package com.aaharnest.app.localization

import android.content.Context
import android.content.res.Configuration
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import java.util.Locale

enum class AppLanguage(
    val code: String,
    val englishName: String,
    val nativeLabel: String,
    val bcp47Tag: String
) {
    ENGLISH("en", "English", "English", "en"),
    HINDI("hi", "Hindi", "हिन्दी", "hi"),
    ODIA("or", "Odia", "ଓଡ଼ିଆ", "or"),
    BENGALI("bn", "Bengali", "বাংলা", "bn"),
    GUJARATI("gu", "Gujarati", "ગુજરાતી", "gu"),
    TAMIL("ta", "Tamil", "தமிழ்", "ta"),
    TELUGU("te", "Telugu", "తెలుగు", "te");

    companion object {
        val supportedCodes: Set<String> = entries.map { it.code }.toSet()

        fun normalizeCode(raw: String?): String {
            val cleaned = raw?.trim()?.lowercase(Locale.ROOT).orEmpty()
            return if (cleaned in supportedCodes) cleaned else ENGLISH.code
        }

        fun fromCode(raw: String?): AppLanguage {
            val norm = normalizeCode(raw)
            return entries.firstOrNull { it.code == norm } ?: ENGLISH
        }
    }
}

@Immutable
class AppStrings(val language: AppLanguage) {
    private val websiteTable: Map<String, String> = WebsiteTranslations.tables[language.code].orEmpty()
    private val extraTable: Map<String, String> = NestiTranslations.extraTables[language.code].orEmpty()
    private val englishWebsiteTable: Map<String, String> = WebsiteTranslations.tables["en"].orEmpty()
    private val englishExtraTable: Map<String, String> = NestiTranslations.extraTables["en"].orEmpty()

    operator fun get(key: String): String =
        extraTable[key]
            ?: websiteTable[key]
            ?: englishExtraTable[key]
            ?: englishWebsiteTable[key]
            ?: key

    fun categoryTitle(slug: String, fallbackEnglish: String): String {
        val key = "cat.$slug"
        return websiteTable[key]
            ?: englishWebsiteTable[key]
            ?: fallbackEnglish
    }

    fun nestiSuggestions(): List<String> =
        NestiTranslations.suggestionsByLang[language.code]
            ?: NestiTranslations.suggestionsByLang["en"].orEmpty()
}

val LocalAppStrings = staticCompositionLocalOf { AppStrings(AppLanguage.ENGLISH) }
val LocalAppLanguage = staticCompositionLocalOf { AppLanguage.ENGLISH }

@Composable
fun rememberAppStrings(languageCode: String): AppStrings {
    val lang = AppLanguage.fromCode(languageCode)
    return remember(lang.code) { AppStrings(lang) }
}

/**
 * Updates default JVM/Android configuration locale cleanly for platform formatting & Android resources.
 */
fun applyAppLocale(context: Context, languageCode: String): Context {
    val lang = AppLanguage.fromCode(languageCode)
    val locale = Locale.forLanguageTag(lang.bcp47Tag)
    Locale.setDefault(locale)
    val config = Configuration(context.resources.configuration)
    config.setLocale(locale)
    return context.createConfigurationContext(config)
}
