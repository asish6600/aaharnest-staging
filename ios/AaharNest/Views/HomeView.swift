import SwiftUI

struct HomeView: View {
    @ObservedObject var store: StoreViewModel
    let navigate: (StoreRoute) -> Void

    private let categoryGridColumns = [
        GridItem(.flexible(), spacing: 10),
        GridItem(.flexible(), spacing: 10)
    ]

    private var todaysDeals: [Product] {
        CatalogData.todaysDeals()
    }

    private var bestSellers: [Product] {
        Array(CatalogData.bestSellers().prefix(8))
    }

    private var odishaStaples: [Product] {
        CatalogData.featuredOdishaStaples()
    }

    var body: some View {
        VStack(spacing: 0) {
            TopAnnouncementMarquee()

            ScrollView {
                VStack(alignment: .leading, spacing: 20) {
                    AaharNestHeaderBar(
                        wishlistCount: store.wishlistSlugs.count,
                        onSearchTap: { navigate(.search()) },
                        onWishlistTap: { navigate(.wishlist) }
                    )

                    searchBarPrompt
                        .padding(.horizontal, 16)

                    heroBanner
                        .padding(.horizontal, 16)

                    horizontalCategoryStrip

                    if !todaysDeals.isEmpty {
                        todaysDealsSection
                    }

                    shopAllCategoriesGrid
                        .padding(.horizontal, 16)

                    bestSellersSection

                    buildBoxPromoCard
                        .padding(.horizontal, 16)

                    odishaStaplesSection

                    combosSection

                    Spacer(minLength: 24)
                }
            }
            .background(AaharNestColors.warmCream)
        }
        .background(AaharNestColors.warmCream.ignoresSafeArea())
        .navigationBarHidden(true)
    }

