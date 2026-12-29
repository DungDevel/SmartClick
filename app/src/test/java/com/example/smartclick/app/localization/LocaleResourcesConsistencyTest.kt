package com.example.smartclick.app.localization

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.w3c.dom.Element
import java.io.File
import javax.xml.parsers.DocumentBuilderFactory

class LocaleResourcesConsistencyTest {

    @Test
    fun `captured screenshot strings are translated instead of copied from English`() {
        val resRoot = File("src/main/res")
        val base = readResources(File(resRoot, "values"))
        val galleryKeys = setOf(
            "gallery_title", "gallery_empty", "gallery_unsaved", "gallery_delete",
            "gallery_cancel", "gallery_confirm_delete", "gallery_saved", "gallery_back",
            "gallery_thumbnail_description", "gallery_error_generic", "gallery_permission_denied",
            "gallery_delete_accessibility", "gallery_selection_selected", "gallery_selection_unselected",
            "gallery_deleted_count", "gallery_download", "gallery_close_image", "gallery_exit_selection",
            "gallery_close_gallery", "gallery_download_partial", "gallery_download_error",
            "gallery_download_permission_denied", "gallery_downloading", "gallery_download_accessibility",
            "gallery_selected_count", "gallery_download_success_count"
        )
        val localeFolders = mapOf(
            "in" to "values-in", "it" to "values-it", "ja" to "values-ja", "ko" to "values-ko",
            "nl" to "values-nl", "pl" to "values-pl", "pt-BR" to "values-pt-rBR", "ru" to "values-ru",
            "th" to "values-th", "tr" to "values-tr", "zh-CN" to "values-zh-rCN",
            "vi" to "values-vi", "de" to "values-de", "es" to "values-es", "fr" to "values-fr",
            "hi" to "values-hi", "ar" to "values-ar"
        )
        localeFolders.forEach { (locale, folder) ->
            val translated = readResources(File(resRoot, folder))
            galleryKeys.forEach { key ->
                assertEquals("Missing gallery key $key in $locale", base[key]?.type, translated[key]?.type)
                assertNotEquals("Gallery key $key is still English in $locale", base[key]?.values, translated[key]?.values)
            }
        }
    }

    @Test
    fun `screenshot settings labels are translated in target locales`() {
        val resRoot = File("src/main/res")
        val base = readResources(File(resRoot, "values"))
        val screenshotSettingsKeys = setOf(
            "screenshot_settings_description",
            "screenshot_section_image",
            "screenshot_section_feedback",
            "screenshot_settings_done",
            "screenshot_feedback_description",
            "screenshot_support_supported",
            "screenshot_support_needs_setup",
            "screenshot_support_unsupported",
            "screenshot_support_unknown",
            "screenshot_after_capture",
            "screenshot_ask"
        )
        val localeFolders = mapOf(
            "in" to "values-in", "it" to "values-it", "ja" to "values-ja", "ko" to "values-ko",
            "nl" to "values-nl", "pl" to "values-pl", "pt-BR" to "values-pt-rBR", "ru" to "values-ru",
            "th" to "values-th", "tr" to "values-tr", "zh-CN" to "values-zh-rCN",
            "hi" to "values-hi", "ar" to "values-ar"
        )
        localeFolders.forEach { (locale, folder) ->
            val translated = readResources(File(resRoot, folder))
            screenshotSettingsKeys.forEach { key ->
                assertEquals("Missing screenshot setting key $key in $locale", base[key]?.type, translated[key]?.type)
                assertNotEquals("Screenshot setting key $key is still English in $locale", base[key]?.values, translated[key]?.values)
            }
        }
    }

    @Test
    fun `english resources match the default resource set`() = assertLocale("en")

    @Test
    fun `vietnamese resources match the default resource set`() = assertLocale("vi")

    @Test
    fun `spanish resources match the default resource set`() = assertLocale("es")

    @Test
    fun `brazilian portuguese resources match the default resource set`() = assertLocale("pt-BR")

    @Test
    fun `german resources match the default resource set`() = assertLocale("de")

    @Test
    fun `french resources match the default resource set`() = assertLocale("fr")

    @Test
    fun `korean resources match the default resource set`() = assertLocale("ko")

    @Test
    fun `italian resources match the default resource set`() = assertLocale("it")

    @Test
    fun `russian resources match the default resource set`() = assertLocale("ru")

    @Test
    fun `turkish resources match the default resource set`() = assertLocale("tr")

    @Test
    fun `dutch resources match the default resource set`() = assertLocale("nl")

    @Test
    fun `polish resources match the default resource set`() = assertLocale("pl")

    @Test
    fun `japanese resources match the default resource set`() = assertLocale("ja")

    @Test
    fun `thai resources match the default resource set`() = assertLocale("th")

    @Test
    fun `indonesian resources match the default resource set`() = assertLocale("in")

    @Test
    fun `chinese simplified resources match the default resource set`() = assertLocale("zh-CN")

    @Test
    fun `hindi resources match the default resource set`() = assertLocale("hi")

    @Test
    fun `arabic resources match the default resource set`() = assertLocale("ar")

