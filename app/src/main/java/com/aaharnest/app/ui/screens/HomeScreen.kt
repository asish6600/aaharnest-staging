package com.aaharnest.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Category
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.localization.AppLanguage
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.ProductCard
import com.aaharnest.app.ui.components.SectionHeader
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassSurface
import com.aaharnest.app.ui.theme.GlassVariant
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Language
import kotlinx.coroutines.delay

private data class HeroSlideSpec(
    val badge: String,
    val title: String,
    val subtitle: String,
    val imageUri: String,
    val primaryCta: String,
    val targetCategorySlug: String? = null
)

@Composable
fun HomeScreen(
    storeState: PersistedStoreState,
    onOpenSearch: () -> Unit,
    onOpenShop: (categorySlug: String?, onlyDeals: Boolean) -> Unit,
    onOpenProduct: (String) -> Unit,
    onOpenComboBuilder: () -> Unit,
    onAddToCart: (Product) -> Unit,
    onDecrementCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    onOpenOurStory: () -> Unit = {},
    onOpenFarmerStories: () -> Unit = {},
    onOpenAiAssistant: () -> Unit = {},
    onSelectLanguage: (String) -> Unit = {},
    onDismissLanguageOnboarding: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val allCategories = remember { CatalogData.categories }
    val todaysDeals = remember { CatalogData.todaysDeals() }
    val comboPacks = remember { CatalogData.combos }
    val topSellers = remember { CatalogData.bestSellers() }
    val popularProducts = remember { CatalogData.popularProducts().take(6) }
    val odishaStaples = remember { CatalogData.featuredOdishaStaples() }

    val heroSlides = remember {
        listOf(
            HeroSlideSpec(
                badge = "AAHARNEST LAUNCH OFFER · FLAT 20% OFF",
                title = "Celebrate Tradition,\nChoose Health",
                subtitle = "Wholesome millets, dals, spices and cold-pressed oils delivered across India.",
                imageUri = "file:///android_asset/m/hero-960.webp",
                primaryCta = "Shop the 20% Offer"
            ),
            HeroSlideSpec(
                badge = "FROM ODISHA'S KITCHENS",
                title = "Know your food.\nChoose with confidence.",
                subtitle = "Honest sourcing, transparent ingredients and traditional pantry staples.",
                imageUri = "file:///android_asset/m/b_konark-1080.webp",
                primaryCta = "Browse the full Shop"
            ),
            HeroSlideSpec(
                badge = "MILLETS & WHOLEGRAINS",
                title = "Ancient Grains,\nEveryday Goodness",
                subtitle = "Mandia, foxtail, little, kodo, bajra and jowar — stone-milled and whole.",
                imageUri = "file:///android_asset/m/b_millets-1080.webp",
                primaryCta = "Explore Millets",
                targetCategorySlug = "organic-millets-grains"
            ),
            HeroSlideSpec(
                badge = "SPICES & COLD-PRESSED OILS",
                title = "Kandhamal Haldi.\nKachi Ghani Oil.",
                subtitle = "Single-origin spices and wood-pressed oils packed to preserve natural aroma.",
                imageUri = "file:///android_asset/m/b_oils-1080.webp",
                primaryCta = "Explore Oils",
                targetCategorySlug = "cold-pressed-oils"
            )
        )
    }

    val pagerState = rememberPagerState(pageCount = { heroSlides.size })
    LaunchedEffect(pagerState) {
        while (true) {
            delay(5000)
            val next = (pagerState.currentPage + 1) % heroSlides.size
            pagerState.animateScrollToPage(next)
        }
    }

    val cartQtyBySlug = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("home_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        if (!storeState.languageSelectedOnLaunch) {
            item {
                GlassSurface(
                    variant = GlassVariant.GoldTint,
                    shape = RoundedCornerShape(18.dp),
                    enableFrostLayer = true,
                    contentPadding = PaddingValues(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("home_language_onboarding_banner")
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Language,
                                    contentDescription = null,
                                    tint = DeepForest,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = strings["onboarding.chooseLangTitle"],
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 14.sp,
                                    color = DeepForest
                                )
                            }
                            Surface(
                                color = PureWhite.copy(alpha = 0.7f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .clickable(onClick = onDismissLanguageOnboarding)
                                    .testTag("dismiss_lang_onboarding")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Close,
                                        contentDescription = strings["ai.cancel"],
                                        tint = DeepForest,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(AppLanguage.entries) { lang ->
                                val selected = lang.code == AppLanguage.normalizeCode(storeState.languageCode)
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (selected) DeepForest else PureWhite,
                                    border = BorderStroke(1.dp, if (selected) DeepForest else WarmBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { onSelectLanguage(lang.code) }
                                        .testTag("onboarding_lang_${lang.code}")
                                ) {
                                    Text(
                                        text = lang.nativeLabel,
                                        color = if (selected) PureWhite else DeepForest,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 1. Glassmorphic Search Bar matching web header search placeholder
        item {
            GlassSurface(
                variant = GlassVariant.Light,
                shape = RoundedCornerShape(99.dp),
                elevation = 4.dp,
                enableFrostLayer = true,
                onClick = onOpenSearch,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(50.dp)
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(start = 14.dp, end = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = strings["header.search"],
                        tint = MutedSageText,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = strings["header.searchPlaceholder"],
                        fontSize = 13.sp,
                        color = MutedSageText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Surface(
                        color = DeepForest,
                        shape = RoundedCornerShape(99.dp)
                    ) {
                        Text(
                            text = strings["header.search"],
                            color = PureWhite,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }

        // 2. Horizontal Categories Section using all 15 real categories from the web app
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = strings["home.shopByCategory"],
                    subtitle = strings["home.pantry"],
                    actionLabel = strings["common.viewAll"],
                    onActionClick = { onOpenShop(null, false) }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.testTag("home_category_strip")
                ) {
                    items(allCategories, key = { it.slug }) { category ->
                        HomeCategoryTile(
                            category = category,
                            onClick = { onOpenShop(category.slug, false) }
                        )
                    }
                }
            }
        }

        // 3. Hero Carousel matching web slides and real AaharNest assets
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalPager(
                    state = pagerState,
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    pageSpacing = 12.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(236.dp)
                        .testTag("home_hero_banner")
                ) { page ->
                    val slide = heroSlides[page]
                    Card(
                        shape = RoundedCornerShape(20.dp),
                        colors = CardDefaults.cardColors(containerColor = DeepForest),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            AssetImage(
                                uri = slide.imageUri,
                                contentDescription = slide.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            0.0f to DeepForest.copy(alpha = 0.94f),
                                            0.64f to DeepForest.copy(alpha = 0.78f),
                                            1.0f to DeepForest.copy(alpha = 0.28f)
                                        )
                                    )
                            )
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.fillMaxWidth(0.86f)) {
                                    Surface(
                                        color = SoftSage.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(99.dp),
                                        border = BorderStroke(1.dp, SoftSage.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = slide.badge,
                                            fontSize = 9.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 0.8.sp,
                                            color = SoftSage,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = slide.title,
                                        fontFamily = PlayfairDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 23.sp,
                                        lineHeight = 28.sp,
                                        color = PureWhite
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = slide.subtitle,
                                        fontSize = 12.5.sp,
                                        lineHeight = 17.sp,
                                        color = PureWhite.copy(alpha = 0.86f),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Button(
                                        onClick = { onOpenShop(slide.targetCategorySlug, false) },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = HarvestGold,
                                            contentColor = DeepForest
                                        ),
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("hero_shop_now_button")
                                    ) {
                                        Text(slide.primaryCta, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                                    }
                                    OutlinedButton(
                                        onClick = onOpenComboBuilder,
                                        shape = RoundedCornerShape(10.dp),
                                        border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.55f)),
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                        modifier = Modifier
                                            .height(40.dp)
                                            .testTag("hero_build_box_button")
                                    ) {
                                        Text("Build Your Box", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    repeat(heroSlides.size) { index ->
                        val active = pagerState.currentPage == index
                        Box(
                            modifier = Modifier
                                .padding(horizontal = 3.dp)
                                .height(6.dp)
                                .width(if (active) 18.dp else 6.dp)
                                .clip(CircleShape)
                                .background(if (active) DeepForest else WarmBorder)
                        )
                    }
                }
            }
        }

        // 4. Today's Deals Section
        if (todaysDeals.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = strings["nav.deals"],
                        subtitle = strings["home.dealsSub"],
                        actionLabel = strings["home.seeAllDeals"],
                        onActionClick = { onOpenShop(null, true) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.testTag("home_todays_deals")
                    ) {
                        items(todaysDeals, key = { it.slug }) { product ->
                            ProductCard(
                                product = product,
                                isWished = product.slug in storeState.wishlistSlugs,
                                cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                                onClick = { onOpenProduct(product.slug) },
                                onAddToCart = { onAddToCart(product) },
                                onDecrementCart = { onDecrementCart(product) },
                                onToggleWishlist = { onToggleWishlist(product) },
                                isDealPricePulse = true,
                                enableAddToCartShine = true,
                                modifier = Modifier.width(176.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Our Top Selling Products (mirror shine on Add to Cart on Home)
        if (topSellers.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Our Top Selling Products",
                        subtitle = "Staples our customers reorder most this month",
                        actionLabel = "See all",
                        onActionClick = { onOpenShop(null, false) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(topSellers, key = { it.slug }) { product ->
                            ProductCard(
                                product = product,
                                isWished = product.slug in storeState.wishlistSlugs,
                                cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                                onClick = { onOpenProduct(product.slug) },
                                onAddToCart = { onAddToCart(product) },
                                onDecrementCart = { onDecrementCart(product) },
                                onToggleWishlist = { onToggleWishlist(product) },
                                enableAddToCartShine = true,
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // 6. Combo Boxes Showcase
        if (comboPacks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Combo Boxes",
                        subtitle = "Curated bundles that save more than buying separately",
                        actionLabel = "See all",
                        onActionClick = { onOpenShop("combos", false) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(comboPacks, key = { it.slug }) { combo ->
                            ComboShowcaseCard(
                                combo = combo,
                                cartQuantity = cartQtyBySlug[combo.slug] ?: 0,
                                onClick = { onOpenProduct(combo.slug) },
                                onAddToCart = { onAddToCart(combo) }
                            )
                        }
                    }
                }
            }
        }

        // 7. Build Your Own Box Promotional Banner
        item {
            Card(
                onClick = onOpenComboBuilder,
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = DeepForest),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .testTag("home_build_box_banner")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Surface(
                            color = HarvestGold,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "BUILD YOUR OWN BOX",
                                color = DeepForest,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = "Mix & Save on Pantry Essentials",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = PureWhite
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "• 5% off with 3 eligible items\n• 10% off with 5 or more eligible items",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = SoftSage,
                            fontWeight = FontWeight.Medium
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Eligible across Millets, Dals, Flours & Spices",
                            fontSize = 11.5.sp,
                            color = PureWhite.copy(alpha = 0.72f)
                        )
                        Spacer(Modifier.height(12.dp))
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = "Start Building",
                                fontSize = 13.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = HarvestGold
                            )
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = HarvestGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Surface(
                        color = PrimaryGreen,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Filled.Inventory2,
                                contentDescription = null,
                                tint = HarvestGold,
                                modifier = Modifier.size(30.dp)
                            )
                        }
                    }
                }
            }
        }

        // 8. Popular Products 2-Column Grid (mirror shine on Add to Cart on Home)
        if (popularProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Popular Products",
                        subtitle = "Everyday cooking essentials at honest prices",
                        actionLabel = "Browse",
                        onActionClick = { onOpenShop(null, false) }
                    )
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        popularProducts.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                pair.forEach { product ->
                                    ProductCard(
                                        product = product,
                                        isWished = product.slug in storeState.wishlistSlugs,
                                        cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                                        onClick = { onOpenProduct(product.slug) },
                                        onAddToCart = { onAddToCart(product) },
                                        onDecrementCart = { onDecrementCart(product) },
                                        onToggleWishlist = { onToggleWishlist(product) },
                                        enableAddToCartShine = true,
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }
        }

        // 9. Featured Odisha Staples (mirror shine on Add to Cart on Home)
        if (odishaStaples.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Featured Odisha Staples",
                        subtitle = "Single-origin grains, spices and wood-pressed oils",
                        actionLabel = "Explore",
                        onActionClick = { onOpenShop(null, false) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(odishaStaples, key = { it.slug }) { product ->
                            ProductCard(
                                product = product,
                                isWished = product.slug in storeState.wishlistSlugs,
                                cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                                onClick = { onOpenProduct(product.slug) },
                                onAddToCart = { onAddToCart(product) },
                                onDecrementCart = { onDecrementCart(product) },
                                onToggleWishlist = { onToggleWishlist(product) },
                                enableAddToCartShine = true,
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // 10. Kataka to California Story + Farmer Stories Glass Cards
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.padding(horizontal = 16.dp)
            ) {
                GlassSurface(
                    variant = GlassVariant.Forest,
                    shape = RoundedCornerShape(20.dp),
                    elevation = 6.dp,
                    enableFrostLayer = true,
                    contentPadding = PaddingValues(18.dp),
                    onClick = onOpenOurStory,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_our_story_card")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text(
                                text = strings["story.headline"],
                                color = HarvestGold,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 0.8.sp
                            )
                            Text(
                                text = strings["story.tagline"],
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = PureWhite
                            )
                            Text(
                                text = strings["story.openAction"],
                                color = SoftSage,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            tint = HarvestGold
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    GlassSurface(
                        variant = GlassVariant.GoldTint,
                        shape = RoundedCornerShape(16.dp),
                        enableFrostLayer = true,
                        contentPadding = PaddingValues(14.dp),
                        onClick = onOpenFarmerStories,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_farmer_stories_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings["farmers.navTitle"],
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = DeepForest
                            )
                            Text(
                                text = strings["home.odishaEyebrow"],
                                fontSize = 11.5.sp,
                                color = CharcoalText.copy(alpha = 0.78f)
                            )
                        }
                    }
                    GlassSurface(
                        variant = GlassVariant.Subtle,
                        shape = RoundedCornerShape(16.dp),
                        enableFrostLayer = true,
                        contentPadding = PaddingValues(14.dp),
                        onClick = onOpenAiAssistant,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_nesti_card")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = strings["nav.ai"],
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = DeepForest
                            )
                            Text(
                                text = strings["chat.open"],
                                fontSize = 11.5.sp,
                                color = CharcoalText.copy(alpha = 0.78f)
                            )
                        }
                    }
                }
            }
        }

        // 11. Glassmorphic Trust Bar matching the web app
        item {
            GlassSurface(
                variant = GlassVariant.Light,
                shape = RoundedCornerShape(18.dp),
                elevation = 4.dp,
                enableFrostLayer = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 8.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TrustBadgeItem(
                        icon = Icons.Filled.Agriculture,
                        title = strings["nav.farmers"],
                        subtitle = strings["home.odishaEyebrow"],
                        modifier = Modifier.weight(1f)
                    )
                    TrustBadgeItem(
                        icon = Icons.Filled.VerifiedUser,
                        title = strings["common.pureGenuine"],
                        subtitle = strings["common.madeInIndia"],
                        modifier = Modifier.weight(1f)
                    )
                    TrustBadgeItem(
                        icon = Icons.Filled.LocalShipping,
                        title = strings["util.freeShipping"],
                        subtitle = strings["home.trustShipping"],
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeCategoryTile(
    category: Category,
    onClick: () -> Unit
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(88.dp)
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("home_category_${category.slug}")
    ) {
        Surface(
            shape = RoundedCornerShape(16.dp),
            color = PureWhite,
            border = BorderStroke(1.dp, WarmBorder),
            shadowElevation = 1.dp,
            modifier = Modifier.size(76.dp)
        ) {
            AssetImage(
                uri = category.imageUri,
                contentDescription = category.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(4.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
        }
        Spacer(Modifier.height(7.dp))
        val strings = LocalAppStrings.current
        Text(
            text = strings.categoryTitle(category.slug, category.shortName),
            fontSize = 11.5.sp,
            fontWeight = FontWeight.SemiBold,
            color = CharcoalText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 14.5.sp,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ComboShowcaseCard(
    combo: Product,
    cartQuantity: Int,
    onClick: () -> Unit,
    onAddToCart: () -> Unit
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, WarmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = Modifier
            .width(278.dp)
            .testTag("home_combo_${combo.slug}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(92.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(WarmCream)
            ) {
                AssetImage(
                    uri = combo.imageUri,
                    contentDescription = combo.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(6.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                if (combo.savingsAmount > 0) {
                    Surface(
                        color = HarvestGold,
                        shape = RoundedCornerShape(5.dp)
                    ) {
                        Text(
                            text = "Save ${formatInr(combo.savingsAmount)}",
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = DeepForest,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                }
                Text(
                    text = combo.name,
                    fontWeight = FontWeight.Bold,
                    fontSize = 14.sp,
                    color = CharcoalText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = combo.packSize,
                    fontSize = 11.5.sp,
                    color = MutedSageText
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = formatInr(combo.effectivePrice),
                        fontWeight = FontWeight.Bold,
                        fontSize = 16.sp,
                        color = DeepForest
                    )
                    Button(
                        onClick = onAddToCart,
                        shape = RoundedCornerShape(8.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (cartQuantity > 0) DeepForest else PrimaryGreen,
                            contentColor = PureWhite
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier.height(34.dp)
                    ) {
                        Text(
                            text = if (cartQuantity > 0) "Added ($cartQuantity)" else "Add",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TrustBadgeItem(
    icon: ImageVector,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier.padding(horizontal = 4.dp)
    ) {
        Surface(
            color = SageSurface,
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.size(36.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = DeepForest,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            fontSize = 11.5.sp,
            fontWeight = FontWeight.Bold,
            color = CharcoalText,
            textAlign = TextAlign.Center
        )
        Text(
            text = subtitle,
            fontSize = 10.5.sp,
            color = MutedSageText,
            textAlign = TextAlign.Center
        )
    }
}
