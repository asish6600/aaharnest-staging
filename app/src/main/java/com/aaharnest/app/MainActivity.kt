package com.aaharnest.app

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GridView
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import com.aaharnest.app.data.DeepLinkDestination
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.LocalAppLanguage
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.localization.applyAppLocale
import com.aaharnest.app.localization.rememberAppStrings
import com.aaharnest.app.notifications.AaharNestPushManager
import com.aaharnest.app.notifications.DeepLinkParser
import com.aaharnest.app.ui.StoreViewModel
import com.aaharnest.app.ui.components.AaharNestTopBar
import com.aaharnest.app.ui.screens.AccountScreen
import com.aaharnest.app.ui.screens.AccountSubSection
import com.aaharnest.app.ui.screens.AiAssistantScreen
import com.aaharnest.app.ui.screens.AuthScreen
import com.aaharnest.app.ui.screens.BuildYourBoxScreen
import com.aaharnest.app.ui.screens.CartCheckoutScreen
import com.aaharnest.app.ui.screens.CategoriesScreen
import com.aaharnest.app.ui.screens.FarmerStoriesScreen
import com.aaharnest.app.ui.screens.HeritageScreen
import com.aaharnest.app.ui.screens.HomeScreen
import com.aaharnest.app.ui.screens.OurStoryScreen
import com.aaharnest.app.ui.screens.ProductDetailScreen
import com.aaharnest.app.ui.screens.RecipesScreen
import com.aaharnest.app.ui.screens.SearchScreen
import com.aaharnest.app.ui.screens.ShopScreen
import com.aaharnest.app.ui.screens.SplashScreen
import com.aaharnest.app.ui.screens.WishlistScreen
import com.aaharnest.app.ui.theme.AaharNestTheme
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassFloatingBar
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmCream
import kotlinx.serialization.Serializable

// Type-safe Navigation Compose Routes
@Serializable object SplashRoute
@Serializable object AuthRoute
@Serializable object HomeRoute
@Serializable object CategoriesTabRoute
@Serializable object AiAssistantRoute
@Serializable object CartTabRoute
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
@Serializable object HeritageRoute
@Serializable object RecipesRoute
@Serializable object OurStoryRoute
@Serializable object FarmerStoriesRoute

class MainActivity : ComponentActivity() {

