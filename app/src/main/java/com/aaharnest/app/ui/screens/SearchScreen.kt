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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.ui.components.ProductListRowCard
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SearchScreen(
    initialQuery: String = "",
    storeState: PersistedStoreState,
    onOpenProduct: (String) -> Unit,
    onOpenCategory: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onDecrementCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    val popularQueries = remember { CatalogData.popularSearches }
    val coreCategories = remember { CatalogData.categories }

    val cartQtyBySlug = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    val results = remember(query) {
        if (query.isBlank()) {
            emptyList()
        } else {
            CatalogData.filterProducts(
                CatalogData.ProductFilter(query = query),
                coreOnly = true
            )
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("search_screen"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Search Pantry",
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 24.sp,
                    color = CharcoalText
                )
                Text(
                    text = "Type a product name — for example Ragi, Mustard Oil or Moong Dal.",
                    fontSize = 13.sp,
                    color = MutedSageText
                )
                Spacer(Modifier.height(6.dp))
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text(
                            text = "Search millets, rice, spices...",
                            fontSize = 14.sp,
                            color = MutedSageText
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = null,
                            tint = DeepForest
                        )
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(
                                    imageVector = Icons.Filled.Close,
                                    contentDescription = "Clear search",
                                    tint = MutedSageText
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = DeepForest,
                        unfocusedBorderColor = WarmBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("search_input_field")
                )
            }
        }

        if (query.isBlank()) {
            // Popular Searches
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.TrendingUp,
                            contentDescription = null,
                            tint = DeepForest,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Popular Searches",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = CharcoalText
                        )
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        popularQueries.forEach { term ->
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = PureWhite,
                                border = BorderStroke(1.dp, WarmBorder),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { query = term }
                                    .testTag("popular_search_${term.lowercase().replace(" ", "_")}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = MutedSageText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = term,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Medium,
                                        color = CharcoalText
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Browse by Core Category
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Browse by Category",
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                        color = CharcoalText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        coreCategories.forEach { cat ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = SageSurface,
                                border = BorderStroke(1.dp, SoftSage),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onOpenCategory(cat.slug) }
                            ) {
                                Text(
                                    text = cat.shortName,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = DeepForest,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Suggested Staples
            item {
                Text(
                    text = "Frequently Searched Staples",
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 19.sp,
                    color = CharcoalText
                )
            }
            items(CatalogData.featuredOdishaStaples().take(5), key = { it.slug }) { product ->
                ProductListRowCard(
                    product = product,
                    isWished = product.slug in storeState.wishlistSlugs,
                    cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                    onClick = { onOpenProduct(product.slug) },
                    onAddToCart = { onAddToCart(product) },
                    onDecrementCart = { onDecrementCart(product) },
                    onToggleWishlist = { onToggleWishlist(product) }
                )
            }
        } else {
            item {
                Text(
                    text = "${results.size} ${if (results.size == 1) "product" else "products"} matching \"$query\"",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MutedSageText
                )
            }
            if (results.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = SageSurface,
                                modifier = Modifier.size(64.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Search,
                                        contentDescription = null,
                                        tint = DeepForest,
                                        modifier = Modifier.size(30.dp)
                                    )
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "No matching staples found",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = CharcoalText
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Try searching for Ragi Flour, Sesame Oil, Moong Dal, Turmeric, or an origin belt like Odisha.",
                                fontSize = 13.sp,
                                color = MutedSageText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { query = "" },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                Text("Clear Search", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else {
                items(results, key = { it.slug }) { product ->
                    val matchHint = remember(product, query) {
                        val q = query.trim().lowercase()
                        when {
                            product.originRegion?.lowercase()?.contains(q) == true ->
                                "${product.packSize} · Origin: ${product.originRegion}"
                            product.ingredients.lowercase().contains(q) ->
                                "${product.packSize} · ${product.ingredients}"
                            else -> null
                        }
                    }
                    ProductListRowCard(
                        product = product,
                        isWished = product.slug in storeState.wishlistSlugs,
                        cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                        subtitleNote = matchHint,
                        onClick = { onOpenProduct(product.slug) },
                        onAddToCart = { onAddToCart(product) },
                        onDecrementCart = { onDecrementCart(product) },
                        onToggleWishlist = { onToggleWishlist(product) }
                    )
                }
            }
        }
    }
}
