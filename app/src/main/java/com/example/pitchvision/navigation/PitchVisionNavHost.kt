package com.example.pitchvision.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.pitchvision.di.AppContainer
import com.example.pitchvision.ui.account.AccountScreen
import com.example.pitchvision.ui.analysis.AnalysisListScreen
import com.example.pitchvision.ui.analysis.NewAnalysisScreen
import com.example.pitchvision.ui.analysis.ResultScreen
import com.example.pitchvision.ui.auth.AuthScreen
import com.example.pitchvision.ui.matches.MatchesScreen
import com.example.pitchvision.ui.settings.SettingsScreen
import com.example.pitchvision.viewmodel.AnalysisListViewModel
import com.example.pitchvision.viewmodel.AuthViewModel
import com.example.pitchvision.viewmodel.MatchesViewModel
import com.example.pitchvision.viewmodel.NewAnalysisViewModel
import com.example.pitchvision.viewmodel.ResultViewModel
import com.example.pitchvision.viewmodel.SessionState
import com.example.pitchvision.viewmodel.SettingsViewModel

object Routes {
    const val AUTH = "auth"
    const val HOME = "home"
    const val NEW = "new"
    const val RESULT = "result/{id}"
    const val SETTINGS = "settings"
    const val ACCOUNT = "account"
    const val MATCHES = "matches"

    fun result(id: String) = "result/$id"
}

private fun SessionState.userOrNull() = (this as? SessionState.SignedIn)?.user

@Composable
fun PitchVisionNavHost(
    authViewModel: AuthViewModel,
    container: AppContainer,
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
            val user = uiState.session.userOrNull()
            if (user != null) {
                val listViewModel: AnalysisListViewModel = viewModel(
                    key = "list-${user.id}",
                    factory = AnalysisListViewModel.factory(container.analysisRepository, user.id),
                )
                AnalysisListScreen(
                    user = user,
                    viewModel = listViewModel,
                    onNew = { navController.navigate(Routes.NEW) },
                    onOpen = { navController.navigate(Routes.result(it)) },
                    onSettings = { navController.navigate(Routes.SETTINGS) },
                    onAccount = { navController.navigate(Routes.ACCOUNT) },
                    onMatches = { navController.navigate(Routes.MATCHES) },
                )
            }
        }
        composable(Routes.NEW) {
            val user = uiState.session.userOrNull()
            if (user != null) {
                val newViewModel: NewAnalysisViewModel = viewModel(
                    factory = NewAnalysisViewModel.factory(container.analysisRepository, user.id),
                )
                NewAnalysisScreen(
                    viewModel = newViewModel,
                    onBack = { navController.popBackStack() },
                    onCreated = { id ->
                        // Replace the form with the result so Back returns to the history.
                        navController.navigate(Routes.result(id)) {
                            popUpTo(Routes.NEW) { inclusive = true }
                        }
                    },
                )
            }
        }
        composable(
            route = Routes.RESULT,
            arguments = listOf(navArgument("id") { type = NavType.StringType }),
        ) { entry ->
            val id = entry.arguments?.getString("id").orEmpty()
            val resultViewModel: ResultViewModel = viewModel(
                key = "result-$id",
                factory = ResultViewModel.factory(container.analysisRepository, id),
            )
            ResultScreen(viewModel = resultViewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.SETTINGS) {
            val settingsViewModel: SettingsViewModel = viewModel(
                factory = SettingsViewModel.factory(container.settingsStore, container.analysisApi),
            )
            SettingsScreen(viewModel = settingsViewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.MATCHES) {
            val matchesViewModel: MatchesViewModel = viewModel(
                factory = MatchesViewModel.factory(container.matchesRepository),
            )
            MatchesScreen(viewModel = matchesViewModel, onBack = { navController.popBackStack() })
        }
        composable(Routes.ACCOUNT) {
            val user = uiState.session.userOrNull()
            if (user != null) {
                AccountScreen(
                    user = user,
                    onSignOut = authViewModel::signOut,
                    onBack = { navController.popBackStack() },
                )
            }
        }
    }

    LaunchedEffect(uiState.session) {
        val currentRoute = navController.currentDestination?.route
        when (uiState.session) {
            is SessionState.SignedIn -> {
                if (currentRoute == Routes.AUTH) {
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
