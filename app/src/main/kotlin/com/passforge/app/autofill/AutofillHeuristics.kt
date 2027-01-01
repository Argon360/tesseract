/*
 * Copyright (c) 2026 Argon360 (Tesseract)
 *
 * Heuristics, multilingual field dictionaries, context traversal, and form
 * clustering rules adapted from Proton Pass Android (protonpass/android-pass,
 * Copyright (c) 2023-2026 Proton AG), licensed under GPL-3.0-or-later.
 *
 * Tesseract is free software: you can redistribute it and/or modify it under
 * the terms of the GNU General Public License as published by the Free Software
 * Foundation, either version 3 of the License, or (at your option) any later
 * version.
 */

package com.passforge.app.autofill

import android.text.InputType
import android.view.View
import java.text.Normalizer
import kotlin.math.absoluteValue

/**
 * Known Android browser package names for domain isolation, autosave gating,
 * and cross-origin checks. Adapted from Proton Pass `BrowserList.kt`.
 */
val BROWSER_PACKAGES: Set<String> = setOf(
    "alook.browser",
    "alook.browser.google",
    "app.vanadium.browser",
    "app.vanadium.webview",
    "com.aloha.browser",
    "com.alohamobile.browser",
    "com.amazon.cloud9",
    "com.android.browser",
    "com.android.chrome",
    "com.avast.android.secure.browser",
    "com.avg.android.secure.browser",
    "com.brave.browser",
    "com.brave.browser_beta",
    "com.brave.browser_default",
    "com.chrome.beta",
    "com.chrome.canary",
    "com.chrome.dev",
    "com.cookiegames.smartcookie",
    "com.cookiejarapps.android.smartcookieweb",
    "com.duckduckgo.mobile.android",
    "com.ecosia.android",
    "com.google.android.apps.chrome",
    "com.google.android.captiveportallogin",
    "com.iode.firefox",
    "com.jamal2367.styx",
    "com.kiwibrowser.browser",
    "com.microsoft.emmx",
    "com.microsoft.emmx.beta",
    "com.mmbox.browser",
    "com.mmbox.xbrowser",
    "com.mycompany.app.soulbrowser",
    "com.naver.whale",
    "com.opera.browser",
    "com.opera.browser.beta",
    "com.opera.gx",
    "com.opera.mini.native",
    "com.opera.mini.native.beta",
    "com.opera.touch",
    "com.qflair.browserq",
    "com.qwant.liberty",
    "com.sec.android.app.sbrowser",
    "com.sec.android.app.sbrowser.beta",
    "com.startpage.app",
    "com.stoutner.privacybrowser.free",
    "com.stoutner.privacybrowser.standard",
    "com.vivaldi.browser",
    "com.vivaldi.browser.snapshot",
    "com.vivaldi.browser.sopranos",
    "com.yandex.browser",
    "com.z28j.feel",
    "dev.sk2andy.materialbrowser",
    "io.github.forkmaintainers.iceraven",
    "mark.via",
    "mark.via.gp",
    "net.quetta.browser",
    "net.slions.fulguris.full.download",
    "net.slions.fulguris.full.playstore",
    "net.waterfox.android.release",
    "org.adblockplus.browser",
    "org.adblockplus.browser.beta",
    "org.bromite.bromite",
    "org.bromite.chromium",
    "org.chromium.chrome",
    "org.cromite.cromite",
    "org.cromite.webview",
    "org.codeaurora.swe.browser",
    "org.gnu.icecat",
    "org.ironfoxoss.ironfox",
    "org.mozilla.fenix",
    "org.mozilla.fennec_fdroid",
    "org.mozilla.firefox",
    "org.mozilla.firefox_beta",
    "org.mozilla.focus",
    "org.mozilla.reference.browser",
    "org.mozilla.rocket",
    "org.torproject.torbrowser",
    "org.torproject.torbrowser_alpha",
    "org.ungoogled.chromium.extensions.stable",
    "org.ungoogled.chromium.stable",
    "us.spotco.fennec_dos"
)

/** Packages where offering credential autosave is unsafe or noisy. */
val FORBIDDEN_AUTOSAVE_PACKAGES: Set<String> = setOf(
    "com.android.settings"
)

fun isBrowserPackage(packageName: String?): Boolean {
    if (packageName.isNullOrBlank()) return false
    return packageName.lowercase() in BROWSER_PACKAGES
}

internal enum class AutofillFieldType {
    Username,
    Email,
    Password,
    Totp,
    CardNumber,
    CardCvv,
    CardExpirationMMYY,
    CardExpirationMM,
    CardExpirationYY,
    CardExpirationYYYY,
    FirstName,
    MiddleName,
    LastName,
    FullName,
    Address,
    City,
    PostalCode,
    Phone,
    Organization,
    Country,
    SubmitButton,
    Unknown
}

internal sealed interface DetectionType {
    data object ExactMatch : DetectionType
    data class ContextMatch(val isContextBeforeField: Boolean) : DetectionType
}

/**
 * Pure Kotlin representation of an AssistStructure node so extraction and
 * clustering can be exhaustively tested in plain JVM unit tests.
 */
internal data class RawAutofillNode<ID>(
    val id: ID?,
    val nodeKey: Int,
    val className: String? = null,
    val isImportantForAutofill: Boolean = true,
    val text: String? = null,
    val isFocused: Boolean = false,
    val textValue: String = "",
    val inputType: Int = 0,
    val hintKeywords: List<String> = emptyList(),
    val autofillHints: List<String> = emptyList(),
    val htmlAttributes: List<Pair<String, String>> = emptyList(),
    val htmlTag: String = "",
    val listOptions: List<String> = emptyList(),
    val autofillType: Int = View.AUTOFILL_TYPE_NONE,
    val children: List<RawAutofillNode<ID>> = emptyList(),
    val origin: String? = null,
    val webDomain: String? = null
) {
    fun isSupportedInput(): Boolean = when {
        className == "android.widget.EditText" -> true
        className == "android.widget.AutoCompleteTextView" -> true
        className?.contains("EditText", ignoreCase = true) == true -> true
        htmlTag.equals("input", ignoreCase = true) -> {
            val type = htmlAttributes.firstOrNull { it.first == "type" }?.second.orEmpty()
            type !in NON_TEXT_HTML_INPUT_TYPES
        }
        else -> false
    }

    companion object {
        private val NON_TEXT_HTML_INPUT_TYPES = setOf(
            "button", "submit", "reset", "checkbox", "radio", "file", "image", "hidden", "range", "color"
        )
    }
}

