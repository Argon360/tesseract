/*
 * Copyright (c) 2026 Argon360 (Tesseract)
 *
 * Node extraction and form clustering pipeline adapted from Proton Pass Android
 * (protonpass/android-pass, Copyright (c) 2023-2026 Proton AG), GPL-3.0-or-later.
 */

package com.passforge.app.autofill

import android.app.assist.AssistStructure
import android.os.Build
import android.view.View
import android.view.autofill.AutofillId
import java.util.concurrent.atomic.AtomicInteger

data class ParsedAutofillFields(
    val packageName: String?,
    val webDomain: String?,
    val webOrigin: String? = null,
    val isBrowser: Boolean = false,
    val usernameId: AutofillId? = null,
    val usernameValue: String = "",
    val passwordId: AutofillId? = null,
    val passwordValue: String = "",
    val repeatPasswordId: AutofillId? = null,
    val emailId: AutofillId? = null,
    val totpId: AutofillId? = null,
    val focusedId: AutofillId? = null,
    val cardNumberId: AutofillId? = null,
    val cardHolderId: AutofillId? = null,
    val cardHolderFirstId: AutofillId? = null,
    val cardHolderLastId: AutofillId? = null,
    val cardCvvId: AutofillId? = null,
    val cardExpiryId: AutofillId? = null,
    val cardExpiryListOptions: List<String> = emptyList(),
    val cardExpMonthId: AutofillId? = null,
    val cardExpMonthListOptions: List<String> = emptyList(),
    val cardExpYearId: AutofillId? = null,
    val cardExpYearListOptions: List<String> = emptyList(),
    val cardExpIsFullYear: Boolean = false,
    val identityNameId: AutofillId? = null,
    val identityFirstNameId: AutofillId? = null,
    val identityMiddleNameId: AutofillId? = null,
    val identityLastNameId: AutofillId? = null,
    val identityEmailId: AutofillId? = null,
    val identityPhoneId: AutofillId? = null,
    val identityOrganizationId: AutofillId? = null,
    val identityAddressId: AutofillId? = null,
    val identityCityId: AutofillId? = null,
    val identityPostalId: AutofillId? = null,
    val identityCountryId: AutofillId? = null
) {
    internal var cluster: FormCluster<AutofillId> = FormCluster.empty()
    internal var allClusters: List<FormCluster<AutofillId>> = emptyList()

    val hasLoginFields: Boolean get() = usernameId != null || passwordId != null || emailId != null
    val hasTotpField: Boolean get() = totpId != null
    val hasCardFields: Boolean get() = cardNumberId != null
    val hasIdentityFields: Boolean
        get() = listOfNotNull(
            identityNameId,
            identityFirstNameId,
            identityLastNameId,
            identityEmailId,
            identityPhoneId,
            identityAddressId,
            identityCityId,
            identityPostalId,
            identityOrganizationId,
            identityCountryId
        ).size >= 2
    val effectiveUsernameOrFocusId: AutofillId? get() = usernameId ?: emailId ?: focusedId
    val allIds: List<AutofillId>
        get() = listOfNotNull(
            usernameId,
            emailId,
            passwordId,
            repeatPasswordId,
            totpId,
            focusedId,
            cardNumberId,
            cardHolderId,
            cardHolderFirstId,
            cardHolderLastId,
            cardCvvId,
            cardExpiryId,
            cardExpMonthId,
            cardExpYearId,
            identityNameId,
            identityFirstNameId,
            identityMiddleNameId,
            identityLastNameId,
            identityEmailId,
            identityPhoneId,
            identityOrganizationId,
            identityAddressId,
            identityCityId,
            identityPostalId,
            identityCountryId
        ).distinct()
}

internal enum class AutofillFieldRole {
    CARD_NUMBER,
    CARD_HOLDER,
    CARD_CVV,
    CARD_EXP_MONTH,
    CARD_EXP_YEAR,
    CARD_EXPIRY,
    PASSWORD,
    TOTP,
    USERNAME,
    PERSON_NAME,
    PHONE,
    ADDRESS,
    CITY,
    POSTAL,
    UNKNOWN
}

object AutofillStructureParser {
    private val singleFieldEngine = NodeExtractionEngine<Int>(isManualRequest = false)

