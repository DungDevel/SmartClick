package com.example.smartclick.app.features.auth

import androidx.annotation.StringRes
import com.example.smartclick.R
import com.example.smartclick.app.domain.model.AuthError

@StringRes
fun AuthError.toMessageRes(): Int = when (this) {
    AuthError.InvalidCredentials -> R.string.auth_invalid_credentials
    AuthError.EmailAlreadyInUse -> R.string.auth_email_already_in_use
    AuthError.AccountConflict -> R.string.auth_account_conflict
    AuthError.UserDisabled -> R.string.auth_user_disabled
    AuthError.GoogleAccountUnavailable -> R.string.auth_google_account_unavailable
    AuthError.WeakPassword -> R.string.auth_password_too_short
    AuthError.InvalidEmail -> R.string.auth_invalid_email
    AuthError.UserNotFound -> R.string.auth_user_not_found
    AuthError.TooManyRequests -> R.string.auth_too_many_requests
    AuthError.Network -> R.string.auth_network_error
    AuthError.Cancelled -> R.string.auth_cancelled
    AuthError.RequiresRecentLogin -> R.string.auth_requires_recent_login
    AuthError.Unknown -> R.string.auth_unknown_error
}
