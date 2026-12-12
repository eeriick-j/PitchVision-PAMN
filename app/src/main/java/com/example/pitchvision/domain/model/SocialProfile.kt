package com.example.pitchvision.domain.model

/** Identity returned by a verified social sign-in provider. */
data class SocialProfile(
    val provider: AuthProvider,
    val providerId: String,
    val email: String,
    val displayName: String,
    val avatarUrl: String?,
)
