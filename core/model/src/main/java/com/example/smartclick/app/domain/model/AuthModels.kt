package com.example.smartclick.app.domain.model

data class AuthUser(
    val uid: String,
    val email: String?,
    val displayName: String?,
    val photoUrl: String?,
    val providers: Set<String>
)

sealed interface AuthState {
    data object Guest : AuthState
    data object Loading : AuthState
    data class SignedIn(val user: AuthUser) : AuthState
    data class Error(val error: AuthError) : AuthState

    companion object {
        fun fromUser(user: AuthUser?): AuthState = user?.let(::SignedIn) ?: Guest
    }
}

sealed interface AuthError {
    data object InvalidCredentials : AuthError
    data object EmailAlreadyInUse : AuthError
    data object AccountConflict : AuthError
    data object UserDisabled : AuthError
    data object GoogleAccountUnavailable : AuthError
    data object WeakPassword : AuthError
    data object InvalidEmail : AuthError
    data object UserNotFound : AuthError
    data object TooManyRequests : AuthError
    data object Network : AuthError
    data object Cancelled : AuthError
    data object RequiresRecentLogin : AuthError
    data object Unknown : AuthError
}

sealed interface AuthResult<out T> {
    data class Success<T>(val value: T) : AuthResult<T>
    data class Failure(val error: AuthError) : AuthResult<Nothing>
}

fun AuthUser.toLegacyUserAccount(): UserAccount = UserAccount(
    id = uid,
    name = displayName ?: email
)
