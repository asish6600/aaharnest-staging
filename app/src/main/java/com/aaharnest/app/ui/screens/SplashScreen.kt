package com.aaharnest.app.ui.screens

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.aaharnest.app.ui.components.AaharNestLogoMark
import com.aaharnest.app.ui.components.AaharNestWordmark
import com.aaharnest.app.ui.theme.AmberGold
import com.aaharnest.app.ui.theme.MutedSageText
import com.aaharnest.app.ui.theme.SoftSage
import com.aaharnest.app.ui.theme.WarmCream
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Full-screen warm cream Splash Screen displaying the exact real AaharNest logo
 * with a gentle Flipkart-inspired scale + fade + soft glow animation for ~1.7 seconds,
 * while restoring and validating the persisted backend session via GET /api/auth/me.
 */
@Composable
fun SplashScreen(
    onValidateSession: suspend () -> Boolean,
    onFinished: (navigateToHome: Boolean) -> Unit
) {
    val logoScale = remember { Animatable(0.82f) }
    val logoAlpha = remember { Animatable(0f) }
    val textAlpha = remember { Animatable(0f) }

    val glowTransition = rememberInfiniteTransition(label = "splash_glow")
    val glowScale by glowTransition.animateFloat(
        initialValue = 0.94f,
        targetValue = 1.08f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_glow_scale"
    )
    val glowAlpha by glowTransition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 1100, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "splash_glow_alpha"
    )

    LaunchedEffect(Unit) {
        val sessionCheck = async { onValidateSession() }
        launch {
            logoAlpha.animateTo(1f, animationSpec = tween(durationMillis = 600, easing = FastOutSlowInEasing))
        }
        launch {
            logoScale.animateTo(1f, animationSpec = tween(durationMillis = 750, easing = FastOutSlowInEasing))
        }
        delay(320)
        launch {
            textAlpha.animateTo(1f, animationSpec = tween(durationMillis = 500, easing = FastOutSlowInEasing))
        }
        delay(1450)
        val hasValidSession = sessionCheck.await()
        onFinished(hasValidSession)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(WarmCream)
            .testTag("splash_screen"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 32.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(164.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(152.dp)
                        .scale(glowScale)
                        .alpha(logoAlpha.value * glowAlpha)
                        .background(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    AmberGold.copy(alpha = 0.42f),
                                    SoftSage.copy(alpha = 0.30f),
                                    Color.Transparent
                                )
                            ),
                            shape = CircleShape
                        )
                )

                AaharNestLogoMark(
                    size = 96.dp,
                    modifier = Modifier
                        .scale(logoScale.value)
                        .alpha(logoAlpha.value)
                )
            }

            Spacer(Modifier.height(14.dp))

            AaharNestWordmark(
                fontSizeSp = 30f,
                modifier = Modifier.alpha(textAlpha.value)
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = "Wholesome Food for a Healthier You",
                fontSize = 13.5.sp,
                fontWeight = FontWeight.Medium,
                color = MutedSageText,
                modifier = Modifier.alpha(textAlpha.value)
            )
        }
    }
}
