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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Agriculture
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.RestaurantMenu
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.components.AssetImage
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.GlassSurface
import com.aaharnest.app.ui.theme.GlassVariant
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream

private data class StoryChapterSpec(
    val code: String,
    val title: String,
    val body: String,
    val icon: ImageVector,
    val isEditableMilestone: Boolean = false
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun OurStoryScreen(
    onBack: () -> Unit,
    onOpenCategory: (String) -> Unit,
    onOpenFarmerStories: () -> Unit,
    onOpenHeritage: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val chapters = listOf(
        StoryChapterSpec(
            code = "A",
            title = "Our Beginning",
            body = "AaharNest began with a clear, honest focus: helping families discover everyday Indian wholefoods with transparent labels and verified Odisha origin — starting from one state we know closely rather than making vague nationwide sourcing claims.",
            icon = Icons.Filled.Spa
        ),
        StoryChapterSpec(
            code = "B",
            title = "Our Food Heritage",
            body = "Odisha's kitchens are shaped by rain-fed mandia (finger millet) from Koraput, fragrant hill haldi from Kandhamal, heirloom pulses from Kalahandi, and traditional cold-pressed oils. Every category links directly to home recipes — pithas, dalma, pakhala and millet khichdi — so ingredients never sit unused.",
            icon = Icons.Filled.RestaurantMenu
        ),
        StoryChapterSpec(
            code = "C",
            title = "Our Farmers, Our Foundation",
            body = "Today our catalogue draws from smallholder growing belts across six primary Odisha districts — Koraput, Kandhamal, Rayagada, Kalahandi, Mayurbhanj and Sundargarh (as well as coastal Ganjam and upland Kendujhar crops). Whenever practical, AaharNest commits ahead of the season and avoids claiming zero intermediaries where processing layers exist.",
            icon = Icons.Filled.Agriculture
        ),
        StoryChapterSpec(
            code = "D",
            title = "From Odisha to the World",
            body = "Kataka to California reflects AaharNest's long-term vision: delivering Odisha-origin pantry staples across India today, and building the supply-chain readiness and transparency required to share Odisha's food heritage with families around the world.",
            icon = Icons.Filled.Public,
            isEditableMilestone = true
        ),
        StoryChapterSpec(
            code = "E",
            title = "Our Commitment",
            body = "We never fabricate certifications, farmer counts, or sourcing statistics. Organic status, FSSAI details, and packer disclosures are updated strictly as verified supplier documentation arrives, and nutritional content remains general culinary guidance rather than medical claims.",
            icon = Icons.Filled.VerifiedUser
        )
    )

    val exploreSlugs = listOf(
        "organic-millets-grains",
        "organic-spices",
        "organic-pulses-dals",
        "cold-pressed-oils",
        "organic-breakfast"
    )

    Scaffold(
        containerColor = WarmCream,
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings["story.navTitle"],
                        fontFamily = PlayfairDisplay,
                        fontWeight = FontWeight.Bold,
                        color = DeepForest
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("story_back_button")) {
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
                .testTag("our_story_screen"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    AssetImage(
                        uri = "file:///android_asset/m/b_konark-1080.webp",
                        contentDescription = "Kataka to California — Odisha Heritage",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    0.0f to DeepForest.copy(alpha = 0.42f),
                                    0.5f to DeepForest.copy(alpha = 0.78f),
                                    1.0f to DeepForest.copy(alpha = 0.94f)
                                )
                            )
                    )
                    Column(
                        verticalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(20.dp)
                    ) {
                        GlassSurface(
                            variant = GlassVariant.Forest,
                            shape = RoundedCornerShape(99.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 5.dp)
                        ) {
                            Text(
                                text = "AAHARNEST CHRONICLE",
                                color = AmberGold,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.sp
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = "KATAKA TO CALIFORNIA",
                                fontFamily = PlayfairDisplay,
                                fontWeight = FontWeight.Bold,
                                fontSize = 26.sp,
                                color = PureWhite,
                                modifier = Modifier.testTag("story_main_headline")
                            )
                            Text(
                                text = "Rooted in Odisha. Shared with the world.",
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                color = SoftSage
                            )
                        }
                    }
                }
            }

            chapters.forEach { chapter ->
                item(key = chapter.code) {
                    GlassSurface(
                        variant = if (chapter.isEditableMilestone) GlassVariant.GoldTint else GlassVariant.Light,
                        shape = RoundedCornerShape(20.dp),
                        enableFrostLayer = true,
                        contentPadding = PaddingValues(18.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = DeepForest,
                                    modifier = Modifier.size(32.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = chapter.icon,
                                            contentDescription = null,
                                            tint = HarvestGold,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "${chapter.code}. ${chapter.title}",
                                    fontFamily = PlayfairDisplay,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 18.sp,
                                    color = DeepForest
                                )
                            }

                            Text(
                                text = chapter.body,
                                fontSize = 13.5.sp,
                                lineHeight = 20.sp,
                                color = CharcoalText
                            )

                            if (chapter.isEditableMilestone) {
                                Surface(
                                    color = PureWhite.copy(alpha = 0.78f),
                                    shape = RoundedCornerShape(12.dp),
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.Top,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.padding(10.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.EditNote,
                                            contentDescription = null,
                                            tint = DeepForest,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Global Milestone Log (Verified Facts Only): Pan-India delivery is active today. International shipping lanes, export certifications, and partner hubs will be published here once verified.",
                                            fontSize = 12.sp,
                                            lineHeight = 17.sp,
                                            color = MutedSageText
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // F. Explore Odisha
            item {
                GlassSurface(
                    variant = GlassVariant.Subtle,
                    shape = RoundedCornerShape(22.dp),
                    enableFrostLayer = true,
                    contentPadding = PaddingValues(18.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "F. Explore Odisha",
                            fontFamily = PlayfairDisplay,
                            fontWeight = FontWeight.Bold,
                            fontSize = 19.sp,
                            color = DeepForest
                        )
                        Text(
                            text = "Browse Odisha-origin categories, heritage stories, and producer belts directly connected to the grains and spices in this story.",
                            fontSize = 13.sp,
                            color = CharcoalText.copy(alpha = 0.8f)
                        )

                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            exploreSlugs.forEach { slug ->
                                val cat = CatalogData.categories.find { it.slug == slug } ?: return@forEach
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = PureWhite,
                                    border = BorderStroke(1.dp, WarmBorder),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(99.dp))
                                        .clickable { onOpenCategory(cat.slug) }
                                ) {
                                    Text(
                                        text = strings.categoryTitle(cat.slug, cat.name),
                                        color = DeepForest,
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onOpenFarmerStories,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = DeepForest, contentColor = PureWhite),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("story_open_farmers_btn")
                            ) {
                                Text(strings["farmers.navTitle"], fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                            Button(
                                onClick = onOpenHeritage,
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = HarvestGold, contentColor = DeepForest),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text("Taste of Odisha", fontSize = 12.5.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}