    private var pendingDeepLink by mutableStateOf<DeepLinkDestination?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        AaharNestPushManager.createChannels(applicationContext)
        pendingDeepLink = DeepLinkParser.parseFromIntent(intent)
        setContent {
            AaharNestTheme {
                AaharNestApp(
                    pendingDeepLink = pendingDeepLink,
                    onConsumeDeepLink = { pendingDeepLink = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        DeepLinkParser.parseFromIntent(intent)?.let { dest ->
            pendingDeepLink = dest
        }
    }
}

private data class FloatingNavTab(
    val route: Any,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
    val badgeCount: Int = 0
)

@Composable
fun AaharNestApp(
    pendingDeepLink: DeepLinkDestination? = null,
    onConsumeDeepLink: () -> Unit = {},
    viewModel: StoreViewModel = viewModel()
) {
    val navController = rememberNavController()
    val storeState by viewModel.state.collectAsStateWithLifecycle()
    val nestiState by viewModel.nestiState.collectAsStateWithLifecycle()
    val farmersState by viewModel.farmersState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentDest = backStackEntry?.destination
    val context = LocalContext.current

    val activeLanguage = AppLanguage.fromCode(storeState.languageCode)
    val appStrings = rememberAppStrings(activeLanguage.code)

    LaunchedEffect(activeLanguage.code) {
        applyAppLocale(context, activeLanguage.code)
    }

    LaunchedEffect(Unit) {
        viewModel.toastMessage.collect { msg ->
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(msg)
        }
    }

    LaunchedEffect(Unit) {
        if (AaharNestPushManager.isFirebaseConfigured(context) &&
            storeState.notificationPreferences.masterEnabled
        ) {
            viewModel.refreshAndRegisterFcmToken()
        }
    }

    val cartCount = storeState.cart.sumOf { it.quantity }
    val wishlistCount = storeState.wishlistSlugs.size

    val floatingTabs = remember(appStrings, cartCount) {
        listOf(
            FloatingNavTab(HomeRoute, appStrings["nav.home"], Icons.Filled.Home, Icons.Outlined.Home, "bottom_nav_home"),
            FloatingNavTab(CategoriesTabRoute, appStrings["nav.categories"], Icons.Filled.GridView, Icons.Outlined.GridView, "bottom_nav_categories"),
            FloatingNavTab(AiAssistantRoute, appStrings["nav.ai"], Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "bottom_nav_ai"),
            FloatingNavTab(CartTabRoute, appStrings["nav.cart"], Icons.Filled.ShoppingBag, Icons.Outlined.ShoppingBag, "bottom_nav_cart", badgeCount = cartCount),
            FloatingNavTab(AccountRoute(), appStrings["nav.account"], Icons.Filled.Person, Icons.Outlined.Person, "bottom_nav_account")
        )
    }

    val isHomeScreen = currentDest?.hasRoute<HomeRoute>() == true
    val isSplashOrAuth = currentDest?.let { dest ->
        dest.hasRoute<SplashRoute>() || dest.hasRoute<AuthRoute>()
    } ?: true

    val showTopBar = currentDest?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<CategoriesTabRoute>() ||
            dest.hasRoute<AccountRoute>() ||
            dest.hasRoute<SearchRoute>() ||
            dest.hasRoute<WishlistRoute>()
    } ?: false

    val isBottomNavVisible = currentDest?.let { dest ->
        dest.hasRoute<HomeRoute>() ||
            dest.hasRoute<CategoriesTabRoute>() ||
            dest.hasRoute<AiAssistantRoute>() ||
            dest.hasRoute<CartTabRoute>() ||
            dest.hasRoute<AccountRoute>()
    } ?: false

    fun switchTab(route: Any) {
        navController.navigate(route) {
            popUpTo<HomeRoute> { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    LaunchedEffect(pendingDeepLink, isSplashOrAuth) {
        if (pendingDeepLink != null && !isSplashOrAuth) {
            when (pendingDeepLink) {
                is DeepLinkDestination.Product -> navController.navigate(ProductDetailRoute(pendingDeepLink.slug))
                DeepLinkDestination.Deals -> navController.navigate(ShopFilteredRoute(onlyDeals = true))
                DeepLinkDestination.OurStory -> navController.navigate(OurStoryRoute)
                DeepLinkDestination.FarmerStories -> navController.navigate(FarmerStoriesRoute)
                DeepLinkDestination.NestiAssistant -> switchTab(AiAssistantRoute)
            }
            onConsumeDeepLink()
        }
    }

    CompositionLocalProvider(
        LocalAppStrings provides appStrings,
        LocalAppLanguage provides activeLanguage
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            Scaffold(
                containerColor = WarmCream,
                snackbarHost = {
                    SnackbarHost(
                        hostState = snackbarHostState,
                        modifier = Modifier.padding(bottom = if (isBottomNavVisible) 84.dp else 12.dp)
                    )
                },
                topBar = {
                    if (showTopBar) {
                        AaharNestTopBar(
                            cartCount = cartCount,
                            wishlistCount = wishlistCount,
                            showMarquee = isHomeScreen,
                            onSearchClick = { navController.navigate(SearchRoute()) },
                            onWishlistClick = { navController.navigate(WishlistRoute) },
                            onCartClick = { switchTab(CartTabRoute) },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }
                }
            ) { innerPadding ->
                NavHost(
                    navController = navController,
                    startDestination = SplashRoute,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(
                            top = if (showTopBar) innerPadding.calculateTopPadding() else 0.dp,
                            bottom = 0.dp
                        )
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
                            onOpenSearch = { navController.navigate(SearchRoute()) },
                            onOpenShop = { catSlug, dealsOnly ->
                                if (catSlug == null && !dealsOnly) {
                                    navController.navigate(ShopTabRoute)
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
                            onToggleWishlist = { product -> viewModel.toggleWishlist(product) },
                            onOpenOurStory = { navController.navigate(OurStoryRoute) },
                            onOpenFarmerStories = { navController.navigate(FarmerStoriesRoute) },
                            onOpenAiAssistant = { switchTab(AiAssistantRoute) },
                            onSelectLanguage = { code -> viewModel.setLanguage(code, markSelectedOnLaunch = true) },
                            onDismissLanguageOnboarding = { viewModel.markLanguageOnboardingDone() }
                        )
                    }

                    composable<CategoriesTabRoute> {
                        CategoriesScreen(
                            onSelectCategory = { slug ->
                                navController.navigate(ShopFilteredRoute(categorySlug = slug))
                            },
                            onOpenHeritage = { navController.navigate(HeritageRoute) }
                        )
                    }

                    composable<AiAssistantRoute> {
                        AiAssistantScreen(
                            storeState = storeState,
                            nestiState = nestiState,
                            onStartChat = { name, email, phone, consent ->
                                viewModel.startNestiChat(name, email, phone, consent)
                            },
                            onSendMessage = { text -> viewModel.sendNestiMessage(text) },
                            onRetryLastMessage = { viewModel.retryLastNestiMessage() },
                            onChangeLanguage = { code -> viewModel.setNestiLanguage(code) },
                            onResetChat = { viewModel.resetNestiChat() },
                            onOpenSearch = { query -> navController.navigate(SearchRoute(initialQuery = query)) },
                            onOpenProduct = { slug -> navController.navigate(ProductDetailRoute(slug)) },
                            onOpenRecipes = { navController.navigate(RecipesRoute) },
                            onAddVerifiedProductToCart = { product -> viewModel.addToCart(product) },
                            modifier = Modifier.statusBarsPadding()
                        )
                    }

                    composable<CartTabRoute> {
                        CartCheckoutScreen(
                            storeState = storeState,
                            showBackButton = false,
                            onBack = { switchTab(HomeRoute) },
                            onExploreShop = { navController.navigate(ShopTabRoute) },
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

                    composable<ShopTabRoute> {
                        ShopScreen(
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
                            onExploreShop = { navController.navigate(ShopTabRoute) },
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
                            onOpenWishlist = { navController.navigate(WishlistRoute) },
                            onSelectLanguage = { code -> viewModel.setLanguage(code, markSelectedOnLaunch = true) },
                            onUpdateNotifications = { prefs -> viewModel.updateNotificationPreferences(prefs) },
                            onRequestPushRegistration = { viewModel.refreshAndRegisterFcmToken() },
                            onOpenOurStory = { navController.navigate(OurStoryRoute) },
                            onOpenFarmerStories = { navController.navigate(FarmerStoriesRoute) }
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
                            showBackButton = true,
                            onBack = { navController.popBackStack() },
                            onExploreShop = { navController.navigate(ShopTabRoute) },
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

                    composable<HeritageRoute> {
                        HeritageScreen(
                            onBack = { navController.popBackStack() },
                            onOpenCategory = { slug -> navController.navigate(ShopFilteredRoute(categorySlug = slug)) },
                            onOpenSearch = { q -> navController.navigate(SearchRoute(initialQuery = q)) }
                        )
                    }

                    composable<RecipesRoute> {
                        RecipesScreen(
                            storeState = storeState,
                            onOpenRecipe = { /* Opens inline inside RecipesScreen */ },
                            onToggleSaveRecipe = { slug, title -> viewModel.toggleSavedRecipe(slug, title) }
                        )
                    }

                    composable<OurStoryRoute> {
                        OurStoryScreen(
                            onBack = { navController.popBackStack() },
                            onOpenCategory = { slug -> navController.navigate(ShopFilteredRoute(categorySlug = slug)) },
                            onOpenFarmerStories = { navController.navigate(FarmerStoriesRoute) },
                            onOpenHeritage = { navController.navigate(HeritageRoute) }
                        )
                    }

                    composable<FarmerStoriesRoute> {
                        FarmerStoriesScreen(
                            farmersState = farmersState,
                            onLoadFarmers = { force -> viewModel.loadFarmers(force) },
                            onBack = { navController.popBackStack() },
                            onOpenCategory = { slug -> navController.navigate(ShopFilteredRoute(categorySlug = slug)) }
                        )
                    }
                }
            }

            // Floating Glassmorphic 5-Tab Bottom Navigation
            if (isBottomNavVisible) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                        .testTag("floating_bottom_nav_bar")
                ) {
                    GlassFloatingBar(
                        shape = RoundedCornerShape(28.dp),
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            floatingTabs.forEach { tab ->
                                val selected = when (tab.route) {
                                    is HomeRoute -> currentDest?.hasRoute<HomeRoute>() == true
                                    is CategoriesTabRoute -> currentDest?.hasRoute<CategoriesTabRoute>() == true
                                    is AiAssistantRoute -> currentDest?.hasRoute<AiAssistantRoute>() == true
                                    is CartTabRoute -> currentDest?.hasRoute<CartTabRoute>() == true
                                    is AccountRoute -> currentDest?.hasRoute<AccountRoute>() == true
                                    else -> false
                                }
                                FloatingBottomNavItem(
                                    tab = tab,
                                    selected = selected,
                                    onClick = { switchTab(tab.route) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FloatingBottomNavItem(
    tab: FloatingNavTab,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp),
        modifier = modifier
            .clip(RoundedCornerShape(22.dp))
            .background(if (selected) SoftSage.copy(alpha = 0.85f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 7.dp, horizontal = 4.dp)
            .testTag(tab.testTag)
    ) {
        BadgedBox(
            badge = {
                if (tab.badgeCount > 0) {
                    Badge(
                        containerColor = HarvestGold,
                        contentColor = DeepForest
                    ) {
                        Text(
                            text = if (tab.badgeCount > 99) "99+" else tab.badgeCount.toString(),
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 9.sp
                        )
                    }
                }
            }
        ) {
            Icon(
                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                contentDescription = tab.label,
                tint = if (selected) DeepForest else MutedSageText,
                modifier = Modifier.size(21.dp)
            )
        }
        Text(
            text = tab.label,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) DeepForest else MutedSageText,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
