package com.example.smartclick.app.features.auth

import com.example.smartclick.app.domain.model.AuthState
import com.example.smartclick.app.domain.model.AuthUser
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingLoginPolicyTest {
    @Test
    fun `only show login during onboarding when auth is available and user is not signed in`() {
        assertTrue(shouldShowOnboardingLogin(false, AuthState.Guest, true))
        assertFalse(shouldShowOnboardingLogin(true, AuthState.Guest, true))
        assertFalse(shouldShowOnboardingLogin(false, AuthState.Guest, false))
        assertFalse(
            shouldShowOnboardingLogin(
                false,
                AuthState.SignedIn(AuthUser("uid", null, null, null, emptySet())),
                true
            )
        )
    }
}
