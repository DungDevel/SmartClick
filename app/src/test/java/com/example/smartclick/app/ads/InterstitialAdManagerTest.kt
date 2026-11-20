package com.example.smartclick.app.ads

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class InterstitialAdManagerTest {

    @Before
    fun setUp() {
        InterstitialAdManager.testVoiceCount = 0
        InterstitialAdManager.testVoicePendingAd = false
    }

    @Test
    fun `successful voice session increments count and triggers pending ad every 5 sessions`() {
        // Record 4 successful sessions
        repeat(4) {
            InterstitialAdManager.recordSuccessfulVoiceSession()
        }
        assertEquals(4, InterstitialAdManager.testVoiceCount)
        assertTrue(!InterstitialAdManager.testVoicePendingAd)

        // 5th successful session
        InterstitialAdManager.recordSuccessfulVoiceSession()
        assertEquals(5, InterstitialAdManager.testVoiceCount)
        assertTrue(InterstitialAdManager.testVoicePendingAd)
    }
}