internal data class ExtractedField<out ID>(
    val id: ID,
    val nodeKey: Int,
    val type: AutofillFieldType,
    val detectionType: DetectionType,
    val textValue: String,
    val text: String?,
    val isFocused: Boolean,
    val parentPath: List<Int>,
    val origin: String?,
    val webDomain: String?,
    val listOptions: List<String>
) {
    fun hasSameOrigin(other: ExtractedField<*>): Boolean = origin == other.origin
}

internal sealed interface FormCluster<out ID> {
    fun isFocused(): Boolean
    fun fields(): List<ExtractedField<ID>>
    fun origin(): String? = fields().firstOrNull()?.origin
    fun webDomain(): String? = fields().firstOrNull()?.webDomain

    data object Empty : FormCluster<Nothing> {
        override fun isFocused(): Boolean = false
        override fun fields(): List<ExtractedField<Nothing>> = emptyList()
    }

    sealed interface Login<out ID> : FormCluster<ID> {
        override fun isFocused(): Boolean = fields().any { it.isFocused }

        data class OnlyUsername<out ID>(val username: ExtractedField<ID>) : Login<ID> {
            override fun fields(): List<ExtractedField<ID>> = listOf(username)
        }

        data class OnlyPassword<out ID>(val password: ExtractedField<ID>) : Login<ID> {
            override fun fields(): List<ExtractedField<ID>> = listOf(password)
        }

        data class UsernameAndPassword<out ID>(
            val username: ExtractedField<ID>,
            val password: ExtractedField<ID>
        ) : Login<ID> {
            override fun fields(): List<ExtractedField<ID>> = listOf(username, password)
        }
    }

    data class SignUp<out ID>(
        val username: ExtractedField<ID>,
        val password: ExtractedField<ID>,
        val repeatPassword: ExtractedField<ID>,
        val email: ExtractedField<ID>? = null
    ) : FormCluster<ID> {
        override fun isFocused(): Boolean = fields().any { it.isFocused }
        override fun fields(): List<ExtractedField<ID>> = listOfNotNull(username, email, password, repeatPassword)
    }

    data class Totp<out ID>(val field: ExtractedField<ID>) : FormCluster<ID> {
        override fun isFocused(): Boolean = field.isFocused
        override fun fields(): List<ExtractedField<ID>> = listOf(field)
    }

    data class CreditCard<out ID>(
        val cardNumber: ExtractedField<ID>,
        val cardHolder: CardHolder<ID>? = null,
        val cvv: ExtractedField<ID>? = null,
        val expiration: Expiration<ID>? = null
    ) : FormCluster<ID> {
        sealed interface CardHolder<out ID> {
            fun fields(): List<ExtractedField<ID>>
            data class SingleField<out ID>(val field: ExtractedField<ID>) : CardHolder<ID> {
                override fun fields(): List<ExtractedField<ID>> = listOf(field)
            }
            data class FirstNameLastName<out ID>(
                val firstName: ExtractedField<ID>,
                val lastName: ExtractedField<ID>
            ) : CardHolder<ID> {
                override fun fields(): List<ExtractedField<ID>> = listOf(firstName, lastName)
            }
        }

        sealed interface Expiration<out ID> {
            fun fields(): List<ExtractedField<ID>>
            data class MmYySameField<out ID>(val field: ExtractedField<ID>) : Expiration<ID> {
                override fun fields(): List<ExtractedField<ID>> = listOf(field)
            }
            data class MmYyDifferentFields<out ID>(
                val month: ExtractedField<ID>,
                val year: ExtractedField<ID>
            ) : Expiration<ID> {
                override fun fields(): List<ExtractedField<ID>> = listOf(month, year)
            }
            data class MmYyyyDifferentFields<out ID>(
                val month: ExtractedField<ID>,
                val year: ExtractedField<ID>
            ) : Expiration<ID> {
                override fun fields(): List<ExtractedField<ID>> = listOf(month, year)
            }
        }

        override fun isFocused(): Boolean = fields().any { it.isFocused }
        override fun fields(): List<ExtractedField<ID>> = buildList {
            add(cardNumber)
            cardHolder?.let { addAll(it.fields()) }
            cvv?.let(::add)
            expiration?.let { addAll(it.fields()) }
        }
    }

    data class Identity<out ID>(
        val fullName: ExtractedField<ID>? = null,
        val firstName: ExtractedField<ID>? = null,
        val middleName: ExtractedField<ID>? = null,
        val lastName: ExtractedField<ID>? = null,
        val email: ExtractedField<ID>? = null,
        val address: ExtractedField<ID>? = null,
        val city: ExtractedField<ID>? = null,
        val postalCode: ExtractedField<ID>? = null,
        val phoneNumber: ExtractedField<ID>? = null,
        val organization: ExtractedField<ID>? = null,
        val country: ExtractedField<ID>? = null
    ) : FormCluster<ID> {
        override fun isFocused(): Boolean = fields().any { it.isFocused }
        override fun fields(): List<ExtractedField<ID>> = listOfNotNull(
            fullName,
            firstName,
            middleName,
            lastName,
            email,
            address,
            city,
            postalCode,
            phoneNumber,
            organization,
            country
        )
    }

    companion object {
        fun <ID> empty(): FormCluster<ID> = Empty
    }
}

internal fun <ID> List<FormCluster<ID>>.focusedCluster(): FormCluster<ID> =
    firstOrNull { it.isFocused() } ?: firstOrNull() ?: FormCluster.empty()

internal object InputTypeInspector {
    private const val TEXT_FLAG_AUTO_CORRECT = 0x00008000
    private const val TEXT_FLAG_MULTI_LINE = 0x00020000
    private const val TEXT_FLAG_IME_MULTI_LINE = 0x00040000

    fun isMultiline(inputType: Int): Boolean =
        (inputType and TEXT_FLAG_MULTI_LINE) != 0 || (inputType and TEXT_FLAG_IME_MULTI_LINE) != 0

    fun hasAutoCorrect(inputType: Int): Boolean = (inputType and TEXT_FLAG_AUTO_CORRECT) != 0

    fun isPasswordVariation(inputType: Int): Boolean {
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (inputClass) {
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            else -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
        }
    }

    fun isEmailVariation(inputType: Int): Boolean {
        if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
            variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
    }