    internal fun classifyField(
        hints: List<String>,
        inputType: Int,
        htmlAttrs: Map<String, String>,
        textHint: String
    ): AutofillFieldRole? {
        val explicitPassword = InputTypeInspector.isPasswordVariation(inputType) || htmlAttrs["type"] == "password"
        val rawHints = hints + listOfNotNull(
            textHint.takeIf { it.isNotBlank() },
            htmlAttrs["id"],
            htmlAttrs["name"],
            htmlAttrs["placeholder"],
            htmlAttrs["autocomplete"],
            htmlAttrs["aria-label"]
        )
        if (!explicitPassword && FieldKeywordDictionary.isSearchLike(htmlAttrs["type"], rawHints)) {
            return null
        }

        val probe = RawAutofillNode(
            id = 1,
            nodeKey = 1,
            className = "android.widget.EditText",
            inputType = inputType,
            hintKeywords = listOfNotNull(textHint.takeIf { it.isNotBlank() }),
            autofillHints = hints,
            htmlAttributes = htmlAttrs.map { it.key.lowercase() to it.value.lowercase() },
            htmlTag = if (htmlAttrs.isNotEmpty()) "input" else ""
        )
        val extracted = singleFieldEngine.extract(listOf(probe)).fields.firstOrNull()
        val type = extracted?.type ?: singleFieldEngine.detectBySingleHint(textHint)

        return when (type) {
            AutofillFieldType.CardNumber -> AutofillFieldRole.CARD_NUMBER
            AutofillFieldType.FullName -> if (
                textHint.contains("card", ignoreCase = true) ||
                textHint.contains("cc-name", ignoreCase = true) ||
                textHint.contains("holder", ignoreCase = true)
            ) {
                AutofillFieldRole.CARD_HOLDER
            } else {
                AutofillFieldRole.PERSON_NAME
            }
            AutofillFieldType.CardCvv -> AutofillFieldRole.CARD_CVV
            AutofillFieldType.CardExpirationMM -> AutofillFieldRole.CARD_EXP_MONTH
            AutofillFieldType.CardExpirationYY,
            AutofillFieldType.CardExpirationYYYY -> AutofillFieldRole.CARD_EXP_YEAR
            AutofillFieldType.CardExpirationMMYY -> AutofillFieldRole.CARD_EXPIRY
            AutofillFieldType.Password -> AutofillFieldRole.PASSWORD
            AutofillFieldType.Totp -> AutofillFieldRole.TOTP
            AutofillFieldType.Username,
            AutofillFieldType.Email -> AutofillFieldRole.USERNAME
            AutofillFieldType.Phone -> AutofillFieldRole.PHONE
            AutofillFieldType.Address -> AutofillFieldRole.ADDRESS
            AutofillFieldType.City -> AutofillFieldRole.CITY
            AutofillFieldType.PostalCode -> AutofillFieldRole.POSTAL
            AutofillFieldType.FirstName,
            AutofillFieldType.MiddleName,
            AutofillFieldType.LastName,
            AutofillFieldType.Organization,
            AutofillFieldType.Country,
            AutofillFieldType.SubmitButton,
            AutofillFieldType.Unknown -> AutofillFieldRole.UNKNOWN
        }
    }

    internal fun shouldUseFocusFallback(
        hasUsername: Boolean,
        hasPassword: Boolean,
        hasCardNumber: Boolean,
        isManualRequest: Boolean,
        domain: String?,
        hasFocus: Boolean
    ): Boolean = !hasUsername && !hasPassword && !hasCardNumber &&
        (isManualRequest || (!domain.isNullOrBlank() && hasFocus))

