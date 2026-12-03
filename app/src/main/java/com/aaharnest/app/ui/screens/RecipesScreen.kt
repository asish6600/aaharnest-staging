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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Eco
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.PersistedStoreState
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.RecipeData
import com.aaharnest.app.ui.components.ActiveFilterPill
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.components.KonarkWheelArt
import com.aaharnest.app.ui.components.ProductCard
import com.aaharnest.app.ui.theme.AmberGold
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
import com.aaharnest.app.ui.theme.SoftCream
import com.aaharnest.app.ui.theme.SoftGold
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmIvory

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun RecipesScreen(
    storeState: PersistedStoreState,
    onOpenRecipe: (String) -> Unit,
    onToggleSaveRecipe: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var mealFilter by remember { mutableStateOf("All") }
    var healthyOnly by remember { mutableStateOf(false) }
    var popularOnly by remember { mutableStateOf(false) }
    var festiveOnly by remember { mutableStateOf(false) }
    var noCookOnly by remember { mutableStateOf(false) }
    var timeFilter by remember { mutableStateOf("All") } // All, <=15, <=30, 45+
    var difficultyFilter by remember { mutableStateOf("All") } // All, Easy, Medium, Hard
    var sortBy by remember { mutableStateOf("featured") } // featured, fastest, easiest, alpha
    var activeFestivalKey by remember { mutableStateOf<String?>(null) }
    var ingredientQuery by remember { mutableStateOf("") }
    var showFilterSheet by remember { mutableStateOf(false) }

    val activeFestival = remember(activeFestivalKey) {
        RecipeData.festivalCollections.find { it.key == activeFestivalKey }
    }

    val advancedFilterCount = remember(
        healthyOnly, popularOnly, festiveOnly, noCookOnly, timeFilter, difficultyFilter, sortBy
    ) {
        var c = 0
        if (healthyOnly) c++
        if (popularOnly) c++
        if (festiveOnly) c++
        if (noCookOnly) c++
        if (timeFilter != "All") c++
        if (difficultyFilter != "All") c++
        if (sortBy != "featured") c++
        c
    }

    val filteredRecipes = remember(
        mealFilter, healthyOnly, popularOnly, festiveOnly, noCookOnly,
        timeFilter, difficultyFilter, sortBy, activeFestivalKey, ingredientQuery
    ) {
        val q = ingredientQuery.trim().lowercase()
        val matched = RecipeData.allRecipes.filter { r ->
            val matchesMeal = mealFilter == "All" || r.mealCategory == mealFilter
            val matchesHealthy = !healthyOnly || r.healthy
            val matchesPopular = !popularOnly || r.popular
            val matchesFestiveOnly = !festiveOnly || r.festive != null
            val matchesNoCook = !noCookOnly || r.cook.contains("0", ignoreCase = true) ||
                r.cook.contains("no", ignoreCase = true) ||
                r.tags.any { it.contains("no-cook", ignoreCase = true) || it.contains("cooling", ignoreCase = true) }
            val matchesTime = when (timeFilter) {
                "<=15" -> r.minutes <= 15
                "<=30" -> r.minutes <= 30
                "45+" -> r.minutes >= 45
                else -> true
            }
            val matchesDiff = difficultyFilter == "All" || r.difficulty.equals(difficultyFilter, ignoreCase = true)
            val matchesFest = activeFestival == null || activeFestival.matcher(r)
            val matchesQuery = q.isEmpty() ||
                r.title.lowercase().contains(q) ||
                r.summary.lowercase().contains(q) ||
                r.tags.any { it.lowercase().contains(q) } ||
                r.ingredients.any { it.lowercase().contains(q) }
            matchesMeal && matchesHealthy && matchesPopular && matchesFestiveOnly &&
                matchesNoCook && matchesTime && matchesDiff && matchesFest && matchesQuery
        }
        when (sortBy) {
            "fastest" -> matched.sortedBy { it.minutes }
            "easiest" -> matched.sortedBy {
                when (it.difficulty.lowercase()) {
                    "easy" -> 0
                    "medium" -> 1
                    else -> 2
                }
            }
            "alpha" -> matched.sortedBy { it.title }
            else -> matched
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(WarmIvory)
            .testTag("recipes_screen"),
        contentPadding = PaddingValues(bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Editorial Deep Forest Header Banner
        item {
            Box(
                modifier = Modifier
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(26.dp))
                    .background(
                        Brush.linearGradient(
                            listOf(MidnightForest, DeepForest, EmeraldAccent)
                        )
                    )
            ) {
                KonarkWheelArt(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 8.dp, bottom = 6.dp)
                        .width(138.dp)
                        .height(78.dp)
                )
                Column(modifier = Modifier.padding(20.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "ODIA KITCHEN",
                            fontSize = 10.5.sp,
                            fontWeight = FontWeight.ExtraBold,
                            letterSpacing = 2.sp,
                            color = AmberGold
                        )
                        Surface(
                            color = Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(99.dp),
                            border = BorderStroke(1.dp, AmberGold.copy(alpha = 0.45f))
                        ) {
                            Text(
                                text = "${filteredRecipes.size} of ${RecipeData.allRecipes.size} recipes",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = SoftGold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Authentic Recipes from Odisha",
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        fontSize = 27.sp,
                        lineHeight = 31.sp,
                        color = SoftCream
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = "Traditional pithas, dalma, pakhala, besara and temple khechedi — linked straight to your pantry staples.",
                        fontSize = 13.sp,
                        color = SoftCream.copy(alpha = 0.84f),
                        lineHeight = 19.sp
                    )
                }
            }
        }

        // Festival Collections Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, tint = DeepAmber, modifier = Modifier.size(16.dp))
                        Text(
                            text = "Festival Collections",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 18.sp,
                            color = ForestText
                        )
                    }
                    if (activeFestivalKey != null) {
                        Text(
                            text = "Clear",
                            color = ForestGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.5.sp,
                            modifier = Modifier
                                .clickable { activeFestivalKey = null }
                                .padding(4.dp)
                        )
                    }
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(RecipeData.festivalCollections, key = { it.key }) { fest ->
                        val on = activeFestivalKey == fest.key
                        val count = RecipeData.allRecipes.count(fest.matcher)
                        Card(
                            onClick = { activeFestivalKey = if (on) null else fest.key },
                            shape = RoundedCornerShape(20.dp),
                            colors = CardDefaults.cardColors(containerColor = if (on) DeepForest else PureCream),
                            border = BorderStroke(1.dp, if (on) AmberGold else SageBorder),
                            elevation = CardDefaults.cardElevation(defaultElevation = if (on) 4.dp else 1.dp),
                            modifier = Modifier
                                .width(178.dp)
                                .testTag("festival_chip_${fest.key}")
                        ) {
                            Column(modifier = Modifier.padding(14.dp)) {
                                Text(
                                    text = fest.season.uppercase(),
                                    color = if (on) AmberGold else DeepAmber,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Bold,
                                    letterSpacing = 1.2.sp
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = fest.name,
                                    fontFamily = PlayfairDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 16.sp,
                                    color = if (on) SoftCream else ForestText
                                )
                                Text(
                                    text = "$count ${if (count == 1) "recipe" else "recipes"}",
                                    fontSize = 11.5.sp,
                                    color = if (on) SoftCream.copy(alpha = 0.78f) else MutedSageText
                                )
                            }
                        }
                    }
                }
            }
        }

        // Search by Ingredient + Advanced Filter Sheet Button
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = ingredientQuery,
                        onValueChange = { ingredientQuery = it },
                        placeholder = { Text("Search ingredient (ragi, jaggery…)", fontSize = 13.5.sp, color = MutedSageText) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = ForestGreen) },
                        trailingIcon = {
                            if (ingredientQuery.isNotEmpty()) {
                                IconButton(onClick = { ingredientQuery = "" }) {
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
                            .weight(1f)
                            .testTag("recipe_ingredient_input")
                    )

                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = if (advancedFilterCount > 0) DeepForest else PureCream,
                        border = BorderStroke(
                            1.dp,
                            if (advancedFilterCount > 0) AmberGold.copy(alpha = 0.7f) else SageBorder
                        ),
                        modifier = Modifier
                            .height(54.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .clickable { showFilterSheet = true }
                            .testTag("recipe_filter_sheet_btn")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Tune,
                                contentDescription = "Filter recipes",
                                tint = if (advancedFilterCount > 0) SoftGold else ForestGreen,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Filters",
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (advancedFilterCount > 0) Color.White else ForestGreen
                            )
                            if (advancedFilterCount > 0) {
                                Surface(shape = CircleShape, color = NatureLime, modifier = Modifier.size(20.dp)) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = advancedFilterCount.toString(),
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = DeepForest
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(RecipeData.ingredientChips) { chip ->
                        val active = ingredientQuery.equals(chip, ignoreCase = true)
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = if (active) NatureLime else PureCream,
                            border = BorderStroke(1.dp, if (active) NatureLime else SageBorder),
                            modifier = Modifier
                                .height(34.dp)
                                .clip(RoundedCornerShape(99.dp))
                                .clickable { ingredientQuery = if (active) "" else chip }
                        ) {
                            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp)) {
                                Text(
                                    text = chip,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (active) DeepForest else ForestGreen
                                )
                            }
                        }
                    }
                }
            }
        }

        // Meal Tabs + Quick Time / Healthy Toggles
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(RecipeData.mealGroups) { group ->
                    val on = mealFilter == group
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (on) DeepForest else Color.White,
                        border = BorderStroke(1.dp, if (on) DeepForest else WarmBorder),
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { mealFilter = group }
                    ) {
                        Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 14.dp)) {
                            Text(
                                text = group,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = if (on) SoftGold else ForestText
                            )
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (timeFilter == "<=30") AmberGold else Color.White,
                        border = BorderStroke(1.dp, if (timeFilter == "<=30") AmberGold else WarmBorder),
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { timeFilter = if (timeFilter == "<=30") "All" else "<=30" }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.AccessTime, contentDescription = null, tint = DeepForest, modifier = Modifier.size(15.dp))
                            Text("Under 30m", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = DeepForest)
                        }
                    }
                }
                item {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = if (healthyOnly) NatureLime else Color.White,
                        border = BorderStroke(1.dp, if (healthyOnly) NatureLime else WarmBorder),
                        modifier = Modifier
                            .height(38.dp)
                            .clip(RoundedCornerShape(99.dp))
                            .clickable { healthyOnly = !healthyOnly }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 13.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.Eco, contentDescription = null, tint = DeepForest, modifier = Modifier.size(15.dp))
                            Text("Healthy", fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, color = DeepForest)
                        }
                    }
                }
            }
        }

        // Active Filter Summary Pills
        if (advancedFilterCount > 0 || mealFilter != "All" || activeFestivalKey != null) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (mealFilter != "All") {
                        item { ActiveFilterPill(label = mealFilter, onRemove = { mealFilter = "All" }) }
                    }
                    if (activeFestival != null) {
                        item { ActiveFilterPill(label = activeFestival.name, onRemove = { activeFestivalKey = null }) }
                    }
                    if (timeFilter != "All") {
                        val timeLabel = when (timeFilter) {
                            "<=15" -> "≤ 15 min"
                            "<=30" -> "≤ 30 min"
                            else -> "45+ min"
                        }
                        item { ActiveFilterPill(label = timeLabel, onRemove = { timeFilter = "All" }) }
                    }
                    if (difficultyFilter != "All") {
                        item { ActiveFilterPill(label = difficultyFilter, onRemove = { difficultyFilter = "All" }) }
                    }
                    if (healthyOnly) {
                        item { ActiveFilterPill(label = "Healthy", onRemove = { healthyOnly = false }) }
                    }
                    if (popularOnly) {
                        item { ActiveFilterPill(label = "Popular", onRemove = { popularOnly = false }) }
                    }
                    if (festiveOnly) {
                        item { ActiveFilterPill(label = "Festive", onRemove = { festiveOnly = false }) }
                    }
                    if (noCookOnly) {
                        item { ActiveFilterPill(label = "No-Cook", onRemove = { noCookOnly = false }) }
                    }
                    if (sortBy != "featured") {
                        val sLabel = when (sortBy) {
                            "fastest" -> "Fastest"
                            "easiest" -> "Easiest"
                            else -> "A–Z"
                        }
                        item { ActiveFilterPill(label = "Sort: $sLabel", onRemove = { sortBy = "featured" }) }
                    }
                    item {
                        Text(
                            text = "Reset all",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = ForestGreen,
                            modifier = Modifier
                                .clip(RoundedCornerShape(99.dp))
                                .clickable {
                                    mealFilter = "All"
                                    healthyOnly = false
                                    popularOnly = false
                                    festiveOnly = false
                                    noCookOnly = false
                                    timeFilter = "All"
                                    difficultyFilter = "All"
                                    sortBy = "featured"
                                    activeFestivalKey = null
                                }
                                .padding(horizontal = 8.dp, vertical = 6.dp)
                                .testTag("recipe_reset_filters")
                        )
                    }
                }
            }
        }

        // Recipe List
        if (filteredRecipes.isEmpty()) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(32.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("No matching Odia recipes", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 20.sp, color = ForestText)
                    Spacer(Modifier.height(4.dp))
                    Text("Try clearing a filter or picking another ingredient chip.", color = MutedSageText, fontSize = 13.sp)
                    Spacer(Modifier.height(14.dp))
                    Button(
                        onClick = {
                            mealFilter = "All"
                            healthyOnly = false
                            popularOnly = false
                            festiveOnly = false
                            noCookOnly = false
                            timeFilter = "All"
                            difficultyFilter = "All"
                            sortBy = "featured"
                            activeFestivalKey = null
                            ingredientQuery = ""
                        },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ForestGreen)
                    ) {
                        Text("Reset Filters", fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            items(filteredRecipes, key = { it.slug }) { recipe ->
                val isSaved = recipe.slug in storeState.savedRecipeSlugs
                Card(
                    onClick = { onOpenRecipe(recipe.slug) },
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = PureCream),
                    border = BorderStroke(1.dp, WarmBorder),
                    elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .fillMaxWidth()
                        .testTag("recipe_card_${recipe.slug}")
                ) {
                    Column {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                        ) {
                            AssetImage(
                                uri = recipe.imageUri,
                                contentDescription = recipe.title,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(54.dp)
                                    .align(Alignment.BottomCenter)
                                    .background(
                                        Brush.verticalGradient(
                                            listOf(Color.Transparent, MidnightForest.copy(alpha = 0.55f))
                                        )
                                    )
                            )
                            Row(
                                modifier = Modifier
                                    .align(Alignment.TopStart)
                                    .padding(10.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                if (recipe.festive != null) {
                                    Surface(color = AmberGold, shape = RoundedCornerShape(99.dp)) {
                                        Text(
                                            text = recipe.festive,
                                            color = DeepForest,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                if (recipe.healthy) {
                                    Surface(color = NatureLime, shape = RoundedCornerShape(99.dp)) {
                                        Text(
                                            text = "Healthy",
                                            color = DeepForest,
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }
                            Surface(
                                shape = CircleShape,
                                color = if (isSaved) NatureLime else Color.White.copy(alpha = 0.92f),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(10.dp)
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .clickable { onToggleSaveRecipe(recipe.slug, recipe.title) }
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                        contentDescription = "Save recipe",
                                        tint = DeepForest,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            // Bottom glass time + level pill
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MidnightForest.copy(alpha = 0.72f),
                                modifier = Modifier
                                    .align(Alignment.BottomStart)
                                    .padding(10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(Icons.Filled.AccessTime, contentDescription = null, tint = SoftGold, modifier = Modifier.size(12.dp))
                                    Text(
                                        text = "${recipe.minutes} min · ${recipe.difficulty} · Serves ${recipe.servings}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = SoftCream
                                    )
                                }
                            }
                        }
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = recipe.mealCategory.uppercase(),
                                color = DeepAmber,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.2.sp
                            )
                            Spacer(Modifier.height(3.dp))
                            Text(
                                text = recipe.title,
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 21.sp,
                                color = ForestText
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = recipe.summary,
                                fontSize = 13.5.sp,
                                color = MutedSageText,
                                lineHeight = 19.sp,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }

    if (showFilterSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showFilterSheet = false },
            sheetState = sheetState,
            containerColor = WarmIvory,
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Filter Odia Kitchen",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 23.sp,
                            color = ForestText
                        )
                        Text(
                            text = "${filteredRecipes.size} matching recipes",
                            fontSize = 12.sp,
                            color = MutedSageText
                        )
                    }
                    IconButton(onClick = { showFilterSheet = false }) {
                        Icon(Icons.Filled.Close, contentDescription = "Close", tint = ForestText)
                    }
                }
                Spacer(Modifier.height(8.dp))
                HorizontalDivider(color = WarmBorder)

                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    // Time
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Prep & Cook Time", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ForestText)
                        val times = listOf("All" to "Any time", "<=15" to "≤ 15 min", "<=30" to "≤ 30 min", "45+" to "45+ min")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            times.forEach { (key, label) ->
                                RecipeSheetChip(label = label, selected = timeFilter == key) { timeFilter = key }
                            }
                        }
                    }

                    // Difficulty
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Difficulty Level", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ForestText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            listOf("All", "Easy", "Medium", "Hard").forEach { diff ->
                                RecipeSheetChip(label = diff, selected = difficultyFilter == diff) { difficultyFilter = diff }
                            }
                        }
                    }

                    // Style toggles
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Dish Style", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ForestText)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            RecipeSheetChip(label = "Healthy", selected = healthyOnly) { healthyOnly = !healthyOnly }
                            RecipeSheetChip(label = "Popular", selected = popularOnly) { popularOnly = !popularOnly }
                            RecipeSheetChip(label = "Festive", selected = festiveOnly) { festiveOnly = !festiveOnly }
                            RecipeSheetChip(label = "No-Cook / Cooling", selected = noCookOnly) { noCookOnly = !noCookOnly }
                        }
                    }

                    // Sort
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("Sort Recipes", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ForestText)
                        val sorts = listOf("featured" to "Featured", "fastest" to "Fastest First", "easiest" to "Easiest First", "alpha" to "A – Z")
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            sorts.forEach { (key, label) ->
                                RecipeSheetChip(label = label, selected = sortBy == key) { sortBy = key }
                            }
                        }
                    }
                }

                HorizontalDivider(color = WarmBorder)
                Spacer(Modifier.height(12.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            healthyOnly = false
                            popularOnly = false
                            festiveOnly = false
                            noCookOnly = false
                            timeFilter = "All"
                            difficultyFilter = "All"
                            sortBy = "featured"
                        },
                        shape = RoundedCornerShape(99.dp),
                        border = BorderStroke(1.dp, ForestGreen),
                        modifier = Modifier.weight(0.4f).height(48.dp)
                    ) {
                        Text("Reset", color = ForestGreen, fontWeight = FontWeight.Bold)
                    }
                    Button(
                        onClick = { showFilterSheet = false },
                        shape = RoundedCornerShape(99.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = Color.White),
                        modifier = Modifier.weight(0.6f).height(48.dp).testTag("recipe_apply_filters_btn")
                    ) {
                        Text("Show ${filteredRecipes.size} Recipes", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
private fun RecipeSheetChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = if (selected) DeepForest else Color.White,
        border = BorderStroke(1.dp, if (selected) DeepForest else SageBorder),
        modifier = Modifier
            .height(38.dp)
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            if (selected) {
                Icon(Icons.Filled.Check, contentDescription = null, tint = NatureLime, modifier = Modifier.size(14.dp))
            }
            Text(
                text = label,
                fontSize = 12.5.sp,
                fontWeight = FontWeight.SemiBold,
                color = if (selected) Color.White else ForestText
            )
        }
    }
}