    fun isPersonNameVariation(inputType: Int): Boolean {
        if ((inputType and InputType.TYPE_MASK_CLASS) != InputType.TYPE_CLASS_TEXT) return false
        return (inputType and InputType.TYPE_MASK_VARIATION) == InputType.TYPE_TEXT_VARIATION_PERSON_NAME
    }

    fun isPhoneClass(inputType: Int): Boolean =
        (inputType and InputType.TYPE_MASK_CLASS) == InputType.TYPE_CLASS_PHONE
}

internal object FieldKeywordDictionary {
    private const val MOZILLA_BROWSER_PREFIX = "mozac"
    private val DEFAULT_DENIED = setOf("composer", "message", MOZILLA_BROWSER_PREFIX)
    val DENIED_USERNAME_KEYWORDS = setOf("connectionsroletag", "toot_text", "toottext")
    val DENIED_SEARCH_KEYWORDS = setOf("search", "buscar", "urlbar")
    private val PHONE_KEYWORDS = setOf("phone", "teleph", "mobile", "cellphone", "telef", "movil", "celular")
    private val ADDRESS_KEYWORDS = setOf("address", "street", "home", "house", "direccion", "calle", "casa", "adresse")
    private val EMAIL_KEYWORDS = setOf("email")
    private val COUNTRY_KEYWORDS = setOf("country", "pais", "pays")

    private val DIACRITICS_REGEX = Regex("\\p{InCombiningDiacriticalMarks}+")
    private val REGEX_OPTIONS = setOf(RegexOption.IGNORE_CASE)

    val USERNAME_REGEX = Regex(
        "(?:(?:n(?:ouvelleses|uevase|ewses)s|iniciarses|connex)io|anmeldedate|sign[io])n|in(?:iciarsessao|troduce)|a(?:uthenticate|nmeld(?:ung|en))|authentifier|s(?:econnect|identifi)er|novasessao|(?:introduci|conecta|entr[ae])r|prihlasit|connect|acceder|login",
        REGEX_OPTIONS
    )
    val EMAIL_REGEX = Regex("co(?:urriel|rrei?o)|email", REGEX_OPTIONS)
    val FULL_NAME_REGEX = Regex("(?<!user)(?<!last)(name|\\b(nom(?:bre)?(?:complet)?)\\b)", REGEX_OPTIONS)

    data class Rule(
        val fieldType: AutofillFieldType,
        val allowed: Set<String>,
        val denied: Set<String>
    )

    private fun rule(
        type: AutofillFieldType,
        allowed: Set<String>,
        denied: Set<String> = emptySet()
    ) = Rule(type, allowed, denied + DEFAULT_DENIED)

    // Order is intentional: specific card/OTP fields precede broad username/address matches.
    val rules: List<Rule> = listOf(
        rule(
            type = AutofillFieldType.CardNumber,
            allowed = setOf("cardnumber", "cardnum", "ccnumber", "inputcard", "numerodetarjeta")
        ),
        rule(
            type = AutofillFieldType.CardCvv,
            allowed = setOf("cvc", "cvv", "cccsc", "securitycode")
        ),
        rule(
            type = AutofillFieldType.CardExpirationMMYY,
            allowed = setOf("mmyy", "mmaa", "ccexp", "expdate", "expirationdate")
        ),
        rule(
            type = AutofillFieldType.CardExpirationMM,
            allowed = setOf("cardmonth", "expmonth", "ccexpmonth", "expirationmonth", "expirationdatemonth", "mesmm")
        ),
        rule(
            type = AutofillFieldType.CardExpirationYYYY,
            allowed = setOf("4digityear", "yyyy")
        ),
        rule(
            type = AutofillFieldType.CardExpirationYY,
            allowed = setOf("cardyear", "expyear", "ccexpyear", "expirationyear", "expirationdateyear", "yy", "anoaa")
        ),
        rule(
            type = AutofillFieldType.Password,
            allowed = setOf("password", "passcode", "passwd", "pwd", "newpassword", "currentpassword"),
            denied = DENIED_SEARCH_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Totp,
            allowed = setOf("totp", "onetimecode", "2fa", "mfa", "tfa", "otp"),
            denied = DENIED_SEARCH_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Username,
            allowed = setOf(
                View.AUTOFILL_HINT_USERNAME,
                "username",
                "identifier",
                "accountname",
                "userid"
            ),
            denied = DENIED_USERNAME_KEYWORDS + DENIED_SEARCH_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Email,
            allowed = EMAIL_KEYWORDS,
            denied = DENIED_USERNAME_KEYWORDS + DENIED_SEARCH_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.FirstName,
            allowed = setOf("firstname", "givenname")
        ),
        rule(
            type = AutofillFieldType.MiddleName,
            allowed = setOf("middlename", "additionalname")
        ),
        rule(
            type = AutofillFieldType.LastName,
            allowed = setOf("lastname", "familyname")
        ),
        rule(
            type = AutofillFieldType.FullName,
            allowed = setOf("cardholder", "cardname", "holdername", "ccname", "namefull", "fullname", "nameoncard")
        ),
        rule(
            type = AutofillFieldType.City,
            allowed = setOf("city", "ciudad", "ville", "addresslevel2"),
            denied = PHONE_KEYWORDS + setOf("street", "calle", "rue")
        ),
        rule(
            type = AutofillFieldType.PostalCode,
            allowed = setOf("postal", "zip", "zipcode", "postcode"),
            denied = setOf("address", "direccion", "adresse")
        ),
        rule(
            type = AutofillFieldType.Address,
            allowed = ADDRESS_KEYWORDS,
            denied = setOf("line2", "linea2", "ligne2", "button") + EMAIL_KEYWORDS + PHONE_KEYWORDS + COUNTRY_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Phone,
            allowed = PHONE_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Country,
            allowed = COUNTRY_KEYWORDS
        ),
        rule(
            type = AutofillFieldType.Organization,
            allowed = setOf("organi", "company", "business")
        )
    )

    fun sanitizeHint(raw: String): String {
        val stripped = raw.lowercase()
            .replace("-", "")
            .replace("_", "")
            .replace("/", "")
            .replace(" ", "")
        val normalized = Normalizer.normalize(stripped, Normalizer.Form.NFD)
        return DIACRITICS_REGEX.replace(normalized, "")
    }

    fun matchKeywords(sanitizedValues: List<String>): AutofillFieldType {
        for (rule in rules) {
            for (value in sanitizedValues) {
                if (value.isBlank()) continue
                if (rule.denied.any { value.contains(it) }) continue
                if (rule.allowed.any { value.contains(it) }) {
                    return rule.fieldType
                }
            }
        }
        return AutofillFieldType.Unknown
    }

