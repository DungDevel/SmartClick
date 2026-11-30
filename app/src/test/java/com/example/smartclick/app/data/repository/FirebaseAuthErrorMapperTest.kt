package com.example.smartclick.app.data.repository

import com.example.smartclick.app.domain.model.AuthError
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Test

class FirebaseAuthErrorMapperTest {
    @Test
    fun `known Firebase error codes map to stable domain errors`() {
        val expected = mapOf(
            "ERROR_INVALID_CREDENTIAL" to AuthError.InvalidCredentials,
            "ERROR_WRONG_PASSWORD" to AuthError.InvalidCredentials,
            "ERROR_EMAIL_ALREADY_IN_USE" to AuthError.EmailAlreadyInUse,
            "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL" to AuthError.AccountConflict,
            "ERROR_CREDENTIAL_ALREADY_IN_USE" to AuthError.AccountConflict,
            "ERROR_USER_DISABLED" to AuthError.UserDisabled,
            "ERROR_WEAK_PASSWORD" to AuthError.WeakPassword,
            "ERROR_INVALID_EMAIL" to AuthError.InvalidEmail,
            "ERROR_USER_NOT_FOUND" to AuthError.UserNotFound,
            "ERROR_TOO_MANY_REQUESTS" to AuthError.TooManyRequests,
            "ERROR_NETWORK_REQUEST_FAILED" to AuthError.Network,
            "ERROR_REQUIRES_RECENT_LOGIN" to AuthError.RequiresRecentLogin
        )

        expected.forEach { (code, error) ->
            assertEquals(code, error, mapFirebaseAuthErrorCode(code))
        }
    }

    @Test
    fun `auth state after a failed action reflects the current Firebase user`() {
        val user = com.example.smartclick.app.domain.model.AuthUser(
            "uid-1", "user@example.com", "User", null, setOf("password")
        )
        assertEquals(com.example.smartclick.app.domain.model.AuthState.Guest, authStateAfterFailure(null))
        assertEquals(
            com.example.smartclick.app.domain.model.AuthState.SignedIn(user),
            authStateAfterFailure(user)
        )
    }

    @Test
    fun `unknown codes and coroutine cancellation map without exposing exception text`() {
        assertEquals(AuthError.Unknown, mapFirebaseAuthErrorCode("ERROR_UNRECOGNIZED"))
        assertEquals(AuthError.Cancelled, mapFirebaseAuthException(CancellationException("private detail")))
    }
}
