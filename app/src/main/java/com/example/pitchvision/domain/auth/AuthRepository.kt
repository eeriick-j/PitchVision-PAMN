package com.example.pitchvision.domain.auth

import com.example.pitchvision.domain.model.SocialProfile
import com.example.pitchvision.domain.model.User
import kotlinx.coroutines.flow.Flow

interface AuthRepository {
    /** Emits the persisted session user, or null when signed out. */
    val currentUser: Flow<User?>

    suspend fun register(displayName: String, email: String, password: String): User

    suspend fun login(email: String, password: String): User

    suspend fun signInWith(profile: SocialProfile): User

    suspend fun signOut()
}
