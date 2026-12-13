package com.example.pitchvision.data.auth

import android.app.Activity
import com.example.pitchvision.domain.model.SocialProfile

/**
 * Sign-in with an external identity provider (Google, Microsoft).
 *
 * The AuthViewModel depends on this contract instead of the concrete clients,
 * so it can be built in unit tests without an Android Context.
 */
interface SocialSignInClient {
    suspend fun signIn(activity: Activity): SocialProfile
}
