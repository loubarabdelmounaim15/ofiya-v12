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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.LocalReducedMotion

private val BrandCharcoalBg = Color(0xFF191814)

/**
 * Exact OfiYa brand emblem: decorated gold/amber letter O with house/roof inside,
 * dark charcoal background (#191814), and 'OfiYa' gold lettering below.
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

    val transition = rememberInfiniteTransition(label = "ofiya_brand_halo")
    val pulseScale by transition.animateFloat(
        initialValue = if (effectiveHalo) 0.97f else 1f,
        targetValue = if (effectiveHalo) 1.03f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "logo_pulse"
    )
    val haloSweep by transition.animateFloat(
        initialValue = 0f,
        targetValue = if (effectiveHalo) 360f else 0f,
        animationSpec = infiniteRepeatable(
            animation = tween(8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "logo_sweep"
    )

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        if (animatedHalo) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                drawArc(
                    color = AmberLight.copy(alpha = 0.55f),
                    startAngle = haloSweep,
                    sweepAngle = 110f,
                    useCenter = false,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
                )
                drawArc(
                    color = AmberPrimary.copy(alpha = 0.25f),
                    startAngle = haloSweep + 180f,
                    sweepAngle = 90f,
                    useCenter = false,
                    style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(if (animatedHalo) 6.dp else 0.dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(BrandCharcoalBg)
                .border(borderWidth, AmberPrimary, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = R.drawable.ofiya_logo),
                contentDescription = "OfiYa",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(2.dp)
            )
        }
    }
}
