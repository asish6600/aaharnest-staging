package com.aaharnest.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DangerRed
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

@Composable
fun WishlistScreen(
    storeState: PersistedStoreState,
    onOpenProduct: (String) -> Unit,
    onExploreShop: () -> Unit,
    onMoveToCart: (Product) -> Unit,
    onMoveAllToCart: (List<Product>) -> Unit,
    onRemoveFromWishlist: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    val savedProducts = remember(storeState.wishlistSlugs) {
        storeState.wishlistSlugs.mapNotNull { CatalogData.productBySlug(it) }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("wishlist_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Wishlist",
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 24.sp,
                        color = CharcoalText
                    )
                    Text(
                        text = "${savedProducts.size} saved ${if (savedProducts.size == 1) "staple" else "staples"}",
                        fontSize = 13.sp,
                        color = MutedSageText
                    )
                }
                if (savedProducts.size > 1) {
                    OutlinedButton(
                        onClick = { onMoveAllToCart(savedProducts) },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DeepForest),
                        modifier = Modifier.testTag("wishlist_move_all_button")
                    ) {
                        Text("Move All to Cart", color = DeepForest, fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        if (savedProducts.isEmpty()) {
            item {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = PureWhite,
                    border = BorderStroke(1.dp, WarmBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .testTag("wishlist_empty_state")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = SageSurface,
                            modifier = Modifier.size(72.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Favorite,
                                    contentDescription = null,
                                    tint = DeepForest,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = "Your wishlist is empty",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = CharcoalText
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Save your favourite millets, dals, flours, spices and cold-pressed oils here for quick reordering.",
                            fontSize = 13.5.sp,
                            lineHeight = 19.sp,
                            color = MutedSageText,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(20.dp))
                        Button(
                            onClick = onExploreShop,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                            modifier = Modifier
                                .height(46.dp)
                                .testTag("wishlist_explore_button")
                        ) {
                            Text("Explore Pantry", fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 12.dp))
                        }
                    }
                }
            }
        } else {
            items(savedProducts, key = { it.slug }) { product ->
                Card(
                    onClick = { onOpenProduct(product.slug) },
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = PureWhite),
                    border = BorderStroke(1.dp, WarmBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("wishlist_item_${product.slug}")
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
                                uri = product.imageUri,
                                contentDescription = product.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(8.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = product.name,
                                        fontWeight = FontWeight.SemiBold,
                                        fontSize = 14.5.sp,
                                        color = CharcoalText,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = product.packSize,
                                        fontSize = 12.sp,
                                        color = MutedSageText,
                                        modifier = Modifier.padding(top = 2.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onRemoveFromWishlist(product) },
                                    modifier = Modifier
                                        .size(36.dp)
                                        .testTag("wishlist_remove_${product.slug}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove from wishlist",
                                        tint = DangerRed,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }

                            Spacer(Modifier.height(6.dp))

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = formatInr(product.effectivePrice),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 16.sp,
                                        color = DeepForest
                                    )
                                    if (product.mrp > product.effectivePrice) {
                                        Text(
                                            text = formatInr(product.mrp),
                                            fontSize = 11.5.sp,
                                            color = MutedSageText,
                                            textDecoration = TextDecoration.LineThrough
                                        )
                                    }
                                }
                                Button(
                                    onClick = { onMoveToCart(product) },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureWhite),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("wishlist_move_to_cart_${product.slug}")
                                ) {
                                    Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(Modifier.width(5.dp))
                                    Text("Move to Cart", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
