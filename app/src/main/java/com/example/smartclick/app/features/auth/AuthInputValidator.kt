package com.example.smartclick.app.features.auth

enum class AuthFormMode { SignIn, SignUp, ForgotPassword }

enum class AuthInputError { InvalidEmail, PasswordTooShort }

private val emailPattern = Regex("^[A-Za-z0-9.!#$%&'*+/=?^_`{|}~-]+@[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?(?:\\.[A-Za-z0-9](?:[A-Za-z0-9-]{0,61}[A-Za-z0-9])?)+$")

fun validateAuthInput(mode: AuthFormMode, email: String, password: String): AuthInputError? {
    if (!emailPattern.matches(email.trim())) return AuthInputError.InvalidEmail
    if (mode != AuthFormMode.ForgotPassword && password.length < 6) {
        return AuthInputError.PasswordTooShort
    }
    return null
}
