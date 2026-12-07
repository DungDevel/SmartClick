package com.example.smartclick.app.features.remote

import com.example.smartclick.R
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport
import org.junit.Assert.assertEquals
import org.junit.Test

class ScreenshotSettingsSupportLabelTest {
    @Test
    fun `capture support maps to localized labels for every status`() {
        assertEquals(R.string.screenshot_support_supported, screenshotSupportLabelResource(ScreenCaptureSupport.SUPPORTED))
        assertEquals(R.string.screenshot_support_needs_setup, screenshotSupportLabelResource(ScreenCaptureSupport.NEEDS_SETUP))
        assertEquals(R.string.screenshot_support_unsupported, screenshotSupportLabelResource(ScreenCaptureSupport.UNSUPPORTED))
        assertEquals(R.string.screenshot_support_unknown, screenshotSupportLabelResource(null))
    }
}