@Composable
fun RecipeDetailScreen(
    slug: String,
    storeState: PersistedStoreState,
    onBack: () -> Unit,
    onToggleSaveRecipe: (String, String) -> Unit,
    onOpenProduct: (String) -> Unit,
    onAddToCart: (Product) -> Unit,
    onToggleWishlist: (Product) -> Unit
) {
    val recipe = remember(slug) { RecipeData.recipeBySlug(slug) }
    if (recipe == null) {
        Box(modifier = Modifier.fillMaxSize().background(WarmIvory), contentAlignment = Alignment.Center) {
            Text("Recipe not found", fontFamily = PlayfairDisplay, fontSize = 20.sp, color = ForestText)
        }
        return
    }

    val isSaved = recipe.slug in storeState.savedRecipeSlugs
    val linkedProducts = remember(recipe.slug) { CatalogData.productsForRecipe(recipe) }
    val cartQtyByProduct = remember(storeState.cart) {
        storeState.cart.groupBy { it.productSlug }.mapValues { (_, items) -> items.sumOf { it.quantity } }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmIvory)
            .testTag("recipe_detail_screen"),
        contentPadding = PaddingValues(bottom = 36.dp)
    ) {
        // Hero Photo
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 11f)
            ) {
                AssetImage(
                    uri = recipe.imageUri,
                    contentDescription = recipe.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.92f)) {
                        IconButton(onClick = onBack, modifier = Modifier.testTag("recipe_detail_back")) {
                            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = ForestText)
                        }
                    }
                    Surface(shape = CircleShape, color = Color.White.copy(alpha = 0.92f)) {
                        IconButton(onClick = { onToggleSaveRecipe(recipe.slug, recipe.title) }) {
                            Icon(
                                imageVector = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Bookmark recipe",
                                tint = ForestGreen
                            )
                        }
                    }
                }
            }
        }

        // Title, Meta, Nutrition
        item {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                    Surface(color = SageSurface, shape = RoundedCornerShape(99.dp)) {
                        Text(
                            text = recipe.mealCategory,
                            color = ForestGreen,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (recipe.festive != null) {
                        Surface(color = AmberGold, shape = RoundedCornerShape(99.dp)) {
                            Text(
                                text = recipe.festive,
                                color = DeepForest,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    text = recipe.title,
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 28.sp,
                    color = ForestText
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = recipe.summary,
                    fontSize = 14.sp,
                    lineHeight = 21.sp,
                    color = ForestText.copy(alpha = 0.85f)
                )

                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MetaPill(Icons.Filled.AccessTime, "Total", "${recipe.minutes} min", Modifier.weight(1f))
                    MetaPill(Icons.Filled.People, "Serves", recipe.servings, Modifier.weight(1f))
                    MetaPill(Icons.Filled.Restaurant, "Level", recipe.difficulty, Modifier.weight(1f))
                }

                // Nutrition
                if (recipe.nutrition.isNotEmpty()) {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recipe.nutrition.forEach { n ->
                            Surface(
                                color = Color.White,
                                shape = RoundedCornerShape(14.dp),
                                border = BorderStroke(1.dp, WarmBorder),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(n.label, fontSize = 10.5.sp, color = MutedSageText)
                                    Text(n.value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ForestGreen)
                                }
                            }
                        }
                    }
                }

                // Ingredients
                Spacer(Modifier.height(20.dp))
                Text("Ingredients", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ForestText)
                Spacer(Modifier.height(8.dp))
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Color.White),
                    border = BorderStroke(1.dp, WarmBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        recipe.ingredients.forEach { ing ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Box(
                                    modifier = Modifier
                                        .padding(top = 7.dp)
                                        .size(6.dp)
                                        .clip(CircleShape)
                                        .background(AmberGold)
                                )
                                Text(ing, fontSize = 14.sp, color = ForestText, lineHeight = 20.sp)
                            }
                        }
                    }
                }

                // Method Steps
                Spacer(Modifier.height(20.dp))
                Text("Traditional Method", fontFamily = PlayfairDisplay, fontWeight = FontWeight.Bold, fontSize = 21.sp, color = ForestText)
                Spacer(Modifier.height(8.dp))
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    recipe.steps.forEachIndexed { idx, step ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
                            colors = CardDefaults.cardColors(containerColor = Color.White),
                            border = BorderStroke(1.dp, WarmBorder)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = DeepForest,
                                    modifier = Modifier.size(26.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text("${idx + 1}", color = SoftGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                    }
                                }
                                Text(
                                    text = step,
                                    fontSize = 14.sp,
                                    lineHeight = 20.sp,
                                    color = ForestText,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // Kitchen Notes
                if (recipe.notes.isNotBlank()) {
                    Spacer(Modifier.height(16.dp))
                    Surface(
                        color = SageSurface,
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, SageBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Text("KITCHEN NOTE", fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp, color = ForestGreen)
                            Spacer(Modifier.height(4.dp))
                            Text(recipe.notes, fontSize = 13.5.sp, color = ForestText, lineHeight = 19.sp)
                        }
                    }
                }
            }
        }

        // Shop Ingredients from AaharNest Pantry
        if (linkedProducts.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp)) {
                        Text(
                            text = "Shop ingredients from AaharNest",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            color = ForestText
                        )
                        Text(
                            text = "Real pantry staples used in ${recipe.title}",
                            fontSize = 12.5.sp,
                            color = MutedSageText
                        )
                    }
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        items(linkedProducts, key = { it.slug }) { prod ->
                            ProductCard(
                                product = prod,
                                isWished = prod.slug in storeState.wishlistSlugs,
                                cartQuantity = cartQtyByProduct[prod.slug] ?: 0,
                                onClick = { onOpenProduct(prod.slug) },
                                onAddToCart = { onAddToCart(prod) },
                                onToggleWishlist = { onToggleWishlist(prod) },
                                modifier = Modifier.width(166.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MetaPill(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    modifier: Modifier = Modifier
) {
    Surface(
        color = SageSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SageBorder),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = ForestGreen, modifier = Modifier.size(18.dp))
            Spacer(Modifier.height(2.dp))
            Text(label, fontSize = 10.5.sp, color = MutedSageText)
            Text(value, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ForestText)
        }
    }
}
