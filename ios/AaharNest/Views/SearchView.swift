import SwiftUI

struct SearchView: View {
    @ObservedObject var store: StoreViewModel
    @State private var query: String
    let navigate: (StoreRoute) -> Void

    init(store: StoreViewModel, initialQuery: String = "", navigate: @escaping (StoreRoute) -> Void) {
        self.store = store
        self._query = State(initialValue: initialQuery)
        self.navigate = navigate
    }

    private let gridColumns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    private var results: [Product] {
        let trimmed = query.trimmingCharacters(in: .whitespacesAndNewlines)
        guard !trimmed.isEmpty else { return [] }
        return CatalogData.filterProducts(ProductFilter(query: trimmed))
    }

    var body: some View {
        ScrollView {
            VStack(alignment: .leading, spacing: 16) {
                HStack(spacing: 10) {
                    Image(systemName: "magnifyingglass")
                        .foregroundColor(AaharNestColors.primaryGreen)
                    TextField("Search ragi, mustard oil, moong dal, turmeric...", text: $query)
                        .textInputAutocapitalization(.never)
                        .autocorrectionDisabled()
                        .accessibilityIdentifier("search_query_field")
                    if !query.isEmpty {
                        Button {
                            query = ""
                        } label: {
                            Image(systemName: "xmark.circle.fill")
                                .foregroundColor(AaharNestColors.mutedSageText)
                        }
                    }
                }
                .padding(.horizontal, 14)
                .padding(.vertical, 12)
                .background(AaharNestColors.pureWhite)
                .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                .overlay(
                    RoundedRectangle(cornerRadius: 14, style: .continuous)
                        .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                )

                if query.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty {
                    VStack(alignment: .leading, spacing: 10) {
                        Text("Popular Searches")
                            .font(AaharNestTypography.editorialHeadline(17, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)

                        FlowChipsRow(items: CatalogData.popularSearches) { term in
                            query = term
                        }
                    }

                    VStack(alignment: .leading, spacing: 10) {
                        Text("Quick Aisles")
                            .font(AaharNestTypography.editorialHeadline(17, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)

                        LazyVGrid(columns: gridColumns, spacing: 10) {
                            ForEach(CatalogData.categories) { cat in
                                Button {
                                    navigate(.productList(categorySlug: cat.slug, title: cat.shortName))
                                } label: {
                                    HStack {
                                        Text(cat.shortName)
                                            .font(AaharNestTypography.body(13, weight: .semibold))
                                            .foregroundColor(AaharNestColors.deepForest)
                                        Spacer()
                                        Image(systemName: "chevron.right")
                                            .font(.caption)
                                            .foregroundColor(AaharNestColors.mutedSageText)
                                    }
                                    .padding(12)
                                    .background(AaharNestColors.pureWhite)
                                    .clipShape(RoundedRectangle(cornerRadius: 12, style: .continuous))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 12, style: .continuous)
                                            .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                                    )
                                }
                                .buttonStyle(.plain)
                            }
                        }
                    }
                } else if results.isEmpty {
                    VStack(spacing: 12) {
                        Image(systemName: "magnifyingglass")
                            .font(.system(size: 34))
                            .foregroundColor(AaharNestColors.mutedSageText)
                        Text("No products found for \"\(query)\"")
                            .font(AaharNestTypography.editorialHeadline(17, weight: .bold))
                            .foregroundColor(AaharNestColors.deepForest)
                        Text("Try searching for Ragi, Foxtail Millet, Mustard Oil, or Moong Dal.")
                            .font(AaharNestTypography.body(13))
                            .foregroundColor(AaharNestColors.mutedSageText)
                            .multilineTextAlignment(.center)
                    }
                    .frame(maxWidth: .infinity)
                    .padding(.vertical, 36)
                } else {
                    Text("\(results.count) matching products")
                        .font(AaharNestTypography.body(13, weight: .semibold))
                        .foregroundColor(AaharNestColors.mutedSageText)

                    LazyVGrid(columns: gridColumns, spacing: 12) {
                        ForEach(results) { product in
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
            }
            .padding(16)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle("Search")
        .navigationBarTitleDisplayMode(.inline)
    }
}

private struct FlowChipsRow: View {
    let items: [String]
    let onTap: (String) -> Void

    var body: some View {
        ScrollView(.horizontal, showsIndicators: false) {
            HStack(spacing: 8) {
                ForEach(items, id: \.self) { item in
                    Button {
                        onTap(item)
                    } label: {
                        Text(item)
                            .font(AaharNestTypography.body(13, weight: .semibold))
                            .foregroundColor(AaharNestColors.deepForest)
                            .padding(.horizontal, 14)
                            .padding(.vertical, 8)
                            .background(AaharNestColors.sageSurface)
                            .clipShape(Capsule())
                    }
                }
            }
        }
    }
}
