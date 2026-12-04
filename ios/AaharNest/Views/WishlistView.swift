import SwiftUI

struct WishlistView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    private let columns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    var body: some View {
        Group {
            if store.wishlistProducts.isEmpty {
                VStack(spacing: 12) {
                    Spacer()
                    Image(systemName: "heart")
                        .font(.system(size: 44))
                        .foregroundColor(AaharNestColors.mutedSageText)
                    Text("No saved favourites yet")
                        .font(AaharNestTypography.editorialHeadline(20, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                    Text("Tap the heart on any AaharNest staple to save it for later.")
                        .font(AaharNestTypography.body(13.5))
                        .foregroundColor(AaharNestColors.mutedSageText)
                        .multilineTextAlignment(.center)
                        .padding(.horizontal, 32)
                    Spacer()
                }
                .frame(maxWidth: .infinity)
            } else {
                ScrollView {
                    LazyVGrid(columns: columns, spacing: 12) {
                        ForEach(store.wishlistProducts) { product in
                            ProductCardView(
                                product: product,
                                isWishlisted: true,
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
                    .padding(16)
                }
            }
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Wishlist (\(store.wishlistProducts.count))")
        .navigationBarTitleDisplayMode(.inline)
    }
}
