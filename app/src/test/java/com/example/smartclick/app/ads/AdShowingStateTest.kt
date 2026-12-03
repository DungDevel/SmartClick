package com.example.smartclick.app.ads

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdShowingStateTest {
    private val timeoutMs = 2 * 60 * 1000L

    @Test
    fun dismissedResetsShowingFlag() {
        val state = AdShowingState(timeoutMs)
        state.setShowing(1_000L)
        state.reset() // onAdDismissedFullScreenContent
        assertFalse(state.isShowing(2_000L))
    }

    @Test
    fun failedToShowResetsShowingFlag() {
        val state = AdShowingState(timeoutMs)
        state.setShowing(1_000L)
        state.reset() // onAdFailedToShowFullScreenContent
        assertFalse(state.isShowing(2_000L))
    }

    @Test
    fun stuckFlagResetsAfterTimeout() {
        val state = AdShowingState(timeoutMs)
        state.setShowing(1_000L)
        assertTrue(state.isShowing(1_000L + timeoutMs - 1L))
        assertFalse(state.isShowing(1_000L + timeoutMs))
    }

    @Test
    fun nextShowIsNotBlockedAfterDismissal() {
        val state = AdShowingState(timeoutMs)
        state.setShowing(1_000L)
        state.reset() // dismissed callback clears the guard checked by showIfEligible
        assertFalse(state.isShowing(2_000L))
    }
}
