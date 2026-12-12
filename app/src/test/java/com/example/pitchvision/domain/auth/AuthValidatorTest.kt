package com.example.pitchvision.domain.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthValidatorTest {

    @Test
    fun `name needs at least two characters`() {
        assertEquals(NameValidation.TOO_SHORT, AuthValidator.validateName(""))
        assertEquals(NameValidation.TOO_SHORT, AuthValidator.validateName(" A "))
        assertNull(AuthValidator.validateName("Al"))
        assertNull(AuthValidator.validateName(" Erick "))
    }

    @Test
    fun `email must have a host and a top level domain`() {
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail(""))
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail("erick"))
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail("erick@test"))
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail("erick@test."))
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail("erick test@mail.com"))
        assertEquals(EmailValidation.INVALID, AuthValidator.validateEmail("erick@@mail.com"))
        assertNull(AuthValidator.validateEmail("erick@test.com"))
        assertNull(AuthValidator.validateEmail("first.last+tag@sub.mail.co.uk"))
    }

    @Test
    fun `email is normalized to trimmed lowercase`() {
        assertEquals("erick@test.com", AuthValidator.normalizeEmail("  Erick@Test.COM "))
        assertNull(AuthValidator.validateEmail("  Erick@Test.COM "))
    }

    @Test
    fun `password requires eight characters with letters and digits`() {
        assertEquals(PasswordValidation.TOO_SHORT, AuthValidator.validatePassword("a1b2c3"))
        assertEquals(PasswordValidation.TOO_WEAK, AuthValidator.validatePassword("onlyletters"))
        assertEquals(PasswordValidation.TOO_WEAK, AuthValidator.validatePassword("12345678"))
        assertNull(AuthValidator.validatePassword("pitch2026"))
        assertNull(AuthValidator.validatePassword("Pitch2026!"))
    }

    @Test
    fun `confirmation must match exactly`() {
        assertEquals(
            ConfirmValidation.MISMATCH,
            AuthValidator.validateConfirmPassword("pitch2026", "Pitch2026"),
        )
        assertNull(AuthValidator.validateConfirmPassword("pitch2026", "pitch2026"))
    }

    @Test
    fun `field errors report whether any validation failed`() {
        assertEquals(false, AuthFieldErrors().hasErrors)
        assertEquals(true, AuthFieldErrors(email = EmailValidation.INVALID).hasErrors)
        assertEquals(true, AuthFieldErrors(confirmPassword = ConfirmValidation.MISMATCH).hasErrors)
    }
}