    fun isAllowed(fieldType: AutofillFieldType, rawHints: List<String>): Boolean {
        val rule = rules.firstOrNull { it.fieldType == fieldType } ?: return true
        for (raw in rawHints) {
            val lowered = raw.lowercase()
            val sanitized = sanitizeHint(raw)
            if (rule.denied.any { lowered.contains(it) || sanitized.contains(it) }) {
                return false
            }
        }
        return true
    }

    fun isSearchLike(htmlType: String?, rawHints: List<String>): Boolean {
        if (htmlType == "search") return true
        return rawHints.any { raw ->
            val lowered = raw.lowercase()
            val sanitized = sanitizeHint(raw)
            lowered.contains("search") ||
                lowered.contains("buscar") ||
                lowered.contains("url_bar") ||
                sanitized.contains("urlbar") ||
                lowered.contains("mozac")
        }
    }
}

internal class NodeExtractionEngine<ID>(
    private val isManualRequest: Boolean = false
) {
    data class ExtractionResult<ID>(
        val fields: List<ExtractedField<ID>>
    ) {
        fun mainOrigin(): String? =
            fields.firstOrNull { it.isFocused && !it.origin.isNullOrBlank() }?.origin
                ?: fields.firstOrNull { !it.origin.isNullOrBlank() }?.origin

        fun mainWebDomain(): String? =
            fields.firstOrNull { it.isFocused && !it.webDomain.isNullOrBlank() }?.webDomain
                ?: fields.firstOrNull { !it.webDomain.isNullOrBlank() }?.webDomain
    }

    private data class ForbiddenAppCriteria(
        val targetHints: List<String>,
        val targetInputTypes: List<Int>
    )

    private data class TraversalContext<ID>(
        val node: RawAutofillNode<ID>,
        val parent: TraversalContext<ID>?,
        val siblingsByProximity: Map<Int, List<RawAutofillNode<ID>>>,
        val parentPath: List<Int>,
        val parentOrigin: String?,
        val parentDomain: String?
    )

    private val extractedFields = mutableListOf<ExtractedField<ID>>()
    private val extractedKeys = mutableSetOf<Int>()
    private var detectedOrigin: String? = null
    private var detectedDomain: String? = null
    private var inCreditCardContext = false

    private val proximityComparator = Comparator<Int> { a, b ->
        val absCmp = a.absoluteValue.compareTo(b.absoluteValue)
        if (absCmp != 0) absCmp else a.compareTo(b)
    }

    fun extract(
        roots: List<RawAutofillNode<ID>>,
        packageName: String? = null
    ): ExtractionResult<ID> {
        extractedFields.clear()
        extractedKeys.clear()
        detectedOrigin = null
        detectedDomain = null
        inCreditCardContext = false

        val pkg = packageName?.lowercase()
        val forbidden = pkg?.let { FORBIDDEN_APPS[it] }
        if (forbidden != null && roots.any { matchesAllInHierarchy(it, forbidden) }) {
            return ExtractionResult(emptyList())
        }

        roots.forEach { root ->
            traverse(
                TraversalContext(
                    node = root,
                    parent = null,
                    siblingsByProximity = emptyMap(),
                    parentPath = emptyList(),
                    parentOrigin = root.origin,
                    parentDomain = root.webDomain
                )
            )
        }

        val isBrowser = isBrowserPackage(packageName)
        val browserHasOrigins = isBrowser && extractedFields.any { it.origin != null }
        val finalFields = if (detectedOrigin != null && !browserHasOrigins) {
            extractedFields.map { field ->
                if (field.origin == null) {
                    field.copy(origin = detectedOrigin, webDomain = field.webDomain ?: detectedDomain)
                } else {
                    field
                }
            }
        } else {
            extractedFields.toList()
        }

        return ExtractionResult(finalFields)
    }

    private fun traverse(ctx: TraversalContext<ID>) {
        if (detectedOrigin == null && !ctx.node.origin.isNullOrBlank()) {
            detectedOrigin = ctx.node.origin
        }
        if (detectedDomain == null && !ctx.node.webDomain.isNullOrBlank()) {
            detectedDomain = ctx.node.webDomain
        }

        val pathToCurrent = ctx.parentPath + ctx.node.nodeKey
        val nextOrigin = ctx.node.origin?.takeIf { it.isNotBlank() } ?: ctx.parentOrigin
        val nextDomain = ctx.node.webDomain?.takeIf { it.isNotBlank() } ?: ctx.parentDomain

        if (!hasMeaningfulChildren(ctx.node)) {
            extractLeaf(ctx)?.let(::recordField)
        } else {
            ctx.node.children.forEachIndexed { index, child ->
                traverse(
                    TraversalContext(
                        node = child,
                        parent = ctx,
                        siblingsByProximity = elementsByProximity(ctx.node.children, index),
                        parentPath = pathToCurrent,
                        parentOrigin = nextOrigin,
                        parentDomain = nextDomain
                    )
                )
            }
        }
    }

    private fun hasMeaningfulChildren(node: RawAutofillNode<ID>): Boolean {
        if (node.children.size == 1) {
            val child = node.children.first()
            if (child.className == "android.widget.TextView" &&
                child.children.isEmpty() &&
                child.text.isNullOrBlank() &&
                child.autofillHints.all { it.isBlank() }
            ) {
                return false
            }
        }
        return node.children.isNotEmpty()
    }

    private fun recordField(field: ExtractedField<ID>) {
        when (field.type) {
            AutofillFieldType.CardNumber -> inCreditCardContext = true
            AutofillFieldType.CardExpirationMM,
            AutofillFieldType.CardExpirationMMYY,
            AutofillFieldType.CardExpirationYY,
            AutofillFieldType.CardExpirationYYYY -> {
                if (!inCreditCardContext) return
            }
            else -> Unit
        }
        extractedFields.add(field)
        extractedKeys.add(field.nodeKey)
    }

    private fun extractLeaf(ctx: TraversalContext<ID>): ExtractedField<ID>? {
        val node = ctx.node
        val id = node.id ?: return null
        val isSupported = node.isSupportedInput()
        val isImportant = node.isImportantForAutofill || isManualRequest
        if (!isImportant && !isSupported) return null

        val htmlType = node.htmlAttributes.firstOrNull { it.first == "type" }?.second
        val directExplicitPassword = InputTypeInspector.isPasswordVariation(node.inputType) || htmlType == "password"
        val rawHintsForSelf = node.autofillHints + node.hintKeywords + node.htmlAttributes.map { it.second }
        if (!directExplicitPassword && FieldKeywordDictionary.isSearchLike(htmlType, rawHintsForSelf)) {
            return null
        }

        // Discard multiline & autocorrect free-text inputs unless explicitly typed as password/email.
        val isExplicitCredentialInput = directExplicitPassword ||
            InputTypeInspector.isEmailVariation(node.inputType) ||
            htmlType == "email"
        val skipByInputFlags = !isExplicitCredentialInput &&
            (InputTypeInspector.isMultiline(node.inputType) || InputTypeInspector.hasAutoCorrect(node.inputType))

        val directType = if (skipByInputFlags) {
            AutofillFieldType.Unknown
        } else {
            detectDirectFieldType(node)
        }

        val resolvedOrigin = node.origin?.takeIf { it.isNotBlank() } ?: ctx.parentOrigin
        val resolvedDomain = node.webDomain?.takeIf { it.isNotBlank() } ?: ctx.parentDomain

        if (directType != AutofillFieldType.Unknown && directType != AutofillFieldType.SubmitButton) {
            val allowed = FieldKeywordDictionary.isAllowed(directType, node.autofillHints + node.hintKeywords)
            if (!allowed) return null
            return ExtractedField(
                id = id,
                nodeKey = node.nodeKey,
                type = directType,
                detectionType = DetectionType.ExactMatch,
                textValue = node.textValue,
                text = node.text,
                isFocused = node.isFocused,
                parentPath = ctx.parentPath,
                origin = resolvedOrigin,
                webDomain = resolvedDomain,
                listOptions = node.listOptions
            )
        }

        // Fall back to walking siblings and up to MAX_CONTEXT_JUMPS ancestors for unlabeled inputs.
        if (!isSupported || skipByInputFlags) return null
        val contextMatch = detectFromContext(ctx) ?: return null
        if (!FieldKeywordDictionary.isAllowed(contextMatch.first, node.autofillHints + node.hintKeywords)) {
            return null
        }
        return ExtractedField(
            id = id,
            nodeKey = node.nodeKey,
            type = contextMatch.first,
            detectionType = DetectionType.ContextMatch(isContextBeforeField = contextMatch.second),
            textValue = node.textValue,
            text = node.text,
            isFocused = node.isFocused,
            parentPath = ctx.parentPath,
            origin = resolvedOrigin,
            webDomain = resolvedDomain,
            listOptions = node.listOptions
        )
    }

    private fun detectFromContext(ctx: TraversalContext<ID>): Pair<AutofillFieldType, Boolean>? {
        val contextNodes = collectContextNodes(ctx)
        for ((_, byProximity) in contextNodes.toSortedMap()) {
            for ((proximity, nodes) in byProximity.toSortedMap(proximityComparator)) {
                for (candidate in nodes) {
                    val candidateHtmlType = candidate.htmlAttributes.firstOrNull { it.first == "type" }?.second
                    val candidateRawHints = candidate.autofillHints + candidate.hintKeywords +
                        candidate.htmlAttributes.map { it.second }
                    if (FieldKeywordDictionary.isSearchLike(candidateHtmlType, candidateRawHints) ||
                        candidateRawHints.any { raw ->
                            val low = raw.lowercase()
                            low.contains("composer") || low.contains("message")
                        }
                    ) {
                        continue
                    }
                    // Do not borrow context from multiline/autocorrect free-text inputs (e.g. bios, notes, composers).
                    if (candidate.isSupportedInput() &&
                        (InputTypeInspector.isMultiline(candidate.inputType) ||
                            InputTypeInspector.hasAutoCorrect(candidate.inputType))
                    ) {
                        continue
                    }
                    val hintType = detectByAutofillHints(candidate.autofillHints)
                    if (hintType != AutofillFieldType.Unknown && hintType != AutofillFieldType.SubmitButton) {
                        return hintType to (proximity < 0)
                    }
                    val htmlType = detectByHtmlInfo(candidate.htmlAttributes)
                    if (htmlType != AutofillFieldType.Unknown && htmlType != AutofillFieldType.SubmitButton) {
                        return htmlType to (proximity < 0)
                    }
                    val inputType = detectByInputType(ctx.node.inputType)
                    if (inputType != AutofillFieldType.Unknown) {
                        return inputType to (proximity < 0)
                    }
                    val kwType = detectByHintKeywords(candidate.hintKeywords)
                    if (kwType != AutofillFieldType.Unknown && kwType != AutofillFieldType.SubmitButton) {
                        return kwType to (proximity < 0)
                    }
                }
            }
        }
        return null
    }

    private fun collectContextNodes(ctx: TraversalContext<ID>): Map<Int, Map<Int, List<RawAutofillNode<ID>>>> {
        val levels = mutableMapOf<Int, Map<Int, List<RawAutofillNode<ID>>>>()
        levels[0] = ctx.siblingsByProximity.mapValues { (_, list) ->
            list.filter { it.nodeKey !in extractedKeys }
        }
        var currentParent = ctx.parent
        for (level in 1..MAX_CONTEXT_JUMPS) {
            val p = currentParent ?: break
            val levelMap = mutableMapOf<Int, List<RawAutofillNode<ID>>>()
            if (p.node.nodeKey !in extractedKeys) {
                levelMap[0] = listOf(p.node)
            }
            p.siblingsByProximity.forEach { (proximity, siblings) ->
                val filtered = siblings.filter { it.nodeKey !in extractedKeys }
                if (filtered.isNotEmpty()) {
                    levelMap[proximity + 1] = filtered
                }
            }
            levels[level] = levelMap
            currentParent = p.parent
        }
        return levels
    }

    private fun detectDirectFieldType(node: RawAutofillNode<ID>): AutofillFieldType {
        var type = detectByAutofillHints(node.autofillHints)
        if (type == AutofillFieldType.Unknown && node.htmlAttributes.isNotEmpty()) {
            type = detectByHtmlInfo(node.htmlAttributes)
        }
        if (type == AutofillFieldType.Unknown) {
            type = detectByInputType(node.inputType)
        }
        if (type == AutofillFieldType.Unknown) {
            type = detectByHintKeywords(node.hintKeywords)
        }
        return type
    }

    private fun detectByAutofillHints(hints: List<String>): AutofillFieldType {
        for (hint in hints) {
            val type = detectBySingleHint(hint)
            if (type != AutofillFieldType.Unknown) return type
        }
        return AutofillFieldType.Unknown
    }

    internal fun detectBySingleHint(hint: String): AutofillFieldType {
        val lowered = hint.lowercase().trim()
        val exact = when (lowered) {
            View.AUTOFILL_HINT_EMAIL_ADDRESS -> AutofillFieldType.Email
            View.AUTOFILL_HINT_USERNAME -> AutofillFieldType.Username
            View.AUTOFILL_HINT_PASSWORD, HINT_CURRENT_PASSWORD, HINT_NEW_PASSWORD -> AutofillFieldType.Password
            HINT_ONE_TIME_CODE -> AutofillFieldType.Totp
            View.AUTOFILL_HINT_CREDIT_CARD_NUMBER -> AutofillFieldType.CardNumber
            View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_DATE -> AutofillFieldType.CardExpirationMMYY
            View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_MONTH -> AutofillFieldType.CardExpirationMM
            View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_YEAR -> AutofillFieldType.CardExpirationYY
            View.AUTOFILL_HINT_CREDIT_CARD_SECURITY_CODE -> AutofillFieldType.CardCvv
            View.AUTOFILL_HINT_POSTAL_ADDRESS -> AutofillFieldType.Address
            View.AUTOFILL_HINT_POSTAL_CODE -> AutofillFieldType.PostalCode
            View.AUTOFILL_HINT_PHONE -> AutofillFieldType.Phone
            View.AUTOFILL_HINT_NAME, "personname" -> AutofillFieldType.FullName
            else -> AutofillFieldType.Unknown
        }
        if (exact != AutofillFieldType.Unknown) return exact

        val sanitized = FieldKeywordDictionary.sanitizeHint(hint)
        if (sanitized.isBlank()) return AutofillFieldType.Unknown
        if (FieldKeywordDictionary.DENIED_SEARCH_KEYWORDS.any { sanitized.contains(it) }) {
            return AutofillFieldType.Unknown
        }

        val kwType = FieldKeywordDictionary.matchKeywords(listOf(sanitized))
        if (kwType != AutofillFieldType.Unknown) return kwType

        val userCandidate = sanitized.takeIf { d ->
            FieldKeywordDictionary.DENIED_USERNAME_KEYWORDS.none { d.contains(it) }
        }.orEmpty()
        if (FieldKeywordDictionary.EMAIL_REGEX.containsMatchIn(sanitized)) return AutofillFieldType.Email
        if (FieldKeywordDictionary.USERNAME_REGEX.containsMatchIn(userCandidate)) return AutofillFieldType.Username
        if (FieldKeywordDictionary.FULL_NAME_REGEX.containsMatchIn(sanitized)) return AutofillFieldType.FullName
        return AutofillFieldType.Unknown
    }

    private fun detectByHtmlInfo(attributes: List<Pair<String, String>>): AutofillFieldType {
        if (attributes.isEmpty()) return AutofillFieldType.Unknown
        val typeAttr = attributes.firstOrNull { it.first == "type" }?.second
        when (typeAttr) {
            "email" -> return AutofillFieldType.Email
            "password" -> return AutofillFieldType.Password
            "tel" -> return AutofillFieldType.Phone
            "submit" -> return AutofillFieldType.SubmitButton
        }
        val autocomplete = attributes.firstOrNull { it.first == "autocomplete" }?.second
        if (autocomplete != null) {
            val fromAutocomplete = detectBySingleHint(autocomplete)
            if (fromAutocomplete != AutofillFieldType.Unknown) return fromAutocomplete
        }
        val sanitizedValues = attributes.map { FieldKeywordDictionary.sanitizeHint(it.second) }
        return FieldKeywordDictionary.matchKeywords(sanitizedValues)
    }

    private fun detectByHintKeywords(keywords: List<String>): AutofillFieldType {
        for (raw in keywords) {
            val type = detectBySingleHint(raw)
            if (type != AutofillFieldType.Unknown) return type
        }
        return AutofillFieldType.Unknown
    }

    private fun detectByInputType(inputType: Int): AutofillFieldType = when {
        InputTypeInspector.isPasswordVariation(inputType) -> AutofillFieldType.Password
        InputTypeInspector.isEmailVariation(inputType) -> AutofillFieldType.Email
        InputTypeInspector.isPersonNameVariation(inputType) -> AutofillFieldType.FullName
        InputTypeInspector.isPhoneClass(inputType) -> AutofillFieldType.Phone
        else -> AutofillFieldType.Unknown
    }

    private fun <T> elementsByProximity(list: List<T>, position: Int): Map<Int, List<T>> =
        list.mapIndexed { index, element -> (index - position) to element }
            .filter { it.first != 0 }
            .groupBy({ it.first }, { it.second })

    private fun matchesAllInHierarchy(root: RawAutofillNode<ID>, criteria: ForbiddenAppCriteria): Boolean {
        val foundHints = mutableSetOf<String>()
        val foundTypes = mutableSetOf<Int>()
        val stack = ArrayDeque<RawAutofillNode<ID>>()
        stack.add(root)
        while (stack.isNotEmpty()) {
            val cur = stack.removeFirst()
            criteria.targetHints.forEach { hint ->
                if (cur.hintKeywords.any { it.contains(hint, ignoreCase = true) }) {
                    foundHints.add(hint)
                }
            }
            if (cur.inputType in criteria.targetInputTypes) {
                foundTypes.add(cur.inputType)
            }
            if (foundHints.size == criteria.targetHints.size && foundTypes.size == criteria.targetInputTypes.size) {
                return true
            }
            cur.children.forEach { stack.add(it) }
        }
        return false
    }

    companion object {
        const val MAX_CONTEXT_JUMPS = 3
        const val HINT_CURRENT_PASSWORD = "current-password"
        const val HINT_NEW_PASSWORD = "new-password"
        const val HINT_ONE_TIME_CODE = "one-time-code"

        private val FORBIDDEN_APPS = mapOf(
            "com.azure.authenticator" to ForbiddenAppCriteria(
                targetHints = listOf("accountListFragment"),
                targetInputTypes = listOf(524_417)
            )
        )
    }
}

