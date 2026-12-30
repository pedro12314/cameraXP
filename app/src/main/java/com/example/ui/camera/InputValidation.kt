package com.example.ui.camera

// =============================================================================
//  VALIDAZIONE E SANITIZZAZIONE INPUT CHAT & ACCOUNT (allineata a firestore.rules)
// =============================================================================

import android.util.Patterns

object InputValidation {
    const val USERNAME_MIN = 3
    const val USERNAME_MAX = 24
    const val DISPLAY_NAME_MAX = 40
    const val BIO_MAX = 140
    const val EMAIL_MAX = 254
    const val PASSWORD_MIN = 6
    const val PASSWORD_LEGACY_MIN = 4
    const val PASSWORD_MAX = 128
    const val MESSAGE_MAX = 1000
    const val LEGACY_EMAIL_DOMAIN = "cameraxp.app"

    private val USERNAME_REGEX = Regex("^[a-z0-9._-]{3,24}$")
    private val CONTROL_CHARS_INLINE = Regex("[\\u0000-\\u001F\\u007F]")
    private val CONTROL_CHARS_MULTILINE = Regex("[\\u0000-\\u0008\\u000B\\u000C\\u000E-\\u001F\\u007F]")

    fun filterUsernameInput(raw: String): String =
        raw.filter { it.isLetterOrDigit() || it == '_' || it == '.' || it == '-' }
            .take(USERNAME_MAX)

    fun normalizeUsername(raw: String): String =
        raw.trim()
            .removePrefix("@")
            .lowercase()
            .replace(Regex("[^a-z0-9._-]"), "_")
            .take(USERNAME_MAX)

    private val PROFILE_LINK_REGEX = Regex(
        """^(?:[a-z][a-z0-9+.-]*://[^/\s]*/u/|cameraxp://u/|u/)([^/?#\s]*)""",
        RegexOption.IGNORE_CASE
    )
    private val SEARCH_LINK_HINT_REGEX = Regex("""^(?:cameraxp|https?|u/)""", RegexOption.IGNORE_CASE)

    /** Keeps profile links intact when pasted into chat search, otherwise filters as a username. */
    fun filterUserSearchInput(raw: String): String {
        val cleaned = raw.replace(CONTROL_CHARS_INLINE, "").trimStart()
        val looksLikeLink = cleaned.contains(":/") ||
            cleaned.contains("/") ||
            SEARCH_LINK_HINT_REGEX.containsMatchIn(cleaned)
        if (looksLikeLink) {
            return cleaned
                .filter { it.isLetterOrDigit() || it in "._-@:/?&=+#%" }
                .take(120)
        }
        val limited = filterUsernameInput(cleaned.removePrefix("@"))
        return if (cleaned.startsWith("@")) "@$limited" else limited
    }

    /** Extracts a normalized username from either a plain @username or a cameraxp://u/<username> profile link. */
    fun extractSearchUsername(raw: String): String {
        val trimmed = raw.trim()
        val match = PROFILE_LINK_REGEX.find(trimmed)
        if (match != null) {
            val seg = match.groupValues[1].trim().removePrefix("@")
            return if (seg.isEmpty()) "" else normalizeUsername(seg)
        }
        if (trimmed.contains(":/") || trimmed.contains("/")) {
            return ""
        }
        return normalizeUsername(trimmed)
    }

    fun isValidUsername(raw: String): Boolean =
        USERNAME_REGEX.matches(normalizeUsername(raw))

    fun normalizeEmail(raw: String): String =
        raw.trim().lowercase().take(EMAIL_MAX)

    fun isLegacySyntheticEmail(email: String?): Boolean =
        !email.isNullOrBlank() && email.trim().endsWith("@$LEGACY_EMAIL_DOMAIN", ignoreCase = true)

    fun isValidRealEmail(raw: String): Boolean {
        val clean = normalizeEmail(raw)
        if (clean.isEmpty() || clean.length > EMAIL_MAX) return false
        if (isLegacySyntheticEmail(clean)) return false
        return Patterns.EMAIL_ADDRESS.matcher(clean).matches()
    }

    fun isValidPassword(raw: String, legacyAllowed: Boolean = false): Boolean {
        val min = if (legacyAllowed) PASSWORD_LEGACY_MIN else PASSWORD_MIN
        return raw.length in min..PASSWORD_MAX
    }

    fun sanitizeDisplayName(raw: String, fallback: String): String {
        val cleaned = raw.replace(CONTROL_CHARS_INLINE, " ")
            .replace(Regex("\\s+"), " ")
            .trim()
            .take(DISPLAY_NAME_MAX)
        return cleaned.ifBlank { fallback.take(DISPLAY_NAME_MAX) }
    }

    fun sanitizeBio(raw: String): String =
        raw.replace(CONTROL_CHARS_MULTILINE, "")
            .trim()
            .take(BIO_MAX)

    fun sanitizeMessageText(raw: String): String =
        raw.replace(CONTROL_CHARS_MULTILINE, "")
            .trim()
            .take(MESSAGE_MAX)

    fun validationMessage(key: String, trans: Trans6): String = when (key) {
        "invalid_username" -> trans(
            "Username must be 3–24 chars (letters, numbers, . _ -)",
            "Lo username deve avere 3–24 caratteri (lettere, numeri, . _ -)",
            "Le pseudo doit contenir 3–24 caractères (lettres, chiffres, . _ -)",
            "Benutzername: 3–24 Zeichen (Buchstaben, Zahlen, . _ -)",
            "El usuario debe tener 3–24 caracteres (letras, números, . _ -)",
            "Имя: 3–24 символа (буквы, цифры, . _ -)"
        )
        "invalid_email" -> trans(
            "Enter a valid email address",
            "Inserisci un indirizzo email valido",
            "Saisissez une adresse e-mail valide",
            "Gib eine gültige E-Mail-Adresse ein",
            "Ingresa un correo electrónico válido",
            "Введите корректный адрес эл. почты"
        )
        "invalid_password" -> trans(
            "Password must be at least 6 characters",
            "La password deve avere almeno 6 caratteri",
            "Le mot de passe doit contenir au moins 6 caractères",
            "Passwort muss mindestens 6 Zeichen lang sein",
            "La contraseña debe tener al menos 6 caracteres",
            "Пароль должен быть не короче 6 символов"
        )
        else -> trans(
            "Invalid input",
            "Dati non validi",
            "Données invalides",
            "Ungültige Eingabe",
            "Datos no válidos",
            "Некорректные данные"
        )
    }
}
