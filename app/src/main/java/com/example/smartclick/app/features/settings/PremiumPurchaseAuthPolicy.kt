package com.example.smartclick.app.features.settings

import com.example.smartclick.app.domain.model.AuthState

fun shouldRequireLoginForPremiumPurchase(isAvailable: Boolean, authState: AuthState): Boolean =
    isAvailable && authState !is AuthState.SignedIn