internal object FormClusterer {

    fun <ID> cluster(fields: List<ExtractedField<ID>>): List<FormCluster<ID>> {
        if (fields.isEmpty()) return emptyList()
        val clusters = mutableListOf<FormCluster<ID>>()
        val consumed = mutableSetOf<Int>()

        // Cluster credentials separately per origin so multi-iframe pages never cross-pair.
        fields.groupBy { it.origin }.values.forEach { originFields ->
            clusterLoginsAndSignUps(originFields, clusters, consumed)
        }
        clusterTotp(fields, clusters, consumed)
        clusterCreditCards(fields, clusters, consumed)
        clusterIdentities(fields, clusters, consumed)
        return clusters
    }

    private fun <ID> findNearestByParentPath(
        current: ExtractedField<ID>,
        candidates: List<ExtractedField<ID>>
    ): ExtractedField<ID>? {
        if (candidates.isEmpty()) return null
        var nearest = candidates.first()
        var minJumps = Int.MAX_VALUE
        val currentSet = current.parentPath.toSet()
        for (candidate in candidates) {
            val common = currentSet.intersect(candidate.parentPath.toSet()).size
            val jumps = (current.parentPath.size - common) + (candidate.parentPath.size - common)
            if (jumps < minJumps) {
                minJumps = jumps
                nearest = candidate
            }
        }
        return nearest
    }

