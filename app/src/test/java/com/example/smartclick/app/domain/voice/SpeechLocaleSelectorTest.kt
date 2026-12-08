package com.example.smartclick.app.domain.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechLocaleSelectorTest {
    @Test
    fun `default uses app language tag with a full region`() {
        val mappings = mapOf(
            "en" to "en-US",
            "vi" to "vi-VN",
            "es" to "es-ES",
            "pt-BR" to "pt-BR",
            "de" to "de-DE",
            "fr" to "fr-FR",
            "ko" to "ko-KR",
            "ja" to "ja-JP",
            "th" to "th-TH",
            "in" to "id-ID",
            "zh-CN" to "zh-CN",
            "it" to "it-IT",
            "ru" to "ru-RU",
            "tr" to "tr-TR",
            "nl" to "nl-NL",
            "pl" to "pl-PL",
            "hi" to "hi-IN"
        )
        mappings.forEach { (appLanguageTag, expected) ->
            assertEquals(appLanguageTag, expected, SpeechLocaleSelector.forDefault(appLanguageTag, "en-US"))
        }
    }

    @Test
    fun `default falls back to device locale when app language is unset or system default`() {
        assertEquals("fr-CA", SpeechLocaleSelector.forDefault(null, "fr-CA"))
        assertEquals("vi-VN", SpeechLocaleSelector.forDefault("sys", "vi"))
        assertEquals("en-US", SpeechLocaleSelector.forDefault("default", "en"))
    }

    @Test
    fun `specific recognition language keeps existing mapping`() {
        assertEquals("vi-VN", SpeechLocaleSelector.forLanguageTag("vi"))
        assertEquals("es-ES", SpeechLocaleSelector.forLanguageTag("es-MX"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("fr"))
    }

    @Test
    fun `maps supported app languages to recognition locales and safely falls back`() {
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("en"))
        assertEquals("vi-VN", SpeechLocaleSelector.forLanguageTag("vi"))
        assertEquals("es-ES", SpeechLocaleSelector.forLanguageTag("es-MX"))
        assertEquals("pt-BR", SpeechLocaleSelector.forLanguageTag("pt-BR"))
        assertEquals("de-DE", SpeechLocaleSelector.forLanguageTag("de-AT"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("fr"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("ko"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("ja"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("th"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("in"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("zh-CN"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("it"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("ru"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("tr"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("nl"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("pl"))
        assertEquals("en-US", SpeechLocaleSelector.forLanguageTag("xx-ZZ"))
    }
}
