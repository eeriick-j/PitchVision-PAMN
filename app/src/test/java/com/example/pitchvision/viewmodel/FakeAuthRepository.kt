package com.example.pitchvision.viewmodel

import android.app.Activity
import com.example.pitchvision.data.auth.SocialSignInClient
import com.example.pitchvision.domain.auth.AuthException
import com.example.pitchvision.domain.auth.AuthRepository
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.domain.model.SocialProfile
import com.example.pitchvision.domain.model.User
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow

/** In-memory session: no Room, no DataStore, no password hashing. */
class FakeAuthRepository : AuthRepository {
    val session = MutableStateFlow<User?>(null)
    override val currentUser: Flow<User?> = session

    /** When set, login and register fail with this exception. */
    var failure: AuthException? = null

    val logins = mutableListOf<String>()
    val registrations = mutableListOf<String>()

    override suspend fun register(displayName: String, email: String, password: String): User {
        registrations += email
        failure?.let { throw it }
        return signIn(displayName, email)
    }

    override suspend fun login(email: String, password: String): User {
        logins += email
        failure?.let { throw it }
        return signIn("Usuario", email)
    }

    override suspend fun signInWith(profile: SocialProfile): User =
        throw UnsupportedOperationException("No se usa en estos tests")

    override suspend fun signOut() {
        session.value = null
    }

    private fun signIn(displayName: String, email: String): User =
        testUser(displayName, email).also { session.value = it }
}

fun testUser(displayName: String = "Ana Pérez", email: String = "ana@example.com") = User(
    id = "u1",
    displayName = displayName,
    email = email,
    provider = AuthProvider.LOCAL,
    avatarUrl = null,
    createdAt = 0L,
)

/** Google and Microsoft need an Activity and real accounts: these tests never call them. */
object UnusedSocialClient : SocialSignInClient {
    override suspend fun signIn(activity: Activity): SocialProfile =
        throw UnsupportedOperationException("No se usa en estos tests")
}