    private fun <ID> clusterLoginsAndSignUps(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        detectSignUpForm(fields, clusters, consumed)
        detectCardNumberAsUsername(fields, clusters, consumed)

        val usernames = fields.filter {
            it.nodeKey !in consumed && (it.type == AutofillFieldType.Username || it.type == AutofillFieldType.Email)
        }
        val passwords = fields.filter { it.nodeKey !in consumed && it.type == AutofillFieldType.Password }

        for (user in usernames) {
            if (user.nodeKey in consumed) continue
            val availablePasswords = passwords.filter { it.nodeKey !in consumed }
            val nearestPw = findNearestByParentPath(user, availablePasswords)
            if (nearestPw != null) {
                val availableUsers = usernames.filter { it.nodeKey !in consumed }
                val mutualNearest = findNearestByParentPath(nearestPw, availableUsers)
                if (mutualNearest?.nodeKey == user.nodeKey) {
                    clusters.add(FormCluster.Login.UsernameAndPassword(user, nearestPw))
                    consumed.add(user.nodeKey)
                    consumed.add(nearestPw.nodeKey)
                    continue
                }
            }
            clusters.add(FormCluster.Login.OnlyUsername(user))
            consumed.add(user.nodeKey)
        }

        passwords.filter { it.nodeKey !in consumed }.forEach { pw ->
            clusters.add(FormCluster.Login.OnlyPassword(pw))
            consumed.add(pw.nodeKey)
        }
    }

