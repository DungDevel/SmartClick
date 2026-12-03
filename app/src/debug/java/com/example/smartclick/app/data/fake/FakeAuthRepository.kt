package com.example.smartclick.app.data.fake

import com.example.smartclick.app.domain.model.AuthError
import com.example.smartclick.app.domain.model.AuthResult
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import com.example.smartclick.app.domain.repository.IAuthRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class FakeAuthRepository @Inject constructor() : IAuthRepository {
    override val isAvailable: Boolean = true
    private val mutableAuthState = MutableStateFlow<AuthState>(AuthState.Guest)
    override val authState: StateFlow<AuthState> = mutableAuthState

    override suspend fun login(userId: String) {
        mutableAuthState.value = AuthState.fromUser(
            AuthUser(userId, null, "Guest User", null, setOf("debug"))
        )
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): AuthResult<AuthUser> =
        signIn(AuthUser("debug-google-user", null, "Guest User", null, setOf("google.com")))

    override suspend fun signUpEmail(email: String, password: String): AuthResult<AuthUser> =
        if (password.length < 6) failure(AuthError.WeakPassword)
        else signIn(AuthUser("debug-email-user", email, email.substringBefore('@'), null, setOf("password")))

    override suspend fun signInEmail(email: String, password: String): AuthResult<AuthUser> =
        if (email.isBlank() || password.isBlank()) failure(AuthError.InvalidCredentials)
        else signIn(AuthUser("debug-email-user", email, email.substringBefore('@'), null, setOf("password")))

    override suspend fun sendPasswordReset(email: String): AuthResult<Unit> =
        if (email.isBlank()) failure(AuthError.InvalidEmail) else AuthResult.Success(Unit)

    override suspend fun signOut(): AuthResult<Unit> {
        mutableAuthState.value = AuthState.Guest
        return AuthResult.Success(Unit)
    }

    override suspend fun deleteAccount(): AuthResult<Unit> = signOut()

    private fun signIn(user: AuthUser): AuthResult<AuthUser> {
        mutableAuthState.value = AuthState.fromUser(user)
        return AuthResult.Success(user)
    }

    private fun <T> failure(error: AuthError): AuthResult<T> {
        mutableAuthState.value = AuthState.Error(error)
        return AuthResult.Failure(error)
    }
}
