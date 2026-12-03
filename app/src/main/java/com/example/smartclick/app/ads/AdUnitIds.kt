package com.example.smartclick.app.ads

import com.example.smartclick.BuildConfig

object AdUnitIds {
    val BANNER: String get() = BuildConfig.ADMOB_BANNER_ID
    val INTERSTITIAL: String get() = BuildConfig.ADMOB_INTERSTITIAL_ID
    val APP_OPEN: String get() = BuildConfig.ADMOB_APP_OPEN_ID
    val NATIVE_APPS: String get() = BuildConfig.ADMOB_NATIVE_APPS_ID
    val NATIVE_CAST: String get() = BuildConfig.ADMOB_NATIVE_CAST_ID
}
