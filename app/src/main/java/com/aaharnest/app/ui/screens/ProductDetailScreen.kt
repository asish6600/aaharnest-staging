package com.aaharnest.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.PackVariant
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.ProductCard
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
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProductDetailScreen(
    slug: String,
    storeState: PersistedStoreState,
    onBack: () -> Unit,
    onRecordViewed: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenProduct: (String) -> Unit,
    onAddToCart: (Product, PackVariant?, Int) -> Unit,
    onDecrementCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    onSubmitReview: (String, Int, String) -> Unit
) {
    val product = remember(slug) { CatalogData.productBySlug(slug) }

    LaunchedEffect(slug) {
        if (product != null) onRecordViewed(slug)
    }

    if (product == null) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(WarmCream),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text("Product not found", fontFamily = PlayfairDisplay, fontSize = 22.sp, color = CharcoalText)
                Spacer(Modifier.height(12.dp))
                Button(onClick = onBack, colors = ButtonDefaults.buttonColors(containerColor = DeepForest)) {
                    Text("Back to Shop")
                }
            }
        }
        return
    }

    var selectedVariant by remember(slug) { mutableStateOf(product.variants.firstOrNull()) }
    var qty by remember(slug) { mutableIntStateOf(1) }
    val activePrice = selectedVariant?.price ?: product.effectivePrice
    val activeMrp = selectedVariant?.mrp ?: product.mrp
    val activePack = selectedVariant?.packSize ?: product.packSize
    val activeSavings = (activeMrp - activePrice).coerceAtLeast(0)
    val activeDiscount = if (activeMrp > activePrice && activeMrp > 0) {
        ((activeMrp - activePrice) * 100.0 / activeMrp).roundToInt()
    } else 0
    val isWished = product.slug in storeState.wishlistSlugs

    val relatedProducts = remember(product.slug) {
        CatalogData.relatedProducts(product).filter { it.category in CatalogData.coreCategorySlugs }
    }
    val productReviews = remember(storeState.reviews, product.slug) {
        storeState.reviews.filter { it.productSlug == product.slug }
    }
    val cartQtyBySlug = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    var reviewRating by remember { mutableIntStateOf(5) }
    var reviewText by remember { mutableStateOf("") }

    Scaffold(
        containerColor = WarmCream,
        bottomBar = {
            // Sticky Quantity + Add to Cart Footer
            Surface(
                color = PureWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, WarmBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = WarmCream,
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { if (qty > 1) qty-- },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("pdp_qty_minus")
                            ) {
                                Icon(Icons.Filled.Remove, contentDescription = "Decrease quantity", tint = DeepForest, modifier = Modifier.size(18.dp))
                            }
                            Text(
                                text = qty.toString(),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = CharcoalText,
                                modifier = Modifier.padding(horizontal = 6.dp)
                            )
                            IconButton(
                                onClick = { qty++ },
                                modifier = Modifier
                                    .size(44.dp)
                                    .testTag("pdp_qty_plus")
                            ) {
                                Icon(Icons.Filled.Add, contentDescription = "Increase quantity", tint = DeepForest, modifier = Modifier.size(18.dp))
                            }
                        }
                    }

                    Button(
                        onClick = { onAddToCart(product, selectedVariant, qty) },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("pdp_add_to_cart")
                    ) {
                        Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "Add to Cart · ${formatInr(activePrice * qty)}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.5.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = innerPadding.calculateBottomPadding())
                .testTag("product_detail_screen"),
            contentPadding = PaddingValues(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Uncropped fitCenter Product Hero Packaging Gallery
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(PureWhite)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(top = 56.dp, bottom = 16.dp, start = 20.dp, end = 20.dp)
                            .aspectRatio(1.08f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(WarmCream)
                    ) {
                        AssetImage(
                            uri = product.imageUri,
                            contentDescription = product.name,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(18.dp)
                        )
                        if (activeDiscount > 0) {
                            Surface(
                                color = HarvestGold,
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "Save ${formatInr(activeSavings)} ($activeDiscount% OFF)",
                                    color = DeepForest,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    // Top Navigation Overlay
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pdp_back_button")
                        ) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepForest)
                        }
                        IconButton(
                            onClick = { onToggleWishlist(product) },
                            modifier = Modifier
                                .size(48.dp)
                                .testTag("pdp_wishlist_button")
                        ) {
                            Icon(
                                imageVector = if (isWished) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = if (isWished) "Remove from wishlist" else "Save to wishlist",
                                tint = DeepForest
                            )
                        }
                    }
                }
            }

            // Title, Price & Pack-Size Selector Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        val categoryLabel = CatalogData.coreCategoryLabel(product.category)
                        Surface(
                            color = SageSurface,
                            shape = RoundedCornerShape(6.dp),
                            modifier = Modifier.clickable { onOpenCategory(product.category) }
                        ) {
                            Text(
                                text = categoryLabel.uppercase(),
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp,
                                color = DeepForest,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }

                        Spacer(Modifier.height(8.dp))

                        Text(
                            text = product.name,
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 25.sp,
                            lineHeight = 30.sp,
                            color = CharcoalText
                        )

                        if (product.odiaName.isNotBlank()) {
                            Text(
                                text = "Local name: ${product.odiaName}",
                                fontSize = 13.5.sp,
                                color = PrimaryGreen,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(top = 3.dp)
                            )
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = formatInr(activePrice),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 26.sp,
                                color = DeepForest
                            )
                            if (activeMrp > activePrice) {
                                Text(
                                    text = "MRP ${formatInr(activeMrp)}",
                                    fontSize = 14.sp,
                                    color = MutedSageText,
                                    textDecoration = TextDecoration.LineThrough
                                )
                            }
                        }
                        Text(
                            text = "Inclusive of all taxes · Pack size: $activePack",
                            fontSize = 12.sp,
                            color = MutedSageText,
                            modifier = Modifier.padding(top = 2.dp)
                        )

                        // Pack-size selector when multiple verified pack variants exist
                        if (product.variants.size > 1) {
                            Spacer(Modifier.height(16.dp))
                            Text(
                                text = "Select Pack Size",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = CharcoalText
                            )
                            Spacer(Modifier.height(8.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                product.variants.forEach { variant ->
                                    val selected = selectedVariant?.slug == variant.slug
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = if (selected) SageSurface else PureWhite,
                                        border = BorderStroke(
                                            width = if (selected) 1.5.dp else 1.dp,
                                            color = if (selected) DeepForest else WarmBorder
                                        ),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable {
                                                selectedVariant = variant
                                                qty = 1
                                            }
                                            .testTag("pack_option_${variant.slug}")
                                    ) {
                                        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)) {
                                            Text(
                                                text = variant.packSize,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = CharcoalText
                                            )
                                            Text(
                                                text = formatInr(variant.price),
                                                fontWeight = FontWeight.SemiBold,
                                                fontSize = 12.sp,
                                                color = DeepForest
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Combo Box Contents (if combo)
            if (product.isCombo && product.netQuantity.isNotBlank()) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = "Included in this Combo Pack",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = CharcoalText
                            )
                            Spacer(Modifier.height(8.dp))
                            product.netQuantity.split(", ").forEach { itemName ->
                                Text(
                                    text = "• $itemName",
                                    fontSize = 13.5.sp,
                                    color = CharcoalText,
                                    modifier = Modifier.padding(vertical = 2.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Structured Specification Grid: Ingredients, Origin Belt, Pack Size, Storage, Shelf Life
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(
                            text = "Product Specifications",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = CharcoalText
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpecTile(
                                icon = Icons.Filled.LocationOn,
                                label = "Origin Belt",
                                value = product.originRegion ?: product.countryOfOrigin,
                                modifier = Modifier.weight(1f)
                            )
                            SpecTile(
                                icon = Icons.Filled.Inventory2,
                                label = "Pack Size",
                                value = activePack,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SpecTile(
                                icon = Icons.Filled.AccessTime,
                                label = "Shelf Life",
                                value = product.shelfLife,
                                modifier = Modifier.weight(1f)
                            )
                            SpecTile(
                                icon = Icons.Filled.Kitchen,
                                label = "Storage",
                                value = product.storage,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        SpecTile(
                            icon = Icons.Filled.Spa,
                            label = "Ingredients",
                            value = product.ingredients,
                            modifier = Modifier.fillMaxWidth()
                        )

                        if (product.description.isNotBlank()) {
                            HorizontalDivider(color = WarmBorder)
                            Text(
                                text = "About this staple",
                                fontWeight = FontWeight.Bold,
                                fontSize = 14.sp,
                                color = CharcoalText
                            )
                            Text(
                                text = product.description,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = MutedSageText
                            )
                        }
                    }
                }
            }

            // Nutrition (when verified in catalog)
            if (product.nutrition.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = PureWhite),
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Nutrition Overview",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = CharcoalText
                            )
                            product.nutrition.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { entry ->
                                        Surface(
                                            color = WarmCream,
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Text(entry.label, fontSize = 11.5.sp, color = MutedSageText)
                                                Text(entry.value, fontSize = 14.5.sp, fontWeight = FontWeight.Bold, color = DeepForest)
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            }

            // Customer Reviews
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "Customer Reviews (${productReviews.size})",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = CharcoalText
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                            (1..5).forEach { star ->
                                IconButton(
                                    onClick = { reviewRating = star },
                                    modifier = Modifier.size(38.dp)
                                ) {
                                    Icon(
                                        imageVector = if (star <= reviewRating) Icons.Filled.Star else Icons.Outlined.StarOutline,
                                        contentDescription = "Rate $star stars",
                                        tint = HarvestGold
                                    )
                                }
                            }
                        }
                        OutlinedTextField(
                            value = reviewText,
                            onValueChange = { reviewText = it },
                            placeholder = { Text("Share your feedback on this product...", fontSize = 13.sp) },
                            minLines = 2,
                            maxLines = 4,
                            shape = RoundedCornerShape(12.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = DeepForest,
                                unfocusedBorderColor = WarmBorder
                            ),
                            modifier = Modifier.fillMaxWidth()
                        )
                        Button(
                            onClick = {
                                if (reviewText.isNotBlank()) {
                                    onSubmitReview(product.slug, reviewRating, reviewText)
                                    reviewText = ""
                                }
                            },
                            enabled = reviewText.isNotBlank(),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                        ) {
                            Text("Submit Review", fontWeight = FontWeight.SemiBold)
                        }

                        productReviews.forEach { rev ->
                            HorizontalDivider(color = WarmBorder)
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(rev.authorName, fontWeight = FontWeight.Bold, fontSize = 13.5.sp, color = CharcoalText)
                                    Text(rev.createdAt, fontSize = 11.5.sp, color = MutedSageText)
                                }
                                Row {
                                    repeat(rev.rating) {
                                        Icon(Icons.Filled.Star, contentDescription = null, tint = HarvestGold, modifier = Modifier.size(14.dp))
                                    }
                                }
                                Text(rev.comment, fontSize = 13.sp, color = CharcoalText)
                            }
                        }
                    }
                }
            }

            // Related Staples
            if (relatedProducts.isNotEmpty()) {
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "You May Also Like",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CharcoalText,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(relatedProducts, key = { it.slug }) { rp ->
                                ProductCard(
                                    product = rp,
                                    isWished = rp.slug in storeState.wishlistSlugs,
                                    cartQuantity = cartQtyBySlug[rp.slug] ?: 0,
                                    onClick = { onOpenProduct(rp.slug) },
                                    onAddToCart = { onAddToCart(rp, null, 1) },
                                    onDecrementCart = { onDecrementCart(rp) },
                                    onToggleWishlist = { onToggleWishlist(rp) },
                                    modifier = Modifier.width(168.dp)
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
private fun SpecTile(
    icon: ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SageSurface,
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, SoftSage),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Top
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = DeepForest,
                modifier = Modifier.size(18.dp)
            )
            Column {
                Text(label, fontSize = 11.sp, color = MutedSageText, fontWeight = FontWeight.Medium)
                Spacer(Modifier.height(2.dp))
                Text(value, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = CharcoalText, lineHeight = 17.sp)
            }
        }
    }
}
