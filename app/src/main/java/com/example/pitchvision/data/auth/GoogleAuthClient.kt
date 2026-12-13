package com.example.pitchvision.data.auth

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import com.example.pitchvision.BuildConfig
import com.example.pitchvision.domain.auth.AuthException
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.domain.model.SocialProfile
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenParsingException

/**
 * Google Identity Services through Credential Manager.
 *
 * A web OAuth client ID (not the Android client) is required as the server
 * client ID. Configure it as GOOGLE_WEB_CLIENT_ID in local.properties.
 */
class GoogleAuthClient(context: Context) : SocialSignInClient {
    private val credentialManager = CredentialManager.create(context.applicationContext)

    override suspend fun signIn(activity: Activity): SocialProfile {
        if (BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) {
            throw AuthException.ProviderNotConfigured(AuthProvider.GOOGLE)
        }

        val googleIdOption = GetGoogleIdOption.Builder()
            .setServerClientId(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setFilterByAuthorizedAccounts(false)
            .setAutoSelectEnabled(false)
            .build()

        val request = GetCredentialRequest.Builder()
            .addCredentialOption(googleIdOption)
            .build()

        val response = try {
            credentialManager.getCredential(activity, request)
        } catch (exception: GetCredentialCancellationException) {
            throw AuthException.Cancelled
        } catch (exception: NoCredentialException) {
            throw AuthException.NoAccountAvailable(AuthProvider.GOOGLE)
        } catch (exception: GetCredentialException) {
            Log.w(TAG, "Google Credential Manager request failed", exception)
            throw AuthException.SocialSignInFailed(AuthProvider.GOOGLE, exception.message)
        }

        val credential = response.credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) {
            throw AuthException.SocialSignInFailed(
                provider = AuthProvider.GOOGLE,
                detail = "Unexpected credential type.",
            )
        }

        val googleCredential = try {
            GoogleIdTokenCredential.createFrom(credential.data)
        } catch (exception: GoogleIdTokenParsingException) {
            Log.w(TAG, "Could not parse the Google ID token", exception)
            throw AuthException.SocialSignInFailed(AuthProvider.GOOGLE, exception.message)
        }

        val email = googleCredential.email?.trim().orEmpty()
        if (email.isBlank()) {
            throw AuthException.SocialSignInFailed(
                provider = AuthProvider.GOOGLE,
                detail = "The Google account did not return an email address.",
            )
        }

        val providerId = googleCredential.uniqueId?.takeIf { it.isNotBlank() }
            ?: googleCredential.id?.takeIf { it.isNotBlank() }
            ?: email

        return SocialProfile(
            provider = AuthProvider.GOOGLE,
            providerId = providerId,
            email = email,
            displayName = googleCredential.displayName?.trim().orEmpty(),
            avatarUrl = googleCredential.profilePictureUri?.toString(),
        )
    }

    private companion object {
        const val TAG = "GoogleAuthClient"
    }
}
