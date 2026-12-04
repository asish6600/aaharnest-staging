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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LocalCafe
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.KonarkWheelArt
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.ForestGreen
import com.aaharnest.app.ui.theme.MidnightForest
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.NatureLime
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PureCream
import com.aaharnest.app.ui.theme.SageBorder
import com.aaharnest.app.ui.theme.SoftGold
import com.aaharnest.app.ui.theme.WarmIvory

private data class CategoryChipSpec(val id: String, val label: String, val icon: ImageVector)

@Composable
fun CategoriesScreen(
    onSelectCategory: (String) -> Unit,
    onOpenHeritage: () -> Unit,
    modifier: Modifier = Modifier
) {
    var activeFilter by remember { mutableStateOf("all") }
    var searchQuery by remember { mutableStateOf("") }
    var sortMode by remember { mutableStateOf("featured") } // featured, most, alpha

    val chips = remember {
        listOf(
            CategoryChipSpec("all", "All", Icons.Filled.GridView),
            CategoryChipSpec("grains", "Grains", Icons.Filled.Grass),
            CategoryChipSpec("oils", "Oils", Icons.Filled.WaterDrop),
            CategoryChipSpec("spices", "Spices", Icons.Filled.LocalFireDepartment),
            CategoryChipSpec("snacks_tea", "Snacks & Tea", Icons.Filled.LocalCafe),
            CategoryChipSpec("traditional", "Traditional", Icons.Filled.Layers)
        )
    }

    val filteredCategories = remember(activeFilter, searchQuery, sortMode) {
        val base = if (activeFilter == "all") {
            CatalogData.categories
        } else {
            val slugs = CatalogData.categoryFilterGroups[activeFilter].orEmpty()
            CatalogData.categories.filter { it.slug in slugs }
        }
        val q = searchQuery.trim().lowercase()
        val queried = if (q.isEmpty()) {
            base
        } else {
            base.filter {
                it.name.lowercase().contains(q) || it.tagline.lowercase().contains(q)
            }
        }
        when (sortMode) {
            "most" -> queried.sortedByDescending { CatalogData.countForCategory(it.slug) }
            "alpha" -> queried.sortedBy { it.name }
            else -> queried
        }
    }

    val bannerConfig = remember(activeFilter) {
        when (activeFilter) {
            "oils" -> Triple("cold-pressed-oils", "Wood-Pressed Oils", "file:///android_asset/m/b_oils-1080.webp")
            "spices" -> Triple("organic-spices", "Single-Origin Spices", "file:///android_asset/m/b_spices-1080.webp")
            else -> Triple("organic-millets-grains", "Millets & Traditional Grains", "file:///android_asset/m/b_millets-1080.webp")
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(WarmIvory)
            .testTag("categories_screen")
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = 104.dp)
        ) {
            // HEADER + SEARCH + CHIPS + FEATURED BANNER OVER FOREST BACKDROP
            item {
                Box(modifier = Modifier.fillMaxWidth()) {
                    // Deep forest green botanical backdrop fading into WarmIvory
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(500.dp)
                            .background(DeepForest)
                    ) {
                        AssetImage(
                            uri = "file:///android_asset/m/bg_leaves-480.webp",
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        colors = listOf(
                                            MidnightForest.copy(alpha = 0.62f),
                                            DeepForest.copy(alpha = 0.88f),
                                            WarmIvory
                                        )
                                    )
                                )
                        )
                    }

                    Column(modifier = Modifier.fillMaxWidth()) {
                        // Title + Konark Art
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 14.dp)
                        ) {
                            KonarkWheelArt(
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .width(150.dp)
                                    .height(84.dp)
                            )
                            Column(modifier = Modifier.fillMaxWidth(0.74f)) {
                                Text(
                                    text = buildAnnotatedString {
                                        append("Explore Our ")
                                        withStyle(SpanStyle(color = AmberGold)) {
                                            append("Categories")
                                        }
                                    },
                                    fontFamily = PlayfairDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 30.sp,
                                    lineHeight = 34.sp,
                                    color = Color.White
                                )
                                Spacer(Modifier.height(6.dp))
                                Text(
                                    text = "15 curated collections from Odisha's heritage",
                                    color = Color.White.copy(alpha = 0.86f),
                                    fontSize = 13.5.sp
                                )
                                Spacer(Modifier.height(8.dp))
                                Box(
                                    modifier = Modifier
                                        .width(42.dp)
                                        .height(2.5.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .background(AmberGold)
                                )
                            }
                        }

                        // Live Category Search Bar
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = {
                                Text("Filter categories (millets, spices, oils, tea…)", fontSize = 13.sp, color = Color.White.copy(alpha = 0.7f))
                            },
                            leadingIcon = {
                                Icon(Icons.Filled.Search, contentDescription = null, tint = SoftGold)
                            },
                            trailingIcon = {
                                if (searchQuery.isNotEmpty()) {
                                    IconButton(onClick = { searchQuery = "" }) {
                                        Icon(Icons.Filled.Close, contentDescription = "Clear", tint = Color.White)
                                    }
                                }
                            },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedContainerColor = Color.White.copy(alpha = 0.14f),
                                unfocusedContainerColor = Color.White.copy(alpha = 0.11f),
                                focusedBorderColor = AmberGold,
                                unfocusedBorderColor = Color.White.copy(alpha = 0.28f),
                                focusedTextColor = Color.White,
                                unfocusedTextColor = Color.White,
                                cursorColor = AmberGold
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("categories_search_input")
                        )

                        Spacer(Modifier.height(12.dp))

                        // Filter Chips
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            items(chips, key = { it.id }) { chip ->
                                val selected = chip.id == activeFilter
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = if (selected) NatureLime else Color.White.copy(alpha = 0.14f),
                                    border = if (selected) null else BorderStroke(1.dp, SageBorder.copy(alpha = 0.35f)),
                                    modifier = Modifier
                                        .height(40.dp)
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { activeFilter = chip.id }
                                        .testTag("category_chip_${chip.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 15.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = chip.icon,
                                            contentDescription = null,
                                            tint = if (selected) DeepForest else Color.White,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = chip.label,
                                            color = if (selected) DeepForest else Color.White,
                                            fontWeight = FontWeight.SemiBold,
                                            fontSize = 13.sp
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        // Featured Category Banner
                        val (bannerSlug, bannerTitle, bannerImg) = bannerConfig
                        Card(
                            onClick = { onSelectCategory(bannerSlug) },
                            shape = RoundedCornerShape(26.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f)),
                            elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                            modifier = Modifier
                                .padding(horizontal = 16.dp)
                                .fillMaxWidth()
                                .height(216.dp)
                                .testTag("featured_category_banner")
                        ) {
                            Box(modifier = Modifier.fillMaxSize()) {
                                AssetImage(
                                    uri = bannerImg,
                                    contentDescription = bannerTitle,
                                    modifier = Modifier.fillMaxSize()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.horizontalGradient(
                                                colors = listOf(
                                                    MidnightForest.copy(alpha = 0.94f),
                                                    DeepForest.copy(alpha = 0.68f),
                                                    Color.Transparent
                                                )
                                            )
                                        )
                                )
                                Column(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .fillMaxWidth(0.75f)
                                        .padding(20.dp),
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Surface(
                                        color = Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(99.dp),
                                        border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "FEATURED CATEGORY",
                                            color = AmberGold,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Bold,
                                            letterSpacing = 1.4.sp,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                    Spacer(Modifier.height(10.dp))
                                    Text(
                                        text = bannerTitle,
                                        fontFamily = PlayfairDisplay,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 23.sp,
                                        lineHeight = 27.sp,
                                        color = Color.White
                                    )
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = "Nutritious, naturally grown and rooted in Odisha.",
                                        color = Color.White.copy(alpha = 0.85f),
                                        fontSize = 12.5.sp,
                                        maxLines = 2
                                    )
                                    Spacer(Modifier.height(14.dp))
                                    Surface(
                                        color = AmberGold,
                                        shape = RoundedCornerShape(99.dp)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Text(
                                                text = "Explore now",
                                                color = MidnightForest,
                                                fontWeight = FontWeight.ExtraBold,
                                                fontSize = 12.5.sp
                                            )
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                                contentDescription = null,
                                                tint = MidnightForest,
                                                modifier = Modifier.size(14.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Sort Controls + Result Count Bar
            item {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .padding(top = 18.dp, bottom = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${filteredCategories.size} collections",
                        fontWeight = FontWeight.Bold,
                        fontSize = 13.sp,
                        color = MutedSageText
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("featured" to "Featured", "most" to "Most Items", "alpha" to "A–Z").forEach { (key, label) ->
                            val on = sortMode == key
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = if (on) DeepForest else PureCream,
                                border = BorderStroke(1.dp, if (on) DeepForest else SageBorder),
                                modifier = Modifier
                                    .height(30.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .clickable { sortMode = key }
                                    .testTag("category_sort_$key")
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 10.dp)) {
                                    Text(
                                        text = label,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (on) SoftGold else ForestGreen
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // CATEGORY 2-COLUMN GRID
            item {
                if (filteredCategories.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(32.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No matching categories", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 19.sp, color = DeepForest)
                        Spacer(Modifier.height(4.dp))
                        Text("Try clearing your search or selecting All.", fontSize = 13.sp, color = MutedSageText)
                    }
                } else {
                    Column(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        filteredCategories.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { cat ->
                                    val count = CatalogData.countForCategory(cat.slug)
                                    Card(
                                        onClick = { onSelectCategory(cat.slug) },
                                        shape = RoundedCornerShape(24.dp),
                                        colors = CardDefaults.cardColors(containerColor = PureCream),
                                        border = BorderStroke(1.dp, Color.White),
                                        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("category_card_${cat.slug}")
                                    ) {
                                        Column(modifier = Modifier.padding(8.dp)) {
                                            Box {
                                                AssetImage(
                                                    uri = cat.imageUri,
                                                    contentDescription = cat.name,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .aspectRatio(5f / 4f)
                                                        .clip(RoundedCornerShape(18.dp))
                                                )
                                                Surface(
                                                    color = MidnightForest.copy(alpha = 0.78f),
                                                    shape = RoundedCornerShape(99.dp),
                                                    modifier = Modifier
                                                        .align(Alignment.TopEnd)
                                                        .padding(7.dp)
                                                ) {
                                                    Text(
                                                        text = "$count",
                                                        fontSize = 10.5.sp,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = SoftGold,
                                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                                    )
                                                }
                                            }
                                            Row(
                                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Surface(
                                                    shape = CircleShape,
                                                    color = SageBorder.copy(alpha = 0.75f),
                                                    modifier = Modifier.size(30.dp)
                                                ) {
                                                    Box(contentAlignment = Alignment.Center) {
                                                        Icon(
                                                            imageVector = Icons.Filled.Eco,
                                                            contentDescription = null,
                                                            tint = ForestGreen,
                                                            modifier = Modifier.size(15.dp)
                                                        )
                                                    }
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    val strings = LocalAppStrings.current
                                                    Text(
                                                        text = strings.categoryTitle(cat.slug, cat.name),
                                                        fontWeight = FontWeight.Bold,
                                                        fontSize = 13.sp,
                                                        lineHeight = 16.sp,
                                                        color = ForestGreen,
                                                        maxLines = 2,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "$count ${strings["common.products"]}",
                                                        fontSize = 11.sp,
                                                        color = MutedSageText
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                                if (row.size == 1) Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }

            // TRUST STRIP
            item {
                val trust = listOf(
                    Pair(Icons.Filled.Eco, "Transparent Sourcing"),
                    Pair(Icons.Filled.Verified, "Quality Assured"),
                    Pair(Icons.Filled.People, "Local Producers"),
                    Pair(Icons.Filled.LocalShipping, "Pan-India Delivery")
                )
                Card(
                    shape = RoundedCornerShape(22.dp),
                    colors = CardDefaults.cardColors(containerColor = PureCream),
                    border = BorderStroke(1.dp, Color.White),
                    modifier = Modifier
                        .padding(horizontal = 16.dp, vertical = 18.dp)
                        .fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        trust.chunked(2).forEach { row ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                row.forEach { (icon, label) ->
                                    Row(
                                        modifier = Modifier.weight(1f),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = icon,
                                            contentDescription = null,
                                            tint = ForestGreen,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Text(
                                            text = label,
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = CharcoalText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // TASTE OF ODISHA KONARK BANNER
            item {
                Card(
                    onClick = onOpenHeritage,
                    shape = RoundedCornerShape(26.dp),
                    border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .height(192.dp)
                        .testTag("taste_of_odisha_banner")
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        AssetImage(
                            uri = "file:///android_asset/m/b_konark-1080.webp",
                            contentDescription = "Konark Sun Temple chariot wheel at golden hour",
                            modifier = Modifier.fillMaxSize()
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MidnightForest.copy(alpha = 0.94f),
                                            DeepForest.copy(alpha = 0.72f),
                                            Color.Transparent
                                        )
                                    )
                                )
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .fillMaxWidth(0.72f)
                                .padding(20.dp),
                            verticalArrangement = Arrangement.Center
                        ) {
                            Text(
                                text = "A Taste of Odisha",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 23.sp,
                                color = Color.White
                            )
                            Spacer(Modifier.height(6.dp))
                            Box(
                                modifier = Modifier
                                    .width(40.dp)
                                    .height(2.5.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(AmberGold)
                            )
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Discover regional food traditions and stories from Odisha's kitchens.",
                                color = Color.White.copy(alpha = 0.86f),
                                fontSize = 12.5.sp
                            )
                            Spacer(Modifier.height(12.dp))
                            Surface(
                                color = AmberGold,
                                shape = RoundedCornerShape(99.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "Explore Odisha Foods",
                                        color = MidnightForest,
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 12.5.sp
                                    )
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                        contentDescription = null,
                                        tint = MidnightForest,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
