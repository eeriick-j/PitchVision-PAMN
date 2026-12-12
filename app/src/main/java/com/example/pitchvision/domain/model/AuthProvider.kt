package com.example.pitchvision.domain.model

/**
 * Where an account was created or first linked.
 *
 * Only [LOCAL] accounts have a password; social accounts are authenticated by
 * their identity provider and linked to a single profile per verified email.
 */
enum class AuthProvider {
    LOCAL,
    GOOGLE,
    MICROSOFT,
}
