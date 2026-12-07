package com.example.smartclick.app.features.remote

import androidx.annotation.StringRes
import com.example.smartclick.R
import com.example.smartclick.app.domain.connection.ScreenCaptureSupport

@StringRes
internal fun screenshotSupportLabelResource(support: ScreenCaptureSupport?): Int = when (support) {
    ScreenCaptureSupport.SUPPORTED -> R.string.screenshot_support_supported
    ScreenCaptureSupport.NEEDS_SETUP -> R.string.screenshot_support_needs_setup
    ScreenCaptureSupport.UNSUPPORTED -> R.string.screenshot_support_unsupported
    null -> R.string.screenshot_support_unknown
}
