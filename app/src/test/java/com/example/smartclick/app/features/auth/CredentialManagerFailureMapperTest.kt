package com.example.smartclick.app.features.auth

import com.example.smartclick.app.domain.model.AuthError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CredentialManagerFailureMapperTest {
    @Test
    fun `credential manager failures map to friendly domain errors`() {
        assertEquals(
            AuthError.GoogleAccountUnavailable,
            mapCredentialManagerFailure(CredentialManagerFailureKind.NoCredential)
        )
        assertEquals(
            AuthError.Network,
            mapCredentialManagerFailure(CredentialManagerFailureKind.ServiceOrNetwork)
        )
        assertEquals(AuthError.Unknown, mapCredentialManagerFailure(CredentialManagerFailureKind.Unknown))
        assertNull(mapCredentialManagerFailure(CredentialManagerFailureKind.Cancelled))
    }
}
