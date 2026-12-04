package com.aaharnest.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Remove
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.aaharnest.app.data.CatalogData
import com.aaharnest.app.data.Product
import com.aaharnest.app.data.formatInr
import com.aaharnest.app.localization.LocalAppStrings
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.CharcoalText
import com.aaharnest.app.ui.theme.DeepAmber
import com.aaharnest.app.ui.theme.DeepForest
import com.aaharnest.app.ui.theme.ForestGreen
import com.aaharnest.app.ui.theme.HarvestGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.PlayfairDisplay
import com.aaharnest.app.ui.theme.PrimaryGreen
import com.aaharnest.app.ui.theme.PureWhite
import com.aaharnest.app.ui.theme.SageSurface
import com.aaharnest.app.ui.theme.SoftGold
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmBorder
import com.aaharnest.app.ui.theme.WarmCream
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

const val AAHARNEST_LOGO_ASSET_URI = "file:///android_asset/aaharnest-mark.png"

@Composable
fun AssetImage(
    uri: String,
    contentDescription: String?,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Fit
) {
    AsyncImage(
        model = uri,
        contentDescription = contentDescription,
        contentScale = contentScale,
        modifier = modifier
    )
}

/**
 * Exact unaltered original AaharNest brand logo.
 * Preserves original aspect ratio, transparency, colours and proportions without cropping or distortion.
 */
@Composable
fun AaharNestLogoMark(
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    AsyncImage(
        model = AAHARNEST_LOGO_ASSET_URI,
        contentDescription = "AaharNest logo",
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size)
    )
}

/**
 * Two-tone AaharNest brand wordmark matching the live web app ("Aahar" in deep forest + "Nest" in harvest gold).
 */
@Composable
fun AaharNestWordmark(
    fontSizeSp: Float = 21f,
    modifier: Modifier = Modifier
) {
    Text(
        text = buildAnnotatedString {
            withStyle(SpanStyle(color = DeepForest)) { append("Aahar") }
            withStyle(SpanStyle(color = HarvestGold)) { append("Nest") }
        },
        fontFamily = PlayfairDisplay,
        fontWeight = FontWeight.Bold,
        fontSize = fontSizeSp.sp,
        lineHeight = (fontSizeSp + 2f).sp,
        modifier = modifier
    )
}

/**
 * Continuous right-to-left scrolling marquee announcement bar for the Home Screen top.
 */
