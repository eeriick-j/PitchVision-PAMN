package com.example.pitchvision.domain.auth

enum class NameValidation { TOO_SHORT }

enum class EmailValidation { INVALID }

enum class PasswordValidation { TOO_SHORT, TOO_WEAK }

enum class ConfirmValidation { MISMATCH }

data class AuthFieldErrors(
    val name: NameValidation? = null,
    val email: EmailValidation? = null,
    val password: PasswordValidation? = null,
    val confirmPassword: ConfirmValidation? = null,
) {
    val hasErrors: Boolean
        get() = name != null || email != null || password != null || confirmPassword != null
}

/** Pure form rules, kept outside the ViewModel and UI so they can be unit tested. */
object AuthValidator {
    private const val MIN_NAME_LENGTH = 2
    private const val MIN_PASSWORD_LENGTH = 8

    // Intentionally pragmatic: one @, a valid host and a TLD. The provider remains
    // the source of truth for social accounts.
    private val emailRegex = Regex(
        "^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?" +
            "(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$",
    )

    fun normalizeEmail(email: String): String = email.trim().lowercase()

    fun validateName(name: String): NameValidation? =
        if (name.trim().length < MIN_NAME_LENGTH) NameValidation.TOO_SHORT else null

    fun validateEmail(email: String): EmailValidation? =
        if (!emailRegex.matches(normalizeEmail(email))) EmailValidation.INVALID else null

    fun validatePassword(password: String): PasswordValidation? = when {
        password.length < MIN_PASSWORD_LENGTH -> PasswordValidation.TOO_SHORT
        !password.any(Char::isLetter) || !password.any(Char::isDigit) -> PasswordValidation.TOO_WEAK
        else -> null
    }

    fun validateConfirmPassword(password: String, confirmPassword: String): ConfirmValidation? =
        if (password != confirmPassword) ConfirmValidation.MISMATCH else null
}
