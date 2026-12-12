package com.example.pitchvision.di

import android.content.Context
import com.example.pitchvision.data.auth.AuthRepositoryImpl
import com.example.pitchvision.data.auth.GoogleAuthClient
import com.example.pitchvision.data.auth.MicrosoftAuthClient
import com.example.pitchvision.data.auth.PasswordHasher
import com.example.pitchvision.data.auth.SessionStore
import com.example.pitchvision.data.local.PitchVisionDatabase
import com.example.pitchvision.domain.auth.AuthRepository

/** Manual dependency container: small enough that a DI framework would add noise. */
class AppContainer(context: Context) {
    private val database = PitchVisionDatabase.get(context)

    val authRepository: AuthRepository = AuthRepositoryImpl(
        userDao = database.userDao(),
        sessionStore = SessionStore(context),
        passwordHasher = PasswordHasher(),
    )

    val googleAuthClient = GoogleAuthClient(context)
    val microsoftAuthClient = MicrosoftAuthClient(context)
}