    fun parse(structure: AssistStructure, isManualRequest: Boolean = false): ParsedAutofillFields {
        var pkg: String? = structure.activityComponent?.packageName
        var fallbackDomain: String? = null
        var focusedRawId: AutofillId? = null
        var focusedRawValue = ""
        var focusedRawOrigin: String? = null
        var focusedRawDomain: String? = null
        val fallbackCandidates = mutableListOf<Triple<AutofillId, String, String?>>()
        val keyGen = AtomicInteger(1)

        fun toRawNode(
            node: AssistStructure.ViewNode,
            inheritedOrigin: String?,
            inheritedDomain: String?
        ): RawAutofillNode<AutofillId> {
            if (pkg.isNullOrBlank() && !node.idPackage.isNullOrBlank()) {
                pkg = node.idPackage
            }
            val nodeDomain = node.webDomain?.takeIf { it.isNotBlank() }
            if (fallbackDomain.isNullOrBlank() && nodeDomain != null) {
                fallbackDomain = nodeDomain
            }
            val nodeOrigin = nodeDomain?.let { d ->
                val scheme = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    node.webScheme?.takeIf { it.isNotBlank() } ?: "https"
                } else {
                    "https"
                }
                "$scheme://$d"
            }

            val htmlTag = node.htmlInfo?.tag?.lowercase().orEmpty()
            val htmlAttrs = node.htmlInfo?.attributes
                ?.filter { it.first != null && it.second != null && it.first.isNotBlank() && it.second.isNotBlank() }
                ?.map { it.first.lowercase() to it.second.lowercase() }
                .orEmpty()
            val hints = node.autofillHints
                ?.filter { !it.isNullOrBlank() }
                ?.map { it.trim() }
                .orEmpty()
            val hintKeywords = buildList {
                node.text?.toString()?.takeIf { it.isNotBlank() }?.let(::add)
                node.idEntry?.takeIf { it.isNotBlank() }?.let(::add)
                node.hint?.takeIf { it.isNotBlank() }?.let(::add)
                node.contentDescription?.toString()?.takeIf { it.isNotBlank() }?.let(::add)
                node.autofillOptions?.forEach { opt ->
                    opt?.toString()?.takeIf { it.isNotBlank() }?.let(::add)
                }
            }
            val listOptions = node.autofillOptions
                ?.mapNotNull { it?.toString() }
                .orEmpty()
            val textValue = node.autofillValue?.takeIf { it.isText }?.textValue?.toString().orEmpty()
            val isImportant = isNodeImportantForAutofill(node)
            val id = node.autofillId
            val effectiveOrigin = nodeOrigin ?: inheritedOrigin
            val effectiveDomain = nodeDomain ?: inheritedDomain

            val raw = RawAutofillNode(
                id = id,
                nodeKey = keyGen.getAndIncrement(),
                className = node.className,
                isImportantForAutofill = isImportant,
                text = node.text?.toString(),
                isFocused = node.isFocused,
                textValue = textValue,
                inputType = node.inputType,
                hintKeywords = hintKeywords,
                autofillHints = hints,
                htmlAttributes = htmlAttrs,
                htmlTag = htmlTag,
                listOptions = listOptions,
                autofillType = node.autofillType,
                origin = nodeOrigin,
                webDomain = nodeDomain
            )

            // Collect non-search editable candidates for manual / 2-step focus fallback.
            if (id != null && raw.isSupportedInput()) {
                val htmlType = htmlAttrs.firstOrNull { it.first == "type" }?.second
                val allHintStrings = hints + hintKeywords + htmlAttrs.map { it.second }
                val explicitPw = InputTypeInspector.isPasswordVariation(node.inputType) || htmlType == "password"
                val isSearch = !explicitPw && FieldKeywordDictionary.isSearchLike(htmlType, allHintStrings)
                if (!isSearch) {
                    if (node.isFocused && focusedRawId == null) {
                        focusedRawId = id
                        focusedRawValue = textValue
                        focusedRawOrigin = effectiveOrigin
                        focusedRawDomain = effectiveDomain
                    }
                    fallbackCandidates.add(Triple(id, textValue, effectiveDomain))
                }
            }

            val children = if (node.childCount > 0) {
                (0 until node.childCount).map { idx ->
                    toRawNode(node.getChildAt(idx), effectiveOrigin, effectiveDomain)
                }
            } else {
                emptyList()
            }
            return raw.copy(children = children)
        }

        val roots = (0 until structure.windowNodeCount).map { idx ->
            toRawNode(structure.getWindowNodeAt(idx).rootViewNode, null, null)
        }

        val isBrowser = isBrowserPackage(pkg)
        val extraction = NodeExtractionEngine<AutofillId>(isManualRequest = isManualRequest)
            .extract(roots, packageName = pkg)
        val clusters = FormClusterer.cluster(extraction.fields)
        val focusedCluster = clusters.focusedCluster()

