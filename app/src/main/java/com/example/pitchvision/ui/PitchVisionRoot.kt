package com.example.pitchvision.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.pitchvision.di.AppContainer
import com.example.pitchvision.navigation.PitchVisionNavHost
import com.example.pitchvision.viewmodel.AuthViewModel
import com.example.pitchvision.viewmodel.SessionState

@Composable
fun PitchVisionRoot(container: AppContainer) {
    val factory = remember(container) {
        AuthViewModel.factory(
            authRepository = container.authRepository,
            googleAuthClient = container.googleAuthClient,
            microsoftAuthClient = container.microsoftAuthClient,
        )
    }
    val authViewModel: AuthViewModel = viewModel(factory = factory)
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()

    val session = uiState.session
    if (session is SessionState.Loading) {
        SplashScreen()
    } else {
        PitchVisionNavHost(
            authViewModel = authViewModel,
            container = container,
            isSignedIn = session is SessionState.SignedIn,
        )
    }
}
