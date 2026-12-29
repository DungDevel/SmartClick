package com.example.smartclick.app.domain.model

enum class ThemeMode { DARK, LIGHT, SYSTEM }

data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val hapticEnabled: Boolean = true,
    val languageTag: String? = null,
    val onboardingCompleted: Boolean = false,
    val remoteMode: String = "DPAD",
    val lastPairedAt: Long = 0L,
    val lastScanningAppOpenDate: String = "",
    val lastExitAt: Long = 0L,
    val screenshotFormat: String = "PNG",
    val screenshotJpegQuality: String = "HIGH",
    val screenshotAfterCapture: String = "ASK",
    val screenshotFeedback: Boolean = true,
    val slideshowImageSeconds: Int = 5,
)
