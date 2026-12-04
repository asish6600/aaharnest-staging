package com.aaharnest.app.ui.theme

import android.os.Build
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

enum class GlassVariant {
    Light,
    NavPill,
    Forest,
    GoldTint,
    Subtle
}

@Immutable
data class GlassTokens(
    val lightContainer: Color = Color(0xDCFFFFFF),
    val subtleContainer: Color = Color(0xCCEDF3E8),
    val navPillContainer: Color = Color(0xE8FFFFFF),
    val forestContainer: Color = Color(0xE6073B29),
    val goldTintContainer: Color = Color(0xE6FFF7E2),
    val lightBorderStart: Color = Color(0xF0FFFFFF),
    val lightBorderEnd: Color = Color(0x99DDE8D5),
    val forestBorderStart: Color = Color(0x66E8B547),
    val forestBorderEnd: Color = Color(0x33FFFFFF),
    val goldBorderStart: Color = Color(0x99E8B547),
    val goldBorderEnd: Color = Color(0x55DDE8D5),
    val shadowAmbient: Color = Color(0x1F073B29),
    val shadowSpot: Color = Color(0x28073B29),
    val darkOverlayFrost: Color = Color(0xB3052B1E)
)

val LocalGlassTokens = staticCompositionLocalOf { GlassTokens() }

fun supportsNativeBackdropBlur(): Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

/**
 * Refined performance-safe glassmorphic container.
 * Uses Android 12+ RenderEffect blur strictly on an isolated under-layer mist so foreground text,
 * numbers, and product assets remain razor-sharp across all API levels (24..36).
 */
@Composable
fun GlassSurface(
    modifier: Modifier = Modifier,
    variant: GlassVariant = GlassVariant.Light,
    shape: Shape = RoundedCornerShape(22.dp),
    elevation: Dp = 6.dp,
    borderWidth: Dp = 1.dp,
    enableFrostLayer: Boolean = false,
    contentPadding: PaddingValues = PaddingValues(0.dp),
    onClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val tokens = LocalGlassTokens.current
    val fillColor = when (variant) {
        GlassVariant.Light -> tokens.lightContainer
        GlassVariant.NavPill -> tokens.navPillContainer
        GlassVariant.Forest -> tokens.forestContainer
        GlassVariant.GoldTint -> tokens.goldTintContainer
        GlassVariant.Subtle -> tokens.subtleContainer
    }
    val borderBrush = when (variant) {
        GlassVariant.Forest -> Brush.linearGradient(
            listOf(tokens.forestBorderStart, tokens.forestBorderEnd)
        )
        GlassVariant.GoldTint -> Brush.linearGradient(
            listOf(tokens.goldBorderStart, tokens.goldBorderEnd)
        )
        else -> Brush.linearGradient(
            listOf(tokens.lightBorderStart, tokens.lightBorderEnd)
        )
    }

    val clickableModifier = if (onClick != null) {
        Modifier.clickable(onClick = onClick)
    } else {
        Modifier
    }

    Surface(
        shape = shape,
        color = fillColor,
        border = BorderStroke(borderWidth, borderBrush),
        tonalElevation = 0.dp,
        shadowElevation = 0.dp,
        modifier = modifier
            .shadow(
                elevation = elevation,
                shape = shape,
                ambientColor = tokens.shadowAmbient,
                spotColor = tokens.shadowSpot,
                clip = false
            )
            .clip(shape)
            .then(clickableModifier)
    ) {
        Box {
            if (enableFrostLayer && supportsNativeBackdropBlur()) {
                val sheenColor = when (variant) {
                    GlassVariant.Forest -> HarvestGold.copy(alpha = 0.14f)
                    GlassVariant.GoldTint -> AmberGold.copy(alpha = 0.16f)
                    else -> SoftSage.copy(alpha = 0.28f)
                }
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(sheenColor, Color.Transparent)
                            )
                        )
                        .blur(18.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
                )
            }
            Box(modifier = Modifier.padding(contentPadding), content = content)
        }
    }
}

@Composable
fun GlassFloatingBar(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(28.dp),
    variant: GlassVariant = GlassVariant.NavPill,
    contentPadding: PaddingValues = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        variant = variant,
        shape = shape,
        elevation = 10.dp,
        borderWidth = 1.dp,
        enableFrostLayer = true,
        contentPadding = contentPadding,
        content = content
    )
}

@Composable
fun GlassModalSurface(
    modifier: Modifier = Modifier,
    shape: Shape = RoundedCornerShape(26.dp),
    contentPadding: PaddingValues = PaddingValues(20.dp),
    content: @Composable BoxScope.() -> Unit
) {
    GlassSurface(
        modifier = modifier,
        variant = GlassVariant.Light,
        shape = shape,
        elevation = 14.dp,
        borderWidth = 1.dp,
        enableFrostLayer = true,
        contentPadding = contentPadding,
        content = content
    )
}
