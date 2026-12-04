import SwiftUI

struct ProductDetailView: View {
    @ObservedObject var store: StoreViewModel
    let productSlug: String
    let navigate: (StoreRoute) -> Void

    @State private var selectedVariantIndex: Int = 0
    @State private var quantity: Int = 1
    @State private var reviewRating: Int = 5
    @State private var reviewComment: String = ""

    private var product: Product? {
        CatalogData.product(for: productSlug)
    }

    var body: some View {
        Group {
            if let product {
                detailContent(for: product)
            } else {
                VStack(spacing: 12) {
                    Text("Product not found")
                        .font(AaharNestTypography.editorialHeadline(18, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                }
                .frame(maxWidth: .infinity, maxHeight: .infinity)
                .background(AaharNestColors.warmCream)
            }
        }
        .navigationBarTitleDisplayMode(.inline)
    }

    private func detailContent(for product: Product) -> some View {
        let selectedVariant: PackVariant? = product.variants.indices.contains(selectedVariantIndex)
            ? product.variants[selectedVariantIndex]
            : nil
        let activePrice = selectedVariant?.price ?? product.effectivePrice
        let activeMRP = selectedVariant?.mrp ?? product.mrp
        let activePack = selectedVariant?.packSize ?? product.packSize
        let related = CatalogData.relatedProducts(to: product)
        let productReviews = store.reviews(for: product.slug)

        return ZStack(alignment: .bottom) {
            ScrollView {
                VStack(alignment: .leading, spacing: 18) {
                    ZStack {
                        AaharNestColors.softCream
                        BrandAssetImage(subpath: product.imageSubpath, contentMode: .fit)
                            .frame(maxWidth: .infinity, minHeight: 220, maxHeight: 360)
                            .padding(12)
                    }
                    .frame(maxWidth: .infinity)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
                    .overlay(
                        RoundedRectangle(cornerRadius: 18, style: .continuous)
                            .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                    )
                    .accessibilityElement(children: .ignore)
                    .accessibilityLabel(product.name)
                    .accessibilityIdentifier("pdp_product_image")

                    VStack(alignment: .leading, spacing: 6) {
                        HStack {
                            Text(CatalogData.categoryLabel(for: product.category).uppercased())
                                .font(.system(size: 11, weight: .bold))
                                .foregroundColor(AaharNestColors.primaryGreen)
                            Spacer()
                            Text("SKU: \(product.sku)")
                                .font(AaharNestTypography.body(11))
                                .foregroundColor(AaharNestColors.mutedSageText)
                        }

                        Text(product.name)
                            .font(AaharNestTypography.editorialHeadline(23, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                            .accessibilityIdentifier("pdp_product_title")

                        if !product.odiaName.isEmpty {
                            Text("Odia name: \(product.odiaName)")
                                .font(AaharNestTypography.body(13.5, weight: .medium))
                                .foregroundColor(AaharNestColors.primaryGreen)
                        }

                        HStack(alignment: .firstTextBaseline, spacing: 8) {
                            Text(formatINR(activePrice))
                                .font(AaharNestTypography.body(24, weight: .bold))
                                .foregroundColor(product.isTodaysDeal ? AaharNestColors.deepAmber : AaharNestColors.deepForest)

                            if activeMRP > activePrice {
                                Text(formatINR(activeMRP))
                                    .font(AaharNestTypography.body(15))
                                    .foregroundColor(AaharNestColors.mutedSageText)
                                    .strikethrough()

                                let disc = Int((Double(activeMRP - activePrice) * 100.0 / Double(activeMRP)).rounded())
                                Text("Save \(disc)%")
                                    .font(AaharNestTypography.body(12, weight: .bold))
                                    .foregroundColor(AaharNestColors.deepForest)
                                    .padding(.horizontal, 8)
                                    .padding(.vertical, 3)
                                    .background(AaharNestColors.harvestGold.opacity(0.35))
                                    .clipShape(Capsule())
                            }
                        }

                        Text("Pack size: \(activePack) • Origin: \(product.originRegion)")
                            .font(AaharNestTypography.body(12.5))
                            .foregroundColor(AaharNestColors.mutedSageText)
                    }

                    if !product.variants.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Select Pack Size")
                                .font(AaharNestTypography.body(14, weight: .bold))
                                .foregroundColor(AaharNestColors.deepForest)

                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 10) {
                                    ForEach(Array(product.variants.enumerated()), id: \.element.slug) { index, variant in
                                        let isSelected = index == selectedVariantIndex
                                        Button {
                                            selectedVariantIndex = index
                                        } label: {
                                            VStack(alignment: .leading, spacing: 2) {
                                                Text(variant.packSize)
                                                    .font(AaharNestTypography.body(13, weight: .bold))
                                                Text(formatINR(variant.price))
                                                    .font(AaharNestTypography.body(12))
                                            }
                                            .foregroundColor(isSelected ? AaharNestColors.pureWhite : AaharNestColors.deepForest)
                                            .padding(.horizontal, 14)
                                            .padding(.vertical, 9)
                                            .background(isSelected ? AaharNestColors.deepForest : AaharNestColors.pureWhite)
                                            .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                            .overlay(
                                                RoundedRectangle(cornerRadius: 12, style: .continuous)
                                                    .stroke(isSelected ? AaharNestColors.deepForest : AaharNestColors.warmBorder, lineWidth: 1)
                                            )
                                        }
                                        .buttonStyle(.plain)
                                    }
                                }
                            }
                        }
                    }

                    if !product.dietary.isEmpty {
                        ScrollView(.horizontal, showsIndicators: false) {
                            HStack(spacing: 8) {
                                ForEach(product.dietary, id: \.self) { tag in
                                    Text(tag)
                                        .font(AaharNestTypography.body(11.5, weight: .semibold))
                                        .foregroundColor(AaharNestColors.deepForest)
                                        .padding(.horizontal, 10)
                                        .padding(.vertical, 5)
                                        .background(AaharNestColors.sageSurface)
                                        .clipShape(Capsule())
                                }
                            }
                        }
                    }

                    VStack(alignment: .leading, spacing: 8) {
                        Text("About this staple")
                            .font(AaharNestTypography.editorialHeadline(17, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                        Text(product.description)
                            .font(AaharNestTypography.body(14))
                            .foregroundColor(AaharNestColors.charcoalText)
                    }
                    .padding(14)
                    .frame(maxWidth: .infinity, alignment: .leading)
                    .background(AaharNestColors.pureWhite)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                    VStack(alignment: .leading, spacing: 8) {
                        specRow(title: "Ingredients", value: product.ingredients)
                        Divider()
                        specRow(title: "Net Quantity", value: product.netQuantity)
                        Divider()
                        specRow(title: "Shelf Life", value: product.shelfLife)
                        Divider()
                        specRow(title: "Storage", value: product.storage)
                        Divider()
                        specRow(title: "Country of Origin", value: product.countryOfOrigin)
                    }
                    .padding(14)
                    .background(AaharNestColors.pureWhite)
                    .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))

                    if !product.nutrition.isEmpty {
                        VStack(alignment: .leading, spacing: 8) {
                            Text("Nutrition Facts")
                                .font(AaharNestTypography.editorialHeadline(16, weight: .bold))
                                .foregroundColor(AaharNestColors.deepForest)
                            ForEach(product.nutrition, id: \.label) { entry in
                                HStack {
                                    Text(entry.label)
                                        .font(AaharNestTypography.body(13))
                                        .foregroundColor(AaharNestColors.mutedSageText)
                                    Spacer()
                                    Text(entry.value)
                                        .font(AaharNestTypography.body(13, weight: .semibold))
                                        .foregroundColor(AaharNestColors.charcoalText)
                                }
                            }
                        }
                        .padding(14)
                        .background(AaharNestColors.pureWhite)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                    }

                    reviewsSection(for: product, items: productReviews)

                    if !related.isEmpty {
                        VStack(alignment: .leading, spacing: 10) {
                            Text("You may also like")
                                .font(AaharNestTypography.editorialHeadline(18, weight: .bold))
                                .foregroundColor(AaharNestColors.deepForest)
                            ScrollView(.horizontal, showsIndicators: false) {
                                HStack(spacing: 12) {
                                    ForEach(related) { item in
                                        ProductCardView(
                                            product: item,
                                            isWishlisted: store.isWishlisted(item.slug),
                                            cartQuantity: store.quantityInCart(variantSlug: item.slug),
                                            onSelect: { navigate(.productDetail(productSlug: item.slug)) },
                                            onToggleWishlist: { store.toggleWishlist(item.slug) },
                                            onAddToCart: { store.addToCart(product: item) }
                                        )
                                        .frame(width: 164)
                                    }
                                }
                            }
                        }
                    }

                    Spacer(minLength: 92)
                }
                .padding(16)
            }
            .background(AaharNestColors.warmCream.ignoresSafeArea())

            HStack(spacing: 12) {
                HStack(spacing: 0) {
                    Button {
                        if quantity > 1 { quantity -= 1 }
                    } label: {
                        Image(systemName: "minus")
                            .frame(width: 34, height: 42)
                    }
                    Text("\(quantity)")
                        .font(AaharNestTypography.body(14, weight: .bold))
                        .frame(minWidth: 26)
                    Button {
                        quantity += 1
                    } label: {
                        Image(systemName: "plus")
                            .frame(width: 34, height: 42)
                    }
                }
                .foregroundColor(AaharNestColors.deepForest)
                .background(AaharNestColors.sageSurface)
                .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))

                Button {
                    store.addToCart(product: product, variant: selectedVariant, quantity: quantity)
                } label: {
                    Text("Add to Cart • \(formatINR(activePrice * quantity))")
                        .font(AaharNestTypography.body(15, weight: .bold))
                        .foregroundColor(AaharNestColors.pureWhite)
                        .frame(maxWidth: .infinity)
                        .frame(height: 46)
                        .background(AaharNestColors.deepForest)
                        .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                }
                .accessibilityIdentifier("pdp_add_to_cart_button")
            }
            .padding(.horizontal, 16)
            .padding(.vertical, 10)
            .background(AaharNestColors.pureWhite.shadow(color: .black.opacity(0.08), radius: 8, y: -2))
        }
        .toolbar {
            ToolbarItem(placement: .topBarTrailing) {
                Button {
                    store.toggleWishlist(product.slug)
                } label: {
                    Image(systemName: store.isWishlisted(product.slug) ? "heart.fill" : "heart")
                        .foregroundColor(store.isWishlisted(product.slug) ? AaharNestColors.deepAmber : AaharNestColors.deepForest)
                }
            }
        }
    }

    private func specRow(title: String, value: String) -> some View {
        VStack(alignment: .leading, spacing: 2) {
            Text(title)
                .font(AaharNestTypography.body(11.5, weight: .semibold))
                .foregroundColor(AaharNestColors.mutedSageText)
            Text(value)
                .font(AaharNestTypography.body(13))
                .foregroundColor(AaharNestColors.charcoalText)
        }
    }

    private func reviewsSection(for product: Product, items: [ProductReview]) -> some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("Customer Reviews (\(items.count))")
                .font(AaharNestTypography.editorialHeadline(16, weight: .bold))
                .foregroundColor(AaharNestColors.deepForest)

            HStack(spacing: 4) {
                ForEach(1...5, id: \.self) { star in
                    Button {
                        reviewRating = star
                    } label: {
                        Image(systemName: star <= reviewRating ? "star.fill" : "star")
                            .foregroundColor(AaharNestColors.harvestGold)
                    }
                }
                Spacer()
            }

            HStack(spacing: 8) {
                TextField("Share how you cooked or liked this item...", text: $reviewComment)
                    .padding(10)
                    .background(AaharNestColors.softCream)
                    .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))

                Button("Post") {
                    store.addReview(productSlug: product.slug, rating: reviewRating, comment: reviewComment)
                    reviewComment = ""
                }
                .font(AaharNestTypography.body(13, weight: .bold))
                .foregroundColor(AaharNestColors.pureWhite)
                .padding(.horizontal, 14)
                .padding(.vertical, 10)
                .background(AaharNestColors.primaryGreen)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                .disabled(reviewComment.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty)
            }

            ForEach(items) { review in
                VStack(alignment: .leading, spacing: 4) {
                    HStack {
                        Text(review.authorName)
                            .font(AaharNestTypography.body(13, weight: .semibold))
                        Spacer()
                        Text("\(review.rating) ★ • \(review.createdAt)")
                            .font(AaharNestTypography.body(11.5))
                            .foregroundColor(AaharNestColors.mutedSageText)
                    }
                    Text(review.comment)
                        .font(AaharNestTypography.body(13))
                        .foregroundColor(AaharNestColors.charcoalText)
                }
                .padding(10)
                .background(AaharNestColors.softCream)
                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
            }
        }
        .padding(14)
        .background(AaharNestColors.pureWhite)
        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
    }
}
