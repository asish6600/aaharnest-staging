package com.aaharnest.app.data

import kotlinx.serialization.Serializable
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToInt

data class Category(
    val slug: String,
    val name: String,
    val tagline: String,
    val imageUri: String,
    val shortName: String = name
)

data class NutritionEntry(
    val label: String,
    val value: String
)

data class PackVariant(
    val slug: String,
    val packSize: String,
    val price: Int,
    val mrp: Int
)

data class Product(
    val slug: String,
    val sku: String,
    val name: String,
    val odiaName: String = "",
    val category: String,
    val subcategory: String,
    val price: Int,
    val mrp: Int,
    val packSize: String,
    val netQuantity: String = packSize,
    val imageUri: String,
    val shortDescription: String,
    val description: String,
    val ingredients: String,
    val storage: String = "Store in an airtight container in a cool, dry place away from sunlight.",
    val shelfLife: String = "12 months from packing",
    val countryOfOrigin: String = "India",
    val originRegion: String? = "Odisha",
    val manufacturerNote: String = "Marketed by AaharNest. Packer / manufacturer address: to be updated",
    val fssaiNote: String = "FSSAI licence number: to be updated by AaharNest",
    val organicStatus: Boolean = false,
    val dietary: List<String> = emptyList(),
    val nutrition: List<NutritionEntry> = emptyList(),
    val recipeSlugs: List<String> = emptyList(),
    val variants: List<PackVariant> = emptyList(),
    val isCombo: Boolean = false,
    val isNew: Boolean = false,
    val topSellerRank: Int? = null,
    val isTodaysDeal: Boolean = false,
    val dealPrice: Int? = null,
    val dealBadge: String = "",
    val searchKeywords: String = ""
) {
    val effectivePrice: Int
        get() = if (isTodaysDeal && dealPrice != null) dealPrice else price

    val discountPct: Int
        get() = if (mrp > effectivePrice && mrp > 0) {
            ((mrp - effectivePrice) * 100.0 / mrp).roundToInt()
        } else {
            0
        }

    val savingsAmount: Int
        get() = (mrp - effectivePrice).coerceAtLeast(0)
}

data class Recipe(
    val slug: String,
    val title: String,
    val mealCategory: String,
    val summary: String,
    val minutes: Int,
    val prep: String,
    val cook: String,
    val servings: String,
    val difficulty: String,
    val imageUri: String,
    val ingredients: List<String>,
    val steps: List<String>,
    val notes: String,
    val tags: List<String>,
    val nutrition: List<NutritionEntry>,
    val healthy: Boolean = false,
    val popular: Boolean = false,
    val festive: String? = null
)

data class FestivalCollection(
    val key: String,
    val name: String,
    val season: String,
    val matcher: (Recipe) -> Boolean
)

data class HeritageChapter(
    val id: String,
    val kicker: String,
    val title: String,
    val body: String,
    val imageUri: String,
    val linkLabel: String,
    val targetCategorySlug: String? = null,
    val targetSearchQuery: String? = null
)

data class FaqItem(
    val question: String,
    val answer: String
)

@Serializable
enum class OrderStatus(val label: String, val stepIndex: Int) {
    PLACED("Placed", 0),
    PACKED("Packed", 1),
    SHIPPED("Shipped", 2),
    DELIVERED("Delivered", 3),
    CANCELLED("Cancelled", -1);

    val canCancel: Boolean
        get() = this == PLACED || this == PACKED

    companion object {
        fun fromRaw(raw: String): OrderStatus = when (raw.trim().lowercase()) {
            "placed", "confirmed", "confirmed · packing" -> PLACED
            "packed" -> PACKED
            "shipped" -> SHIPPED
            "delivered" -> DELIVERED
            "cancelled", "canceled" -> CANCELLED
            else -> PLACED
        }
    }
}

@Serializable
enum class UserRole {
    CUSTOMER,
    ADMIN
}

@Serializable
data class AuthSession(
    val isSignedIn: Boolean = false,
    val email: String = "",
    val role: UserRole = UserRole.CUSTOMER,
    val backendBaseUrl: String = ""
)

