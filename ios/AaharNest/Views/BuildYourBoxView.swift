import SwiftUI

struct BuildYourBoxView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    @State private var selectedCategory: String? = nil

    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    private let eligibleCategories = CatalogData.categories.filter {
        BoxDiscountEngine.isEligible(categorySlug: $0.slug)
    }

    private var products: [Product] {
        let base = CatalogData.boxEligibleProducts()
        guard let selectedCategory else { return base }
        return base.filter { $0.category == selectedCategory }
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 14) {
                summaryCard

                ScrollView(.horizontal, showsIndicators: false) {
                    HStack(spacing: 8) {
                        filterChip(title: "All Eligible", isSelected: selectedCategory == nil) {
                            selectedCategory = nil
                        }
                        ForEach(eligibleCategories) { cat in
                            filterChip(title: cat.shortName, isSelected: selectedCategory == cat.slug) {
                                selectedCategory = cat.slug
                            }
                        }
                    }
                }

                LazyVGrid(columns: columns, spacing: 12) {
                    ForEach(products) { product in
                        ProductCardView(
                            product: product,
                            isWishlisted: store.isWishlisted(product.slug),
                            cartQuantity: store.quantityInCart(variantSlug: product.slug),
                            onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                            onToggleWishlist: { store.toggleWishlist(product.slug) },
                            onAddToCart: { store.addToCart(product: product) },
                            onDecrementCart: {
                                let current = store.quantityInCart(variantSlug: product.slug)
                                store.updateCartQuantity(variantSlug: product.slug, quantity: current - 1)
                            }
                        )
                    }
                }
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Build Your Own Box")
        .navigationBarTitleDisplayMode(.inline)
    }

    private var summaryCard: some View {
        let summary = store.boxDiscount

        return VStack(alignment: .leading, spacing: 8) {
            HStack {
                VStack(alignment: .leading, spacing: 2) {
                    Text("Custom Box Progress")
                        .font(AaharNestTypography.editorialHeadline(18, weight: .bold))
                        .foregroundColor(AaharNestColors.pureWhite)
                    Text("\(summary.distinctEligibleCount) distinct box items in cart • \(summary.discountPct)% active discount")
                        .font(AaharNestTypography.body(12.5))
                        .foregroundColor(AaharNestColors.warmCream.opacity(0.9))
                }
                Spacer()
                if summary.discountAmount > 0 {
                    Text("-\(formatINR(summary.discountAmount))")
                        .font(AaharNestTypography.body(15, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                        .padding(.horizontal, 10)
                        .padding(.vertical, 5)
                        .background(AaharNestColors.harvestGold)
                        .clipShape(Capsule())
                }
            }

            if summary.nextTierRemaining > 0, let nextPct = summary.nextTierPct {
                Text("Add \(summary.nextTierRemaining) more distinct staple(s) from Millets, Dals, Flours or Spices to unlock \(nextPct)% off!")
                    .font(AaharNestTypography.body(12, weight: .semibold))
                    .foregroundColor(AaharNestColors.harvestGold)
            } else {
                Text("Maximum 10% Custom Box discount unlocked!")
                    .font(AaharNestTypography.body(12, weight: .semibold))
                    .foregroundColor(AaharNestColors.harvestGold)
            }
        }
        .padding(16)
        .background(AaharNestColors.deepForest)
        .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
    }

    private func filterChip(title: String, isSelected: Bool, action: @escaping () -> Void) -> some View {
        Button(action: action) {
            Text(title)
                .font(AaharNestTypography.body(12.5, weight: .semibold))
                .foregroundColor(isSelected ? AaharNestColors.pureWhite : AaharNestColors.deepForest)
                .padding(.horizontal, 12)
                .padding(.vertical, 7)
                .background(isSelected ? AaharNestColors.deepForest : AaharNestColors.pureWhite)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(AaharNestColors.warmBorder, lineWidth: 1))
        }
    }
}
