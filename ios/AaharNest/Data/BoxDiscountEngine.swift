import Foundation

enum BoxDiscountEngine {
    static let eligibleCategories: Set<String> = [
        "organic-millets-grains",
        "organic-pulses-dals",
        "organic-flours",
        "organic-spices"
    ]

    static func isEligible(categorySlug: String) -> Bool {
        eligibleCategories.contains(categorySlug)
    }

    static func calculate(cartItems: [CartItem]) -> BoxDiscountSummary {
        let eligibleItems = cartItems.filter { eligibleCategories.contains($0.categorySlug) && $0.quantity > 0 }
        let distinctEligibleCount = Set(eligibleItems.map { $0.productSlug }).count
        let eligibleSubtotal = eligibleItems.reduce(0) { $0 + ($1.unitPrice * $1.quantity) }

        let discountPct: Int
        if distinctEligibleCount >= 5 {
            discountPct = 10
        } else if distinctEligibleCount >= 3 {
            discountPct = 5
        } else {
            discountPct = 0
        }

        let discountAmount = (eligibleSubtotal * discountPct) / 100

        let nextTierRemaining: Int
        let nextTierPct: Int
        if distinctEligibleCount < 3 {
            nextTierRemaining = 3 - distinctEligibleCount
            nextTierPct = 5
        } else if distinctEligibleCount < 5 {
            nextTierRemaining = 5 - distinctEligibleCount
            nextTierPct = 10
        } else {
            nextTierRemaining = 0
            nextTierPct = 10
        }

        return BoxDiscountSummary(
            distinctEligibleCount: distinctEligibleCount,
            discountPct: discountPct,
            eligibleSubtotal: eligibleSubtotal,
            discountAmount: discountAmount,
            nextTierRemaining: nextTierRemaining,
            nextTierPct: nextTierPct
        )
    }
}