        val focusedExtracted = extraction.fields.firstOrNull { it.isFocused }
        val resolvedOrigin = focusedCluster.origin() ?: extraction.mainOrigin() ?: focusedRawOrigin
        val resolvedDomain = focusedCluster.webDomain() ?: extraction.mainWebDomain() ?: focusedRawDomain ?: fallbackDomain

        var usernameId: AutofillId? = null
        var usernameVal = ""
        var emailId: AutofillId? = null
        var passwordId: AutofillId? = null
        var passwordVal = ""
        var repeatPasswordId: AutofillId? = null
        var totpId: AutofillId? = null
        var cardNumberId: AutofillId? = null
        var cardHolderId: AutofillId? = null
        var cardHolderFirstId: AutofillId? = null
        var cardHolderLastId: AutofillId? = null
        var cardCvvId: AutofillId? = null
        var cardExpiryId: AutofillId? = null
        var cardExpiryOptions: List<String> = emptyList()
        var cardExpMonthId: AutofillId? = null
        var cardExpMonthOptions: List<String> = emptyList()
        var cardExpYearId: AutofillId? = null
        var cardExpYearOptions: List<String> = emptyList()
        var cardExpIsFullYear = false
        var identityNameId: AutofillId? = null
        var identityFirstNameId: AutofillId? = null
        var identityMiddleNameId: AutofillId? = null
        var identityLastNameId: AutofillId? = null
        var identityEmailId: AutofillId? = null
        var identityPhoneId: AutofillId? = null
        var identityOrganizationId: AutofillId? = null
        var identityAddressId: AutofillId? = null
        var identityCityId: AutofillId? = null
        var identityPostalId: AutofillId? = null
        var identityCountryId: AutofillId? = null

        fun applyLogin(login: FormCluster.Login<AutofillId>) {
            when (login) {
                is FormCluster.Login.UsernameAndPassword -> {
                    usernameId = login.username.id
                    usernameVal = login.username.textValue
                    passwordId = login.password.id
                    passwordVal = login.password.textValue
                }
                is FormCluster.Login.OnlyUsername -> {
                    usernameId = login.username.id
                    usernameVal = login.username.textValue
                }
                is FormCluster.Login.OnlyPassword -> {
                    passwordId = login.password.id
                    passwordVal = login.password.textValue
                }
            }
        }

        fun applySignUp(signUp: FormCluster.SignUp<AutofillId>) {
            usernameId = signUp.username.id
            usernameVal = signUp.username.textValue
            emailId = signUp.email?.id
            passwordId = signUp.password.id
            passwordVal = signUp.password.textValue
            repeatPasswordId = signUp.repeatPassword.id
        }

        fun applyCreditCard(card: FormCluster.CreditCard<AutofillId>) {
            cardNumberId = card.cardNumber.id
            cardCvvId = card.cvv?.id
            when (val holder = card.cardHolder) {
                is FormCluster.CreditCard.CardHolder.SingleField -> cardHolderId = holder.field.id
                is FormCluster.CreditCard.CardHolder.FirstNameLastName -> {
                    cardHolderFirstId = holder.firstName.id
                    cardHolderLastId = holder.lastName.id
                }
                null -> Unit
            }
            when (val exp = card.expiration) {
                is FormCluster.CreditCard.Expiration.MmYySameField -> {
                    cardExpiryId = exp.field.id
                    cardExpiryOptions = exp.field.listOptions
                }
                is FormCluster.CreditCard.Expiration.MmYyDifferentFields -> {
                    cardExpMonthId = exp.month.id
                    cardExpMonthOptions = exp.month.listOptions
                    cardExpYearId = exp.year.id
                    cardExpYearOptions = exp.year.listOptions
                    cardExpIsFullYear = false
                }
                is FormCluster.CreditCard.Expiration.MmYyyyDifferentFields -> {
                    cardExpMonthId = exp.month.id
                    cardExpMonthOptions = exp.month.listOptions
                    cardExpYearId = exp.year.id
                    cardExpYearOptions = exp.year.listOptions
                    cardExpIsFullYear = true
                }
                null -> Unit
            }
        }

