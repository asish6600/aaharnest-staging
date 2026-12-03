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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ViewList
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.SwapVert
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.ui.components.ActiveFilterPill
import com.aaharnest.app.ui.components.ProductCard
import com.aaharnest.app.ui.components.ProductListRowCard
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

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ShopScreen(
    initialCategorySlug: String? = null,
    initialQuery: String = "",
    initialOnlyDeals: Boolean = false,
    showBackButton: Boolean = false,
    storeState: PersistedStoreState,
    cartCount: Int,
    onBack: () -> Unit = {},
    onOpenCart: () -> Unit = {},
    onOpenProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onDecrementCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit,
    modifier: Modifier = Modifier
) {
    val coreCategories = remember { CatalogData.categories }

    var query by remember(initialQuery) { mutableStateOf(initialQuery) }
    var selectedCategory by remember(initialCategorySlug) { mutableStateOf(initialCategorySlug) }
    var selectedDietary by remember { mutableStateOf<Set<String>>(emptySet()) }
    var minPrice by remember { mutableFloatStateOf(0f) }
    var maxPrice by remember { mutableFloatStateOf(1000f) }
    var minDiscount by remember { mutableIntStateOf(0) }
    var onlyDeals by remember(initialOnlyDeals) { mutableStateOf(initialOnlyDeals) }
    var sortBy by remember { mutableStateOf("recommended") }
    var isGridView by remember { mutableStateOf(true) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFilterSheet by remember { mutableStateOf(false) }

    val filter = CatalogData.ProductFilter(
        query = query,
        categorySlug = selectedCategory,
        dietaryTags = selectedDietary,
        minPrice = minPrice.roundToInt(),
        maxPrice = maxPrice.roundToInt(),
        minDiscountPct = minDiscount,
        onlyDeals = onlyDeals,
        sortBy = sortBy
    )

    val filteredProducts = remember(filter) {
        CatalogData.filterProducts(filter, coreOnly = true)
    }

    val cartQtyBySlug = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, list) -> list.sumOf { it.quantity } }
    }

    val sortOptions = remember {
        listOf(
            "recommended" to "Recommended",
            "price_asc" to "Price: Low to High",
            "price_desc" to "Price: High to Low",
            "discount" to "Biggest Discount",
            "name_asc" to "Name: A to Z"
        )
    }
    val currentSortLabel = sortOptions.find { it.first == sortBy }?.second ?: "Sort"

    fun clearAllFilters() {
        query = ""
        selectedCategory = null
        selectedDietary = emptySet()
        minPrice = 0f
        maxPrice = 1000f
        minDiscount = 0
        onlyDeals = false
        sortBy = "recommended"
    }

    val content: @Composable (PaddingValues) -> Unit = { innerPad ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(WarmCream)
                .padding(innerPad)
                .testTag("shop_screen"),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Bar inside Shop
            item {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = {
                        Text("Search millets, dals, flours, spices, oils...", fontSize = 13.5.sp, color = MutedSageText)
                    },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = DeepForest, modifier = Modifier.size(20.dp))
                    },
                    trailingIcon = {
                        if (query.isNotEmpty()) {
                            IconButton(onClick = { query = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = MutedSageText)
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
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("shop_search_input")
                )
            }

            // Strictly 6 Core Categories + All
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        CategoryPillChip(
                            label = "All",
                            selected = selectedCategory == null,
                            onClick = { selectedCategory = null },
                            tag = "shop_cat_all"
                        )
                    }
                    items(coreCategories, key = { it.slug }) { cat ->
                        CategoryPillChip(
                            label = cat.shortName,
                            selected = selectedCategory == cat.slug,
                            onClick = { selectedCategory = if (selectedCategory == cat.slug) null else cat.slug },
                            tag = "shop_cat_${cat.slug}"
                        )
                    }
                }
            }

            // Controls Row: Filters, Sort, Grid/List Toggle
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Filter sheet button
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (filter.activeCount > 0) DeepForest else PureWhite,
                            border = BorderStroke(1.dp, if (filter.activeCount > 0) DeepForest else WarmBorder),
                            modifier = Modifier
                                .height(40.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { showFilterSheet = true }
                                .testTag("shop_filter_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Tune,
                                    contentDescription = "Filters",
                                    tint = if (filter.activeCount > 0) PureWhite else DeepForest,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (filter.activeCount > 0) "Filters (${filter.activeCount})" else "Filters",
                                    fontSize = 12.5.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (filter.activeCount > 0) PureWhite else CharcoalText
                                )
                            }
                        }

                        // Sort dropdown
                        Box {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = PureWhite,
                                border = BorderStroke(1.dp, WarmBorder),
                                modifier = Modifier
                                    .height(40.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { showSortMenu = true }
                                    .testTag("shop_sort_button")
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.SwapVert,
                                        contentDescription = "Sort",
                                        tint = DeepForest,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = currentSortLabel,
                                        fontSize = 12.5.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = CharcoalText
                                    )
                                }
                            }
                            DropdownMenu(
                                expanded = showSortMenu,
                                onDismissRequest = { showSortMenu = false },
                                containerColor = PureWhite
                            ) {
                                sortOptions.forEach { (key, label) ->
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                text = label,
                                                fontWeight = if (sortBy == key) FontWeight.Bold else FontWeight.Normal,
                                                color = if (sortBy == key) DeepForest else CharcoalText
                                            )
                                        },
                                        onClick = {
                                            sortBy = key
                                            showSortMenu = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    // Grid / List Toggle
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier.height(40.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = { isGridView = true },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(if (isGridView) SageSurface else PureWhite)
                                    .testTag("shop_toggle_grid")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.GridView,
                                    contentDescription = "Grid view",
                                    tint = if (isGridView) DeepForest else MutedSageText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            IconButton(
                                onClick = { isGridView = false },
                                modifier = Modifier
                                    .size(40.dp)
                                    .background(if (!isGridView) SageSurface else PureWhite)
                                    .testTag("shop_toggle_list")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ViewList,
                                    contentDescription = "List view",
                                    tint = if (!isGridView) DeepForest else MutedSageText,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Active Filter Pills + Clear Filters
            if (filter.activeCount > 0 || query.isNotBlank()) {
                item {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (selectedCategory != null) {
                            item {
                                ActiveFilterPill(
                                    label = CatalogData.coreCategoryLabel(selectedCategory!!),
                                    onRemove = { selectedCategory = null }
                                )
                            }
                        }
                        if (onlyDeals) {
                            item {
                                ActiveFilterPill(label = "Today's Deals", onRemove = { onlyDeals = false })
                            }
                        }
                        if (minDiscount > 0) {
                            item {
                                ActiveFilterPill(label = "$minDiscount%+ Off", onRemove = { minDiscount = 0 })
                            }
                        }
                        if (minPrice > 0f || maxPrice < 1000f) {
                            item {
                                ActiveFilterPill(
                                    label = "${formatInr(minPrice.roundToInt())} – ${formatInr(maxPrice.roundToInt())}",
                                    onRemove = {
                                        minPrice = 0f
                                        maxPrice = 1000f
                                    }
                                )
                            }
                        }
                        items(selectedDietary.toList(), key = { it }) { tag ->
                            ActiveFilterPill(
                                label = tag,
                                onRemove = { selectedDietary = selectedDietary - tag }
                            )
                        }
                        item {
                            TextButton(
                                onClick = { clearAllFilters() },
                                modifier = Modifier.testTag("shop_clear_filters")
                            ) {
                                Text("Clear all", color = DeepForest, fontWeight = FontWeight.Bold, fontSize = 12.5.sp)
                            }
                        }
                    }
                }
            }

            // Result Count
            item {
                Text(
                    text = "${filteredProducts.size} ${if (filteredProducts.size == 1) "product" else "products"}",
                    fontSize = 12.5.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = MutedSageText,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }

            // Empty State or Product Grid/List
            if (filteredProducts.isEmpty()) {
                item {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = PureWhite,
                        border = BorderStroke(1.dp, WarmBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Surface(shape = CircleShape, color = SageSurface, modifier = Modifier.size(64.dp)) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Search, contentDescription = null, tint = DeepForest, modifier = Modifier.size(30.dp))
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = "No matching products",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 19.sp,
                                color = CharcoalText
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Try adjusting your price range, category or dietary filters.",
                                fontSize = 13.sp,
                                color = MutedSageText,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(16.dp))
                            Button(
                                onClick = { clearAllFilters() },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = PrimaryGreen)
                            ) {
                                Text("Clear Filters", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            } else if (isGridView) {
                items(filteredProducts.chunked(2), key = { it.first().slug }) { rowProducts ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowProducts.forEach { product ->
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
                        if (rowProducts.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            } else {
                items(filteredProducts, key = { it.slug }) { product ->
                    ProductListRowCard(
                        product = product,
                        isWished = product.slug in storeState.wishlistSlugs,
                        cartQuantity = cartQtyBySlug[product.slug] ?: 0,
                        onClick = { onOpenProduct(product.slug) },
                        onAddToCart = { onAddToCart(product) },
                        onDecrementCart = { onDecrementCart(product) },
                        onToggleWishlist = { onToggleWishlist(product) },
                        modifier = Modifier.padding(horizontal = 16.dp)
                    )
                }
            }
        }
    }

    if (showBackButton) {
        Scaffold(
            containerColor = WarmCream,
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite),
                    navigationIcon = {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("shop_back_button")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = DeepForest)
                        }
                    },
                    title = {
                        Text(
                            text = selectedCategory?.let { CatalogData.coreCategoryLabel(it) }
                                ?: if (onlyDeals) "Today's Deals" else "Shop Pantry",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = CharcoalText
                        )
                    },
                    actions = {
                        IconButton(onClick = onOpenCart, modifier = Modifier.testTag("shop_cart_button")) {
                            BadgedBox(
                                badge = {
                                    if (cartCount > 0) {
                                        Badge(containerColor = HarvestGold, contentColor = DeepForest) {
                                            Text(cartCount.toString(), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                                        }
                                    }
                                }
                            ) {
                                Icon(Icons.Filled.ShoppingBag, contentDescription = "Cart", tint = DeepForest)
                            }
                        }
                    }
                )
            }
        ) { pad ->
            content(pad)
        }
    } else {
        content(PaddingValues(0.dp))
    }

    if (showFilterSheet) {
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
            containerColor = PureWhite
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Filter Staples",
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp,
                        color = CharcoalText
                    )
                    TextButton(onClick = { clearAllFilters() }) {
                        Text("Reset", color = DeepForest, fontWeight = FontWeight.Bold)
                    }
                }

                // Price Range
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("Price Range", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                        Text(
                            text = "${formatInr(minPrice.roundToInt())} – ${formatInr(maxPrice.roundToInt())}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = DeepForest
                        )
                    }
                    RangeSlider(
                        value = minPrice..maxPrice,
                        onValueChange = { range ->
                            minPrice = range.start
                            maxPrice = range.endInclusive
                        },
                        valueRange = 0f..1000f,
                        steps = 19,
                        colors = SliderDefaults.colors(
                            thumbColor = DeepForest,
                            activeTrackColor = DeepForest,
                            inactiveTrackColor = SoftSage
                        )
                    )
                }

                HorizontalDivider(color = WarmBorder)

                // Discount & Deals
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Discounts & Deals", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterOptionChip(
                            label = "Today's Deals",
                            selected = onlyDeals,
                            onClick = { onlyDeals = !onlyDeals }
                        )
                        listOf(0 to "Any Discount", 10 to "10%+ Off", 15 to "15%+ Off", 20 to "20%+ Off").forEach { (pct, label) ->
                            FilterOptionChip(
                                label = label,
                                selected = minDiscount == pct,
                                onClick = { minDiscount = pct }
                            )
                        }
                    }
                }

                HorizontalDivider(color = WarmBorder)

                // Verified Dietary Attributes
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Dietary Attributes", fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = CharcoalText)
                    Text(
                        text = "Filtered strictly using verified product catalog attributes.",
                        fontSize = 12.sp,
                        color = MutedSageText
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CatalogData.allDietaryTags.forEach { tag ->
                            val selected = tag in selectedDietary
                            FilterOptionChip(
                                label = tag,
                                selected = selected,
                                onClick = {
                                    selectedDietary = if (selected) selectedDietary - tag else selectedDietary + tag
                                }
                            )
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = { clearAllFilters() },
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, DeepForest),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                    ) {
                        Text("Clear Filters", color = DeepForest, fontWeight = FontWeight.SemiBold)
                    }
                    Button(
                        onClick = { showFilterSheet = false },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForest),
                        modifier = Modifier
                            .weight(1.4f)
                            .height(48.dp)
                    ) {
                        Text("Show ${filteredProducts.size} Products", fontWeight = FontWeight.Bold)
                    }
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    }
}

@Composable
private fun CategoryPillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) DeepForest else PureWhite,
        border = BorderStroke(1.dp, if (selected) DeepForest else WarmBorder),
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
            .testTag(tag)
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.padding(horizontal = 15.dp)
        ) {
            Text(
                text = label,
                fontSize = 13.sp,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                color = if (selected) PureWhite else CharcoalText
            )
        }
    }
}

@Composable
private fun FilterOptionChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(10.dp),
        color = if (selected) SageSurface else PureWhite,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, if (selected) DeepForest else WarmBorder),
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
    ) {
        Text(
            text = label,
            fontSize = 12.5.sp,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            color = if (selected) DeepForest else CharcoalText,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
        )
    }
}
