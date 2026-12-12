package com.example.pitchvision.viewmodel

import android.app.Activity
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.pitchvision.data.auth.GoogleAuthClient
import com.example.pitchvision.data.auth.MicrosoftAuthClient
import com.example.pitchvision.domain.auth.AuthException
import com.example.pitchvision.domain.auth.AuthFieldErrors
import com.example.pitchvision.domain.auth.AuthRepository
import com.example.pitchvision.domain.auth.AuthValidator
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.domain.model.SocialProfile
import com.example.pitchvision.domain.model.User
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AuthMode { LOGIN, REGISTER }

sealed interface SessionState {
    data object Loading : SessionState

    data object SignedOut : SessionState

    data class SignedIn(val user: User) : SessionState
}

sealed interface AuthFailure {
    data object InvalidCredentials : AuthFailure

    data object EmailAlreadyRegistered : AuthFailure

    data object Generic : AuthFailure

    data class ProviderNotConfigured(val provider: AuthProvider) : AuthFailure

    data class NoAccountAvailable(val provider: AuthProvider) : AuthFailure

    data class SocialSignInFailed(val provider: AuthProvider) : AuthFailure
}

data class AuthUiState(
    val session: SessionState = SessionState.Loading,
    val mode: AuthMode = AuthMode.LOGIN,
    val displayName: String = "",
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fieldErrors: AuthFieldErrors = AuthFieldErrors(),
    val isSubmitting: Boolean = false,
    val socialProvider: AuthProvider? = null,
    val failure: AuthFailure? = null,
) {
    val isBusy: Boolean get() = isSubmitting || socialProvider != null
}

class AuthViewModel(
    private val authRepository: AuthRepository,
    private val googleAuthClient: GoogleAuthClient,
    private val microsoftAuthClient: MicrosoftAuthClient,
) : ViewModel() {

    private val _uiState = MutableStateFlow(AuthUiState())
    val uiState: StateFlow<AuthUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            authRepository.currentUser.collect { user ->
                _uiState.update { state ->
                    if (user == null) {
                        state.copy(
                            session = SessionState.SignedOut,
                            isSubmitting = false,
                            socialProvider = null,
                            password = "",
                            confirmPassword = "",
                        )
                    } else {
                        state.copy(
                            session = SessionState.SignedIn(user),
                            isSubmitting = false,
                            socialProvider = null,
                            failure = null,
                            password = "",
                            confirmPassword = "",
                        )
                    }
                }
            }
        }
    }

    fun onModeChanged(mode: AuthMode) {
        _uiState.update { state ->
            if (state.isBusy) {
                state
            } else {
                state.copy(
                    mode = mode,
                    failure = null,
                    fieldErrors = AuthFieldErrors(),
                    confirmPassword = "",
                )
            }
        }
    }

    fun onDisplayNameChanged(value: String) {
        _uiState.update { state ->
            state.copy(displayName = value, fieldErrors = state.fieldErrors.copy(name = null))
        }
    }

    fun onEmailChanged(value: String) {
        _uiState.update { state ->
            state.copy(email = value, fieldErrors = state.fieldErrors.copy(email = null))
        }
    }

    fun onPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                password = value,
                fieldErrors = state.fieldErrors.copy(password = null, confirmPassword = null),
            )
        }
    }

    fun onConfirmPasswordChanged(value: String) {
        _uiState.update { state ->
            state.copy(
                confirmPassword = value,
                fieldErrors = state.fieldErrors.copy(confirmPassword = null),
            )
        }
    }

    fun dismissFailure() {
        _uiState.update { state -> state.copy(failure = null) }
    }

    fun submit() {
        val state = _uiState.value
        if (state.isBusy) return

        val errors = validate(state)
        if (errors.hasErrors) {
            _uiState.update { it.copy(fieldErrors = errors, failure = null) }
            return
        }

        _uiState.update {
            it.copy(isSubmitting = true, fieldErrors = AuthFieldErrors(), failure = null)
        }

        viewModelScope.launch {
            try {
                when (state.mode) {
                    AuthMode.LOGIN -> authRepository.login(state.email, state.password)
                    AuthMode.REGISTER -> authRepository.register(
                        displayName = state.displayName,
                        email = state.email,
                        password = state.password,
                    )
                }
                _uiState.update { it.copy(isSubmitting = false) }
            } catch (exception: AuthException) {
                _uiState.update {
                    it.copy(isSubmitting = false, failure = exception.toFailure())
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Unexpected authentication failure", exception)
                _uiState.update {
                    it.copy(isSubmitting = false, failure = AuthFailure.Generic)
                }
            }
        }
    }

    fun signInWithGoogle(activity: Activity) {
        signInWithProvider(AuthProvider.GOOGLE) { googleAuthClient.signIn(activity) }
    }

    fun signInWithMicrosoft(activity: Activity) {
        signInWithProvider(AuthProvider.MICROSOFT) { microsoftAuthClient.signIn(activity) }
    }

    fun signOut() {
        viewModelScope.launch {
            try {
                authRepository.signOut()
            } catch (exception: Exception) {
                Log.e(TAG, "Could not sign out", exception)
            }
        }
    }

    private fun signInWithProvider(
        provider: AuthProvider,
        signIn: suspend () -> SocialProfile,
    ) {
        if (_uiState.value.isBusy) return

        _uiState.update {
            it.copy(
                socialProvider = provider,
                failure = null,
                fieldErrors = AuthFieldErrors(),
            )
        }

        viewModelScope.launch {
            try {
                authRepository.signInWith(signIn())
                _uiState.update { it.copy(socialProvider = null) }
            } catch (exception: AuthException) {
                _uiState.update {
                    it.copy(socialProvider = null, failure = exception.toFailure())
                }
            } catch (exception: Exception) {
                Log.e(TAG, "Unexpected social sign-in failure", exception)
                _uiState.update {
                    it.copy(
                        socialProvider = null,
                        failure = AuthFailure.SocialSignInFailed(provider),
                    )
                }
            }
        }
    }

    private fun validate(state: AuthUiState): AuthFieldErrors = AuthFieldErrors(
        name = if (state.mode == AuthMode.REGISTER) {
            AuthValidator.validateName(state.displayName)
        } else {
            null
        },
        email = AuthValidator.validateEmail(state.email),
        password = AuthValidator.validatePassword(state.password),
        confirmPassword = if (state.mode == AuthMode.REGISTER) {
            AuthValidator.validateConfirmPassword(state.password, state.confirmPassword)
        } else {
            null
        },
    )

    private fun AuthException.toFailure(): AuthFailure? = when (this) {
        AuthException.InvalidCredentials -> AuthFailure.InvalidCredentials
        AuthException.EmailAlreadyRegistered -> AuthFailure.EmailAlreadyRegistered
        AuthException.Cancelled -> null
        is AuthException.NoAccountAvailable -> AuthFailure.NoAccountAvailable(provider)
        is AuthException.ProviderNotConfigured -> AuthFailure.ProviderNotConfigured(provider)
        is AuthException.SocialSignInFailed -> AuthFailure.SocialSignInFailed(provider)
        is AuthException.Unexpected -> AuthFailure.Generic
    }

    companion object {
        private const val TAG = "AuthViewModel"

        fun factory(
            authRepository: AuthRepository,
            googleAuthClient: GoogleAuthClient,
            microsoftAuthClient: MicrosoftAuthClient,
        ): ViewModelProvider.Factory = viewModelFactory {
            initializer {
                AuthViewModel(
                    authRepository = authRepository,
                    googleAuthClient = googleAuthClient,
                    microsoftAuthClient = microsoftAuthClient,
                )
            }
        }
    }
}
