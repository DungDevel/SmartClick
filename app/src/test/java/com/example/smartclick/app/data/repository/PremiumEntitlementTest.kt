package com.example.smartclick.app.data.repository

import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PremiumEntitlementTest {
    private val uidA = "firebase-user-123"
    private val uidB = "firebase-user-456"
    private val accountHashA = obfuscatedAccountId(uidA)

    @Test
    fun `obfuscated account id is stable sha256 hex`() {
        assertEquals(
            "4ab08c5d68eeb18c08df44084fd659b3945ca897720de9a8bce5301bd7d2360d",
            accountHashA
        )
    }

    @Test
    fun `guest never receives premium`() {
        assertFalse(isPremiumForAccount(AuthState.Guest, setOf(accountHashA), accountHashA))
    }

    @Test
    fun `signed in account gets matching play purchase`() {
        assertTrue(isPremiumForAccount(signedIn(uidA), setOf(accountHashA), null))
    }

    @Test
    fun `signed in account does not get another accounts purchase`() {
        assertFalse(isPremiumForAccount(signedIn(uidB), setOf(accountHashA), null))
    }

    @Test
    fun `changing accounts changes premium owner`() {
        val purchases = setOf(accountHashA)
        assertTrue(isPremiumForAccount(signedIn(uidA), purchases, null))
        assertFalse(isPremiumForAccount(signedIn(uidB), purchases, null))
    }

    @Test
    fun `signing out removes premium`() {
        assertTrue(isPremiumForAccount(signedIn(uidA), emptySet(), accountHashA))
        assertFalse(isPremiumForAccount(AuthState.Guest, emptySet(), accountHashA))
    }

    @Test
    fun `test entitlement is scoped to its owner`() {
        assertTrue(isPremiumForAccount(signedIn(uidA), emptySet(), accountHashA))
        assertFalse(isPremiumForAccount(signedIn(uidB), emptySet(), accountHashA))
    }

    private fun signedIn(uid: String) = AuthState.SignedIn(
        AuthUser(uid = uid, email = null, displayName = null, photoUrl = null, providers = emptySet())
    )
}