        fun applyIdentity(identity: FormCluster.Identity<AutofillId>) {
            identityNameId = identity.fullName?.id
            identityFirstNameId = identity.firstName?.id
            identityMiddleNameId = identity.middleName?.id
            identityLastNameId = identity.lastName?.id
            identityEmailId = identity.email?.id
            identityPhoneId = identity.phoneNumber?.id
            identityOrganizationId = identity.organization?.id
            identityAddressId = identity.address?.id
            identityCityId = identity.city?.id
            identityPostalId = identity.postalCode?.id
            identityCountryId = identity.country?.id
        }

        when (focusedCluster) {
            is FormCluster.Login -> applyLogin(focusedCluster)
            is FormCluster.SignUp -> applySignUp(focusedCluster)
            is FormCluster.Totp -> totpId = focusedCluster.field.id
            is FormCluster.CreditCard -> applyCreditCard(focusedCluster)
            is FormCluster.Identity -> applyIdentity(focusedCluster)
            FormCluster.Empty -> Unit
        }

        // Also surface same-origin credit card or identity clusters when appropriate without cross-origin leakage.
        val sameOriginClusters = clusters.filter { it !== focusedCluster && it.origin() == resolvedOrigin }
        sameOriginClusters.forEach { other ->
            when (other) {
                is FormCluster.CreditCard -> if (cardNumberId == null) applyCreditCard(other)
                is FormCluster.Identity -> if (
                    identityNameId == null && identityAddressId == null && identityFirstNameId == null
                ) {
                    applyIdentity(other)
                }
                is FormCluster.Totp -> if (totpId == null) totpId = other.field.id
                else -> Unit
            }
        }

        val effectiveFocusedId = focusedExtracted?.id ?: focusedRawId

        // Manual long-press or 2-step browser login fallback on non-search inputs.
        if (shouldUseFocusFallback(
                hasUsername = usernameId != null || emailId != null,
                hasPassword = passwordId != null || totpId != null,
                hasCardNumber = cardNumberId != null,
                isManualRequest = isManualRequest,
                domain = resolvedDomain,
                hasFocus = effectiveFocusedId != null
            )
        ) {
            val chosenId = effectiveFocusedId ?: fallbackCandidates.firstOrNull()?.first
            if (chosenId != null) {
                usernameId = chosenId
                usernameVal = focusedRawValue.ifEmpty {
                    fallbackCandidates.firstOrNull { it.first == chosenId }?.second.orEmpty()
                }
            }
        }

        return ParsedAutofillFields(
            packageName = pkg,
            webDomain = resolvedDomain,
            webOrigin = resolvedOrigin,
            isBrowser = isBrowser,
            usernameId = usernameId,
            usernameValue = usernameVal,
            passwordId = passwordId,
            passwordValue = passwordVal,
            repeatPasswordId = repeatPasswordId,
            emailId = emailId,
            totpId = totpId,
            focusedId = effectiveFocusedId,
            cardNumberId = cardNumberId,
            cardHolderId = cardHolderId,
            cardHolderFirstId = cardHolderFirstId,
            cardHolderLastId = cardHolderLastId,
            cardCvvId = cardCvvId,
            cardExpiryId = cardExpiryId,
            cardExpiryListOptions = cardExpiryOptions,
            cardExpMonthId = cardExpMonthId,
            cardExpMonthListOptions = cardExpMonthOptions,
            cardExpYearId = cardExpYearId,
            cardExpYearListOptions = cardExpYearOptions,
            cardExpIsFullYear = cardExpIsFullYear,
            identityNameId = identityNameId,
            identityFirstNameId = identityFirstNameId,
            identityMiddleNameId = identityMiddleNameId,
            identityLastNameId = identityLastNameId,
            identityEmailId = identityEmailId,
            identityPhoneId = identityPhoneId,
            identityOrganizationId = identityOrganizationId,
            identityAddressId = identityAddressId,
            identityCityId = identityCityId,
            identityPostalId = identityPostalId,
            identityCountryId = identityCountryId
        ).also {
            it.cluster = focusedCluster
            it.allClusters = clusters
        }
    }

    private fun isNodeImportantForAutofill(node: AssistStructure.ViewNode): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            when (node.importantForAutofill) {
                View.IMPORTANT_FOR_AUTOFILL_AUTO,
                View.IMPORTANT_FOR_AUTOFILL_YES,
                View.IMPORTANT_FOR_AUTOFILL_YES_EXCLUDE_DESCENDANTS -> true
                else -> false
            }
        } else {
            true
        }
}
