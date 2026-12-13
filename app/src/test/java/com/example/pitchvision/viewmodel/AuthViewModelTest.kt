package com.example.pitchvision.viewmodel

import com.example.pitchvision.domain.auth.AuthException
import com.example.pitchvision.domain.auth.ConfirmValidation
import com.example.pitchvision.domain.auth.EmailValidation
import com.example.pitchvision.domain.auth.PasswordValidation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class AuthViewModelTest {
    @get:Rule
    val mainDispatcherRule = MainDispatcherRule()

    private val repository = FakeAuthRepository()

    private fun viewModel() = AuthViewModel(repository, UnusedSocialClient, UnusedSocialClient)

    private fun AuthViewModel.fillLogin(email: String = "ana@example.com", password: String = "secreta123") {
        onEmailChanged(email)
        onPasswordChanged(password)
    }

    private fun AuthViewModel.fillRegister(confirm: String = "secreta123") {
        onModeChanged(AuthMode.REGISTER)
        onDisplayNameChanged("Ana Pérez")
        fillLogin()
        onConfirmPasswordChanged(confirm)
    }

    @Test
    fun `without a saved session the user is signed out`() {
        val viewModel = viewModel()

        assertEquals(SessionState.SignedOut, viewModel.uiState.value.session)
    }

    @Test
    fun `a saved session signs the user in on start`() {
        repository.session.value = testUser()

        val viewModel = viewModel()

        assertEquals(SessionState.SignedIn(testUser()), viewModel.uiState.value.session)
    }

    @Test
    fun `invalid fields are reported without calling the repository`() {
        val viewModel = viewModel()
        viewModel.fillLogin(email = "no-es-un-correo", password = "corta")

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(EmailValidation.INVALID, state.fieldErrors.email)
        assertEquals(PasswordValidation.TOO_SHORT, state.fieldErrors.password)
        assertTrue(repository.logins.isEmpty())
        assertFalse(state.isSubmitting)
    }

    @Test
    fun `registration requires both passwords to match`() {
        val viewModel = viewModel()
        viewModel.fillRegister(confirm = "otra12345")

        viewModel.submit()

        assertEquals(ConfirmValidation.MISMATCH, viewModel.uiState.value.fieldErrors.confirmPassword)
        assertTrue(repository.registrations.isEmpty())
    }

    @Test
    fun `wrong credentials show an error and the form stays usable`() {
        repository.failure = AuthException.InvalidCredentials
        val viewModel = viewModel()
        viewModel.fillLogin()

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(AuthFailure.InvalidCredentials, state.failure)
        assertFalse(state.isSubmitting)
        assertEquals(SessionState.SignedOut, state.session)
    }

    @Test
    fun `a successful registration signs in and clears the passwords`() {
        val viewModel = viewModel()
        viewModel.fillRegister()

        viewModel.submit()

        val state = viewModel.uiState.value
        assertEquals(listOf("ana@example.com"), repository.registrations)
        assertTrue(state.session is SessionState.SignedIn)
        assertEquals("", state.password)
        assertEquals("", state.confirmPassword)
        assertNull(state.failure)
    }

    @Test
    fun `registering an email that already exists shows the error`() {
        repository.failure = AuthException.EmailAlreadyRegistered
        val viewModel = viewModel()
        viewModel.fillRegister()

        viewModel.submit()

        assertEquals(AuthFailure.EmailAlreadyRegistered, viewModel.uiState.value.failure)
    }

    @Test
    fun `changing between login and register clears the previous error`() {
        repository.failure = AuthException.InvalidCredentials
        val viewModel = viewModel()
        viewModel.fillLogin()
        viewModel.submit()

        viewModel.onModeChanged(AuthMode.REGISTER)

        assertNull(viewModel.uiState.value.failure)
        assertEquals(AuthMode.REGISTER, viewModel.uiState.value.mode)
    }

    @Test
    fun `signing out returns to the signed out state`() {
        repository.session.value = testUser()
        val viewModel = viewModel()

        viewModel.signOut()

        assertEquals(SessionState.SignedOut, viewModel.uiState.value.session)
    }
}
