package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.CharcoalBrand
import com.example.ui.theme.LocalReducedMotion

/**
 * Exact OfiYa brand emblem: thick orange/amber letter O on dark charcoal (#212123),
 * house roof cutout inside the O, and tilted cream wrench with orange outline.
 * Optional dual-arc halo animation is capped for smooth Huawei POT-LX1 rendering
 * and fully disabled when reduced motion is active.
 */
@Composable
fun OfiYaBrandLogo(
    size: Dp,
    modifier: Modifier = Modifier,
    animatedHalo: Boolean = false,
    borderWidth: Dp = 2.dp
) {
    val reducedMotion = LocalReducedMotion.current
    val effectiveHalo = animatedHalo && !reducedMotion

    val pulseScale: Float
    val haloSweep: Float
    if (effectiveHalo) {
        val transition = rememberInfiniteTransition(label = "ofiya_brand_halo")
        val animPulse by transition.animateFloat(
            initialValue = 0.975f,
            targetValue = 1.025f,
            animationSpec = infiniteRepeatable(
                animation = tween(1800, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "logo_pulse"
        )
        val animSweep by transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(8400, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "logo_sweep"
        )
        pulseScale = animPulse
        haloSweep = animSweep
    } else {
        pulseScale = 1f
        haloSweep = 0f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (effectiveHalo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(AmberPrimary.copy(alpha = 0.22f), Color.Transparent)
                    ),
                    radius = this.size.minDimension * 0.54f
                )
                drawArc(
                    color = AmberGlow.copy(alpha = 0.7f),
                    startAngle = haloSweep,
                    sweepAngle = 105f,
                    useCenter = false,
                    style = Stroke(width = 2.8.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = AmberPrimary.copy(alpha = 0.30f),
                    startAngle = haloSweep + 180f,
                    sweepAngle = 82f,
                    useCenter = false,
                    style = Stroke(width = 1.8.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        } else if (animatedHalo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawCircle(
                    color = AmberPrimary.copy(alpha = 0.22f),
                    radius = this.size.minDimension * 0.48f,
                    style = Stroke(width = 1.5.dp.toPx())
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (animatedHalo) 6.dp else 0.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(CharcoalBrand)
                .border(
                    width = borderWidth,
                    brush = Brush.sweepGradient(
                        colors = listOf(AmberPrimary, AmberGlow, AmberLight, AmberPrimary)
                    ),
                    shape = CircleShape
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ofiya_logo),
                contentDescription = "OfiYa",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}