data class BoxDiscountSummary(
    val distinctEligibleCount: Int,
    val discountPct: Int,
    val eligibleSubtotal: Int,
    val discountAmount: Int,
    val nextTierRemaining: Int,
    val nextTierPct: Int?
)

@Serializable
data class CartItem(
    val variantSlug: String,
    val productSlug: String,
    val name: String,
    val packSize: String,
    val unitPrice: Int,
    val quantity: Int,
    val imageUri: String,
    val categorySlug: String = "",
    val mrp: Int = unitPrice
)

@Serializable
data class Address(
    val id: String,
    val label: String,
    val recipientName: String,
    val phone: String,
    val line1: String,
    val city: String,
    val state: String,
    val pincode: String,
    val isDefault: Boolean = false
)

@Serializable
enum class PaymentMethod {
    COD,
    ONLINE
}

@Serializable
data class Order(
    val orderNumber: String,
    val createdAtIso: String,
    val status: String = OrderStatus.PLACED.label,
    val items: List<CartItem>,
    val subtotal: Int,
    val boxDiscount: Int = 0,
    val shipping: Int,
    val coinsDiscount: Int = 0,
    val total: Int,
    val coinsEarned: Int = 0,
    val paymentMethod: PaymentMethod,
    val paymentReference: String = "",
    val deliveryAddress: Address,
    val cancelledAt: String? = null
) {
    val resolvedStatus: OrderStatus
        get() = OrderStatus.fromRaw(status)
}

@Serializable
data class ProductReview(
    val id: String,
    val productSlug: String,
    val authorName: String,
    val rating: Int,
    val comment: String,
    val createdAt: String
)

@Serializable
data class UserProfile(
    val displayName: String = "AaharNest Customer",
    val email: String = "customer@aaharnest.in",
    val mobile: String = "9861012345",
    val city: String = "Bhubaneswar, Odisha"
)

@Serializable
data class CoinEntry(
    val id: String,
    val title: String,
    val dateLabel: String,
    val delta: Int
)

@Serializable
data class NotificationPreferences(
    val masterEnabled: Boolean = true,
    val offersEnabled: Boolean = true,
    val ordersEnabled: Boolean = true,
    val newProductsEnabled: Boolean = true,
    val permissionPrompted: Boolean = false
)

sealed interface DeepLinkDestination {
    data class Product(val slug: String) : DeepLinkDestination
    data object Deals : DeepLinkDestination
    data object OurStory : DeepLinkDestination
    data object FarmerStories : DeepLinkDestination
    data object NestiAssistant : DeepLinkDestination
}

@Serializable
data class PersistedStoreState(
    val cart: List<CartItem> = emptyList(),
    val wishlistSlugs: List<String> = emptyList(),
    val savedRecipeSlugs: List<String> = emptyList(),
    val recentlyViewedSlugs: List<String> = emptyList(),
    val addresses: List<Address> = listOf(
        Address(
            id = "addr_default_bbsr",
            label = "Home",
            recipientName = "AaharNest Customer",
            phone = "9861012345",
            line1 = "Plot 42, Saheed Nagar",
            city = "Bhubaneswar",
            state = "Odisha",
            pincode = "751007",
            isDefault = true
        )
    ),
    val orders: List<Order> = emptyList(),
    val reviews: List<ProductReview> = emptyList(),
    val profile: UserProfile = UserProfile(),
    val authSession: AuthSession = AuthSession(),
    val coinsBalance: Int = 50,
    val coinHistory: List<CoinEntry> = listOf(
        CoinEntry(
            id = "coin_welcome",
            title = "Welcome to AaharNest",
            dateLabel = "Welcome Bonus",
            delta = 50
        )
    ),
    val languageCode: String = "en",
    val languageSelectedOnLaunch: Boolean = false,
    val notificationPreferences: NotificationPreferences = NotificationPreferences(),
    val fcmToken: String = "",
    val fcmTokenRegistered: Boolean = false
)

fun formatInr(amount: Int): String {
    val formatter = NumberFormat.getNumberInstance(Locale("en", "IN"))
    return "₹${formatter.format(amount)}"
}