    private var searchBarPrompt: some View {
        Button {
            navigate(.search())
        } label: {
            HStack(spacing: 10) {
                Image(systemName: "magnifyingglass")
                    .foregroundColor(AaharNestColors.primaryGreen)
                Text("Search organic staples, millets, dals, oils...")
                    .font(AaharNestTypography.body(13.5))
                    .foregroundColor(AaharNestColors.mutedSageText)
                    .lineLimit(1)
                Spacer()
            }
            .padding(.horizontal, 14)
            .padding(.vertical, 12)
            .background(AaharNestColors.pureWhite)
            .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 14, style: .continuous)
                    .stroke(AaharNestColors.warmBorder, lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("home_search_bar")
    }

    private var heroBanner: some View {
        VStack(alignment: .leading, spacing: 10) {
            Text("DIRECT FROM FARMERS & MILLERS")
                .font(.system(size: 10, weight: .bold))
                .tracking(1.1)
                .foregroundColor(AaharNestColors.harvestGold)

            Text("Unpolished Indian Staples,\nZero Shortcuts.")
                .font(AaharNestTypography.editorialHeadline(22, weight: .bold))
                .foregroundColor(AaharNestColors.pureWhite)

            Text("Single-origin millets, wood-pressed oils, and stone-ground flours packed in small batches.")
                .font(AaharNestTypography.body(12.5))
                .foregroundColor(AaharNestColors.warmCream.opacity(0.9))

            HStack(spacing: 10) {
                Button {
                    navigate(.productList(categorySlug: nil, title: "All Products"))
                } label: {
                    Text("Shop All Staples")
                        .font(AaharNestTypography.body(13, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                        .padding(.horizontal, 14)
                        .padding(.vertical, 9)
                        .background(AaharNestColors.harvestGold)
                        .clipShape(Capsule())
                }

                Button {
                    store.selectedTab = .buildBox
                } label: {
                    Text("Build a Box • Save 10%")
                        .font(AaharNestTypography.body(12.5, weight: .semibold))
                        .foregroundColor(AaharNestColors.pureWhite)
                        .padding(.horizontal, 12)
                        .padding(.vertical, 9)
                        .background(Color.white.opacity(0.14))
                        .clipShape(Capsule())
                }
            }
            .padding(.top, 2)
        }
        .padding(18)
        .frame(maxWidth: .infinity, alignment: .leading)
        .background(
            LinearGradient(
                gradient: Gradient(colors: [AaharNestColors.deepForest, AaharNestColors.primaryGreen]),
                startPoint: .topLeading,
                endPoint: .bottomTrailing
            )
        )
        .clipShape(RoundedRectangle(cornerRadius: 18, style: .continuous))
    }

    private var horizontalCategoryStrip: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Browse Categories",
                subtitle: "15 authentic pantry aisles",
                actionTitle: "View All",
                onAction: { store.selectedTab = .categories }
            )
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(CatalogData.categories) { category in
                        Button {
                            navigate(.productList(categorySlug: category.slug, title: category.shortName))
                        } label: {
                            VStack(spacing: 6) {
                                BrandAssetImage(subpath: category.assetSubpath, contentMode: .fill)
                                    .frame(width: 68, height: 68)
                                    .background(AaharNestColors.pureWhite)
                                    .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
                                    .overlay(
                                        RoundedRectangle(cornerRadius: 16, style: .continuous)
                                            .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                                    )
                                Text(category.shortName)
                                    .font(AaharNestTypography.body(11.5, weight: .semibold))
                                    .foregroundColor(AaharNestColors.charcoalText)
                                    .lineLimit(2)
                                    .multilineTextAlignment(.center)
                                    .frame(width: 76, height: 30, alignment: .top)
                            }
                        }
                        .buttonStyle(.plain)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
    }

    private var todaysDealsSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Today's Deals",
                subtitle: "Fresh pantry picks with special savings",
                actionTitle: "All Deals",
                onAction: { navigate(.productList(categorySlug: nil, title: "Today's Deals", onlyDeals: true)) }
            )
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(todaysDeals) { product in
                        ProductCardView(
                            product: product,
                            isWishlisted: store.isWishlisted(product.slug),
                            cartQuantity: store.quantityInCart(variantSlug: product.slug),
                            enableMetallicButtonShine: true,
                            onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                            onToggleWishlist: { store.toggleWishlist(product.slug) },
                            onAddToCart: { store.addToCart(product: product) },
                            onDecrementCart: {
                                let current = store.quantityInCart(variantSlug: product.slug)
                                store.updateCartQuantity(variantSlug: product.slug, quantity: current - 1)
                            }
                        )
                        .frame(width: 172)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
    }

    private var shopAllCategoriesGrid: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Pantry Essentials",
                subtitle: "Curated Indian staples by category",
                actionTitle: "All 15",
                onAction: { store.selectedTab = .categories }
            )

