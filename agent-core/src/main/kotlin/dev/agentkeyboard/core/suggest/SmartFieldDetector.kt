// SPDX-License-Identifier: GPL-3.0-only
package dev.agentkeyboard.core.suggest

import java.util.Locale

/**
 * Heuristic email & password field detector and inline `@` domain completion helper (Block 4).
 * Pure logic, no I/O, never logs field contents.
 */
object SmartFieldDetector {
    private val PASSWORD_AUTOFILL = setOf(
        "password", "newpassword", "currentpassword", "creditcardsecuritycode",
    )
    private val PASSWORD_WORDS = Regex(
        "(?<![\\p{L}])(passwort|password|kennwort|geheimzahl|passcode|cvv|cvc|sicherheitscode|zugangscode|masterpasswort|contraseña)(?![\\p{L}])"
    )
    /** Stage 121: "Pin" is also a post or a needle on a map ("Describe your Pin"): then such a word stands beside it, or a whole sentence. */
    private val PIN = Regex("(?<![\\p{L}])pin(?![\\p{L}])", RegexOption.IGNORE_CASE)
    private val SECRET_PIN = Regex("(?<![\\p{L}])PIN(?![\\p{L}])")
    private val OTHER_PIN = Regex("(?<![\\p{L}])(titel|title|name|benenn\\p{L}*|describe|description|beschreib\\p{L}*|comment|kommentar|board|map|(?:auf|in) (?:der|die|einer|eine) karte|story|about)(?![\\p{L}])",
        RegexOption.IGNORE_CASE)
    private const val PIN_HINT_WORDS = 5
    /** Stage 123 (review): a longer sentence that asks for the number ("Please enter your 4 digit pin"). */
    private val ASKS_TO_TYPE = Regex("(?<![\\p{L}])(enter|type|digits?|code|card|karte|konto|account|eingeben|gib|geben|\\p{L}*stellige?n?|ziffern|introduce|ingresa)(?![\\p{L}])",
        RegexOption.IGNORE_CASE)
    private val NOT_PASSWORD = Regex("(?<![\\p{L}])(pinwand|pinterest|pinnwand|email|e-mail|benutzername|username)(?![\\p{L}])")

    private val EMAIL_AUTOFILL = setOf("emailaddress", "email")
    private val EMAIL_WORDS = Regex("(?<![\\p{L}])(e-mail|email|mailadresse|emailadresse|correo)(?![\\p{L}])")

    private val DEFAULT_DOMAINS = listOf(
        "gmail.com",
        "gmx.de",
        "web.de",
        "icloud.com",
        "outlook.com",
        "proton.me",
        "yahoo.com",
    )

    /**
     * Returns true when field metadata strongly indicates a password/secret field even if the app
     * forgot to set Android's `TYPE_TEXT_VARIATION_PASSWORD`.
     */
    @JvmStatic
    fun looksLikePasswordField(
        hint: CharSequence?,
        label: CharSequence?,
        fieldName: String?,
        autofillHints: Array<String>? = null,
    ): Boolean {
        if (autofillHints != null) {
            for (h in autofillHints) {
                val norm = h.lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
                if (norm in PASSWORD_AUTOFILL) return true
            }
        }
        val combined = normalizeMeta(hint, label, fieldName)
        if (combined.isEmpty() || NOT_PASSWORD.containsMatchIn(combined)) return false
        return PASSWORD_WORDS.containsMatchIn(combined) ||
            listOf(hint, label, fieldName?.let(::nameWords)).any { it != null && asksForPin(it) }
    }

    private fun asksForPin(text: CharSequence) = PIN.containsMatchIn(text) &&
        (SECRET_PIN.containsMatchIn(text) ||
            !OTHER_PIN.containsMatchIn(text) && (text.trim().split(' ').size <= PIN_HINT_WORDS || ASKS_TO_TYPE.containsMatchIn(text)))

    private fun nameWords(fieldName: String) = fieldName.replace(Regex("([a-z])([A-Z])"), "$1 $2").replace('_', ' ')

    /** Returns true when field metadata strongly indicates an email field. */
    @JvmStatic
    fun looksLikeEmailField(
        hint: CharSequence?,
        label: CharSequence?,
        fieldName: String?,
        autofillHints: Array<String>? = null,
    ): Boolean {
        if (looksLikePasswordField(hint, label, fieldName, autofillHints)) return false
        if (autofillHints != null) {
            for (h in autofillHints) {
                val norm = h.lowercase(Locale.ROOT).replace(Regex("[^a-z]"), "")
                if (norm in EMAIL_AUTOFILL) return true
            }
        }
        val combined = normalizeMeta(hint, label, fieldName)
        return combined.isNotEmpty() && EMAIL_WORDS.containsMatchIn(combined)
    }

    /**
     * When [textBeforeCursor] ends with an active email local-part + `@` + optional partial domain
     * (e.g. "max@" or "max@gm"), returns up to [limit] pairs of `(displayLabel, suffixToInsert)`.
     * Returns empty if the domain already has a TLD dot or is not an email pattern.
     */
    @JvmStatic
    fun emailDomainCompletions(textBeforeCursor: CharSequence?, limit: Int = 4): List<Pair<String, String>> {
        if (textBeforeCursor.isNullOrEmpty() || limit <= 0) return emptyList()
        val s = textBeforeCursor.toString()
        // Extract token after last whitespace
        val tokenStart = s.indexOfLast { it.isWhitespace() } + 1
        val token = s.substring(tokenStart)
        val atIndex = token.lastIndexOf('@')
        if (atIndex <= 0) return emptyList() // need at least 1 char before '@' (avoids @commands!)
        val localPart = token.substring(0, atIndex)
        if (!localPart.all { it.isLetterOrDigit() || it in "._+-" }) return emptyList()
        val typedDomain = token.substring(atIndex + 1).lowercase(Locale.ROOT)
        if (!typedDomain.all { it.isLetterOrDigit() || it in ".-" }) return emptyList()
        // Already looks complete (has a dot + >=2 chars after dot)
        val lastDot = typedDomain.lastIndexOf('.')
        if (lastDot > 0 && typedDomain.length - lastDot - 1 >= 2) return emptyList()

        return DEFAULT_DOMAINS.asSequence()
            .filter { it.startsWith(typedDomain) && it.length > typedDomain.length }
            .take(limit)
            .map { domain -> "@$domain" to domain.substring(typedDomain.length) }
            .toList()
    }

    private fun normalizeMeta(hint: CharSequence?, label: CharSequence?, fieldName: String?): String {
        val parts = listOfNotNull(
            hint?.toString()?.takeIf { it.isNotBlank() },
            label?.toString()?.takeIf { it.isNotBlank() },
            fieldName?.takeIf { it.isNotBlank() }?.let(::nameWords),
        )
        return parts.joinToString(" ").lowercase(Locale.ROOT).trim()
    }
}
