package com.aaharnest.app

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.StoreRepository
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.AppStrings
import com.aaharnest.app.localization.NestiTranslations
import com.aaharnest.app.localization.WebsiteTranslations
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class LocalizationTests {

    private val expectedNavKeys = listOf(
        "nav.home",
        "nav.categories",
        "nav.ai",
        "nav.cart",
        "nav.account"
    )

    private val expectedCoreKeys = listOf(
        "util.madeInIndia",
        "header.tagline",
        "header.searchPlaceholder",
        "home.shopByCategory",
        "cart.title",
        "cart.checkout",
        "account.language",
        "chat.title",
        "chat.startChat",
        "story.headline",
        "farmers.navTitle",
        "notif.title"
    )

    @Test
    fun allSevenLanguagesHaveVerifiedTranslationsWithoutRawKeyFallbacks() {
        assertEquals(7, AppLanguage.entries.size)
        val englishStrings = AppStrings(AppLanguage.ENGLISH)

        AppLanguage.entries.forEach { lang ->
            val strings = AppStrings(lang)
            (expectedNavKeys + expectedCoreKeys).forEach { key ->
                val resolved = strings[key]
                assertTrue("Key '$key' was empty for ${lang.code}", resolved.isNotBlank())
                assertNotEquals("Key '$key' fell back to raw key name for ${lang.code}", key, resolved)
            }

            if (lang != AppLanguage.ENGLISH) {
                assertNotEquals(
                    "Home nav label should differ from English for ${lang.code}",
                    englishStrings["nav.home"],
                    strings["nav.home"]
                )
            }

            assertTrue(
                "Suggestions missing for ${lang.code}",
                strings.nestiSuggestions().size >= 4
            )
            assertEquals(190, WebsiteTranslations.tables[lang.code]?.size)
        }
    }

    @Test
    fun unicodeScriptsArePreservedAcrossRegionalLanguages() {
        assertTrue(AppStrings(AppLanguage.HINDI)["nav.home"].any { it in '\u0900'..'\u097F' })
        assertTrue(AppStrings(AppLanguage.ODIA)["nav.home"].any { it in '\u0B00'..'\u0B7F' })
        assertTrue(AppStrings(AppLanguage.BENGALI)["nav.home"].any { it in '\u0980'..'\u09FF' })
        assertTrue(AppStrings(AppLanguage.GUJARATI)["nav.home"].any { it in '\u0A80'..'\u0AFF' })
        assertTrue(AppStrings(AppLanguage.TAMIL)["nav.home"].any { it in '\u0B80'..'\u0BFF' })
        assertTrue(AppStrings(AppLanguage.TELUGU)["nav.home"].any { it in '\u0C00'..'\u0C7F' })
        assertFalse(NestiTranslations.suggestionsByLang["or"].orEmpty().isEmpty())
    }

    @Test
    fun categoryLocalizationResolvesVerifiedCategorySlugs() {
        val sampleCategory = CatalogData.categories.first()
        val odia = AppStrings(AppLanguage.ODIA)
        val localized = odia.categoryTitle(sampleCategory.slug, sampleCategory.name)
        assertTrue(localized.isNotBlank())
        assertNotEquals(sampleCategory.name, localized)
    }

    @Test
    fun languagePreferencePersistsAcrossRepositoryInstances() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo1 = StoreRepository(context)
        repo1.setLanguage("or", markSelectedOnLaunch = true)
        assertEquals("or", repo1.state.value.languageCode)
        assertTrue(repo1.state.value.languageSelectedOnLaunch)

        val repo2 = StoreRepository(context)
        assertEquals("or", repo2.state.value.languageCode)
        assertTrue(repo2.state.value.languageSelectedOnLaunch)

        // Reset back cleanly
        repo2.setLanguage("en")
    }
}
