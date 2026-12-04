package com.aaharnest.app.notifications

import com.aaharnest.app.data.StoreRepository
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * Handles Firebase Cloud Messaging token rotation and incoming push notifications
 * when Firebase is configured via google-services.json.
 */
class AaharNestMessagingService : FirebaseMessagingService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNewToken(token: String) {
        super.onNewToken(token)
        if (!AaharNestPushManager.isFirebaseConfigured(applicationContext)) return
        val repo = StoreRepository(applicationContext)
        repo.updateFcmToken(token)
        if (repo.state.value.notificationPreferences.masterEnabled) {
            serviceScope.launch {
                repo.syncFcmTokenWithBackend(token)
            }
        }
    }

    override fun onMessageReceived(message: RemoteMessage) {
        super.onMessageReceived(message)
        if (!AaharNestPushManager.isFirebaseConfigured(applicationContext)) return

        val repo = StoreRepository(applicationContext)
        val prefs = repo.state.value.notificationPreferences
        val data = message.data
        val type = data[DeepLinkParser.EXTRA_NOTIFICATION_TYPE]
        if (!AaharNestPushManager.shouldDisplayForPreferences(type, prefs)) {
            return
        }

        val dedupId = data[DeepLinkParser.EXTRA_OFFER_ID]
            ?: data["campaign_slug"]
            ?: message.messageId
        if (AaharNestPushManager.markAndCheckDuplicate(applicationContext, dedupId)) {
            return
        }

        val title = message.notification?.title ?: data["title"] ?: "AaharNest"
        val body = message.notification?.body ?: data["body"] ?: return
        val deepLinkUri = data["deep_link"]
        val productSlug = data[DeepLinkParser.EXTRA_PRODUCT_SLUG]

        AaharNestPushManager.showNotification(
            context = applicationContext,
            title = title,
            body = body,
            type = type,
            deepLinkUri = deepLinkUri,
            productSlug = productSlug
        )
    }
}
