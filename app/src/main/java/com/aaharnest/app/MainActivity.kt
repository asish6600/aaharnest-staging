package com.aaharnest.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.aaharnest.app.ui.StoreViewModel
import com.aaharnest.app.ui.components.AaharNestTopBar
import com.aaharnest.app.ui.screens.AccountScreen
import com.aaharnest.app.ui.screens.AccountSubSection
import com.aaharnest.app.ui.screens.AuthScreen
import com.aaharnest.app.ui.screens.BuildYourBoxScreen
import com.aaharnest.app.ui.screens.CartCheckoutScreen
import com.aaharnest.app.ui.screens.HomeScreen
import com.aaharnest.app.ui.screens.ProductDetailScreen
import com.aaharnest.app.ui.screens.SearchScreen
import com.aaharnest.app.ui.screens.ShopScreen
import com.aaharnest.app.ui.screens.SplashScreen
import com.aaharnest.app.ui.screens.WishlistScreen
import com.aaharnest.app.ui.theme.AaharNestTheme
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream
import kotlinx.serialization.Serializable

// Type-safe Navigation Compose Routes
@Serializable object SplashRoute
@Serializable object AuthRoute
@Serializable object HomeRoute
@Serializable object ShopTabRoute
@Serializable data class SearchRoute(val initialQuery: String = "")
@Serializable object WishlistRoute
@Serializable data class AccountRoute(val showOrders: Boolean = false)

@Serializable data class ShopFilteredRoute(
    val categorySlug: String? = null,
    val query: String = "",
    val onlyDeals: Boolean = false
)
@Serializable data class ProductDetailRoute(val slug: String)
@Serializable object CartRoute
@Serializable object BuildBoxRoute

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            AaharNestTheme {
                AaharNestApp()
            }
        }
    }
}

private data class BottomNavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun AaharNestApp(viewModel: StoreViewModel = viewModel()) {
    val navController = rememberNavController()
    val storeState by viewModel.state.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    val topLevelTabs = remember {
        listOf(
            BottomNavTab(HomeRoute, "Home", Icons.Filled.Home, Icons.Outlined.Home, "bottom_nav_home"),
            BottomNavTab(ShopTabRoute, "Shop", Icons.Filled.GridView, Icons.Outlined.GridView, "bottom_nav_shop"),
            BottomNavTab(SearchRoute(), "Search", Icons.Filled.Search, Icons.Outlined.Search, "bottom_nav_search"),
            BottomNavTab(WishlistRoute, "Wishlist", Icons.Filled.Favorite, Icons.Outlined.FavoriteBorder, "bottom_nav_wishlist"),
            BottomNavTab(AccountRoute(), "Account", Icons.Filled.Person, Icons.Outlined.Person, "bottom_nav_account")
        )
    }

