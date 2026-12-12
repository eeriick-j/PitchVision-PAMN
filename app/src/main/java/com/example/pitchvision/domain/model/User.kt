package com.example.pitchvision.domain.model

/** A user profile as exposed to the UI. Password material never leaves the data layer. */
data class User(
    val id: String,
    val displayName: String,
    val email: String,
    val provider: AuthProvider,
    val avatarUrl: String?,
    val createdAt: Long,
) {
    val initials: String
        get() {
            val parts = displayName.trim().split(Regex("\\s+")).filter { it.isNotBlank() }
            return when {
                parts.isEmpty() -> email.take(1).uppercase()
                parts.size == 1 -> parts.first().take(1).uppercase()
                else -> (parts.first().take(1) + parts.last().take(1)).uppercase()
            }
        }

    val firstName: String
        get() = displayName.trim().substringBefore(' ').ifBlank { email.substringBefore('@') }
}
