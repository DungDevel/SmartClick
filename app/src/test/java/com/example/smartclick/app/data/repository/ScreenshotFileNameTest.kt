package com.example.smartclick.app.data.repository

import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenshotFileNameTest {
    @Test fun pngUsesPngExtensionAndExpectedPrefix() {
        val name = screenshotDisplayName(0L, "PNG")
        assertTrue(name.startsWith("SmartClick_"))
        assertTrue(name.endsWith(".png"))
        assertTrue(Regex("SmartClick_\\d{8}_\\d{6}\\.png").matches(name))
    }

    @Test fun jpegUsesJpgExtension() {
        assertTrue(screenshotDisplayName(0L, "JPEG").endsWith(".jpg"))
    }
}
