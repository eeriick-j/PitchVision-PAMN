package com.example.pitchvision.di

import android.content.Context
import com.example.pitchvision.BuildConfig
import com.example.pitchvision.data.analysis.AnalysisRepositoryImpl
import com.example.pitchvision.data.analysis.SettingsStore
import com.example.pitchvision.data.auth.AuthRepositoryImpl
import com.example.pitchvision.data.auth.GoogleAuthClient
import com.example.pitchvision.data.auth.MicrosoftAuthClient
import com.example.pitchvision.data.auth.PasswordHasher
import com.example.pitchvision.data.auth.SessionStore
import com.example.pitchvision.data.local.PitchVisionDatabase
import com.example.pitchvision.data.matches.MatchesRepositoryImpl
import com.example.pitchvision.data.remote.AnalysisApi
import com.example.pitchvision.data.remote.MatchesApi
import com.example.pitchvision.domain.analysis.AnalysisRepository
import com.example.pitchvision.domain.auth.AuthRepository
import com.example.pitchvision.domain.matches.MatchesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

/** Manual dependency container: small enough that a DI framework would add noise. */
class AppContainer(context: Context) {
    private val database = PitchVisionDatabase.get(context)

    val authRepository: AuthRepository = AuthRepositoryImpl(
        userDao = database.userDao(),
        sessionStore = SessionStore(context),
        passwordHasher = PasswordHasher(),
    )

    val settingsStore = SettingsStore(context)
    val analysisApi = AnalysisApi(context)

    /** Lives as long as the process so uploads keep being tracked when the user leaves a screen. */
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    val analysisRepository: AnalysisRepository = AnalysisRepositoryImpl(
        dao = database.analysisDao(),
        api = analysisApi,
        settings = settingsStore,
        scope = appScope,
        sampleJson = { context.assets.open("sample_analysis.json").bufferedReader().use { it.readText() } },
    )

    /** Upcoming and played matches from football-data.org, cached in Room. */
    val matchesRepository: MatchesRepository = MatchesRepositoryImpl(
        dao = database.matchDao(),
        remote = MatchesApi(BuildConfig.FOOTBALL_DATA_API_KEY),
    )

    val googleAuthClient = GoogleAuthClient(context)
    val microsoftAuthClient = MicrosoftAuthClient(context)
}
