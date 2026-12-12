package com.example.pitchvision.ui.auth

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Email
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.pitchvision.BuildConfig
import com.example.pitchvision.R
import com.example.pitchvision.domain.auth.ConfirmValidation
import com.example.pitchvision.domain.auth.EmailValidation
import com.example.pitchvision.domain.auth.NameValidation
import com.example.pitchvision.domain.auth.PasswordValidation
import com.example.pitchvision.domain.model.AuthProvider
import com.example.pitchvision.ui.components.AuthTextField
import com.example.pitchvision.ui.components.PasswordField
import com.example.pitchvision.ui.components.PitchBackdrop
import com.example.pitchvision.ui.components.PitchVisionMark
import com.example.pitchvision.ui.components.ProviderLogo
import com.example.pitchvision.ui.components.displayName
import com.example.pitchvision.ui.theme.PitchVisionTheme
import com.example.pitchvision.viewmodel.AuthFailure
import com.example.pitchvision.viewmodel.AuthMode
import com.example.pitchvision.viewmodel.AuthUiState
import com.example.pitchvision.viewmodel.AuthViewModel

@Composable
fun AuthScreen(
    viewModel: AuthViewModel,
    modifier: Modifier = Modifier,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }

    AuthScreenContent(
        state = state,
        modifier = modifier,
        onModeChanged = viewModel::onModeChanged,
        onDisplayNameChanged = viewModel::onDisplayNameChanged,
        onEmailChanged = viewModel::onEmailChanged,
        onPasswordChanged = viewModel::onPasswordChanged,
        onConfirmPasswordChanged = viewModel::onConfirmPasswordChanged,
        onSubmit = viewModel::submit,
        onDismissFailure = viewModel::dismissFailure,
        onGoogleClick = { activity?.let(viewModel::signInWithGoogle) },
        onMicrosoftClick = { activity?.let(viewModel::signInWithMicrosoft) },
    )
}

