import SwiftUI

enum StoreRoute: Hashable {
    case categories
    case search(initialQuery: String = "")
    case productList(
        categorySlug: String? = nil,
        title: String = "All Products",
        onlyDeals: Bool = false,
        onlyCombos: Bool = false
    )
    case productDetail(productSlug: String)
    case wishlist
    case addresses
    case orders
    case buildBox
}

struct MainTabView: View {
    @ObservedObject var store: StoreViewModel

    @State private var homePath = NavigationPath()
    @State private var categoriesPath = NavigationPath()
    @State private var boxPath = NavigationPath()
    @State private var cartPath = NavigationPath()
    @State private var accountPath = NavigationPath()

    var body: some View {
        ZStack(alignment: .bottom) {
            TabView(selection: $store.selectedTab) {
                NavigationStack(path: $homePath) {
                    HomeView(store: store, navigate: { homePath.append($0) })
                        .navigationDestination(for: StoreRoute.self) { route in
                            destinationView(route, path: $homePath)
                        }
                }
                .tabItem {
                    Label(AppTab.home.title, systemImage: AppTab.home.systemImage)
                }
                .tag(AppTab.home)

                NavigationStack(path: $categoriesPath) {
                    CategoriesView(store: store, navigate: { categoriesPath.append($0) })
                        .navigationDestination(for: StoreRoute.self) { route in
                            destinationView(route, path: $categoriesPath)
                        }
                }
                .tabItem {
                    Label(AppTab.categories.title, systemImage: AppTab.categories.systemImage)
                }
                .tag(AppTab.categories)

                NavigationStack(path: $boxPath) {
                    BuildYourBoxView(store: store, navigate: { boxPath.append($0) })
                        .navigationDestination(for: StoreRoute.self) { route in
                            destinationView(route, path: $boxPath)
                        }
                }
                .tabItem {
                    Label(AppTab.buildBox.title, systemImage: AppTab.buildBox.systemImage)
                }
                .tag(AppTab.buildBox)

                NavigationStack(path: $cartPath) {
                    CartView(store: store, navigate: { cartPath.append($0) })
                        .navigationDestination(for: StoreRoute.self) { route in
                            destinationView(route, path: $cartPath)
                        }
                }
                .badge(store.cartCount > 0 ? store.cartCount : 0)
                .tabItem {
                    Label(AppTab.cart.title, systemImage: AppTab.cart.systemImage)
                }
                .tag(AppTab.cart)

                NavigationStack(path: $accountPath) {
                    AccountView(store: store, navigate: { accountPath.append($0) })
                        .navigationDestination(for: StoreRoute.self) { route in
                            destinationView(route, path: $accountPath)
                        }
                }
                .tabItem {
                    Label(AppTab.account.title, systemImage: AppTab.account.systemImage)
                }
                .tag(AppTab.account)
            }
            .tint(AaharNestColors.deepForest)

            if let toast = store.toastMessage {
                Text(toast)
                    .font(AaharNestTypography.body(13, weight: .semibold))
                    .foregroundColor(AaharNestColors.pureWhite)
                    .padding(.horizontal, 16)
                    .padding(.vertical, 10)
                    .background(AaharNestColors.deepForest.opacity(0.95))
                    .clipShape(Capsule())
                    .shadow(color: .black.opacity(0.18), radius: 8, y: 4)
                    .padding(.bottom, 64)
                    .transition(.move(edge: .bottom).combined(with: .opacity))
            }
        }
        .animation(.easeInOut(duration: 0.2), value: store.toastMessage)
    }

    @ViewBuilder
    private func destinationView(_ route: StoreRoute, path: Binding<NavigationPath>) -> some View {
        switch route {
        case .categories:
            CategoriesView(store: store, navigate: { path.wrappedValue.append($0) })
        case .search(let initialQuery):
            SearchView(store: store, initialQuery: initialQuery, navigate: { path.wrappedValue.append($0) })
        case .productList(let categorySlug, let title, let onlyDeals, let onlyCombos):
            ProductListView(
                store: store,
                initialCategorySlug: categorySlug,
                screenTitle: title,
                onlyDeals: onlyDeals,
                onlyCombos: onlyCombos,
                navigate: { path.wrappedValue.append($0) }
            )
        case .productDetail(let productSlug):
            ProductDetailView(
                store: store,
                productSlug: productSlug,
                navigate: { path.wrappedValue.append($0) }
            )
        case .wishlist:
            WishlistView(store: store, navigate: { path.wrappedValue.append($0) })
        case .addresses:
            AddressesView(store: store)
        case .orders:
            OrdersView(store: store, navigate: { path.wrappedValue.append($0) })
        case .buildBox:
            BuildYourBoxView(store: store, navigate: { path.wrappedValue.append($0) })
        }
    }
}
