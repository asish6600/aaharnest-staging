package com.aaharnest.app.ui.screens

import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.BoxDiscountEngine
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.ui.components.AssetImage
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BuildYourBoxScreen(
    onBack: () -> Unit,
    onAddBoxToCart: (Map<Product, Int>) -> Unit,
    onGoToCart: () -> Unit
) {
    val eligibleProducts = remember { CatalogData.boxEligibleProducts() }
    val eligibleTabs = remember {
        listOf(
            null to "All Eligible",
            "organic-millets-grains" to "Millets",
            "organic-pulses-dals" to "Dals",
            "organic-flours" to "Flours",
            "organic-spices" to "Spices"
        )
    }

    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    val selectedQtyBySlug = remember { mutableStateMapOf<String, Int>() }

    val selectedMap: Map<Product, Int> = remember(selectedQtyBySlug.toMap()) {
        selectedQtyBySlug.entries.mapNotNull { (slug, qty) ->
            val p = eligibleProducts.find { it.slug == slug }
            if (p != null && qty > 0) p to qty else null
        }.toMap()
    }

    val summary = remember(selectedMap) {
        BoxDiscountEngine.calculateForSelection(selectedMap)
    }
    val progressAnim by animateFloatAsState(
        targetValue = (summary.distinctEligibleCount / 5f).coerceIn(0f, 1f),
        label = "box_progress"
    )
    val totalUnits = selectedMap.values.sum()
    val netBoxTotal = (summary.eligibleSubtotal - summary.discountAmount).coerceAtLeast(0)

    val displayedProducts = remember(selectedCategory, searchQuery, eligibleProducts) {
        val q = searchQuery.trim().lowercase()
        eligibleProducts.filter { p ->
            val matchesCat = selectedCategory == null || p.category == selectedCategory
            val matchesQ = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.odiaName.lowercase().contains(q) ||
                p.ingredients.lowercase().contains(q)
            matchesCat && matchesQ
        }
    }

    Scaffold(
        containerColor = WarmCream,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite),
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("build_box_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepForest)
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Build Your Own Box",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CharcoalText
                        )
                        Text(
                            text = "Millets · Dals · Flours · Spices",
                            fontSize = 11.5.sp,
                            color = MutedSageText
                        )
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = PureWhite,
                shadowElevation = 8.dp,
                border = BorderStroke(1.dp, WarmBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "${summary.distinctEligibleCount} distinct ${if (summary.distinctEligibleCount == 1) "item" else "items"} ($totalUnits packs)",
                            fontSize = 11.5.sp,
                            color = MutedSageText
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = formatInr(netBoxTotal),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 19.sp,
                                color = DeepForest
                            )
                            if (summary.discountAmount > 0) {
                                Surface(color = HarvestGold, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "Save ${formatInr(summary.discountAmount)}",
                                        fontSize = 10.5.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = DeepForest,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }

                    Button(
                        onClick = {
                            onAddBoxToCart(selectedMap)
                            selectedQtyBySlug.clear()
                            onGoToCart()
                        },
                        enabled = summary.distinctEligibleCount > 0,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("build_box_add_to_cart")
                    ) {
                        Icon(Icons.Filled.ShoppingBag, contentDescription = null, modifier = Modifier.size(17.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            text = if (summary.discountPct > 0) "Add Box (${summary.discountPct}% Off)" else "Add to Cart",
                            fontWeight = FontWeight.Bold,
                            fontSize = 13.5.sp
                        )
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .testTag("build_box_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Tiered Savings Tracker Card
            item {
                Card(
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = DeepForest),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when {
                                    summary.discountPct >= 10 -> "10% Box Discount Unlocked!"
                                    summary.discountPct >= 5 -> "5% Box Discount Unlocked!"
                                    else -> "Unlock up to 10% Box Savings"
                                },
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 18.sp,
                                color = PureWhite
                            )
                            Surface(
                                color = if (summary.discountPct > 0) HarvestGold else PrimaryGreen,
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Text(
                                    text = "${summary.discountPct}% OFF",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (summary.discountPct > 0) DeepForest else SoftSage,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }

                        LinearProgressIndicator(
                            progress = { progressAnim },
                            color = HarvestGold,
                            trackColor = PrimaryGreen,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "3 distinct items = 5% off",
                                fontSize = 11.5.sp,
                                fontWeight = if (summary.distinctEligibleCount >= 3) FontWeight.Bold else FontWeight.Normal,
                                color = if (summary.distinctEligibleCount >= 3) HarvestGold else SoftSage
                            )
                            Text(
                                text = "5+ distinct items = 10% off",
                                fontSize = 11.5.sp,
                                fontWeight = if (summary.distinctEligibleCount >= 5) FontWeight.Bold else FontWeight.Normal,
                                color = if (summary.distinctEligibleCount >= 5) HarvestGold else SoftSage
                            )
                        }

                        val helperMsg = when {
                            summary.nextTierPct != null ->
                                "Add ${summary.nextTierRemaining} more distinct eligible ${if (summary.nextTierRemaining == 1) "product" else "products"} to unlock ${summary.nextTierPct}% off eligible items."
                            else ->
                                "Maximum 10% discount applies automatically to all eligible Millets, Dals, Flours & Spices."
                        }
                        Text(
                            text = helperMsg,
                            fontSize = 12.sp,
                            color = PureWhite.copy(alpha = 0.85f)
                        )
                        Text(
                            text = "Note: Multiple packs of the same product count as 1 distinct item. Delivery charges are excluded.",
                            fontSize = 11.sp,
                            color = SoftSage.copy(alpha = 0.8f)
                        )
                    }
                }
            }

            // Search inside eligible items
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search eligible millets, dals, flours, spices...", fontSize = 13.5.sp, color = MutedSageText) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeepForest, modifier = Modifier.size(20.dp)) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MutedSageText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = PureWhite,
                        unfocusedContainerColor = PureWhite,
                        focusedBorderColor = DeepForest,
                        unfocusedBorderColor = WarmBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            // Strictly 4 Eligible Category Tabs + All Eligible
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(eligibleTabs, key = { it.second }) { (slug, label) ->
                        val on = selectedCategory == slug
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (on) DeepForest else PureWhite,
                            border = BorderStroke(1.dp, if (on) DeepForest else WarmBorder),
                            modifier = Modifier
                                .height(36.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { selectedCategory = slug }
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 14.dp)
                            ) {
                                Text(
                                    text = label,
                                    fontSize = 12.5.sp,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium,
                                    color = if (on) PureWhite else CharcoalText
                                )
                            }
                        }
                    }
                }
            }

            items(displayedProducts, key = { it.slug }) { product ->
                val qty = selectedQtyBySlug[product.slug] ?: 0
                val isSelected = qty > 0
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isSelected) SageSurface else PureWhite),
                    border = BorderStroke(if (isSelected) 1.5.dp else 1.dp, if (isSelected) DeepForest else WarmBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("box_item_${product.slug}")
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
                                .size(74.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(WarmCream)
                        ) {
                            AssetImage(
                                uri = product.imageUri,
                                contentDescription = product.name,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(6.dp)
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Selected",
                                        tint = DeepForest,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Text(
                                    text = product.name,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 14.sp,
                                    color = CharcoalText,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Text(
                                text = "${CatalogData.coreCategoryLabel(product.category)} · ${product.packSize}",
                                fontSize = 11.5.sp,
                                color = MutedSageText,
                                modifier = Modifier.padding(top = 2.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = formatInr(product.effectivePrice),
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.5.sp,
                                color = DeepForest
                            )
                        }

                        if (qty > 0) {
                            Surface(
                                color = DeepForest,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = {
                                            if (qty <= 1) selectedQtyBySlug.remove(product.slug)
                                            else selectedQtyBySlug[product.slug] = qty - 1
                                        },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Filled.Remove, contentDescription = "Remove one", tint = PureWhite, modifier = Modifier.size(16.dp))
                                    }
                                    Text(
                                        text = qty.toString(),
                                        color = PureWhite,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.5.sp,
                                        modifier = Modifier.padding(horizontal = 4.dp)
                                    )
                                    IconButton(
                                        onClick = { selectedQtyBySlug[product.slug] = qty + 1 },
                                        modifier = Modifier.size(34.dp)
                                    ) {
                                        Icon(Icons.Filled.Add, contentDescription = "Add one", tint = PureWhite, modifier = Modifier.size(16.dp))
                                    }
                                }
                            }
                        } else {
                            Button(
                                onClick = { selectedQtyBySlug[product.slug] = 1 },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen, contentColor = PureWhite),
                                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                                modifier = Modifier.height(38.dp)
                            ) {
                                Text("Add", fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }
        }
    }
}
