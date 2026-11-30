package com.example.smartclick.app.features.auth

import com.example.smartclick.app.domain.model.AuthState

/** Pure routing rule so onboarding login decisions can be tested on the JVM. */
fun shouldShowOnboardingLogin(
    onboardingCompleted: Boolean,
    authState: AuthState,
    isAvailable: Boolean
): Boolean = !onboardingCompleted && isAvailable && authState !is AuthState.SignedIn