@Composable
private fun AuthScreenContent(
    state: AuthUiState,
    onModeChanged: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissFailure: () -> Unit,
    onGoogleClick: () -> Unit,
    onMicrosoftClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        PitchBackdrop()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(modifier = Modifier.heightIn(min = 8.dp))
            BrandHeader()
            Spacer(modifier = Modifier.height(30.dp))
            AuthCard(
                state = state,
                onModeChanged = onModeChanged,
                onDisplayNameChanged = onDisplayNameChanged,
                onEmailChanged = onEmailChanged,
                onPasswordChanged = onPasswordChanged,
                onConfirmPasswordChanged = onConfirmPasswordChanged,
                onSubmit = onSubmit,
                onDismissFailure = onDismissFailure,
                onGoogleClick = onGoogleClick,
                onMicrosoftClick = onMicrosoftClick,
            )
            Spacer(modifier = Modifier.height(20.dp))
            Text(
                text = stringResource(R.string.auth_privacy_note),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun BrandHeader() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        PitchVisionMark(size = 64.dp)
        Spacer(modifier = Modifier.height(16.dp))
        Text(
            text = stringResource(R.string.app_name),
            style = MaterialTheme.typography.headlineMedium,
            color = MaterialTheme.colorScheme.onBackground,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = stringResource(R.string.brand_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
private fun AuthCard(
    state: AuthUiState,
    onModeChanged: (AuthMode) -> Unit,
    onDisplayNameChanged: (String) -> Unit,
    onEmailChanged: (String) -> Unit,
    onPasswordChanged: (String) -> Unit,
    onConfirmPasswordChanged: (String) -> Unit,
    onSubmit: () -> Unit,
    onDismissFailure: () -> Unit,
    onGoogleClick: () -> Unit,
    onMicrosoftClick: () -> Unit,
) {
    val focusManager = LocalFocusManager.current
    val isRegister = state.mode == AuthMode.REGISTER
    val submit = {
        if (!state.isBusy) {
            focusManager.clearFocus()
            onSubmit()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 460.dp),
        shape = RoundedCornerShape(28.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.97f),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.32f),
        ),
        shadowElevation = 20.dp,
    ) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 26.dp)) {
            Crossfade(targetState = state.mode, label = "auth-mode-heading") { mode ->
                Column {
                    Text(
                        text = stringResource(
                            if (mode == AuthMode.LOGIN) {
                                R.string.auth_login_title
                            } else {
                                R.string.auth_register_title
                            },
                        ),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = stringResource(
                            if (mode == AuthMode.LOGIN) {
                                R.string.auth_login_subtitle
                            } else {
                                R.string.auth_register_subtitle
                            },
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            AnimatedVisibility(
                visible = state.failure != null,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                state.failure?.let { failure ->
                    Column {
                        Spacer(modifier = Modifier.height(18.dp))
                        FailureBanner(failure = failure, onDismiss = onDismissFailure)
                    }
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            AnimatedVisibility(
                visible = isRegister,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    AuthTextField(
                        value = state.displayName,
                        onValueChange = onDisplayNameChanged,
                        label = stringResource(R.string.auth_name_label),
                        leadingIcon = Icons.Outlined.Person,
                        enabled = !state.isBusy,
                        errorText = state.fieldErrors.name?.let { stringResource(it.messageRes()) },
                        keyboardOptions = KeyboardOptions(
                            capitalization = KeyboardCapitalization.Words,
                            imeAction = ImeAction.Next,
                        ),
                        keyboardActions = KeyboardActions(
                            onNext = { focusManager.moveFocus(FocusDirection.Down) },
                        ),
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                }
            }

            AuthTextField(
                value = state.email,
                onValueChange = onEmailChanged,
                label = stringResource(R.string.auth_email_label),
                leadingIcon = Icons.Outlined.Email,
                enabled = !state.isBusy,
                errorText = state.fieldErrors.email?.let { stringResource(it.messageRes()) },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Email,
                    imeAction = ImeAction.Next,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                ),
            )
            Spacer(modifier = Modifier.height(12.dp))

            PasswordField(
                value = state.password,
                onValueChange = onPasswordChanged,
                label = stringResource(R.string.auth_password_label),
                leadingIcon = Icons.Outlined.Lock,
                enabled = !state.isBusy,
                errorText = state.fieldErrors.password?.let { stringResource(it.messageRes()) },
                supportingText = if (isRegister && state.fieldErrors.password == null) {
                    stringResource(R.string.auth_password_hint)
                } else {
                    null
                },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Password,
                    imeAction = if (isRegister) ImeAction.Next else ImeAction.Done,
                ),
                keyboardActions = KeyboardActions(
                    onNext = { focusManager.moveFocus(FocusDirection.Down) },
                    onDone = { submit() },
                ),
            )

            AnimatedVisibility(
                visible = isRegister,
                enter = fadeIn() + expandVertically(),
                exit = fadeOut() + shrinkVertically(),
            ) {
                Column {
                    Spacer(modifier = Modifier.height(12.dp))
                    PasswordField(
                        value = state.confirmPassword,
                        onValueChange = onConfirmPasswordChanged,
                        label = stringResource(R.string.auth_confirm_password_label),
                        leadingIcon = Icons.Outlined.Lock,
                        enabled = !state.isBusy,
                        errorText = state.fieldErrors.confirmPassword?.let {
                            stringResource(it.messageRes())
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(onDone = { submit() }),
                    )
                }
            }

            Spacer(modifier = Modifier.height(20.dp))

            Button(
                onClick = submit,
                enabled = !state.isBusy,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(54.dp),
                shape = RoundedCornerShape(16.dp),
                contentPadding = PaddingValues(horizontal = 20.dp),
            ) {
                if (state.isSubmitting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(stringResource(R.string.auth_submitting))
                } else {
                    Text(
                        text = stringResource(
                            if (isRegister) {
                                R.string.auth_submit_register
                            } else {
                                R.string.auth_submit_login
                            },
                        ),
                    )
                }
            }

            Spacer(modifier = Modifier.height(22.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                HorizontalDivider(modifier = Modifier.weight(1f))
                Text(
                    text = stringResource(R.string.auth_social_divider),
                    modifier = Modifier.padding(horizontal = 12.dp),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                HorizontalDivider(modifier = Modifier.weight(1f))
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                SocialButton(
                    provider = AuthProvider.GOOGLE,
                    isLoading = state.socialProvider == AuthProvider.GOOGLE,
                    enabled = !state.isBusy || state.socialProvider == AuthProvider.GOOGLE,
                    onClick = { if (!state.isBusy) onGoogleClick() },
                )
                SocialButton(
                    provider = AuthProvider.MICROSOFT,
                    isLoading = state.socialProvider == AuthProvider.MICROSOFT,
                    enabled = !state.isBusy || state.socialProvider == AuthProvider.MICROSOFT,
                    onClick = { if (!state.isBusy) onMicrosoftClick() },
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(
                        if (isRegister) {
                            R.string.auth_switch_to_login
                        } else {
                            R.string.auth_switch_to_register
                        },
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                TextButton(
                    onClick = {
                        onModeChanged(if (isRegister) AuthMode.LOGIN else AuthMode.REGISTER)
                    },
                    enabled = !state.isBusy,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                ) {
                    Text(
                        text = stringResource(
                            if (isRegister) {
                                R.string.auth_switch_to_login_action
                            } else {
                                R.string.auth_switch_to_register_action
                            },
                        ),
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun RowScope.SocialButton(
    provider: AuthProvider,
    isLoading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = Modifier
            .weight(1f)
            .height(52.dp),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outline.copy(alpha = 0.55f),
        ),
        contentPadding = PaddingValues(horizontal = 10.dp),
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(18.dp),
                strokeWidth = 2.dp,
            )
        } else {
            ProviderLogo(provider = provider, modifier = Modifier.size(20.dp))
        }
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = provider.displayName(),
            maxLines = 1,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun FailureBanner(
    failure: AuthFailure,
    onDismiss: () -> Unit,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, top = 10.dp, end = 4.dp, bottom = 10.dp),
        ) {
            Icon(
                imageVector = Icons.Outlined.Warning,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = 2.dp)
                    .size(18.dp),
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = failure.message(),
                    style = MaterialTheme.typography.bodySmall,
                )
                if (BuildConfig.DEBUG && failure is AuthFailure.ProviderNotConfigured) {
                    Spacer(modifier = Modifier.height(3.dp))
                    Text(
                        text = stringResource(
                            R.string.error_provider_not_configured_hint,
                            failure.provider.configurationKey(),
                        ),
                        style = MaterialTheme.typography.labelMedium,
                    )
                }
            }
            IconButton(
                onClick = onDismiss,
                modifier = Modifier.size(32.dp),
            ) {
                Icon(
                    imageVector = Icons.Outlined.Close,
                    contentDescription = stringResource(R.string.auth_dismiss_error),
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun AuthFailure.message(): String = when (this) {
    AuthFailure.InvalidCredentials -> stringResource(R.string.error_invalid_credentials)
    AuthFailure.EmailAlreadyRegistered -> stringResource(R.string.error_email_registered)
    AuthFailure.Generic -> stringResource(R.string.error_generic)
    is AuthFailure.ProviderNotConfigured ->
        stringResource(R.string.error_provider_not_configured, provider.displayName())
    is AuthFailure.NoAccountAvailable ->
        stringResource(R.string.error_no_account, provider.displayName())
    is AuthFailure.SocialSignInFailed ->
        stringResource(R.string.error_social_sign_in, provider.displayName())
}

private fun AuthProvider.configurationKey(): String = when (this) {
    AuthProvider.GOOGLE -> "GOOGLE_WEB_CLIENT_ID"
    AuthProvider.MICROSOFT -> "MICROSOFT_CLIENT_ID"
    AuthProvider.LOCAL -> ""
}

private fun NameValidation.messageRes(): Int = when (this) {
    NameValidation.TOO_SHORT -> R.string.error_name_too_short
}

private fun EmailValidation.messageRes(): Int = when (this) {
    EmailValidation.INVALID -> R.string.error_invalid_email
}

private fun PasswordValidation.messageRes(): Int = when (this) {
    PasswordValidation.TOO_SHORT -> R.string.error_password_too_short
    PasswordValidation.TOO_WEAK -> R.string.error_password_too_weak
}

private fun ConfirmValidation.messageRes(): Int = when (this) {
    ConfirmValidation.MISMATCH -> R.string.error_password_mismatch
}

private fun Context.findActivity(): Activity? {
    var current = this
    while (current is ContextWrapper) {
        if (current is Activity) return current
        current = current.baseContext
    }
    return null
}

@Preview(name = "Login", showBackground = true, widthDp = 390, heightDp = 844)
@Composable
private fun LoginPreview() {
    PitchVisionTheme(darkTheme = true) {
        AuthScreenContent(
            state = AuthUiState(session = com.example.pitchvision.viewmodel.SessionState.SignedOut),
            onModeChanged = {},
            onDisplayNameChanged = {},
            onEmailChanged = {},
            onPasswordChanged = {},
            onConfirmPasswordChanged = {},
            onSubmit = {},
            onDismissFailure = {},
            onGoogleClick = {},
            onMicrosoftClick = {},
        )
    }
}

@Preview(name = "Register", showBackground = true, widthDp = 390, heightDp = 900)
@Composable
private fun RegisterPreview() {
    PitchVisionTheme(darkTheme = true) {
        AuthScreenContent(
            state = AuthUiState(
                session = com.example.pitchvision.viewmodel.SessionState.SignedOut,
                mode = AuthMode.REGISTER,
            ),
            onModeChanged = {},
            onDisplayNameChanged = {},
            onEmailChanged = {},
            onPasswordChanged = {},
            onConfirmPasswordChanged = {},
            onSubmit = {},
            onDismissFailure = {},
            onGoogleClick = {},
            onMicrosoftClick = {},
        )
    }
}
