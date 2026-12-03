package com.example.smartclick.app.domain.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AuthStateTest {
    @Test
    fun `missing user maps to guest`() {
        assertEquals(AuthState.Guest, AuthState.fromUser(null))
    }

    @Test
    fun `present user maps to signed in state`() {
        val user = AuthUser("uid-1", "user@example.com", "User", null, setOf("password"))
        assertEquals(AuthState.SignedIn(user), AuthState.fromUser(user))
    }
}