    private fun <ID> detectSignUpForm(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        val usernames = fields.filter {
            it.nodeKey !in consumed && (it.type == AutofillFieldType.Username || it.type == AutofillFieldType.Email)
        }
        val onlyUsers = usernames.filter { it.type == AutofillFieldType.Username }
        val onlyEmails = usernames.filter { it.type == AutofillFieldType.Email }
        val allPasswords = fields.filter { it.nodeKey !in consumed && it.type == AutofillFieldType.Password }
        val (exactPws, ctxPws) = allPasswords.partition { it.detectionType == DetectionType.ExactMatch }
        val usablePws = if (exactPws.isNotEmpty()) exactPws else ctxPws

        if (usablePws.size != 2) return
        val pw1 = usablePws[0]
        val pw2 = usablePws[1]

        if (onlyUsers.size == 1 && onlyEmails.size == 1) {
            val u = onlyUsers.first()
            val e = onlyEmails.first()
            val nearU = findNearestByParentPath(u, usablePws)
            val nearE = findNearestByParentPath(e, usablePws)
            if (nearU != null && nearE != null && nearU.nodeKey == nearE.nodeKey) {
                clusters.add(FormCluster.SignUp(username = u, password = pw1, repeatPassword = pw2, email = e))
                consumed.addAll(listOf(u.nodeKey, e.nodeKey, pw1.nodeKey, pw2.nodeKey))
            }
        } else if (usernames.size == 1) {
            val u = usernames.first()
            clusters.add(FormCluster.SignUp(username = u, password = pw1, repeatPassword = pw2))
            consumed.addAll(listOf(u.nodeKey, pw1.nodeKey, pw2.nodeKey))
        }
    }

    private fun <ID> detectCardNumberAsUsername(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        val available = fields.filter { it.nodeKey !in consumed }
        val hasUsername = available.any { it.type == AutofillFieldType.Username || it.type == AutofillFieldType.Email }
        val passwords = available.filter { it.type == AutofillFieldType.Password }
        val cardNumbers = available.filter { it.type == AutofillFieldType.CardNumber }
        if (!hasUsername && passwords.size == 1 && available.size == 2 && cardNumbers.size == 1) {
            val cardUser = cardNumbers.first()
            val pw = passwords.first()
            clusters.add(FormCluster.Login.UsernameAndPassword(username = cardUser, password = pw))
            consumed.add(cardUser.nodeKey)
            consumed.add(pw.nodeKey)
        }
    }

    private fun <ID> clusterTotp(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        fields.filter { it.nodeKey !in consumed && it.type == AutofillFieldType.Totp }.forEach { totp ->
            clusters.add(FormCluster.Totp(totp))
            consumed.add(totp.nodeKey)
        }
    }

    private fun <ID> clusterCreditCards(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        val cardNumber = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardNumber }
            ?: return
        consumed.add(cardNumber.nodeKey)