            LazyVGrid(columns: categoryGridColumns, spacing: 10) {
                ForEach(Array(CatalogData.categories.prefix(6))) { category in
                    Button {
                        navigate(.productList(categorySlug: category.slug, title: category.shortName))
                    } label: {
                        HStack(spacing: 10) {
                            BrandAssetImage(subpath: category.assetSubpath, contentMode: .fill)
                                .frame(width: 48, height: 48)
                                .clipShape(RoundedRectangle(cornerRadius: 10, style: .continuous))
                            VStack(alignment: .leading, spacing: 2) {
                                Text(category.shortName)
                                    .font(AaharNestTypography.body(13, weight: .bold))
                                    .foregroundColor(AaharNestColors.deepForest)
                                    .lineLimit(1)
                                Text("\(CatalogData.count(forCategory: category.slug)) items")
                                    .font(AaharNestTypography.body(11))
                                    .foregroundColor(AaharNestColors.mutedSageText)
                            }
                            Spacer(minLength: 0)
                        }
                        .padding(8)
                        .background(AaharNestColors.pureWhite)
                        .clipShape(RoundedRectangle(cornerRadius: 14, style: .continuous))
                        .overlay(
                            RoundedRectangle(cornerRadius: 14, style: .continuous)
                                .stroke(AaharNestColors.warmBorder, lineWidth: 1)
                        )
                    }
                    .buttonStyle(.plain)
                }
            }
        }
    }

    private var bestSellersSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Most Loved Staples",
                subtitle: "Repeat household favourites",
                actionTitle: "Explore",
                onAction: { navigate(.productList(categorySlug: nil, title: "Best Sellers")) }
            )
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(bestSellers) { product in
                        ProductCardView(
                            product: product,
                            isWishlisted: store.isWishlisted(product.slug),
                            cartQuantity: store.quantityInCart(variantSlug: product.slug),
                            enableMetallicButtonShine: true,
                            onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                            onToggleWishlist: { store.toggleWishlist(product.slug) },
                            onAddToCart: { store.addToCart(product: product) },
                            onDecrementCart: {
                                let current = store.quantityInCart(variantSlug: product.slug)
                                store.updateCartQuantity(variantSlug: product.slug, quantity: current - 1)
                            }
                        )
                        .frame(width: 172)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
    }

    private var buildBoxPromoCard: some View {
        Button {
            store.selectedTab = .buildBox
        } label: {
            HStack(spacing: 14) {
                VStack(alignment: .leading, spacing: 5) {
                    Text("BUILD YOUR OWN BOX")
                        .font(.system(size: 10, weight: .heavy))
                        .tracking(0.9)
                        .foregroundColor(AaharNestColors.deepAmber)
                    Text("Pick 3 items for 5% off, or 5+ for 10% off")
                        .font(AaharNestTypography.editorialHeadline(17, weight: .bold))
                        .foregroundColor(AaharNestColors.deepForest)
                    Text("Applies automatically to Millets, Dals, Flours & Spices in your cart.")
                        .font(AaharNestTypography.body(12))
                        .foregroundColor(AaharNestColors.mutedSageText)
                }
                Spacer()
                Image(systemName: "shippingbox.circle.fill")
                    .font(.system(size: 38))
                    .foregroundColor(AaharNestColors.primaryGreen)
            }
            .padding(16)
            .background(AaharNestColors.sageSurface)
            .clipShape(RoundedRectangle(cornerRadius: 16, style: .continuous))
            .overlay(
                RoundedRectangle(cornerRadius: 16, style: .continuous)
                    .stroke(AaharNestColors.primaryGreen.opacity(0.25), lineWidth: 1)
            )
        }
        .buttonStyle(.plain)
        .accessibilityIdentifier("home_build_box_card")
    }

    private var odishaStaplesSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Odisha Heritage Picks",
                subtitle: "From local farms and mills across Odisha",
                actionTitle: "View All",
                onAction: { navigate(.productList(categorySlug: nil, title: "All Products")) }
            )
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(odishaStaples) { product in
                        ProductCardView(
                            product: product,
                            isWishlisted: store.isWishlisted(product.slug),
                            cartQuantity: store.quantityInCart(variantSlug: product.slug),
                            enableMetallicButtonShine: true,
                            onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                            onToggleWishlist: { store.toggleWishlist(product.slug) },
                            onAddToCart: { store.addToCart(product: product) },
                            onDecrementCart: {
                                let current = store.quantityInCart(variantSlug: product.slug)
                                store.updateCartQuantity(variantSlug: product.slug, quantity: current - 1)
                            }
                        )
                        .frame(width: 172)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
    }

    private var combosSection: some View {
        VStack(alignment: .leading, spacing: 10) {
            SectionHeader(
                title: "Curated Combo Boxes",
                subtitle: "Save more than buying separately",
                actionTitle: "View Combos",
                onAction: { navigate(.productList(categorySlug: "combos", title: "Combo Boxes", onlyCombos: true)) }
            )
            .padding(.horizontal, 16)

            ScrollView(.horizontal, showsIndicators: false) {
                HStack(spacing: 12) {
                    ForEach(CatalogData.combos) { product in
                        ProductCardView(
                            product: product,
                            isWishlisted: store.isWishlisted(product.slug),
                            cartQuantity: store.quantityInCart(variantSlug: product.slug),
                            enableMetallicButtonShine: true,
                            onSelect: { navigate(.productDetail(productSlug: product.slug)) },
                            onToggleWishlist: { store.toggleWishlist(product.slug) },
                            onAddToCart: { store.addToCart(product: product) },
                            onDecrementCart: {
                                let current = store.quantityInCart(variantSlug: product.slug)
                                store.updateCartQuantity(variantSlug: product.slug, quantity: current - 1)
                            }
                        )
                        .frame(width: 172)
                    }
                }
                .padding(.horizontal, 16)
            }
        }
    }
}
