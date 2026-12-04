package com.aaharnest.app

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.aaharnest.app.data.DeepLinkDestination
import com.aaharnest.app.data.NotificationPreferences
import com.aaharnest.app.data.StoreRepository
import com.aaharnest.app.notifications.AaharNestPushManager
import com.aaharnest.app.notifications.DeepLinkParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PushNotificationsAndDeepLinkTests {

    @Test
    fun firebaseIsSafelyDisabledWhenGoogleServicesJsonIsAbsent() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertFalse(AaharNestPushManager.isFirebaseConfigured(context))
        var callbackInvoked = false
        var receivedToken: String? = "non-null"
        AaharNestPushManager.fetchCurrentToken(context) { token ->
            callbackInvoked = true
            receivedToken = token
        }
        assertTrue(callbackInvoked)
        assertNull(receivedToken)
    }

    @Test
    fun deepLinkParserResolvesOfferProductStoryFarmersAndAiRoutes() {
        assertEquals(
            DeepLinkDestination.Deals,
            DeepLinkParser.parseUri("aaharnest://offer")
        )
        assertEquals(
            DeepLinkDestination.Product("organic-bajra-500g"),
            DeepLinkParser.parseUri("aaharnest://product/organic-bajra-500g")
        )
        assertEquals(
            DeepLinkDestination.OurStory,
            DeepLinkParser.parseUri("aaharnest://story")
        )
        assertEquals(
            DeepLinkDestination.FarmerStories,
            DeepLinkParser.parseUri("aaharnest://farmers")
        )
        assertEquals(
            DeepLinkDestination.NestiAssistant,
            DeepLinkParser.parseUri("aaharnest://assistant")
        )
        assertEquals(
            DeepLinkDestination.Product("kandhamal-haldi"),
            DeepLinkParser.parseUri("https://aaharnest.com/or/product/kandhamal-haldi")
        )

        val intentWithExtras = Intent().apply {
            data = Uri.parse("aaharnest://deals")
        }
        assertEquals(DeepLinkDestination.Deals, DeepLinkParser.parseFromIntent(intentWithExtras))

        val intentProductExtra = Intent().apply {
            putExtra(DeepLinkParser.EXTRA_PRODUCT_SLUG, "organic-foxtail-millet")
        }
        assertEquals(
            DeepLinkDestination.Product("organic-foxtail-millet"),
            DeepLinkParser.parseFromIntent(intentProductExtra)
        )
    }

    @Test
    fun notificationPreferencesAndDeduplicationWorkReliably() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val repo = StoreRepository(context)
        val customPrefs = NotificationPreferences(
            masterEnabled = true,
            offersEnabled = false,
            ordersEnabled = true,
            newProductsEnabled = false,
            permissionPrompted = true
        )
        repo.updateNotificationPreferences(customPrefs)
        assertEquals(customPrefs, StoreRepository(context).state.value.notificationPreferences)

        assertFalse(AaharNestPushManager.shouldDisplayForPreferences("offer", customPrefs))
        assertTrue(AaharNestPushManager.shouldDisplayForPreferences("order_status", customPrefs))
        assertFalse(
            AaharNestPushManager.shouldDisplayForPreferences(
                "order_status",
                customPrefs.copy(masterEnabled = false)
            )
        )

        val offerId = "offer_diwali_2026_${System.nanoTime()}"
        assertFalse(AaharNestPushManager.markAndCheckDuplicate(context, offerId))
        assertTrue(AaharNestPushManager.markAndCheckDuplicate(context, offerId))

        // Token update resets registration until synced
        repo.updateFcmToken("test_token_123")
        assertEquals("test_token_123", repo.state.value.fcmToken)
        assertFalse(repo.state.value.fcmTokenRegistered)
    }
}
