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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Spa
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
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.ProductCard
import com.aaharnest.app.ui.components.SectionHeader
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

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
    modifier: Modifier = Modifier
) {
    val coreCategories = remember { CatalogData.coreCategories }
    val todaysDeals = remember { CatalogData.todaysDeals() }
    val comboPacks = remember { CatalogData.combos }
    val bestSellers = remember { CatalogData.bestSellers() }
    val popularProducts = remember { CatalogData.popularProducts().take(6) }
    val odishaStaples = remember { CatalogData.featuredOdishaStaples() }

    val cartQtyBySlug = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("home_screen"),
        contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(22.dp)
    ) {
        // 1. Clean Search Bar Shortcut
        item {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = PureWhite,
                border = BorderStroke(1.dp, WarmBorder),
                shadowElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(48.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable(onClick = onOpenSearch)
                    .testTag("home_search_bar")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = MutedSageText,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = "Search millets, dals, oils, spices...",
                        fontSize = 14.sp,
                        color = MutedSageText,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }

        // 2. Editorial Hero Banner (real AaharNest pantry bowls photo — zero produce)
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = DeepForest),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .height(236.dp)
                    .testTag("home_hero_banner")
            ) {
                Box(modifier = Modifier.fillMaxSize()) {
                    AssetImage(
                        uri = "file:///android_asset/m/hero-960.webp",
                        contentDescription = "AaharNest traditional grains, dals and spices",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    0.0f to DeepForest.copy(alpha = 0.94f),
                                    0.62f to DeepForest.copy(alpha = 0.78f),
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
                        Column(modifier = Modifier.fillMaxWidth(0.84f)) {
                            Surface(
                                color = SoftSage.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(99.dp),
                                border = BorderStroke(1.dp, SoftSage.copy(alpha = 0.35f))
                            ) {
                                Text(
                                    text = "FROM ODISHA'S KITCHENS",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.sp,
                                    color = SoftSage,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Know your food.\nChoose with confidence.",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 24.sp,
                                lineHeight = 29.sp,
                                color = PureWhite
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Unpolished millets, traditional dals, stone-ground flours, single-origin spices and wood-pressed oils.",
                                fontSize = 12.5.sp,
                                lineHeight = 17.sp,
                                color = PureWhite.copy(alpha = 0.86f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = { onOpenShop(null, false) },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = HarvestGold,
                                    contentColor = DeepForest
                                ),
                                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("hero_shop_now_button")
                            ) {
                                Text("Shop Now", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            }
                            OutlinedButton(
                                onClick = onOpenComboBuilder,
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, PureWhite.copy(alpha = 0.55f)),
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = PureWhite),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(40.dp)
                                    .testTag("hero_build_box_button")
                            ) {
                                Text("Build Your Box", fontWeight = FontWeight.SemiBold, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }
        }

        // 3. Shop by Category (Strictly 6 core categories)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                SectionHeader(
                    title = "Shop by Category",
                    subtitle = "Traditional pantry staples across six categories",
                    actionLabel = "View all",
                    onActionClick = { onOpenShop(null, false) }
                )
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    items(coreCategories, key = { it.slug }) { category ->
                        HomeCategoryTile(
                            category = category,
                            onClick = { onOpenShop(category.slug, false) }
                        )
                    }
                }
            }
        }

        // 4. Today's Deals Horizontal Carousel
        if (todaysDeals.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Today's Deals",
                        subtitle = "Limited-time savings on everyday staples",
                        actionLabel = "All deals",
                        onActionClick = { onOpenShop(null, true) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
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
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // 5. Combo Packs Showcase
        if (comboPacks.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Combo Packs",
                        subtitle = "Curated pantry bundles with extra savings",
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

        // 6. Build Your Own Box Promotional Banner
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

        // 7. Best Sellers Carousel
        if (bestSellers.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    SectionHeader(
                        title = "Best Sellers",
                        subtitle = "Most reordered staples across Indian households",
                        actionLabel = "Shop all",
                        onActionClick = { onOpenShop(null, false) }
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(bestSellers, key = { it.slug }) { product ->
                            ProductCard(
                                product = product,
                                isWished = product.slug in storeState.wishlistSlugs,
                                cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                                onClick = { onOpenProduct(product.slug) },
                                onAddToCart = { onAddToCart(product) },
                                onDecrementCart = { onDecrementCart(product) },
                                onToggleWishlist = { onToggleWishlist(product) },
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // 8. Popular Products 2-Column Grid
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

        // 9. Featured Odisha Staples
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
                                modifier = Modifier.width(172.dp)
                            )
                        }
                    }
                }
            }
        }

        // 10. Clean Trust Ribbon
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = PureWhite),
                border = BorderStroke(1.dp, WarmBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 14.dp, horizontal = 10.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TrustBadgeItem(
                        icon = Icons.Filled.Spa,
                        title = "Honest Sourcing",
                        subtitle = "Odisha belts",
                        modifier = Modifier.weight(1f)
                    )
                    TrustBadgeItem(
                        icon = Icons.Filled.LocalShipping,
                        title = "Free Delivery",
                        subtitle = "Orders ₹499+",
                        modifier = Modifier.weight(1f)
                    )
                    TrustBadgeItem(
                        icon = Icons.Filled.VerifiedUser,
                        title = "Trusted Checkout",
                        subtitle = "COD & UPI",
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
            .width(86.dp)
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
        Text(
            text = category.name,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            color = CharcoalText,
            textAlign = TextAlign.Center,
            maxLines = 2,
            lineHeight = 15.sp,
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
