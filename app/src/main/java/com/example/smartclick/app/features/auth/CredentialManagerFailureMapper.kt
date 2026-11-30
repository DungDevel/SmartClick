package com.example.smartclick.app.features.auth

import com.example.smartclick.app.domain.model.AuthError

enum class CredentialManagerFailureKind { Cancelled, NoCredential, ServiceOrNetwork, Unknown }

fun mapCredentialManagerFailure(kind: CredentialManagerFailureKind): AuthError? = when (kind) {
    CredentialManagerFailureKind.Cancelled -> null
    CredentialManagerFailureKind.NoCredential -> AuthError.GoogleAccountUnavailable
    CredentialManagerFailureKind.ServiceOrNetwork -> AuthError.Network
    CredentialManagerFailureKind.Unknown -> AuthError.Unknown
}
