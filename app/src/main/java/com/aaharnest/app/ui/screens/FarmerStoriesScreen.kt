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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aaharnest.app.data.remote.ApiFarmerDto
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.FarmersUiState
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassSurface
import com.aaharnest.app.ui.theme.GlassVariant
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

private data class OdishaBeltInfo(
    val district: String,
    val crops: String,
    val detail: String,
    val targetCategorySlug: String
)

private val verifiedOdishaBelts = listOf(
    OdishaBeltInfo("Koraput", "Finger millet (mandia), minor millets, rajma", "Terraced rain-fed highlands supporting traditional millet crops.", "organic-millets-grains"),
    OdishaBeltInfo("Kandhamal", "Hill turmeric, ginger", "Shade-grown aromatic hill spices harvested and sun-dried near source.", "organic-spices"),
    OdishaBeltInfo("Rayagada", "Millets, niger seed, pulses", "Smallholder hill plots along the Eastern Ghats.", "organic-millets-grains"),
    OdishaBeltInfo("Kalahandi", "Chana, moong, arhar, oilseeds", "Pulse-growing belt supplying core dals.", "organic-pulses-dals"),
    OdishaBeltInfo("Mayurbhanj", "Oilseeds, pulses and tubers", "Forest-fringe smallholdings farmed on seasonal rains.", "cold-pressed-oils"),
    OdishaBeltInfo("Sundargarh", "Rice, sesame and traditional grains", "Mixed plateau cropping in north-west Odisha.", "organic-super-seeds")
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FarmerStoriesScreen(
    farmersState: FarmersUiState,
    onLoadFarmers: (forceRefresh: Boolean) -> Unit,
    onBack: () -> Unit,
    onOpenCategory: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    LaunchedEffect(Unit) {
        onLoadFarmers(false)
    }

    Scaffold(
        containerColor = WarmCream,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings["farmers.navTitle"],
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        color = DeepForest
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("farmers_back_button")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = DeepForest
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PureWhite)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(innerPadding)
                .testTag("farmer_stories_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                GlassSurface(
                    variant = GlassVariant.Forest,
                    shape = RoundedCornerShape(22.dp),
                    enableFrostLayer = true,
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Agriculture,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "GROWN IN ODISHA",
                                color = AmberGold,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 0.8.sp
                            )
                        }
                        Text(
                            text = "Connecting Odisha Growers with Your Kitchen",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 22.sp,
                            color = PureWhite
                        )
                        Text(
                            text = "AaharNest never fabricates farmer profiles or impact numbers. Verified grower stories fetched from our backend appear below; illustrative belt summaries explain where our staples originate today.",
                            fontSize = 13.sp,
                            lineHeight = 19.sp,
                            color = PureWhite.copy(alpha = 0.88f)
                        )
                    }
                }
            }

            if (farmersState.isLoading) {
                item {
                    GlassSurface(
                        variant = GlassVariant.Light,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            CircularProgressIndicator(strokeWidth = 2.dp, color = DeepForest, modifier = Modifier.size(20.dp))
                            Text("Loading verified farmer stories…", color = DeepForest, fontSize = 13.5.sp)
                        }
                    }
                }
            } else if (farmersState.farmers.isNotEmpty()) {
                items(farmersState.farmers, key = { it.id }) { farmer ->
                    FarmerProfileCard(
                        farmer = farmer,
                        onOpenCropCategory = {
                            val slug = guessCategoryForCrop(farmer.crop)
                            onOpenCategory(slug)
                        }
                    )
                }
            } else {
                // Honest editorial empty / fallback state — zero invented personas or statistics
                item {
                    GlassSurface(
                        variant = GlassVariant.GoldTint,
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = PaddingValues(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("farmers_editorial_empty_state")
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "Authentic Producer Profiles Coming Soon",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 17.sp,
                                color = DeepForest
                            )
                            Text(
                                text = if (!farmersState.error.isNullOrBlank()) {
                                    "Live grower stories from AaharNest backend are currently unavailable (${farmersState.error}). Rather than displaying synthetic farmer data, we share the verified Odisha agricultural belts supplying our catalogue."
                                } else {
                                    "Verified individual producer stories are being documented carefully with grower consent. Below are the verified Odisha regions represented across AaharNest."
                                },
                                fontSize = 13.sp,
                                lineHeight = 19.sp,
                                color = CharcoalText
                            )
                            OutlinedButton(
                                onClick = { onLoadFarmers(true) },
                                shape = RoundedCornerShape(10.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Refresh from Server", fontSize = 12.sp)
                            }
                        }
                    }
                }
            }

            item {
                Text(
                    text = "Odisha Sourcing Belts",
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 20.sp,
                    color = DeepForest
                )
            }

            items(verifiedOdishaBelts, key = { it.district }) { belt ->
                GlassSurface(
                    variant = GlassVariant.Light,
                    shape = RoundedCornerShape(18.dp),
                    contentPadding = PaddingValues(16.dp),
                    onClick = { onOpenCategory(belt.targetCategorySlug) },
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.LocationOn,
                                contentDescription = null,
                                tint = AmberGold,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "${belt.district}, Odisha",
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = DeepForest
                            )
                        }
                        Text(
                            text = belt.crops,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = CharcoalText
                        )
                        Text(
                            text = belt.detail,
                            fontSize = 12.5.sp,
                            color = MutedSageText
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FarmerProfileCard(
    farmer: ApiFarmerDto,
    onOpenCropCategory: () -> Unit
) {
    GlassSurface(
        variant = GlassVariant.Light,
        shape = RoundedCornerShape(20.dp),
        enableFrostLayer = true,
        contentPadding = PaddingValues(0.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("farmer_profile_${farmer.id}")
    ) {
        Column {
            if (farmer.image.isNotBlank()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(176.dp)
                        .background(PureWhite)
                ) {
                    AsyncImage(
                        model = farmer.image,
                        contentDescription = farmer.name,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (farmer.demo) {
                        Surface(
                            color = DeepForest.copy(alpha = 0.88f),
                            shape = RoundedCornerShape(99.dp),
                            modifier = Modifier
                                .padding(12.dp)
                                .align(Alignment.TopStart)
                        ) {
                            Text(
                                text = "Illustrative Belt Profile",
                                color = SoftSage,
                                fontSize = 10.5.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(16.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(Icons.Filled.LocationOn, contentDescription = null, tint = AmberGold, modifier = Modifier.size(14.dp))
                    Text(
                        text = listOf(farmer.district.ifBlank { farmer.region }, farmer.crop).filter { it.isNotBlank() }.joinToString(" · "),
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Bold,
                        color = DeepForest
                    )
                }
                Text(
                    text = farmer.name,
                    fontFamily = PlayfairDisplay,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = CharcoalText
                )
                Text(
                    text = farmer.story,
                    fontSize = 13.sp,
                    lineHeight = 19.sp,
                    color = CharcoalText.copy(alpha = 0.85f)
                )
                if (farmer.grows.isNotBlank()) {
                    Text(
                        text = "Crops: ${farmer.grows}",
                        fontSize = 12.sp,
                        color = MutedSageText
                    )
                }
                Button(
                    onClick = onOpenCropCategory,
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite)
                ) {
                    Text("Explore Related Products", fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

private fun guessCategoryForCrop(crop: String): String {
    val c = crop.lowercase()
    return when {
        c.contains("millet") || c.contains("ragi") || c.contains("mandia") -> "organic-millets-grains"
        c.contains("turmeric") || c.contains("spice") -> "organic-spices"
        c.contains("pulse") || c.contains("dal") -> "organic-pulses-dals"
        c.contains("oil") -> "cold-pressed-oils"
        else -> "organic-millets-grains"
    }
}