@Composable
fun TopAnnouncementMarquee(
    text: String? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val resolvedText = text
        ?: "🇮🇳 ${strings["util.madeInIndia"]}   •   ${strings["util.supportLocal"]}   •   ${strings["util.freeShipping"]}   •   ${strings["nav.deals"]}   •   ${strings["common.pureGenuine"]}   •   "
    val infiniteTransition = rememberInfiniteTransition(label = "announcement_marquee")
    val progress by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "marquee_progress"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(32.dp)
            .background(DeepForest)
            .clipToBounds()
            .testTag("home_marquee_banner"),
        contentAlignment = Alignment.CenterStart
    ) {
        Layout(
            content = {
                repeat(3) {
                    Text(
                        text = resolvedText,
                        color = PureWhite,
                        fontSize = 11.5.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        ) { measurables, constraints ->
            val loose = constraints.copy(minWidth = 0, maxWidth = Constraints.Infinity)
            val placed = measurables.map { it.measure(loose) }
            val cycleWidth = placed.first().width.coerceAtLeast(1)
            val xOffset = -(progress * cycleWidth).roundToInt()
            val height = maxOf(constraints.minHeight, placed.first().height)
            layout(constraints.maxWidth, height) {
                placed.forEachIndexed { index, placeable ->
                    val y = (height - placeable.height) / 2
                    placeable.placeRelative(xOffset + index * cycleWidth, y)
                }
            }
        }
    }
}

@Composable
fun BotanicalHairline(modifier: Modifier = Modifier) {
    HorizontalDivider(
        modifier = modifier.fillMaxWidth(),
        thickness = 1.dp,
        color = WarmBorder
    )
}

@Composable
fun AaharNestTopBar(
    cartCount: Int,
    wishlistCount: Int = 0,
    showMarquee: Boolean = false,
    onSearchClick: () -> Unit,
    onWishlistClick: () -> Unit = {},
    onCartClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PureWhite,
        shadowElevation = 1.dp,
        modifier = modifier.fillMaxWidth()
    ) {
        Column {
            if (showMarquee) {
                TopAnnouncementMarquee()
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    AaharNestLogoMark(size = 38.dp)
                    Column {
                        val strings = LocalAppStrings.current
                        AaharNestWordmark(fontSizeSp = 21f)
                        Text(
                            text = strings["header.tagline"],
                            fontSize = 11.sp,
                            color = MutedSageText,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(0.dp)
                ) {
                    IconButton(
                        onClick = onSearchClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("top_bar_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Search,
                            contentDescription = "Search products",
                            tint = DeepForest,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onWishlistClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("top_bar_wishlist_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (wishlistCount > 0) {
                                    Badge(
                                        containerColor = SoftSage,
                                        contentColor = DeepForest
                                    ) {
                                        Text(
                                            text = if (wishlistCount > 99) "99+" else wishlistCount.toString(),
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 9.5.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = if (wishlistCount > 0) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Wishlist",
                                tint = DeepForest,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                    IconButton(
                        onClick = onCartClick,
                        modifier = Modifier
                            .size(44.dp)
                            .testTag("top_bar_cart_button")
                    ) {
                        BadgedBox(
                            badge = {
                                if (cartCount > 0) {
                                    Badge(
                                        containerColor = HarvestGold,
                                        contentColor = DeepForest
                                    ) {
                                        Text(
                                            text = if (cartCount > 99) "99+" else cartCount.toString(),
                                            fontWeight = FontWeight.ExtraBold,
                                            fontSize = 10.sp
                                        )
                                    }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.ShoppingBag,
                                contentDescription = "Shopping cart",
                                tint = DeepForest,
                                modifier = Modifier.size(21.dp)
                            )
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = WarmBorder)
        }
    }
}

@Composable
fun SectionHeader(
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                fontFamily = PlayfairDisplay,
                fontWeight = FontWeight.Bold,
                fontSize = 21.sp,
                lineHeight = 25.sp,
                color = CharcoalText
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    fontSize = 12.5.sp,
                    color = MutedSageText,
                    modifier = Modifier.padding(top = 2.dp)
                )
            }
        }
        if (actionLabel != null && onActionClick != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onActionClick)
                    .padding(horizontal = 6.dp, vertical = 6.dp)
            ) {
                Text(
                    text = actionLabel,
                    fontSize = 13.sp,
                    color = DeepForest,
                    fontWeight = FontWeight.SemiBold
                )
                Spacer(Modifier.width(3.dp))
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                    contentDescription = null,
                    tint = DeepForest,
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

@Composable
fun ActiveFilterPill(
    label: String,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(99.dp),
        color = DeepForest,
        modifier = modifier
            .height(34.dp)
            .clip(RoundedCornerShape(99.dp))
            .clickable(onClick = onRemove)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Text(
                text = label,
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                color = PureWhite
            )
            Icon(
                imageVector = Icons.Filled.Close,
                contentDescription = "Remove filter $label",
                tint = HarvestGold,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun HomeMetallicAddToCartButton(
    text: String,
    containerColor: Color,
    enableShine: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shineModifier = if (enableShine) {
        val infiniteTransition = rememberInfiniteTransition(label = "btn_shine")
        val sweep by infiniteTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 2500, delayMillis = 500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "btn_shine_sweep"
        )
        Modifier.drawWithContent {
            drawContent()
            val bandWidth = size.width * 0.34f
            val centerX = size.width * sweep
            val shineBrush = Brush.linearGradient(
                colors = listOf(
                    Color.Transparent,
                    Color.White.copy(alpha = 0.16f),
                    Color.White.copy(alpha = 0.44f),
                    SoftGold.copy(alpha = 0.24f),
                    Color.Transparent
                ),
                start = Offset(centerX - bandWidth, 0f),
                end = Offset(centerX + bandWidth * 0.65f, size.height)
            )
            drawRect(brush = shineBrush)
        }
    } else {
        Modifier
    }

    Button(
        onClick = onClick,
        shape = RoundedCornerShape(10.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = containerColor,
            contentColor = PureWhite
        ),
        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp),
        modifier = modifier
            .fillMaxWidth()
            .height(38.dp)
            .clip(RoundedCornerShape(10.dp))
            .then(shineModifier)
    ) {
        Text(
            text = text,
            fontSize = 12.5.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1
        )
    }
}

@Composable
private fun PulsingDealPriceBadge(
    priceText: String,
    isPulsing: Boolean
) {
    if (!isPulsing) {
        Text(
            text = priceText,
            fontWeight = FontWeight.Bold,
            fontSize = 16.sp,
            color = DeepForest
        )
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "deal_price_pulse")
    val pulseFactor by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 950, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "deal_pulse_factor"
    )
    val scale = 1f + (0.045f * pulseFactor)
    val bgAlpha = 0.14f + (0.24f * pulseFactor)
    val borderAlpha = 0.35f + (0.55f * pulseFactor)

    Surface(
        color = AmberGold.copy(alpha = bgAlpha),
        shape = RoundedCornerShape(8.dp),
        border = BorderStroke(1.dp, AmberGold.copy(alpha = borderAlpha)),
        modifier = Modifier.scale(scale)
    ) {
        Text(
            text = priceText,
            fontWeight = FontWeight.ExtraBold,
            fontSize = 16.sp,
            color = if (pulseFactor > 0.55f) DeepAmber else DeepForest,
            modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun ProductCard(
    product: Product,
    isWished: Boolean,
    onClick: () -> Unit,
    onAddToCart: () -> Unit,
    onToggleWishlist: () -> Unit,
    modifier: Modifier = Modifier,
    cartQuantity: Int = 0,
    onDecrementCart: (() -> Unit)? = null,
    isDealPricePulse: Boolean = false,
    enableAddToCartShine: Boolean = false
) {
    val heartScale by animateFloatAsState(
        targetValue = if (isWished) 1.15f else 1f,
        animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy),
        label = "heart_scale"
    )
    val heartColor by animateColorAsState(
        targetValue = if (isWished) DeepForest else MutedSageText,
        label = "heart_color"
    )

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, if (isDealPricePulse) AmberGold.copy(alpha = 0.55f) else WarmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier.testTag("product_card_${product.slug}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Uncropped fitCenter product packaging stage
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .background(WarmCream)
            ) {
                AssetImage(
                    uri = product.imageUri,
                    contentDescription = product.name,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp)
                )

                // Selective Harvest Gold discount / deal badge
                val badgeText = when {
                    product.isTodaysDeal && product.discountPct > 0 -> "${product.discountPct}% OFF"
                    product.isCombo && product.savingsAmount > 0 -> "Save ${formatInr(product.savingsAmount)}"
                    product.discountPct >= 10 -> "${product.discountPct}% OFF"
                    else -> null
                }
                if (badgeText != null) {
                    Surface(
                        color = HarvestGold,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = badgeText,
                            color = DeepForest,
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                        )
                    }
                }

                // Today's Deal subtle tag (e.g. Today Only / Flash Deal / Limited Stock)
                if (product.isTodaysDeal && product.dealBadge.isNotBlank()) {
                    Surface(
                        color = DeepForest,
                        shape = RoundedCornerShape(6.dp),
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .padding(8.dp)
                    ) {
                        Text(
                            text = product.dealBadge.uppercase(),
                            color = SoftGold,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }

                // Top-right Wishlist icon
                Surface(
                    shape = CircleShape,
                    color = PureWhite.copy(alpha = 0.94f),
                    shadowElevation = 1.dp,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(34.dp)
                        .clickable(onClick = onToggleWishlist)
                        .testTag("wishlist_btn_${product.slug}")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isWished) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = if (isWished) "Remove from wishlist" else "Save to wishlist",
                            tint = heartColor,
                            modifier = Modifier
                                .size(17.dp)
                                .scale(heartScale)
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 10.dp)
            ) {
                Text(
                    text = product.name,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 13.5.sp,
                    lineHeight = 18.sp,
                    color = CharcoalText,
                    maxLines = 2,
                    minLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(3.dp))
                Text(
                    text = if (product.odiaName.isNotBlank()) "${product.packSize} · ${product.odiaName}" else product.packSize,
                    fontSize = 11.5.sp,
                    color = MutedSageText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    PulsingDealPriceBadge(
                        priceText = formatInr(product.effectivePrice),
                        isPulsing = isDealPricePulse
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
                Spacer(Modifier.height(10.dp))
                if (cartQuantity > 0 && onDecrementCart != null) {
                    Surface(
                        color = DeepForest,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(38.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onDecrementCart,
                                modifier = Modifier.size(38.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Remove,
                                    contentDescription = "Decrease quantity",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                            Text(
                                text = cartQuantity.toString(),
                                color = PureWhite,
                                fontWeight = FontWeight.Bold,
                                fontSize = 13.sp
                            )
                            IconButton(
                                onClick = onAddToCart,
                                modifier = Modifier
                                    .size(38.dp)
                                    .testTag("add_to_cart_${product.slug}")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Add,
                                    contentDescription = "Increase quantity",
                                    tint = PureWhite,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                } else {
                    HomeMetallicAddToCartButton(
                        text = if (cartQuantity > 0) "In Cart ($cartQuantity)" else "Add to Cart",
                        containerColor = if (cartQuantity > 0) DeepForest else PrimaryGreen,
                        enableShine = enableAddToCartShine,
                        onClick = onAddToCart,
                        modifier = Modifier.testTag("add_to_cart_${product.slug}")
                    )
                }
            }
        }
    }
}

@Composable
fun ProductListRowCard(
    product: Product,
    isWished: Boolean,
    onClick: () -> Unit,
    onAddToCart: () -> Unit,
    onToggleWishlist: () -> Unit,
    modifier: Modifier = Modifier,
    cartQuantity: Int = 0,
    onDecrementCart: (() -> Unit)? = null,
    subtitleNote: String? = null
) {
    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = PureWhite),
        border = BorderStroke(1.dp, WarmBorder),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("product_row_${product.slug}")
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
                    .size(96.dp)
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
                if (product.discountPct >= 10) {
                    Surface(
                        color = HarvestGold,
                        shape = RoundedCornerShape(5.dp),
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(5.dp)
                    ) {
                        Text(
                            text = "${product.discountPct}% OFF",
                            color = DeepForest,
                            fontSize = 9.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                        )
                    }
                }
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
                            text = subtitleNote ?: buildString {
                                append(product.packSize)
                                if (!product.originRegion.isNullOrBlank()) {
                                    append(" · ")
                                    append(product.originRegion)
                                }
                            },
                            fontSize = 12.sp,
                            color = MutedSageText,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp)
                        )
                    }
                    IconButton(
                        onClick = onToggleWishlist,
                        modifier = Modifier.size(36.dp)
                    ) {
                        Icon(
                            imageVector = if (isWished) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = "Toggle wishlist",
                            tint = if (isWished) DeepForest else MutedSageText,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }

                Spacer(Modifier.height(10.dp))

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
                            fontSize = 16.5.sp,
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

                    if (cartQuantity > 0 && onDecrementCart != null) {
                        Surface(
                            color = DeepForest,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(onClick = onDecrementCart, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Remove, contentDescription = "Decrease", tint = PureWhite, modifier = Modifier.size(15.dp))
                                }
                                Text(
                                    text = cartQuantity.toString(),
                                    color = PureWhite,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp,
                                    modifier = Modifier.padding(horizontal = 4.dp)
                                )
                                IconButton(onClick = onAddToCart, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Filled.Add, contentDescription = "Increase", tint = PureWhite, modifier = Modifier.size(15.dp))
                                }
                            }
                        }
                    } else {
                        Button(
                            onClick = onAddToCart,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (cartQuantity > 0) DeepForest else PrimaryGreen,
                                contentColor = PureWhite
                            ),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp)
                        ) {
                            Text(
                                text = if (cartQuantity > 0) "In Cart ($cartQuantity)" else "Add to Cart",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FreeShippingProgress(
    subtotal: Int,
    modifier: Modifier = Modifier
) {
    val threshold = CatalogData.FREE_SHIPPING_THRESHOLD
    val remaining = (threshold - subtotal).coerceAtLeast(0)
    val progress = (subtotal.toFloat() / threshold.toFloat()).coerceIn(0f, 1f)
    Surface(
        color = SageSurface,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, SoftSage),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.LocalShipping,
                    contentDescription = null,
                    tint = DeepForest,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = if (remaining > 0) {
                        "Add ${formatInr(remaining)} more for free delivery"
                    } else {
                        "You have unlocked free delivery on this order"
                    },
                    fontSize = 13.sp,
                    color = DeepForest,
                    fontWeight = FontWeight.SemiBold
                )
            }
            Spacer(Modifier.height(8.dp))
            LinearProgressIndicator(
                progress = { progress },
                color = ForestGreen,
                trackColor = PureWhite,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(6.dp)
                    .clip(RoundedCornerShape(99.dp))
            )
        }
    }
}

@Composable
fun KonarkWheelArt(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val sx = w / 160f
        val sy = h / 90f
        val stroke = Stroke(width = 1.5f * sx.coerceAtLeast(0.8f), cap = StrokeCap.Round)
        val gold = AmberGold.copy(alpha = 0.6f)
        val cx = 34f * sx
        val cy = 62f * sy
        val outerR = 24f * minOf(sx, sy)
        val innerR = 19f * minOf(sx, sy)
        val hubR = 4f * minOf(sx, sy)
        drawCircle(color = gold, radius = outerR, center = Offset(cx, cy), style = stroke)
        drawCircle(color = gold, radius = innerR, center = Offset(cx, cy), style = stroke)
        drawCircle(color = gold, radius = hubR, center = Offset(cx, cy), style = stroke)
        for (i in 0 until 8) {
            val a = (i * PI / 4.0)
            drawLine(
                color = gold,
                start = Offset(cx + (hubR * cos(a)).toFloat(), cy + (hubR * sin(a)).toFloat()),
                end = Offset(cx + (innerR * cos(a)).toFloat(), cy + (innerR * sin(a)).toFloat()),
                strokeWidth = 1.2f * sx
            )
        }
        val temple = Path().apply {
            moveTo(62f * sx, 86f * sy)
            lineTo(62f * sx, 70f * sy)
            lineTo(72f * sx, 70f * sy)
            lineTo(72f * sx, 58f * sy)
            quadraticTo(72f * sx, 50f * sy, 80f * sx, 44f * sy)
            quadraticTo(86f * sx, 30f * sy, 98f * sx, 20f * sy)
            quadraticTo(110f * sx, 30f * sy, 116f * sx, 44f * sy)
            quadraticTo(124f * sx, 50f * sy, 124f * sx, 58f * sy)
            lineTo(124f * sx, 70f * sy)
            lineTo(134f * sx, 70f * sy)
            lineTo(134f * sx, 86f * sy)
        }
        drawPath(path = temple, color = gold, style = stroke)
        drawLine(gold, Offset(56f * sx, 86f * sy), Offset(154f * sx, 86f * sy), strokeWidth = 1.3f * sx)
    }
}