        val cvv = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardCvv }
            ?.also { consumed.add(it.nodeKey) }

        val mmYy = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardExpirationMMYY }
        val mm = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardExpirationMM }
        val yyyy = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardExpirationYYYY }
        val yy = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.CardExpirationYY }

        val expiration: FormCluster.CreditCard.Expiration<ID>? = when {
            mm != null && yyyy != null -> {
                consumed.add(mm.nodeKey)
                consumed.add(yyyy.nodeKey)
                FormCluster.CreditCard.Expiration.MmYyyyDifferentFields(mm, yyyy)
            }
            mm != null && yy != null -> {
                consumed.add(mm.nodeKey)
                consumed.add(yy.nodeKey)
                FormCluster.CreditCard.Expiration.MmYyDifferentFields(mm, yy)
            }
            mmYy != null -> {
                consumed.add(mmYy.nodeKey)
                FormCluster.CreditCard.Expiration.MmYySameField(mmYy)
            }
            else -> null
        }

        val fullName = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.FullName }
        val firstName = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.FirstName }
        val lastName = fields.firstOrNull { it.nodeKey !in consumed && it.type == AutofillFieldType.LastName }

        val cardHolder: FormCluster.CreditCard.CardHolder<ID>? = when {
            fullName != null -> {
                consumed.add(fullName.nodeKey)
                FormCluster.CreditCard.CardHolder.SingleField(fullName)
            }
            firstName != null && lastName != null -> {
                consumed.add(firstName.nodeKey)
                consumed.add(lastName.nodeKey)
                FormCluster.CreditCard.CardHolder.FirstNameLastName(firstName, lastName)
            }
            else -> null
        }

        clusters.add(
            FormCluster.CreditCard(
                cardNumber = cardNumber,
                cardHolder = cardHolder,
                cvv = cvv,
                expiration = expiration
            )
        )
    }

    private fun <ID> clusterIdentities(
        fields: List<ExtractedField<ID>>,
        clusters: MutableList<FormCluster<ID>>,
        consumed: MutableSet<Int>
    ) {
        fun ofType(type: AutofillFieldType) = fields.filter { it.nodeKey !in consumed && it.type == type }

        val fullNames = ofType(AutofillFieldType.FullName)
        val firstNames = ofType(AutofillFieldType.FirstName)
        val middleNames = ofType(AutofillFieldType.MiddleName)
        val lastNames = ofType(AutofillFieldType.LastName)
        val emails = ofType(AutofillFieldType.Email)
        val addresses = ofType(AutofillFieldType.Address)
        val cities = ofType(AutofillFieldType.City)
        val postals = ofType(AutofillFieldType.PostalCode)
        val phones = ofType(AutofillFieldType.Phone)
        val orgs = ofType(AutofillFieldType.Organization)
        val countries = ofType(AutofillFieldType.Country)

        val buckets = listOf(
            fullNames, firstNames, middleNames, lastNames, emails,
            addresses, cities, postals, phones, orgs, countries
        ).filter { it.isNotEmpty() }

        // Require at least 2 distinct identity fields so single stray inputs don't trigger identity fill.
        if (buckets.size < 2) return

        val reference = buckets
            .firstOrNull { list -> list.any { it.detectionType == DetectionType.ExactMatch } }
            ?.first()
            ?: buckets.first().first()

        fun pick(list: List<ExtractedField<ID>>): ExtractedField<ID>? {
            val chosen = list.firstOrNull { it.detectionType == DetectionType.ExactMatch }
                ?: list.firstOrNull {
                    it.detectionType is DetectionType.ContextMatch && it.detectionType.isContextBeforeField
                }
                ?: findNearestByParentPath(reference, list)
            if (chosen != null) consumed.add(chosen.nodeKey)
            return chosen
        }

        clusters.add(
            FormCluster.Identity(
                fullName = pick(fullNames),
                firstName = pick(firstNames),
                middleName = pick(middleNames),
                lastName = pick(lastNames),
                email = pick(emails),
                address = pick(addresses),
                city = pick(cities),
                postalCode = pick(postals),
                phoneNumber = pick(phones),
                organization = pick(orgs),
                country = pick(countries)
            )
        )
    }
}

internal object AutofillValueFormatters {

    data class ParsedExpiration(val month: String, val shortYear: String, val fullYear: String)

    /**
     * Parses `MM/YY`, `MM/YYYY`, `YYYY-MM`, `YY-MM`, or `MMYY` expiration formats.
     */
    fun parseExpiration(raw: String): ParsedExpiration? {
        val cleaned = raw.trim()
        if (cleaned.isBlank()) return null
        val parts = cleaned.split('/', '-', ' ').map { it.trim() }.filter { it.isNotEmpty() }
        val (monthRaw, yearRaw) = when {
            parts.size == 2 && parts[0].length == 4 -> parts[1] to parts[0]
            parts.size == 2 -> parts[0] to parts[1]
            parts.size == 1 && parts[0].length == 4 && parts[0].all { it.isDigit() } ->
                parts[0].substring(0, 2) to parts[0].substring(2, 4)
            else -> return null
        }
        val monthInt = monthRaw.toIntOrNull() ?: return null
        if (monthInt !in 1..12) return null
        if (!yearRaw.all { it.isDigit() } || (yearRaw.length != 2 && yearRaw.length != 4)) return null

        val month = monthInt.toString().padStart(2, '0')
        val fullYear = if (yearRaw.length == 2) "20$yearRaw" else yearRaw
        val shortYear = fullYear.takeLast(2)
        return ParsedExpiration(month = month, shortYear = shortYear, fullYear = fullYear)
    }

    /**
     * Matches a value against Android `autofillOptions`, ignoring blanks and
     * handling 2-digit vs 4-digit years and leading zeros.
     */
    fun findListIndex(value: String, options: List<String>): Int? {
        if (options.isEmpty() || value.isBlank()) return null
        val nonBlank = options.filter { it.isNotBlank() }
        val exact = nonBlank.indexOfFirst { it.equals(value, ignoreCase = true) }
        if (exact >= 0) return exact
        if (value.length == 2 && value.all { it.isDigit() }) {
            val expandedYear = "20$value"
            val yearIdx = nonBlank.indexOfFirst { it == expandedYear }
            if (yearIdx >= 0) return yearIdx
            val unpadded = value.trimStart('0')
            if (unpadded.isNotEmpty() && unpadded != value) {
                val monthIdx = nonBlank.indexOfFirst { it == unpadded }
                if (monthIdx >= 0) return monthIdx
            }
        }
        return null
    }

    fun splitCardHolder(cardHolder: String): Pair<String, String> {
        val parts = cardHolder.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
        return when {
            parts.size >= 2 -> parts.first() to parts.drop(1).joinToString(" ")
            parts.size == 1 -> parts.first() to ""
            else -> "" to ""
        }
    }

    /**
     * Rejects masked password dot placeholders (e.g., `•••••` or `••••a`) that
     * some apps expose via `autofillValue` during save requests.
     */
    fun sanitizeSavedPassword(raw: String): String {
        if (raw.isEmpty()) return ""
        val allDotsExceptLast = raw.length >= 2 && raw.dropLast(1).all { it == '•' }
        val allDots = raw.all { it == '•' }
        return if (allDots || allDotsExceptLast) "" else raw
    }

    fun ellipsize(value: String, maxLen: Int = 20): String =
        if (value.length <= maxLen) value else value.take(maxLen - 1).trimEnd() + "…"
}
