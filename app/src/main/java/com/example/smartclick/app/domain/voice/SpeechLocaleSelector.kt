package com.example.smartclick.app.domain.voice

import java.util.Locale

internal object SpeechLocaleSelector {
    private val appLocaleByLanguage = mapOf(
        "en" to "en-US",
        "vi" to "vi-VN",
        "es" to "es-ES",
        "pt" to "pt-BR",
        "de" to "de-DE",
        "fr" to "fr-FR",
        "ko" to "ko-KR",
        "ja" to "ja-JP",
        "th" to "th-TH",
        "in" to "id-ID",
        "id" to "id-ID",
        "zh" to "zh-CN",
        "it" to "it-IT",
        "ru" to "ru-RU",
        "tr" to "tr-TR",
        "nl" to "nl-NL",
        "pl" to "pl-PL",
        "hi" to "hi-IN",
        "ar" to "ar-SA"
    )

    fun forDefault(appLanguageTag: String?, deviceLocaleTag: String): String {
        val appTag = appLanguageTag
            ?.trim()
            ?.takeIf { it.isNotEmpty() && !it.equals("sys", ignoreCase = true) && !it.equals("default", ignoreCase = true) }
        return if (appTag != null) {
            normalizeTag(appTag, useAppLocaleMap = true)
        } else {
            normalizeTag(deviceLocaleTag, useAppLocaleMap = false)
        }
    }

    /** Preserves the existing mapping used when a specific recognition language is selected. */
    fun forLanguageTag(languageTag: String): String = when (languageTag.substringBefore('-').lowercase()) {
        "vi" -> "vi-VN"
        "es" -> "es-ES"
        "pt" -> "pt-BR"
        "de" -> "de-DE"
        "en" -> "en-US"
        else -> "en-US"
    }

    private fun normalizeTag(languageTag: String, useAppLocaleMap: Boolean): String {
        val locale = Locale.forLanguageTag(languageTag)
        val language = locale.language.lowercase(Locale.ROOT)
        if (language.isBlank()) return "en-US"
        if (useAppLocaleMap) return appLocaleByLanguage[language] ?: locale.toLanguageTag().takeIf(String::isNotBlank) ?: "en-US"

        if (locale.country.isNotBlank()) return locale.toLanguageTag().takeIf(String::isNotBlank) ?: "en-US"
        return appLocaleByLanguage[language] ?: locale.toLanguageTag().takeIf(String::isNotBlank) ?: "en-US"
    }
}
