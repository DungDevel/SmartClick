package com.example.smartclick.app.domain.repository

import com.example.smartclick.app.domain.model.AuthResult
import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import com.example.smartclick.app.domain.model.toLegacyUserAccount
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

interface IAuthRepository {
    val isAvailable: Boolean
    val authState: StateFlow<AuthState>
    val currentUser: Flow<com.example.smartclick.app.domain.model.UserAccount?>
        get() = authState.map { state ->
            (state as? AuthState.SignedIn)?.user?.toLegacyUserAccount()
        }

    suspend fun signInWithGoogleIdToken(idToken: String): AuthResult<AuthUser>
    suspend fun signUpEmail(email: String, password: String): AuthResult<AuthUser>
    suspend fun signInEmail(email: String, password: String): AuthResult<AuthUser>
    suspend fun sendPasswordReset(email: String): AuthResult<Unit>
    suspend fun signOut(): AuthResult<Unit>
    suspend fun deleteAccount(): AuthResult<Unit>

    /** Compatibility for the existing debug account screen; Firebase auth never fabricates a user. */
    suspend fun login(userId: String) = Unit

    /** Compatibility for existing callers. */
    suspend fun logout() {
        signOut()
    }
}
