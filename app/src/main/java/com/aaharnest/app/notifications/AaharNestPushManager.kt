package com.aaharnest.app.notifications

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.aaharnest.app.MainActivity
import com.aaharnest.app.R
import com.aaharnest.app.data.DeepLinkDestination
import com.aaharnest.app.data.NotificationPreferences
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging

object DeepLinkParser {

    const val EXTRA_DEEP_LINK = "aaharnest_deep_link"
    const val EXTRA_NOTIFICATION_TYPE = "type"
    const val EXTRA_PRODUCT_SLUG = "product_slug"
    const val EXTRA_OFFER_ID = "offer_id"

    fun parseFromIntent(intent: Intent?): DeepLinkDestination? {
        if (intent == null) return null
        intent.data?.toString()?.let { uriStr ->
            parseUri(uriStr)?.let { return it }
        }
        intent.getStringExtra(EXTRA_DEEP_LINK)?.let { extraUri ->
            parseUri(extraUri)?.let { return it }
        }
        val slug = intent.getStringExtra(EXTRA_PRODUCT_SLUG)?.trim().orEmpty()
        if (slug.isNotEmpty()) {
            return DeepLinkDestination.Product(slug)
        }
        val type = intent.getStringExtra(EXTRA_NOTIFICATION_TYPE)?.trim()?.lowercase().orEmpty()
        if (type == "offer" || type == "deal" || type == "campaign" || type == "new_product") {
            return DeepLinkDestination.Deals
        }
        return null
    }

    fun parseUri(raw: String?): DeepLinkDestination? {
        val text = raw?.trim().orEmpty()
        if (text.isEmpty()) return null
        val uri = runCatching { Uri.parse(text) }.getOrNull() ?: return null
        val scheme = uri.scheme?.lowercase().orEmpty()
        val host = uri.host?.lowercase().orEmpty()
        val segments = uri.pathSegments.orEmpty().map { it.lowercase() }

        if (scheme == "aaharnest") {
            return when (host) {
                "offer", "offers", "deal", "deals", "daily-deals" -> {
                    val productSlug = uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
                    if (productSlug != null) DeepLinkDestination.Product(productSlug) else DeepLinkDestination.Deals
                }
                "product" -> {
                    val slug = uri.pathSegments.firstOrNull()?.takeIf { it.isNotBlank() }
                    if (slug != null) DeepLinkDestination.Product(slug) else DeepLinkDestination.Deals
                }
                "story", "our-story", "kataka-to-california" -> DeepLinkDestination.OurStory
                "farmers", "farmer-stories" -> DeepLinkDestination.FarmerStories
                "assistant", "nesti", "ai" -> DeepLinkDestination.NestiAssistant
                else -> null
            }
        }

        if (scheme == "https" || scheme == "http") {
            val productIdx = segments.indexOf("product")
            if (productIdx != -1 && productIdx + 1 < segments.size) {
                return DeepLinkDestination.Product(uri.pathSegments[productIdx + 1])
            }
            if (segments.contains("daily-deals") || segments.contains("offers")) {
                return DeepLinkDestination.Deals
            }
            if (segments.contains("farmers")) {
                return DeepLinkDestination.FarmerStories
            }
        }
        return null
    }
}

object AaharNestPushManager {

    const val CHANNEL_OFFERS = "aaharnest_offers"
    const val CHANNEL_ORDERS = "aaharnest_orders"
    const val CHANNEL_GENERAL = "aaharnest_general"
    private const val DEDUP_PREFS = "aaharnest_notif_dedup"
    private const val DEDUP_KEY = "recent_ids"

    /**
     * Returns true ONLY when Firebase configuration resources (generated from google-services.json)
     * exist in this build. Safely returns false when unconfigured.
     */
    fun isFirebaseConfigured(context: Context): Boolean {
        val appContext = context.applicationContext
        val googleAppIdRes = appContext.resources.getIdentifier(
            "google_app_id",
            "string",
            appContext.packageName
        )
        if (googleAppIdRes == 0) return false
        val value = runCatching { appContext.getString(googleAppIdRes) }.getOrNull().orEmpty()
        return value.isNotBlank()
    }

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun fetchCurrentToken(context: Context, onResult: (String?) -> Unit) {
        if (!isFirebaseConfigured(context)) {
            onResult(null)
            return
        }
        runCatching {
            val appContext = context.applicationContext
            if (FirebaseApp.getApps(appContext).isEmpty()) {
                FirebaseApp.initializeApp(appContext)
            }
            FirebaseMessaging.getInstance().token
                .addOnSuccessListener { token -> onResult(token) }
                .addOnFailureListener { onResult(null) }
        }.onFailure {
            onResult(null)
        }
    }

    fun createChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        val channels = listOf(
            NotificationChannel(
                CHANNEL_OFFERS,
                "Published Offers & Harvest Alerts",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Deals and seasonal Odisha harvest announcements."
            },
            NotificationChannel(
                CHANNEL_ORDERS,
                "Order Status Updates",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Important shipping and delivery notifications."
            },
            NotificationChannel(
                CHANNEL_GENERAL,
                "General AaharNest Updates",
                NotificationManager.IMPORTANCE_DEFAULT
            )
        )
        manager.createNotificationChannels(channels)
    }

    fun shouldDisplayForPreferences(
        type: String?,
        prefs: NotificationPreferences
    ): Boolean {
        if (!prefs.masterEnabled) return false
        return when (type?.trim()?.lowercase()) {
            "offer", "deal", "campaign", "promotion" -> prefs.offersEnabled
            "order", "order_status", "delivery" -> prefs.ordersEnabled
            "new_product", "arrival" -> prefs.newProductsEnabled
            else -> prefs.offersEnabled || prefs.ordersEnabled || prefs.newProductsEnabled
        }
    }

    fun markAndCheckDuplicate(context: Context, dedupId: String?): Boolean {
        val key = dedupId?.trim().orEmpty()
        if (key.isEmpty()) return false
        val sp = context.applicationContext.getSharedPreferences(DEDUP_PREFS, Context.MODE_PRIVATE)
        val existing = sp.getString(DEDUP_KEY, "")
            .orEmpty()
            .split("|")
            .filter { it.isNotBlank() }
        if (key in existing) return true
        val updated = (listOf(key) + existing).take(40).joinToString("|")
        sp.edit().putString(DEDUP_KEY, updated).apply()
        return false
    }

    fun showNotification(
        context: Context,
        title: String,
        body: String,
        type: String?,
        deepLinkUri: String?,
        productSlug: String?
    ) {
        if (!hasNotificationPermission(context)) return
        createChannels(context)

        val launchIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            if (!deepLinkUri.isNullOrBlank()) {
                data = Uri.parse(deepLinkUri)
                putExtra(DeepLinkParser.EXTRA_DEEP_LINK, deepLinkUri)
            }
            if (!type.isNullOrBlank()) {
                putExtra(DeepLinkParser.EXTRA_NOTIFICATION_TYPE, type)
            }
            if (!productSlug.isNullOrBlank()) {
                putExtra(DeepLinkParser.EXTRA_PRODUCT_SLUG, productSlug)
            }
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            (deepLinkUri ?: title).hashCode(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val channelId = when (type?.trim()?.lowercase()) {
            "order", "order_status", "delivery" -> CHANNEL_ORDERS
            "offer", "deal", "campaign", "new_product" -> CHANNEL_OFFERS
            else -> CHANNEL_GENERAL
        }

        val notification = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title.ifBlank { "AaharNest" })
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()

        runCatching {
            NotificationManagerCompat.from(context)
                .notify((deepLinkUri ?: body).hashCode(), notification)
        }
    }
}
