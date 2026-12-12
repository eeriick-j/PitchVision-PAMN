package com.example.pitchvision.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.example.pitchvision.ui.auth.AuthScreen
import com.example.pitchvision.ui.home.HomeScreen
import com.example.pitchvision.viewmodel.AuthViewModel
import com.example.pitchvision.viewmodel.SessionState

object Routes {
    const val AUTH = "auth"
    const val HOME = "home"
}

@Composable
fun PitchVisionNavHost(
    authViewModel: AuthViewModel,
    isSignedIn: Boolean,
    modifier: Modifier = Modifier,
) {
    val navController = rememberNavController()
    val uiState by authViewModel.uiState.collectAsStateWithLifecycle()
    val startDestination = remember { if (isSignedIn) Routes.HOME else Routes.AUTH }

    NavHost(
        navController = navController,
        startDestination = startDestination,
        modifier = modifier,
    ) {
        composable(Routes.AUTH) {
            AuthScreen(viewModel = authViewModel)
        }
        composable(Routes.HOME) {
            val user = (uiState.session as? SessionState.SignedIn)?.user
            if (user != null) {
                HomeScreen(
                    user = user,
                    onSignOut = authViewModel::signOut,
                )
            }
        }
    }

    LaunchedEffect(uiState.session) {
        val currentRoute = navController.currentDestination?.route
        when (uiState.session) {
            is SessionState.SignedIn -> {
                if (currentRoute != Routes.HOME) {
                    navController.navigate(Routes.HOME) {
                        popUpTo(Routes.AUTH) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            SessionState.SignedOut -> {
                if (currentRoute != Routes.AUTH) {
                    navController.navigate(Routes.AUTH) {
                        popUpTo(navController.graph.id) { inclusive = true }
                        launchSingleTop = true
                    }
                }
            }

            SessionState.Loading -> Unit
        }
    }
}
