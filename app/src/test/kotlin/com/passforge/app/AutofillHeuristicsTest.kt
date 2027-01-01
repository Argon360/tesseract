package com.passforge.app

import android.text.InputType
import android.view.View
import com.passforge.app.autofill.AutofillFieldType
import com.passforge.app.autofill.AutofillValueFormatters
import com.passforge.app.autofill.DetectionType
import com.passforge.app.autofill.FieldKeywordDictionary
import com.passforge.app.autofill.FormCluster
import com.passforge.app.autofill.FormClusterer
import com.passforge.app.autofill.NodeExtractionEngine
import com.passforge.app.autofill.RawAutofillNode
import com.passforge.app.autofill.focusedCluster
import com.passforge.app.autofill.isBrowserPackage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AutofillHeuristicsTest {

    @Test
    fun contextWalkClassifiesUnlabeledSiblingInput() {
        val label = RawAutofillNode<String>(
            id = null,
            nodeKey = 2,
            className = "android.widget.TextView",
            text = "Email address",
            hintKeywords = listOf("Email address")
        )
        val input = RawAutofillNode(
            id = "email_input",
            nodeKey = 3,
            className = "android.widget.EditText",
            inputType = InputType.TYPE_CLASS_TEXT,
            isFocused = true
        )
        val root = RawAutofillNode<String>(
            id = null,
            nodeKey = 1,
            className = "android.widget.LinearLayout",
            children = listOf(label, input)
        )

        val result = NodeExtractionEngine<String>().extract(listOf(root))
        assertEquals(1, result.fields.size)
        assertEquals("email_input", result.fields[0].id)
        assertEquals(AutofillFieldType.Email, result.fields[0].type)
        assertEquals(DetectionType.ContextMatch(isContextBeforeField = true), result.fields[0].detectionType)
    }

    @Test
    fun expirationFieldsRequireCreditCardContext() {
        val strayMonth = RawAutofillNode(
            id = "month_only",
            nodeKey = 2,
            className = "android.widget.EditText",
            hintKeywords = listOf("expmonth")
        )
        val rootWithoutCard = RawAutofillNode(id = null, nodeKey = 1, children = listOf(strayMonth))
        assertTrue(NodeExtractionEngine<String>().extract(listOf(rootWithoutCard)).fields.isEmpty())

        val cardNum = RawAutofillNode(
            id = "cc_num",
            nodeKey = 3,
            className = "android.widget.EditText",
            autofillHints = listOf(View.AUTOFILL_HINT_CREDIT_CARD_NUMBER)
        )
        val expMonth = RawAutofillNode(
            id = "cc_mm",
            nodeKey = 4,
            className = "android.widget.EditText",
            autofillHints = listOf(View.AUTOFILL_HINT_CREDIT_CARD_EXPIRATION_MONTH)
        )
        val expYear = RawAutofillNode(
            id = "cc_yyyy",
            nodeKey = 5,
            className = "android.widget.EditText",
            hintKeywords = listOf("4digityear")
        )
        val rootWithCard = RawAutofillNode(id = null, nodeKey = 1, children = listOf(cardNum, expMonth, expYear))
        val extracted = NodeExtractionEngine<String>().extract(listOf(rootWithCard)).fields
        assertEquals(3, extracted.size)

        val cluster = FormClusterer.cluster(extracted).single() as FormCluster.CreditCard<String>
        assertTrue(cluster.expiration is FormCluster.CreditCard.Expiration.MmYyyyDifferentFields<*>)
    }

    @Test
    fun rejectsDeniedKeywordsAndMultilineAutocorrectInputs() {
        val mozac = RawAutofillNode(
            id = "mozac_bar",
            nodeKey = 1,
            className = "android.widget.EditText",
            hintKeywords = listOf("mozac_browser_toolbar_edit_url_view")
        )
        val composer = RawAutofillNode(
            id = "msg",
            nodeKey = 2,
            className = "android.widget.EditText",
            hintKeywords = listOf("email composer message")
        )
        val multiline = RawAutofillNode(
            id = "bio",
            nodeKey = 3,
            className = "android.widget.EditText",
            hintKeywords = listOf("username"),
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_MULTI_LINE
        )
        val autocorrect = RawAutofillNode(
            id = "note",
            nodeKey = 4,
            className = "android.widget.EditText",
            hintKeywords = listOf("email"),
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_FLAG_AUTO_CORRECT
        )
        val discord = RawAutofillNode(
            id = "discord_tag",
            nodeKey = 5,
            className = "android.widget.EditText",
            hintKeywords = listOf("connectionsRoleTag")
        )
        val root = RawAutofillNode(
            id = null,
            nodeKey = 10,
            children = listOf(mozac, composer, multiline, autocorrect, discord)
        )
        assertTrue(NodeExtractionEngine<String>().extract(listOf(root)).fields.isEmpty())
    }

    @Test
    fun detectsForbiddenAuthenticatorAccountList() {
        val child = RawAutofillNode(
            id = "search",
            nodeKey = 2,
            className = "android.widget.EditText",
            hintKeywords = listOf("accountListFragment"),
            inputType = 524_417
        )
        val root = RawAutofillNode(id = null, nodeKey = 1, children = listOf(child))
        val result = NodeExtractionEngine<String>().extract(listOf(root), packageName = "com.azure.authenticator")
        assertTrue(result.fields.isEmpty())
    }

    @Test
    fun detectsMultilingualAccentedHintsAndTotpFields() {
        val engine = NodeExtractionEngine<String>()
        assertEquals(AutofillFieldType.Email, engine.detectBySingleHint("Correo electrónico"))
        assertEquals(AutofillFieldType.Address, engine.detectBySingleHint("Dirección"))
        assertEquals(AutofillFieldType.City, engine.detectBySingleHint("Ville"))
        assertEquals(AutofillFieldType.Country, engine.detectBySingleHint("País"))
        assertEquals(AutofillFieldType.Phone, engine.detectBySingleHint("Teléfono"))
        assertEquals(AutofillFieldType.Totp, engine.detectBySingleHint("one-time-code"))
        assertEquals(AutofillFieldType.Totp, engine.detectBySingleHint("2FA verification"))
        assertEquals(AutofillFieldType.Totp, engine.detectBySingleHint("totp_input"))
        assertEquals(AutofillFieldType.Password, engine.detectBySingleHint("current-password"))
        assertEquals(AutofillFieldType.Password, engine.detectBySingleHint("new-password"))
        assertEquals("direccion", FieldKeywordDictionary.sanitizeHint("Dirección"))
    }

    @Test
    fun browserExtractionDoesNotBleedOriginAcrossNodes() {
        val tabA = RawAutofillNode(
            id = "user_a",
            nodeKey = 2,
            className = "android.widget.EditText",
            autofillHints = listOf(View.AUTOFILL_HINT_USERNAME),
            origin = "https://bank.example",
            webDomain = "bank.example",
            isFocused = true
        )
        val noOriginWidget = RawAutofillNode(
            id = "user_b",
            nodeKey = 3,
            className = "android.widget.EditText",
            autofillHints = listOf(View.AUTOFILL_HINT_USERNAME)
        )
        val root = RawAutofillNode(id = null, nodeKey = 1, children = listOf(tabA, noOriginWidget))

        assertTrue(isBrowserPackage("org.mozilla.fennec_fdroid"))
        val res = NodeExtractionEngine<String>().extract(listOf(root), packageName = "org.mozilla.fennec_fdroid")
        assertEquals("https://bank.example", res.mainOrigin())
        assertEquals("https://bank.example", res.fields.first { it.id == "user_a" }.origin)
        assertNull(res.fields.first { it.id == "user_b" }.origin)
    }

    @Test
    fun clustersSignUpCardAsUsernameAndRequiresTwoIdentityFields() {
        val signUpFields = listOf(
            RawAutofillNode(id = "u", nodeKey = 2, className = "android.widget.EditText", autofillHints = listOf(View.AUTOFILL_HINT_USERNAME)),
            RawAutofillNode(id = "e", nodeKey = 3, className = "android.widget.EditText", autofillHints = listOf(View.AUTOFILL_HINT_EMAIL_ADDRESS)),
            RawAutofillNode(id = "p1", nodeKey = 4, className = "android.widget.EditText", autofillHints = listOf(View.AUTOFILL_HINT_PASSWORD)),
            RawAutofillNode(id = "p2", nodeKey = 5, className = "android.widget.EditText", autofillHints = listOf("new-password"))
        )
        val signUpExtracted = NodeExtractionEngine<String>().extract(
            listOf(RawAutofillNode(id = null, nodeKey = 1, children = signUpFields))
        ).fields
        val signUpCluster = FormClusterer.cluster(signUpExtracted).focusedCluster()
        assertTrue(signUpCluster is FormCluster.SignUp<*>)

        val cardLogin = NodeExtractionEngine<String>().extract(
            listOf(
                RawAutofillNode(
                    id = null,
                    nodeKey = 1,
                    children = listOf(
                        RawAutofillNode(id = "card_user", nodeKey = 2, className = "android.widget.EditText", autofillHints = listOf(View.AUTOFILL_HINT_CREDIT_CARD_NUMBER)),
                        RawAutofillNode(id = "pw", nodeKey = 3, className = "android.widget.EditText", autofillHints = listOf(View.AUTOFILL_HINT_PASSWORD))
                    )
                )
            )
        ).fields
        assertTrue(FormClusterer.cluster(cardLogin).single() is FormCluster.Login.UsernameAndPassword<*>)

        // Single stray city field should NOT create an Identity cluster
        val singleIdentity = NodeExtractionEngine<String>().extract(
            listOf(
                RawAutofillNode(
                    id = null,
                    nodeKey = 1,
                    children = listOf(
                        RawAutofillNode(id = "city", nodeKey = 2, className = "android.widget.EditText", hintKeywords = listOf("city"))
                    )
                )
            )
        ).fields
        assertTrue(FormClusterer.cluster(singleIdentity).isEmpty())

        // Two identity fields DO create an Identity cluster
        val twoIdentity = NodeExtractionEngine<String>().extract(
            listOf(
                RawAutofillNode(
                    id = null,
                    nodeKey = 1,
                    children = listOf(
                        RawAutofillNode(id = "city", nodeKey = 2, className = "android.widget.EditText", hintKeywords = listOf("city")),
                        RawAutofillNode(id = "zip", nodeKey = 3, className = "android.widget.EditText", hintKeywords = listOf("postal_code"))
                    )
                )
            )
        ).fields
        assertTrue(FormClusterer.cluster(twoIdentity).single() is FormCluster.Identity<*>)
    }

    @Test
    fun formatsExpirationDropdownsCardholderAndMaskedPasswords() {
        val parsed = AutofillValueFormatters.parseExpiration("2029-05")
        assertNotNull(parsed)
        assertEquals("05", parsed?.month)
        assertEquals("29", parsed?.shortYear)
        assertEquals("2029", parsed?.fullYear)

        val compact = AutofillValueFormatters.parseExpiration("0827")
        assertEquals("08", compact?.month)
        assertEquals("27", compact?.shortYear)

        assertEquals(1, AutofillValueFormatters.findListIndex("25", listOf("", "2024", "2025", "2026")))
        assertEquals(1, AutofillValueFormatters.findListIndex("05", listOf("", "4", "5", "6")))
        assertNull(AutofillValueFormatters.findListIndex("99", listOf("2024", "2025")))

        assertEquals("Ada" to "Lovelace Byron", AutofillValueFormatters.splitCardHolder("Ada Lovelace Byron"))
        assertEquals("Cher" to "", AutofillValueFormatters.splitCardHolder("Cher"))

        assertEquals("", AutofillValueFormatters.sanitizeSavedPassword("•••••"))
        assertEquals("", AutofillValueFormatters.sanitizeSavedPassword("••••a"))
        assertEquals("s3cr3t!", AutofillValueFormatters.sanitizeSavedPassword("s3cr3t!"))
        assertFalse(AutofillValueFormatters.ellipsize("Very Long Account Title Here", 20).length > 20)
    }
}
