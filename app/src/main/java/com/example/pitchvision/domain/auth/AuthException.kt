package com.example.pitchvision.domain.auth

import com.example.pitchvision.domain.model.AuthProvider

/** Expected authentication failures. Anything else is a bug and becomes [Unexpected]. */
sealed class AuthException(message: String? = null, cause: Throwable? = null) : Exception(message, cause) {
    data object InvalidCredentials : AuthException()

    data object EmailAlreadyRegistered : AuthException()

    data class ProviderNotConfigured(val provider: AuthProvider) : AuthException()

    data object Cancelled : AuthException()

    data class NoAccountAvailable(val provider: AuthProvider) : AuthException()

    data class SocialSignInFailed(val provider: AuthProvider, val detail: String? = null) :
        AuthException(detail)

    data class Unexpected(val detail: String? = null) : AuthException(detail)
}
