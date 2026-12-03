package com.example.smartclick.app.domain.connection

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TvImageSafetyTest {
    @Test fun acceptsOnlySafeScreenshotNames() {
        assertTrue(isSafeTvImageName("shot.png"))
        assertTrue(isSafeTvImageName("shot.jpg"))
        assertTrue(isSafeTvImageName("shot.jpeg"))
        assertFalse(isSafeTvImageName("../shot.png"))
        assertFalse(isSafeTvImageName("folder/shot.png"))
        assertFalse(isSafeTvImageName("shot.gif"))
    }
}
