package com.passforge.app.autofill

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.graphics.drawable.Icon
import android.os.Build
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.Dataset
import android.service.autofill.Field
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.InlinePresentation
import android.service.autofill.Presentations
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import android.view.Display
import android.view.autofill.AutofillId
import android.view.autofill.AutofillValue
import android.widget.RemoteViews
import androidx.autofill.inline.UiVersions
import androidx.autofill.inline.v1.InlineSuggestionUi
import com.passforge.app.PassForgeApp
import com.passforge.app.R
import com.passforge.app.data.VaultAuthState
import com.passforge.core.domain.ItemContent
import com.passforge.core.domain.VaultItem
import com.passforge.core.totp.TotpEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.util.regex.Pattern

class PassForgeAutofillService : AutofillService() {

    private val matchAllFilter: Pattern by lazy { Pattern.compile(".*", Pattern.DOTALL) }

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback
    ) {
        try {
            if (cancellationSignal.isCanceled) {
                callback.onSuccess(null)
                return
            }

            val windowNode = request.fillContexts.lastOrNull()?.structure?.let { struct ->
                if (struct.windowNodeCount > 0) struct.getWindowNodeAt(struct.windowNodeCount - 1) else null
            }
            val structure = request.fillContexts.lastOrNull()?.structure
            if (structure == null || windowNode == null) {
                callback.onSuccess(null)
                return
            }

            val isManual = (request.flags and FillRequest.FLAG_MANUAL_REQUEST) != 0
            val parsed = AutofillStructureParser.parse(structure, isManualRequest = isManual)

            // Never self-autofill Tesseract's own screens.
            if (parsed.packageName == packageName || parsed.allIds.isEmpty()) {
                callback.onSuccess(null)
                return
            }

            val app = applicationContext as PassForgeApp
            val repo = app.repository
            runBlocking { repo.ensureInitialized() }
            if (cancellationSignal.isCanceled) {
                callback.onSuccess(null)
                return
            }

            val settings = runBlocking { app.preferences.settingsFlow.first() }
            val responseBuilder = FillResponse.Builder()
            val authState = repo.authState.value

            val displayId = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                windowNode.displayId
            } else {
                Display.DEFAULT_DISPLAY
            }
            val allowInline = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && displayId == Display.DEFAULT_DISPLAY
            val inlineReq = if (allowInline) request.inlineSuggestionsRequest else null
            val inlineSpecs = if (allowInline) inlineReq?.inlinePresentationSpecs.orEmpty() else emptyList()
            val maxInline = if (allowInline) inlineReq?.maxSuggestionCount ?: 0 else 0
            var inlineUsed = 0
            fun nextInlineSpec(): android.widget.inline.InlinePresentationSpec? {
                if (!allowInline || inlineUsed >= maxInline || inlineSpecs.isEmpty()) return null
                val spec = inlineSpecs.getOrNull(inlineUsed) ?: inlineSpecs.lastOrNull()
                inlineUsed++
                return spec
            }

            val supportsFillDialog = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                (request.flags and FillRequest.FLAG_SUPPORTS_FILL_DIALOG) != 0
            if (supportsFillDialog && parsed.allIds.isNotEmpty()) {
                responseBuilder.setFillDialogTriggerIds(*parsed.allIds.toTypedArray())
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                    responseBuilder.setShowFillDialogIcon(true)
                }
            }

            val primaryUsernameId = parsed.effectiveUsernameOrFocusId

            if (authState !is VaultAuthState.Unlocked) {
                val unlockIntent = Intent(this, AutofillPickerActivity::class.java).apply {
                    putExtra(AutofillPickerActivity.EXTRA_PACKAGE, parsed.packageName)
                    putExtra(AutofillPickerActivity.EXTRA_DOMAIN, parsed.webDomain)
                    putExtra(AutofillPickerActivity.EXTRA_USERNAME_ID, primaryUsernameId)
                    putExtra(AutofillPickerActivity.EXTRA_PASSWORD_ID, parsed.passwordId)
                    putExtra(AutofillPickerActivity.EXTRA_TOTP_ID, parsed.totpId)
                }
                val pending = PendingIntent.getActivity(
                    this,
                    1001,
                    unlockIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val presentation = createTextPresentation("Unlock Tesseract", "Tap to unlock & autofill")
                val inline = createInlinePresentation(nextInlineSpec(), pending, "Unlock Tesseract")
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val presBuilder = Presentations.Builder()
                        .setMenuPresentation(presentation)
                        .setDialogPresentation(presentation)
                    inline?.let { presBuilder.setInlinePresentation(it) }
                    responseBuilder.setAuthentication(
                        parsed.allIds.toTypedArray(),
                        pending.intentSender,
                        presBuilder.build()
                    )
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && inline != null) {
                    @Suppress("DEPRECATION")
                    responseBuilder.setAuthentication(
                        parsed.allIds.toTypedArray(),
                        pending.intentSender,
                        presentation,
                        inline
                    )
                } else {
                    @Suppress("DEPRECATION")
                    responseBuilder.setAuthentication(
                        parsed.allIds.toTypedArray(),
                        pending.intentSender,
                        presentation
                    )
                }
                callback.onSuccess(responseBuilder.build())
                return
            }

            var datasetCount = 0

            // Direct 2FA / TOTP field autofill — fills live codes on tap without touching clipboard.
            if (parsed.hasTotpField) {
                val matches = repo.findAutofillMatches(parsed.packageName, parsed.webDomain)
                matches.filter { (it.content as ItemContent.Login).totpUri.isNotBlank() }
                    .take(5)
                    .forEachIndexed { idx, item ->
                        val login = item.content as ItemContent.Login
                        val ds = buildTotpDataset(item, login, parsed, nextInlineSpec(), idx)
                        if (ds != null) {
                            responseBuilder.addDataset(ds)
                            datasetCount++
                        }
                    }
            }

            if (parsed.hasLoginFields || (parsed.focusedId != null && !parsed.hasCardFields && !parsed.hasTotpField)) {
                val matches = repo.findAutofillMatches(parsed.packageName, parsed.webDomain)
                matches.take(8).forEachIndexed { idx, item ->
                    val login = item.content as ItemContent.Login
                    val sub = login.email.ifBlank { login.username }.ifBlank { "Login" }
                    val ds = buildLoginDataset(item, login, parsed, nextInlineSpec(), idx, sub)
                    if (ds != null) {
                        responseBuilder.addDataset(ds)
                        datasetCount++
                    }
                }
            }

            if (parsed.hasCardFields) {
                repo.findCreditCards().take(4).forEachIndexed { idx, item ->
                    val card = item.content as ItemContent.CreditCard
                    val ds = buildCardDataset(item, card, parsed, nextInlineSpec(), idx)
                    if (ds != null) {
                        responseBuilder.addDataset(ds)
                        datasetCount++
                    }
                }
            }

            if (parsed.hasIdentityFields) {
                repo.findIdentities().take(4).forEachIndexed { idx, item ->
                    val identity = item.content as ItemContent.Identity
                    val ds = buildIdentityDataset(item, identity, parsed, nextInlineSpec(), idx)
                    if (ds != null) {
                        responseBuilder.addDataset(ds)
                        datasetCount++
                    }
                }
            }

            // Always offer "Open Tesseract" picker dataset on login/TOTP/focused screens.
            if (parsed.hasLoginFields || parsed.hasTotpField || parsed.focusedId != null) {
                val pickerIntent = Intent(this, AutofillPickerActivity::class.java).apply {
                    putExtra(AutofillPickerActivity.EXTRA_PACKAGE, parsed.packageName)
                    putExtra(AutofillPickerActivity.EXTRA_DOMAIN, parsed.webDomain)
                    putExtra(AutofillPickerActivity.EXTRA_USERNAME_ID, primaryUsernameId)
                    putExtra(AutofillPickerActivity.EXTRA_PASSWORD_ID, parsed.passwordId)
                    putExtra(AutofillPickerActivity.EXTRA_TOTP_ID, parsed.totpId)
                }
                val pendingPicker = PendingIntent.getActivity(
                    this,
                    2002,
                    pickerIntent,
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                )
                val pickerSub = if (parsed.hasTotpField) "Search 2FA codes" else "Search all logins"
                val pres = createTextPresentation("Open Tesseract", pickerSub)
                val inline = createInlinePresentation(nextInlineSpec(), pendingPicker, "Tesseract…")
                val pickerDs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    val pBuilder = Presentations.Builder()
                        .setMenuPresentation(pres)
                        .setDialogPresentation(pres)
                    inline?.let { pBuilder.setInlinePresentation(it) }
                    Dataset.Builder(pBuilder.build()).apply {
                        setId("open_tesseract_picker")
                        parsed.allIds.forEach {
                            setField(it, Field.Builder().setFilter(matchAllFilter).build())
                        }
                        setAuthentication(pendingPicker.intentSender)
                    }.build()
                } else {
                    @Suppress("DEPRECATION")
                    Dataset.Builder(pres).apply {
                        setId("open_tesseract_picker")
                        parsed.allIds.forEach { setValue(it, null) }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                            inline?.let { setInlinePresentation(it) }
                        }
                        setAuthentication(pendingPicker.intentSender)
                    }.build()
                }
                responseBuilder.addDataset(pickerDs)
                datasetCount++
            }

            if (settings.autosavePromptEnabled) {
                MultiStepSaveState.attachSaveInfo(
                    responseBuilder = responseBuilder,
                    request = request,
                    cluster = parsed.cluster,
                    packageName = parsed.packageName,
                    webDomain = parsed.webDomain
                )
            }

            if (cancellationSignal.isCanceled) {
                callback.onSuccess(null)
                return
            }
            callback.onSuccess(if (datasetCount > 0) responseBuilder.build() else null)
        } catch (_: Throwable) {
            callback.onSuccess(null)
        }
    }

    override fun onSaveRequest(request: SaveRequest, callback: SaveCallback) {
        val data = MultiStepSaveState.extractSaveData(request)
        if (data == null) {
            callback.onSuccess()
            return
        }
        val launched = runCatching {
            val saveIntent = Intent(this, AutoSaveActivity::class.java).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                putExtra(AutoSaveActivity.EXTRA_PACKAGE, data.packageName)
                putExtra(AutoSaveActivity.EXTRA_DOMAIN, data.domain)
                putExtra(AutoSaveActivity.EXTRA_USERNAME, data.username)
                putExtra(AutoSaveActivity.EXTRA_PASSWORD, data.password)
            }
            startActivity(saveIntent)
        }.isSuccess
        if (launched) {
            callback.onSuccess()
        } else {
            callback.onFailure("Could not open Tesseract to save login")
        }
    }

    private fun buildTotpDataset(
        item: VaultItem,
        login: ItemContent.Login,
        parsed: ParsedAutofillFields,
        inlineSpec: android.widget.inline.InlinePresentationSpec?,
        idx: Int
    ): Dataset? {
        val totpId = parsed.totpId ?: return null
        val totp = TotpEngine.generateCode(login.totpUri).getOrNull() ?: return null
        val builder = Dataset.Builder().setId("totp_${item.id}")
        val sub = "${totp.code} • 2FA code"
        val pres = createTextPresentation(item.title, sub)
        val pending = PendingIntent.getActivity(
            this,
            6000 + idx,
            Intent(this, AutofillPickerActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val inline = createInlinePresentation(inlineSpec, pending, "${totp.code} • ${item.title}")
        setField(builder, totpId, AutofillValue.forText(totp.code), pres, inline, matchAllFilter)
        return builder.build()
    }

    private fun buildLoginDataset(
        item: VaultItem,
        login: ItemContent.Login,
        parsed: ParsedAutofillFields,
        inlineSpec: android.widget.inline.InlinePresentationSpec?,
        idx: Int,
        subtitle: String
    ): Dataset? {
        val userVal = login.email.ifBlank { login.username }
        val emailVal = login.email.ifBlank { userVal }
        val builder = Dataset.Builder().setId("login_${item.id}")
        val pres = createTextPresentation(item.title, subtitle)
        val pending = PendingIntent.getActivity(
            this,
            3000 + idx,
            Intent(this, AutofillPickerActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val inline = createInlinePresentation(inlineSpec, pending, item.title, subtitle)

        var hasAnyField = false
        val uId = parsed.effectiveUsernameOrFocusId
        if (uId != null && userVal.isNotBlank()) {
            setField(builder, uId, AutofillValue.forText(userVal), pres, inline, matchAllFilter)
            hasAnyField = true
        }
        if (parsed.emailId != null && parsed.emailId != uId && emailVal.isNotBlank()) {
            setField(builder, parsed.emailId, AutofillValue.forText(emailVal), pres, inline, matchAllFilter)
            hasAnyField = true
        }
        if (parsed.passwordId != null && login.password.isNotBlank()) {
            setField(builder, parsed.passwordId, AutofillValue.forText(login.password), pres, inline, matchAllFilter)
            hasAnyField = true
        }
        if (parsed.repeatPasswordId != null && login.password.isNotBlank()) {
            setField(builder, parsed.repeatPasswordId, AutofillValue.forText(login.password), pres, inline, matchAllFilter)
            hasAnyField = true
        }
        return if (hasAnyField) builder.build() else null
    }

    private fun buildCardDataset(
        item: VaultItem,
        card: ItemContent.CreditCard,
        parsed: ParsedAutofillFields,
        inlineSpec: android.widget.inline.InlinePresentationSpec?,
        idx: Int
    ): Dataset? {
        val builder = Dataset.Builder().setId("card_${item.id}")
        val last4 = card.number.takeLast(4)
        val pres = createTextPresentation(item.title, "•••• $last4")
        val pending = PendingIntent.getActivity(
            this,
            4000 + idx,
            Intent(this, AutofillPickerActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val inline = createInlinePresentation(inlineSpec, pending, item.title, "•••• $last4")
        var hasAny = false

        if (parsed.cardNumberId != null && card.number.isNotBlank()) {
            setField(builder, parsed.cardNumberId, AutofillValue.forText(card.number), pres, inline, matchAllFilter)
            hasAny = true
        }
        if (card.cardHolder.isNotBlank()) {
            if (parsed.cardHolderId != null) {
                setField(builder, parsed.cardHolderId, AutofillValue.forText(card.cardHolder), pres, inline, matchAllFilter)
                hasAny = true
            }
            if (parsed.cardHolderFirstId != null && parsed.cardHolderLastId != null) {
                val (first, last) = AutofillValueFormatters.splitCardHolder(card.cardHolder)
                setField(builder, parsed.cardHolderFirstId, AutofillValue.forText(first), pres, inline, matchAllFilter)
                setField(builder, parsed.cardHolderLastId, AutofillValue.forText(last), pres, inline, matchAllFilter)
                hasAny = true
            }
        }
        if (parsed.cardCvvId != null && card.cvv.isNotBlank()) {
            setField(builder, parsed.cardCvvId, AutofillValue.forText(card.cvv), pres, inline, matchAllFilter)
            hasAny = true
        }

        val exp = AutofillValueFormatters.parseExpiration(card.expirationDate)
        if (parsed.cardExpiryId != null && exp != null) {
            val mmYy = "${exp.month}/${exp.shortYear}"
            val mmYyyy = "${exp.month}/${exp.fullYear}"
            val listIdx = AutofillValueFormatters.findListIndex(mmYy, parsed.cardExpiryListOptions)
                ?: AutofillValueFormatters.findListIndex(mmYyyy, parsed.cardExpiryListOptions)
            val valToSet = if (listIdx != null) AutofillValue.forList(listIdx) else AutofillValue.forText(mmYy)
            setField(builder, parsed.cardExpiryId, valToSet, pres, inline, if (listIdx == null) matchAllFilter else null)
            hasAny = true
        } else if (parsed.cardExpiryId != null && card.expirationDate.isNotBlank()) {
            setField(builder, parsed.cardExpiryId, AutofillValue.forText(card.expirationDate), pres, inline, matchAllFilter)
            hasAny = true
        }
        if (parsed.cardExpMonthId != null && exp != null) {
            val listIdx = AutofillValueFormatters.findListIndex(exp.month, parsed.cardExpMonthListOptions)
            val valToSet = if (listIdx != null) AutofillValue.forList(listIdx) else AutofillValue.forText(exp.month)
            setField(builder, parsed.cardExpMonthId, valToSet, pres, inline, if (listIdx == null) matchAllFilter else null)
            hasAny = true
        }
        if (parsed.cardExpYearId != null && exp != null) {
            val yearText = if (parsed.cardExpIsFullYear) exp.fullYear else exp.shortYear
            val listIdx = AutofillValueFormatters.findListIndex(yearText, parsed.cardExpYearListOptions)
            val valToSet = if (listIdx != null) AutofillValue.forList(listIdx) else AutofillValue.forText(yearText)
            setField(builder, parsed.cardExpYearId, valToSet, pres, inline, if (listIdx == null) matchAllFilter else null)
            hasAny = true
        }

        return if (hasAny) builder.build() else null
    }

    private fun buildIdentityDataset(
        item: VaultItem,
        identity: ItemContent.Identity,
        parsed: ParsedAutofillFields,
        inlineSpec: android.widget.inline.InlinePresentationSpec?,
        idx: Int
    ): Dataset? {
        val builder = Dataset.Builder().setId("identity_${item.id}")
        val sub = identity.personal.fullName.ifBlank { identity.personal.email }.ifBlank { "Identity" }
        val pres = createTextPresentation(item.title, sub)
        val pending = PendingIntent.getActivity(
            this,
            5000 + idx,
            Intent(this, AutofillPickerActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val inline = createInlinePresentation(inlineSpec, pending, item.title, sub)
        var hasAny = false

        fun fill(id: AutofillId?, value: String) {
            if (id != null && value.isNotBlank()) {
                setField(builder, id, AutofillValue.forText(value), pres, inline, matchAllFilter)
                hasAny = true
            }
        }

        val personal = identity.personal
        val addr = identity.address
        fill(parsed.identityNameId, personal.fullName)
        fill(parsed.identityFirstNameId, personal.firstName.ifBlank { personal.fullName })
        fill(parsed.identityMiddleNameId, personal.middleName)
        fill(parsed.identityLastNameId, personal.lastName)
        fill(parsed.identityEmailId, personal.email)
        fill(parsed.identityPhoneId, personal.phoneNumber)
        fill(parsed.identityOrganizationId, addr.organization.ifBlank { identity.work.company })
        fill(parsed.identityAddressId, addr.streetAddress)
        fill(parsed.identityCityId, addr.city)
        fill(parsed.identityPostalId, addr.zipOrPostalCode)
        fill(parsed.identityCountryId, addr.countryOrRegion)

        return if (hasAny) builder.build() else null
    }

    private fun setField(
        builder: Dataset.Builder,
        id: AutofillId,
        value: AutofillValue,
        pres: RemoteViews,
        inline: InlinePresentation?,
        filter: Pattern? = null
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val pBuilder = Presentations.Builder()
                .setMenuPresentation(pres)
                .setDialogPresentation(pres)
            inline?.let { pBuilder.setInlinePresentation(it) }
            val fieldBuilder = Field.Builder()
                .setValue(value)
                .setPresentations(pBuilder.build())
            if (filter != null) fieldBuilder.setFilter(filter)
            builder.setField(id, fieldBuilder.build())
        } else {
            @Suppress("DEPRECATION")
            if (filter != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && inline != null) {
                builder.setValue(id, value, filter, pres, inline)
            } else if (filter != null && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                builder.setValue(id, value, filter, pres)
            } else {
                builder.setValue(id, value, pres)
            }
        }
    }

    private fun createTextPresentation(title: String, subtitle: String): RemoteViews =
        RemoteViews(packageName, android.R.layout.simple_list_item_2).apply {
            setTextViewText(android.R.id.text1, title)
            setTextViewText(android.R.id.text2, subtitle)
        }

    @SuppressLint("RestrictedApi")
    private fun createInlinePresentation(
        spec: android.widget.inline.InlinePresentationSpec?,
        pendingIntent: PendingIntent,
        label: String,
        subtitle: String? = null
    ): InlinePresentation? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || spec == null) return null
        return runCatching {
            if (!UiVersions.getVersions(spec.style).contains(UiVersions.INLINE_UI_VERSION_1)) return null
            val contentBuilder = InlineSuggestionUi.newContentBuilder(pendingIntent)
                .setTitle(AutofillValueFormatters.ellipsize(label, 20))
                .setStartIcon(Icon.createWithResource(this, R.mipmap.ic_launcher))
                .setContentDescription(label)
            if (!subtitle.isNullOrBlank()) {
                contentBuilder.setSubtitle(AutofillValueFormatters.ellipsize(subtitle, 22))
            }
            InlinePresentation(contentBuilder.build().slice, spec, false)
        }.getOrNull()
    }
}
