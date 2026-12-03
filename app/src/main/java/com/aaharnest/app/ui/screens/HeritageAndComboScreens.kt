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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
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
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.RecipeData
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.BotanicalHairline
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepAmber
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.EmeraldAccent
import com.aaharnest.app.ui.theme.ForestGreen
import com.aaharnest.app.ui.theme.ForestText
import com.aaharnest.app.ui.theme.MidnightForest
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.NatureLime
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PureCream
import com.aaharnest.app.ui.theme.SageBorder
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftGold
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmIvory

@Composable
fun HeritageScreen(
    onBack: () -> Unit,
    onOpenCategory: (String?) -> Unit,
    onOpenSearch: (String) -> Unit
) {
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .testTag("heritage_screen"),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(276.dp)
                    .background(DeepForest)
            ) {
                AssetImage(
                    uri = "file:///android_asset/m/b_konark-1080.webp",
                    contentDescription = "Konark Sun Temple chariot wheel",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(MidnightForest, DeepForest.copy(alpha = 0.82f), Color.Transparent)
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.92f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("heritage_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ForestText)
                        }
                    }
                    Column(modifier = Modifier.padding(bottom = 8.dp)) {
                        Text(
                            text = "ODISHA HERITAGE",
                            color = AmberGold,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            letterSpacing = 2.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "A Taste of Odisha",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 32.sp,
                            color = Color.White
                        )
                        Spacer(Modifier.height(6.dp))
                        Box(
                            modifier = Modifier
                                .width(48.dp)
                                .height(2.5.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .background(AmberGold)
                        )
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "Five illustrated chapters on the simple staples that shape the Odia kitchen.",
                            color = Color.White.copy(alpha = 0.86f),
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(RecipeData.heritageChapters, key = { _, ch -> ch.id }) { idx, chapter ->
            Card(
                shape = RoundedCornerShape(26.dp),
                colors = CardDefaults.cardColors(containerColor = PureCream),
                border = BorderStroke(1.dp, WarmBorder),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Box {
                        AssetImage(
                            uri = chapter.imageUri,
                            contentDescription = chapter.title,
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 10f)
                                .clip(RoundedCornerShape(20.dp))
                        )
                        Surface(
                            color = MidnightForest.copy(alpha = 0.8f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.5f)),
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "CHAPTER 0${idx + 1}",
                                color = SoftGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = chapter.kicker,
                        color = DeepAmber,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        letterSpacing = 1.5.sp
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = chapter.title,
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 23.sp,
                        color = ForestGreen,
                        lineHeight = 27.sp
                    )
                    Spacer(Modifier.height(8.dp))
                    BotanicalHairline()
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = chapter.body,
                        fontSize = 14.sp,
                        color = CharcoalText.copy(alpha = 0.86f),
                        lineHeight = 21.sp
                    )
                    Spacer(Modifier.height(14.dp))
                    Surface(
                        color = SageSurface,
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, SageBorder),
                        modifier = Modifier
                            .clip(RoundedCornerShape(99.dp))
                            .clickable {
                                if (chapter.targetSearchQuery != null) {
                                    onOpenSearch(chapter.targetSearchQuery)
                                } else {
                                    onOpenCategory(chapter.targetCategorySlug)
                                }
                            }
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp)
                        ) {
                            Text(chapter.linkLabel, color = ForestGreen, fontWeight = FontWeight.Bold, fontSize = 13.5.sp)
                            Spacer(Modifier.width(5.dp))
                            Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ComboBuilderScreen(
    onBack: () -> Unit,
    onAddComboToCart: (List<Product>, Int) -> Unit
) {
    val allNonCombo = remember { CatalogData.allProducts.filter { !it.isCombo } }
    val selected = remember { mutableStateListOf<Product>() }

    var searchQuery by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<String?>(null) }
    var selectedDietary by remember { mutableStateOf<String?>(null) }
    var showSelectedOnly by remember { mutableStateOf(false) }

    val candidates = remember(searchQuery, selectedCategory, selectedDietary, showSelectedOnly, selected.size) {
        val q = searchQuery.trim().lowercase()
        allNonCombo.filter { p ->
            val matchesCat = selectedCategory == null || p.category == selectedCategory
            val matchesDiet = selectedDietary == null || p.dietary.any { it.equals(selectedDietary, ignoreCase = true) }
            val matchesSelected = !showSelectedOnly || selected.any { it.slug == p.slug }
            val matchesQ = q.isEmpty() ||
                p.name.lowercase().contains(q) ||
                p.odiaName.lowercase().contains(q) ||
                p.subcategory.lowercase().contains(q)
            matchesCat && matchesDiet && matchesSelected && matchesQ
        }
    }

    val count = selected.size
    val discountPct = when {
        count >= 5 -> 10
        count >= 3 -> 5
        else -> 0
    }
    val rawTotal = selected.sumOf { it.effectivePrice }
    val finalTotal = ((rawTotal * (100 - discountPct)) / 100.0).toInt()
    val savings = rawTotal - finalTotal
    val tierProgress by animateFloatAsState(
        targetValue = (count.toFloat() / 5f).coerceIn(0f, 1f),
        label = "combo_tier_progress"
    )

    Scaffold(
        containerColor = WarmIvory,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WarmIvory),
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ForestGreen)
                    }
                },
                title = {
                    Column {
                        Text(
                            text = "Build Your Own Box",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 21.sp,
                            color = ForestText
                        )
                        Text(
                            text = "${candidates.size} staples available to mix",
                            fontSize = 11.5.sp,
                            color = MutedSageText
                        )
                    }
                },
                actions = {
                    if (count > 0) {
                        Surface(
                            color = if (showSelectedOnly) DeepForest else SageSurface,
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .padding(end = 12.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { showSelectedOnly = !showSelectedOnly }
                        ) {
                            Text(
                                text = "Selected ($count)",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (showSelectedOnly) SoftGold else ForestGreen,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            )
        },
        bottomBar = {
            Surface(
                color = Color.White,
                shadowElevation = 10.dp,
                border = BorderStroke(1.dp, WarmBorder)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = when {
                                discountPct >= 10 -> "$count items · 10% max savings unlocked!"
                                discountPct >= 5 -> "$count items · 5% off (add ${5 - count} more for 10%)"
                                else -> "$count / 3 items to unlock 5% off"
                            },
                            fontSize = 11.5.sp,
                            color = if (discountPct > 0) ForestGreen else MutedSageText,
                            fontWeight = FontWeight.SemiBold
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = formatInr(finalTotal),
                                fontWeight = FontWeight.ExtraBold,
                                fontSize = 20.sp,
                                color = ForestGreen
                            )
                            if (savings > 0) {
                                Surface(color = NatureLime, shape = RoundedCornerShape(6.dp)) {
                                    Text(
                                        text = "Save ${formatInr(savings)}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = DeepForest,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                    }
                    Button(
                        onClick = {
                            if (count >= 3) {
                                onAddComboToCart(selected.toList(), discountPct)
                                onBack()
                            }
                        },
                        enabled = count >= 3,
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = Color.White),
                        modifier = Modifier.height(46.dp).testTag("combo_builder_add_btn")
                    ) {
                        Icon(Icons.Filled.ShoppingBag, contentDescription = null, tint = SoftGold, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Add Box", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    ) { pad ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(pad)
                .testTag("combo_builder_screen"),
            contentPadding = PaddingValues(vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Tier Progress Hero Card
            item {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(22.dp))
                        .background(Brush.linearGradient(listOf(MidnightForest, DeepForest, EmeraldAccent))),
                    color = Color.Transparent
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("CUSTOM PANTRY BUNDLE", color = AmberGold, fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp)
                            Surface(color = NatureLime, shape = RoundedCornerShape(99.dp)) {
                                Text(
                                    text = if (discountPct > 0) "$discountPct% OFF ACTIVE" else "TIERED SAVINGS",
                                    color = DeepForest,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "Pick 3 items for 5% off · 5+ items for 10% off",
                            color = Color.White,
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp
                        )
                        Spacer(Modifier.height(10.dp))
                        LinearProgressIndicator(
                            progress = { tierProgress },
                            color = AmberGold,
                            trackColor = Color.White.copy(alpha = 0.2f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp))
                        )
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("0 items", fontSize = 10.5.sp, color = Color.White.copy(alpha = 0.72f))
                            Text(
                                text = "3 items · 5% off",
                                fontSize = 10.5.sp,
                                fontWeight = if (count >= 3) FontWeight.Bold else FontWeight.Normal,
                                color = if (count >= 3) NatureLime else Color.White.copy(alpha = 0.72f)
                            )
                            Text(
                                text = "5 items · 10% off",
                                fontSize = 10.5.sp,
                                fontWeight = if (count >= 5) FontWeight.Bold else FontWeight.Normal,
                                color = if (count >= 5) AmberGold else Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }

            // Search bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Search staples to add (ragi, dal, oil, tea…)", fontSize = 13.5.sp, color = MutedSageText) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ForestGreen) },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { searchQuery = "" }) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear", tint = MutedSageText)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = Color.White,
                        unfocusedContainerColor = Color.White,
                        focusedBorderColor = ForestGreen,
                        unfocusedBorderColor = SageBorder
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .testTag("combo_builder_search")
                )
            }

            // Category filter chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        ComboFilterChip("All", selectedCategory == null) { selectedCategory = null }
                    }
                    items(CatalogData.categories.filter { it.slug != "combos" }, key = { it.slug }) { cat ->
                        ComboFilterChip(
                            label = cat.name.removePrefix("Organic "),
                            selected = selectedCategory == cat.slug
                        ) {
                            selectedCategory = if (selectedCategory == cat.slug) null else cat.slug
                        }
                    }
                }
            }

            // Dietary quick chips
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(listOf("Gluten-free", "High Protein", "High Fibre", "Vegan")) { diet ->
                        val on = selectedDietary == diet
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (on) NatureLime else PureCream,
                            border = BorderStroke(1.dp, if (on) NatureLime else SageBorder),
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { selectedDietary = if (on) null else diet }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(diet, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = if (on) DeepForest else ForestGreen)
                            }
                        }
                    }
                }
            }

            items(candidates, key = { it.slug }) { product ->
                val isPicked = selected.any { it.slug == product.slug }
                Card(
                    onClick = {
                        if (isPicked) selected.removeAll { it.slug == product.slug }
                        else selected.add(product)
                    },
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = if (isPicked) SageSurface else Color.White),
                    border = BorderStroke(if (isPicked) 1.5.dp else 1.dp, if (isPicked) ForestGreen else WarmBorder),
                    modifier = Modifier.padding(horizontal = 16.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AssetImage(
                            uri = product.imageUri,
                            contentDescription = product.name,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(product.name, fontWeight = FontWeight.Bold, fontSize = 14.5.sp, color = ForestText)
                            if (product.odiaName.isNotBlank()) {
                                Text(product.odiaName, fontFamily = PlayfairDisplay, fontStyle = FontStyle.Italic, fontSize = 12.sp, color = EmeraldAccent)
                            }
                            Text("${product.packSize} · ${formatInr(product.effectivePrice)}", fontSize = 12.5.sp, color = MutedSageText, fontWeight = FontWeight.SemiBold)
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (isPicked) DeepForest else WarmIvory,
                            border = BorderStroke(1.dp, if (isPicked) DeepForest else WarmBorder),
                            modifier = Modifier.size(36.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isPicked) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = NatureLime, modifier = Modifier.size(18.dp))
                                } else {
                                    Text("+", color = ForestGreen, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ComboFilterChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) DeepForest else PureCream,
        border = BorderStroke(1.dp, if (selected) DeepForest else SageBorder),
        modifier = Modifier
            .height(36.dp)
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 13.dp)) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                color = if (selected) SoftGold else ForestGreen
            )
        }
    }
}
