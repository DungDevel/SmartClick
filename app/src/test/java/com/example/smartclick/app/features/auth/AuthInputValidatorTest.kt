package com.example.smartclick.app.features.auth

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class AuthInputValidatorTest {
    @Test
    fun `validates email and password for sign in and sign up`() {
        assertNull(validateAuthInput(AuthFormMode.SignIn, "person@example.com", "secret1"))
        assertNull(validateAuthInput(AuthFormMode.SignUp, "person+tv@example.co.uk", "secret1"))
        assertEquals(AuthInputError.InvalidEmail, validateAuthInput(AuthFormMode.SignIn, "person", "secret1"))
        assertEquals(AuthInputError.PasswordTooShort, validateAuthInput(AuthFormMode.SignUp, "person@example.com", "12345"))
    }

    @Test
    fun `forgot password validates email without requiring a password`() {
        assertNull(validateAuthInput(AuthFormMode.ForgotPassword, "person@example.com", ""))
        assertEquals(AuthInputError.InvalidEmail, validateAuthInput(AuthFormMode.ForgotPassword, "invalid", ""))
    }
}
