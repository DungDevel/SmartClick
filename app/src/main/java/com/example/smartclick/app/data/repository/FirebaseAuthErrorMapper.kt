package com.example.smartclick.app.data.repository

import com.example.smartclick.app.domain.model.AuthError
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.auth.FirebaseAuthException
import java.util.concurrent.CancellationException

/** Pure mapping: callers decide whether to show localized text for the resulting error. */
internal fun mapFirebaseAuthException(exception: Exception): AuthError = when {
    exception is CancellationException -> AuthError.Cancelled
    exception is FirebaseNetworkException -> AuthError.Network
    exception is FirebaseAuthException -> mapFirebaseAuthErrorCode(exception.errorCode)
    else -> AuthError.Unknown
}

internal fun mapFirebaseAuthErrorCode(errorCode: String): AuthError = when (errorCode) {
    "ERROR_INVALID_CREDENTIAL",
    "ERROR_WRONG_PASSWORD",
    "ERROR_INVALID_LOGIN_CREDENTIAL",
    "ERROR_INVALID_USER_TOKEN" -> AuthError.InvalidCredentials
    "ERROR_EMAIL_ALREADY_IN_USE" -> AuthError.EmailAlreadyInUse
    "ERROR_ACCOUNT_EXISTS_WITH_DIFFERENT_CREDENTIAL",
    "ERROR_CREDENTIAL_ALREADY_IN_USE" -> AuthError.AccountConflict
    "ERROR_USER_DISABLED" -> AuthError.UserDisabled
    "ERROR_WEAK_PASSWORD" -> AuthError.WeakPassword
    "ERROR_INVALID_EMAIL" -> AuthError.InvalidEmail
    "ERROR_USER_NOT_FOUND" -> AuthError.UserNotFound
    "ERROR_TOO_MANY_REQUESTS" -> AuthError.TooManyRequests
    "ERROR_NETWORK_REQUEST_FAILED" -> AuthError.Network
    "ERROR_REQUIRES_RECENT_LOGIN" -> AuthError.RequiresRecentLogin
    else -> AuthError.Unknown
}
