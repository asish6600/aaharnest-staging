import Foundation

struct ProductCategory: Identifiable, Hashable, Codable {
    var id: String { slug }
    let slug: String
    let name: String
    let shortName: String
    let tagline: String
    let assetSubpath: String
}

struct NutritionEntry: Hashable, Codable {
    let label: String
    let value: String
}

struct PackVariant: Identifiable, Hashable, Codable {
    var id: String { slug }
    let slug: String
    let packSize: String
    let price: Int
    let mrp: Int
}

struct Product: Identifiable, Hashable, Codable {
    var id: String { slug }
    let slug: String
    let sku: String
    let name: String
    let odiaName: String
    let category: String
    let subcategory: String
    let price: Int
    let mrp: Int
    let packSize: String
    let netQuantity: String
    let imageSubpath: String
    let shortDescription: String
    let description: String
    let ingredients: String
    let storage: String
    let shelfLife: String
    let countryOfOrigin: String
    let originRegion: String
    let dietary: [String]
    let nutrition: [NutritionEntry]
    let variants: [PackVariant]
    let isCombo: Bool
    let isNew: Bool
    let topSellerRank: Int?
    let isTodaysDeal: Bool
    let dealPrice: Int?
    let dealBadge: String
    let searchKeywords: String

    var effectivePrice: Int {
        if isTodaysDeal, let dealPrice {
            return dealPrice
        }
        return price
    }

    var discountPct: Int {
        guard mrp > effectivePrice, mrp > 0 else { return 0 }
        return Int((Double(mrp - effectivePrice) * 100.0 / Double(mrp)).rounded())
    }

    var savingsAmount: Int {
        max(0, mrp - effectivePrice)
    }
}

struct BoxDiscountSummary: Equatable {
    let distinctEligibleCount: Int
    let discountPct: Int
    let eligibleSubtotal: Int
    let discountAmount: Int
    let nextTierRemaining: Int
    let nextTierPct: Int?
}

struct CartItem: Identifiable, Hashable, Codable {
    var id: String { variantSlug }
    let variantSlug: String
    let productSlug: String
    let name: String
    let packSize: String
    let unitPrice: Int
    var quantity: Int
    let imageSubpath: String
    let categorySlug: String
    let mrp: Int
}

struct Address: Identifiable, Hashable, Codable {
    let id: String
    var label: String
    var recipientName: String
    var phone: String
    var line1: String
    var city: String
    var state: String
    var pincode: String
    var isDefault: Bool
}

enum PaymentMethod: String, Codable, CaseIterable {
    case cod = "COD"
    case online = "ONLINE"

    var displayTitle: String {
        switch self {
        case .cod: return "Cash on Delivery (COD)"
        case .online: return "UPI via Razorpay Checkout"
        }
    }
}

enum OrderStatus: String, Codable, CaseIterable {
    case placed = "Placed"
    case packed = "Packed"
    case shipped = "Shipped"
    case delivered = "Delivered"
    case cancelled = "Cancelled"

    var stepIndex: Int {
        switch self {
        case .placed: return 0
        case .packed: return 1
        case .shipped: return 2
        case .delivered: return 3
        case .cancelled: return -1
        }
    }

    var canCancel: Bool {
        self == .placed || self == .packed
    }
}

struct Order: Identifiable, Hashable, Codable {
    var id: String { orderNumber }
    let orderNumber: String
    let createdAtLabel: String
    var status: OrderStatus
    let items: [CartItem]
    let subtotal: Int
    let boxDiscount: Int
    let shipping: Int
    let total: Int
    let paymentMethod: PaymentMethod
    let paymentReference: String
    let deliveryAddress: Address
    var cancelledAt: String?
}

struct ProductReview: Identifiable, Hashable, Codable {
    let id: String
    let productSlug: String
    let authorName: String
    let rating: Int
    let comment: String
    let createdAt: String
}

enum UserRole: String, Codable {
    case customer
    case admin

    init(raw: String) {
        self = raw.lowercased() == "admin" ? .admin : .customer
    }
}

struct AuthSession: Codable, Equatable {
    var isSignedIn: Bool = false
    var email: String = ""
    var displayName: String = "AaharNest Customer"
    var mobile: String = ""
    var city: String = "Bhubaneswar, Odisha"
    var role: UserRole = .customer
    var environment: APIEnvironment = .development
    var customBaseURL: String = AppConfig.developmentBaseURL

    var resolvedBaseURLString: String {
        switch environment {
        case .development:
            return AppConfig.developmentBaseURL
        case .production:
            return AppConfig.futureProductionBaseURL
        case .custom:
            return customBaseURL.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
                ? AppConfig.developmentBaseURL
                : customBaseURL
        }
    }
}

struct PersistedStoreSnapshot: Codable {
    var cart: [CartItem] = []
    var wishlistSlugs: [String] = []
    var addresses: [Address] = [
        Address(
            id: "addr_default_bbsr",
            label: "Home",
            recipientName: "AaharNest Customer",
            phone: "9861012345",
            line1: "Plot 42, Saheed Nagar",
            city: "Bhubaneswar",
            state: "Odisha",
            pincode: "751007",
            isDefault: true
        )
    ]
    var orders: [Order] = []
    var reviews: [ProductReview] = []
    var session: AuthSession = AuthSession()
}
