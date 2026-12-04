import SwiftUI

struct ProductListView: View {
    @ObservedObject var store: StoreViewModel
    let screenTitle: String
    let navigate: (StoreRoute) -> Void

    @State private var filter: ProductFilter
    @State private var isGridView: Bool = true
    @State private var showFilterSheet: Bool = false

    private let gridColumns = [
        GridItem(.flexible(), spacing: 12),
        GridItem(.flexible(), spacing: 12)
    ]

    init(
        store: StoreViewModel,
        initialCategorySlug: String? = nil,
        screenTitle: String = "All Products",
        onlyDeals: Bool = false,
        onlyCombos: Bool = false,
        navigate: @escaping (StoreRoute) -> Void
    ) {
        self.store = store
        self.screenTitle = screenTitle
        self.navigate = navigate
        self._filter = State(
            initialValue: ProductFilter(
                categorySlug: initialCategorySlug,
                onlyDeals: onlyDeals,
                onlyCombos: onlyCombos
            )
        )
    }

    private var filteredProducts: [Product] {
        CatalogData.filterProducts(filter)
    }

    var body: some View {
        VStack(spacing: 0) {
            controlsBar
                .padding(.horizontal, 16)
                .padding(.vertical, 10)
                .background(AaharNestColors.warmCream)

            Divider()

            if filteredProducts.isEmpty {
                VStack(spacing: 12) {
                    Spacer()
                    Image(systemName: "line.3.horizontal.decrease.circle")
                        .font(.system(size: 38))
                        .foregroundColor(AaharNestColors.mutedSageText)
                    Text("No products match your filters")
                        .font(AaharNestTypography.editorialHeadline(18, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                    Button("Clear Filters") {
                        resetFilters()
                    }
                    .font(AaharNestTypography.body(14, weight: .bold))
                    .foregroundColor(AaharNestColors.pureWhite)
                    .padding(.horizontal, 18)
                    .padding(.vertical, 10)
                    .background(AaharNestColors.deepForest)
                    .clipShape(Capsule())
                    Spacer()
                }
                .frame(maxWidth: .infinity)
            } else {
                ScrollView {
                    if isGridView {
                        LazyVGrid(columns: gridColumns, spacing: 12) {
                            ForEach(filteredProducts) { product in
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
                        .padding(16)
                    } else {
                        LazyVStack(spacing: 10) {
                            ForEach(filteredProducts) { product in
                                ProductListRowView(
                                    product: product,
                                    isWishlisted: store.isWishlisted(product.slug),
                                    cartQuantity: store.quantityInCart(variantSlug: product.slug),
                                    onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                                    onToggleWishlist: { store.toggleWishlist(product.slug) },
                                    onAddToCart: { store.addToCart(product: product) }
                                )
                            }
                        }
                        .padding(16)
                    }
                }
            }
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationTitle(screenTitle)
        .navigationBarTitleDisplayMode(.inline)
        .sheet(isPresented: $showFilterSheet) {
            filterSheet
        }
    }

    private var controlsBar: some View {
        HStack(spacing: 8) {
            Button {
                showFilterSheet = true
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "slider.horizontal.3")
                    Text(filter.activeCount > 0 ? "Filters (\(filter.activeCount))" : "Filter")
                }
                .font(AaharNestTypography.body(12.5, weight: .semibold))
                .foregroundColor(AaharNestColors.deepForest)
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(AaharNestColors.pureWhite)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(AaharNestColors.warmBorder, lineWidth: 1))
            }

            Menu {
                Button("Recommended") { filter.sortBy = "recommended" }
                Button("Price: Low to High") { filter.sortBy = "price_asc" }
                Button("Price: High to Low") { filter.sortBy = "price_desc" }
                Button("Highest Discount") { filter.sortBy = "discount" }
                Button("Newest Arrivals") { filter.sortBy = "newest" }
                Button("Name A–Z") { filter.sortBy = "name_asc" }
            } label: {
                HStack(spacing: 5) {
                    Image(systemName: "arrow.up.arrow.down")
                    Text("Sort")
                }
                .font(AaharNestTypography.body(12.5, weight: .semibold))
                .foregroundColor(AaharNestColors.deepForest)
                .padding(.horizontal, 12)
                .padding(.vertical, 8)
                .background(AaharNestColors.pureWhite)
                .clipShape(Capsule())
                .overlay(Capsule().stroke(AaharNestColors.warmBorder, lineWidth: 1))
            }

            if filter.activeCount > 0 {
                Button("Clear") {
                    resetFilters()
                }
                .font(AaharNestTypography.body(12, weight: .semibold))
                .foregroundColor(AaharNestColors.dangerRed)
            }

            Spacer()

            Text("\(filteredProducts.count)")
                .font(AaharNestTypography.body(12, weight: .semibold))
                .foregroundColor(AaharNestColors.mutedSageText)
                .accessibilityIdentifier("product_list_count")

            Button {
                isGridView.toggle()
            } label: {
                Image(systemName: isGridView ? "list.bullet" : "square.grid.2x2")
                    .font(.system(size: 14, weight: .semibold))
                    .foregroundColor(AaharNestColors.deepForest)
                    .frame(width: 34, height: 34)
                    .background(AaharNestColors.pureWhite)
                    .clipShape(Circle())
                    .overlay(Circle().stroke(AaharNestColors.warmBorder, lineWidth: 1))
            }
        }
    }

    private var filterSheet: some View {
        NavigationStack {
            Form {
                Section("Category") {
                    Picker("Category", selection: $filter.categorySlug) {
                        Text("All Categories").tag(String?.none)
                        ForEach(CatalogData.categories) { cat in
                            Text(cat.shortName).tag(Optional(cat.slug))
                        }
                    }
                }

                Section("Dietary") {
                    ForEach(CatalogData.allDietaryTags, id: \.self) { tag in
                        Toggle(tag, isOn: Binding(
                            get: { filter.dietaryTags.contains(tag) },
                            set: { on in
                                if on {
                                    filter.dietaryTags.insert(tag)
                                } else {
                                    filter.dietaryTags.remove(tag)
                                }
                            }
                        ))
                    }
                }

                Section("Offers & Types") {
                    Toggle("Today's Deals only", isOn: $filter.onlyDeals)
                    Toggle("New arrivals only", isOn: $filter.onlyNew)
                    Toggle("Multi-pack sizes", isOn: $filter.onlyMultiPack)
                    Toggle("Combo Boxes only", isOn: $filter.onlyCombos)
                }

                Section("Minimum Discount") {
                    Picker("Discount", selection: $filter.minDiscountPct) {
                        Text("Any").tag(0)
                        Text("10% or more").tag(10)
                        Text("15% or more").tag(15)
                        Text("20% or more").tag(20)
                    }
                    .pickerStyle(.segmented)
                }
            }
            .navigationTitle("Filter Products")
            .navigationBarTitleDisplayMode(.inline)
            .toolbar {
                ToolbarItem(placement: .cancellationAction) {
                    Button("Clear") { resetFilters() }
                }
                ToolbarItem(placement: .confirmationAction) {
                    Button("Done") { showFilterSheet = false }
                }
            }
        }
    }

    private func resetFilters() {
        filter = ProductFilter()
    }
}