    private fun assertLocale(languageTag: String) {
        val resRoot = File("src/main/res")
        assertTrue("Expected test working directory to contain src/main/res", resRoot.isDirectory)
        val configuredLocales = configuredLocales(resRoot)
        assertTrue("Locale $languageTag must be listed in locales_config.xml", languageTag in configuredLocales)

        // English is provided by Android's unqualified default `values/` resource directory.
        val qualifier = when (languageTag) {
            "en" -> "values"
            "pt-BR" -> "values-pt-rBR"
            "zh-CN" -> "values-zh-rCN"
            else -> "values-$languageTag"
        }
        val localeDirectory = File(resRoot, qualifier)
        assertTrue("Missing locale resource directory: ${localeDirectory.path}", localeDirectory.isDirectory)

        val base = readResources(File(resRoot, "values"))
        val translated = readResources(localeDirectory)
        val legalKeys = base.keys.filter {
            it.startsWith("legal_privacy_") || it.startsWith("legal_terms_")
        }.toSet()
        assertTrue("Expected legal resource exceptions to be recorded in step 1", legalKeys.isNotEmpty())
        val excluded = base.filterValues { !it.translatable }.keys + legalKeys
        val expectedKeys = base.keys - excluded
        val actualKeys = translated.keys - excluded
        assertEquals("Resource key mismatch for $languageTag", expectedKeys, actualKeys)

        legalKeys.forEach { key ->
            val source = base.getValue(key)
            val localized = translated[key]
            assertTrue("Missing original-language legal resource $key in $languageTag", localized != null)
            assertEquals("Legal text should remain in its source language for $languageTag: $key", source.values, localized!!.values)
            if (languageTag in setOf("es", "pt-BR", "de", "fr", "it", "ru", "tr", "nl", "pl", "ja", "th", "in", "zh-CN", "hi", "ar")) {
                assertEquals("tools:ignore must be local to legal resource $key", "MissingTranslation", localized.toolsIgnore)
            }
        }

        translated.forEach { (key, resource) ->
            resource.values.values.forEach { value ->
                assertTrue("Empty string resource $key in $languageTag", value.isNotBlank())
            }
            if (key !in legalKeys && resource.translatable) {
                assertEquals("Resource type mismatch for $key in $languageTag", base.getValue(key).type, resource.type)
                val sourceResource = base.getValue(key)
                assertEquals(
                    "Placeholder mismatch for $key in $languageTag",
                    resource.values.keys.associateWith { quantity ->
                        placeholderTokens(
                            sourceResource.values[quantity]
                                ?: sourceResource.values["other"]
                                ?: sourceResource.values.values.first()
                        )
                    },
                    resource.values.mapValues { (_, value) -> placeholderTokens(value) }
                )
            }
        }

        val requiredPluralQuantities = when (languageTag) {
            "es", "pt-BR", "fr" -> setOf("one", "many", "other")
            "de" -> setOf("one", "other")
            "ko", "ja", "th", "in", "zh-CN" -> setOf("other")
            "it" -> setOf("one", "many", "other")
            "ru", "pl" -> setOf("one", "few", "many", "other")
            "tr", "nl" -> setOf("one", "other")
            "ar" -> setOf("one", "two", "few", "many", "other")
            else -> setOf("one", "other")
        }
        base.filterValues { it.type == "plurals" }.forEach { (key, _) ->
            val localized = translated[key]
            assertTrue("Missing plural resource $key in $languageTag", localized != null)
            assertTrue(
                "Plural $key in $languageTag must contain $requiredPluralQuantities, found ${localized!!.values.keys}",
                localized.values.keys.containsAll(requiredPluralQuantities)
            )
        }

        checkXmlEscaping(localeDirectory, languageTag)
    }

    private fun configuredLocales(resRoot: File): Set<String> {
        val xml = parseXml(File(resRoot, "xml/locales_config.xml"))
        val nodes = xml.getElementsByTagName("locale")
        return (0 until nodes.length).map { index ->
            (nodes.item(index) as Element).getAttributeNS("http://schemas.android.com/apk/res/android", "name")
        }.toSet()
    }

    private data class Resource(
        val type: String,
        val translatable: Boolean,
        val values: Map<String, String>,
        val toolsIgnore: String
    )

    private fun readResources(directory: File): Map<String, Resource> {
        val result = mutableMapOf<String, Resource>()
        directory.listFiles { file -> file.extension == "xml" }!!.forEach { file ->
            val root = parseXml(file).documentElement
            val children = root.childNodes
            for (index in 0 until children.length) {
                val child = children.item(index) as? Element ?: continue
                val type = child.tagName
                if (type != "string" && type != "plurals") continue
                val name = child.getAttribute("name")
                val values = if (type == "plurals") {
                    val items = child.getElementsByTagName("item")
                    (0 until items.length).associate { itemIndex ->
                        val item = items.item(itemIndex) as Element
                        item.getAttribute("quantity") to item.textContent
                    }
                } else {
                    mapOf("value" to child.textContent)
                }
                val ignore = child.getAttributeNS("http://schemas.android.com/tools", "ignore")
                result[name] = Resource(
                    type = type,
                    translatable = child.getAttribute("translatable") != "false",
                    values = values,
                    toolsIgnore = ignore
                )
            }
        }
        return result
    }

    private fun placeholderTokens(value: String): List<String> =
        Regex("%(?:[0-9]+\\$)?[sd]").findAll(value).map { it.value }.sorted().toList()

    private fun checkXmlEscaping(directory: File, languageTag: String) {
        val unescapedApostrophe = Regex("(?<!\\\\)'")
        directory.listFiles { file -> file.extension == "xml" }!!.forEach { file ->
            parseXml(file) // An unescaped ampersand makes this XML invalid.
            val source = file.readText()
            Regex("(?s)<(?:string|item)\\b[^>]*>(.*?)</(?:string|item)>")
                .findAll(source)
                .forEach { match ->
                    assertTrue(
                        "Unescaped apostrophe in ${file.path} for $languageTag: ${match.groupValues[1]}",
                        !unescapedApostrophe.containsMatchIn(match.groupValues[1])
                    )
                }
        }
    }

    private fun parseXml(file: File) = DocumentBuilderFactory.newInstance().apply {
        isNamespaceAware = true
    }.newDocumentBuilder().parse(file)
}