    val isHomeScreen = currentDest?.hasRoute<HomeRoute>() == true
    val isTopLevelScreen = currentDest?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<ShopTabRoute>() ||
            dest.hasRoute<SearchRoute>() ||
            dest.hasRoute<WishlistRoute>() ||
            dest.hasRoute<AccountRoute>()
    } ?: false

    val cartCount = storeState.cart.sumOf { it.quantity }
    val wishlistCount = storeState.wishlistSlugs.size

    fun switchTab(route: Any) {
        navController.navigate(route) {
            popUpTo<HomeRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        containerColor = WarmCream,
        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
        topBar = {
            if (isTopLevelScreen) {
                AaharNestTopBar(
                    cartCount = cartCount,
                    wishlistCount = wishlistCount,
                    showMarquee = isHomeScreen,
                    onSearchClick = { switchTab(SearchRoute()) },
                    onWishlistClick = { switchTab(WishlistRoute) },
                    onCartClick = { navController.navigate(CartRoute) },
                    modifier = Modifier.statusBarsPadding()
                )
            }
        },
        bottomBar = {
            if (isTopLevelScreen) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(thickness = 1.dp, color = WarmBorder)
                    NavigationBar(
                        containerColor = PureWhite,
                        tonalElevation = 0.dp
                    ) {
                        topLevelTabs.forEach { tab ->
                            val selected = when (tab.route) {
                                is HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                is ShopTabRoute -> currentDest?.hasRoute<ShopTabRoute>() == true
                                is SearchRoute -> currentDest?.hasRoute<SearchRoute>() == true
                                is WishlistRoute -> currentDest?.hasRoute<WishlistRoute>() == true
                                is AccountRoute -> currentDest?.hasRoute<AccountRoute>() == true
                                else -> false
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { switchTab(tab.route) },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        fontSize = 11.sp,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = DeepForest,
                                    selectedTextColor = DeepForest,
                                    indicatorColor = SoftSage,
                                    unselectedIconColor = MutedSageText,
                                    unselectedTextColor = MutedSageText
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = SplashRoute,
            modifier = Modifier
                .fillMaxSize()
                .padding(if (isTopLevelScreen) innerPadding else PaddingValues(0.dp))
        ) {
            composable<SplashRoute> {
                SplashScreen(
                    onValidateSession = { viewModel.restoreSessionOnLaunch() },
                    onFinished = { goHome ->
                        val nextRoute: Any = if (goHome) HomeRoute else AuthRoute
                        navController.navigate(nextRoute) {
                            popUpTo<SplashRoute> { inclusive = true }
                        }
                    }
                )
            }

            composable<AuthRoute> {
                AuthScreen(
                    initialEmail = storeState.authSession.email,
                    onCheckEmail = { email, cb -> viewModel.checkEmail(email, cb) },
                    onRequestOtp = { email, cb -> viewModel.requestOtp(email, cb) },
                    onVerifyOtp = { email, code, name, cb -> viewModel.verifyOtp(email, code, name, cb) },
                    onSignInWithPassword = { email, pass, cb -> viewModel.signInWithPassword(email, pass, cb) },
                    onForgotPassword = { email, cb -> viewModel.forgotPassword(email, cb) },
                    onResetPassword = { email, code, newPass, cb -> viewModel.resetPassword(email, code, newPass, cb) },
                    onContinueAsGuest = {
                        navController.navigate(HomeRoute) {
                            popUpTo<AuthRoute> { inclusive = true }
                        }
                    },
                    onAuthSuccess = {
                        navController.navigate(HomeRoute) {
                            popUpTo<AuthRoute> { inclusive = true }
                        }
                    }
                )
            }

            composable<HomeRoute> {
                HomeScreen(
                    storeState = storeState,
                    onOpenSearch = { switchTab(SearchRoute()) },
                    onOpenShop = { catSlug, dealsOnly ->
                        if (catSlug == null && !dealsOnly) {
                            switchTab(ShopTabRoute)
                        } else {
                            navController.navigate(
                                ShopFilteredRoute(categorySlug = catSlug, onlyDeals = dealsOnly)
                            )
                        }
                    },
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onOpenComboBuilder = { navController.navigate(BuildBoxRoute) },
                    onAddToCart = { product -> viewModel.addToCart(product) },
                    onDecrementCart = { product -> viewModel.decrementProductInCart(product) },
                    onToggleWishlist = { product -> viewModel.toggleWishlist(product) }
                )
            }

            composable<ShopTabRoute> {
                ShopScreen(
                    showBackButton = false,
                    storeState = storeState,
                    cartCount = cartCount,
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onAddToCart = { product -> viewModel.addToCart(product) },
                    onDecrementCart = { product -> viewModel.decrementProductInCart(product) },
                    onToggleWishlist = { product -> viewModel.toggleWishlist(product) }
                )
            }

            composable<SearchRoute> { entry ->
                val args = entry.toRoute<SearchRoute>()
                SearchScreen(
                    initialQuery = args.initialQuery,
                    storeState = storeState,
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onOpenCategory = { catSlug -> navController.navigate(ShopFilteredRoute(categorySlug = catSlug)) },
                    onAddToCart = { product -> viewModel.addToCart(product) },
                    onDecrementCart = { product -> viewModel.decrementProductInCart(product) },
                    onToggleWishlist = { product -> viewModel.toggleWishlist(product) }
                )
            }

            composable<WishlistRoute> {
                WishlistScreen(
                    storeState = storeState,
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onExploreShop = { switchTab(ShopTabRoute) },
                    onMoveToCart = { product -> viewModel.addToCart(product) },
                    onMoveAllToCart = { products -> viewModel.addAllToCart(products) },
                    onRemoveFromWishlist = { product -> viewModel.toggleWishlist(product) }
                )
            }

            composable<AccountRoute> { entry ->
                val args = entry.toRoute<AccountRoute>()
                AccountScreen(
                    storeState = storeState,
                    initialSubSection = if (args.showOrders) AccountSubSection.ORDERS else AccountSubSection.DASHBOARD,
                    onUpdateProfile = { viewModel.updateProfile(it) },
                    onSaveAddress = { viewModel.saveAddress(it) },
                    onDeleteAddress = { viewModel.deleteAddress(it) },
                    onSetDefaultAddress = { viewModel.setDefaultAddress(it) },
                    onCancelOrder = { orderNumber -> viewModel.cancelOrder(orderNumber) },
                    onUpdateBackendUrl = { url -> viewModel.updateBackendBaseUrl(url) },
                    onTestBackend = { url, cb -> viewModel.verifyBackendConnection(url, cb) },
                    onSignOutBackend = { allDevices ->
                        viewModel.signOut(allDevices = allDevices) {
                            navController.navigate(AuthRoute) {
                                popUpTo<HomeRoute> { inclusive = true }
                            }
                        }
                    },
                    onOpenAuth = { navController.navigate(AuthRoute) },
                    onOpenBuildBox = { navController.navigate(BuildBoxRoute) },
                    onOpenWishlist = { switchTab(WishlistRoute) }
                )
            }

            composable<ShopFilteredRoute> { entry ->
                val args = entry.toRoute<ShopFilteredRoute>()
                ShopScreen(
                    initialCategorySlug = args.categorySlug,
                    initialQuery = args.query,
                    initialOnlyDeals = args.onlyDeals,
                    showBackButton = true,
                    storeState = storeState,
                    cartCount = cartCount,
                    onBack = { navController.popBackStack() },
                    onOpenCart = { navController.navigate(CartRoute) },
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onAddToCart = { product -> viewModel.addToCart(product) },
                    onDecrementCart = { product -> viewModel.decrementProductInCart(product) },
                    onToggleWishlist = { product -> viewModel.toggleWishlist(product) }
                )
            }

            composable<ProductDetailRoute> { entry ->
                val args = entry.toRoute<ProductDetailRoute>()
                ProductDetailScreen(
                    slug = args.slug,
                    storeState = storeState,
                    onBack = { navController.popBackStack() },
                    onRecordViewed = { viewModel.recordRecentlyViewed(it) },
                    onOpenCategory = { cat -> navController.navigate(ShopFilteredRoute(categorySlug = cat)) },
                    onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                    onAddToCart = { p, v, q -> viewModel.addToCart(p, v, q) },
                    onDecrementCart = { p -> viewModel.decrementProductInCart(p) },
                    onToggleWishlist = { p -> viewModel.toggleWishlist(p) },
                    onSubmitReview = { s, r, c -> viewModel.addReview(s, r, c) }
                )
            }

            composable<BuildBoxRoute> {
                BuildYourBoxScreen(
                    onBack = { navController.popBackStack() },
                    onAddBoxToCart = { selectedMap -> viewModel.addBoxSelectionToCart(selectedMap) },
                    onGoToCart = { navController.navigate(CartRoute) }
                )
            }

            composable<CartRoute> {
                CartCheckoutScreen(
                    storeState = storeState,
                    onBack = { navController.popBackStack() },
                    onExploreShop = {
                        navController.navigate(ShopTabRoute) {
                            popUpTo<HomeRoute>()
                        }
                    },
                    onOpenBuildBox = { navController.navigate(BuildBoxRoute) },
                    onUpdateQuantity = { slug, qty -> viewModel.updateCartQuantity(slug, qty) },
                    onRemoveItem = { slug -> viewModel.removeFromCart(slug) },
                    onSaveAddress = { addr -> viewModel.saveAddress(addr) },
                    onPlaceOrder = { addr, pay, coins, ref -> viewModel.placeOrder(addr, pay, coins, ref) },
                    onViewOrders = {
                        navController.navigate(AccountRoute(showOrders = true)) {
                            popUpTo<HomeRoute>()
                        }
                    }
                )
            }
        }
    }
}
