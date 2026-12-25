package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.LocalStrings
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.CharcoalBrand
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream50
import com.example.ui.theme.LocalReducedMotion
import kotlinx.coroutines.delay
import java.util.concurrent.atomic.AtomicBoolean

@Composable
fun SplashScreen(
    onContinue: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val reducedMotion = LocalReducedMotion.current
    var visible by remember { mutableStateOf(reducedMotion) }
    val continuedOnce = remember { AtomicBoolean(false) }

    val triggerContinue = remember(onContinue) {
        {
            if (continuedOnce.compareAndSet(false, true)) {
                onContinue()
            }
        }
    }

    val ringSweep by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 360f else 0f,
        animationSpec = tween(
            durationMillis = if (reducedMotion) 0 else 720,
            easing = FastOutSlowInEasing
        ),
        label = "splash_ring_sweep"
    )
    val logoEntranceScale by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0.80f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_entrance"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 440, easing = FastOutSlowInEasing),
        label = "splash_logo_alpha"
    )

    val latticeShift: Float
    if (!reducedMotion) {
        val latticeTransition = rememberInfiniteTransition(label = "ofiya_ember_grid")
        val animShift by latticeTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 5200, easing = LinearEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "grid_shift"
        )
        latticeShift = animShift
    } else {
        latticeShift = 0.5f
    }

    LaunchedEffect(reducedMotion) {
        visible = true
        delay(if (reducedMotion) 90L else 1200L)
        triggerContinue()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(Color(0xFF262523), CharcoalBrand, Charcoal950)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = triggerContinue
            ),
        contentAlignment = Alignment.Center
    ) {
        // Lightweight architectural dot grid + radial ember glow (fast on Huawei POT-LX1)
        Canvas(modifier = Modifier.fillMaxSize()) {
            val spacing = 36.dp.toPx()
            val cols = (size.width / spacing).toInt() + 1
            val rows = (size.height / spacing).toInt() + 1
            val center = Offset(size.width / 2f, size.height * 0.40f)
            val maxDist = size.minDimension * 0.65f
            val dotColor = AmberPrimary.copy(alpha = 0.09f + latticeShift * 0.04f)
            for (r in 0..rows step 2) {
                for (c in 0..cols step 2) {
                    val x = c * spacing
                    val y = r * spacing
                    val d = (Offset(x, y) - center).getDistance()
                    if (d < maxDist) {
                        val fade = (1f - d / maxDist).coerceIn(0f, 1f)
                        drawCircle(
                            color = dotColor.copy(alpha = dotColor.alpha * fade),
                            radius = 1.6.dp.toPx() + fade * 0.8.dp.toPx(),
                            center = Offset(x, y)
                        )
                    }
                }
            }
            // Warm radial amber glow anchored behind the emblem
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        AmberPrimary.copy(alpha = 0.22f + latticeShift * 0.06f),
                        AmberPrimary.copy(alpha = 0.06f),
                        Color.Transparent
                    ),
                    center = center,
                    radius = size.minDimension * 0.54f
                ),
                radius = size.minDimension * 0.54f,
                center = center
            )
        }

        // Top Skip Action (high contrast pill on charcoal)
        TextButton(
            onClick = triggerContinue,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(horizontal = 14.dp, vertical = 10.dp)
                .testTag("splash_skip_button")
        ) {
            Text(
                text = strings.splashSkipBtn,
                style = MaterialTheme.typography.labelMedium,
                color = Cream200,
                maxLines = 1,
                softWrap = false
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 28.dp)
                .navigationBarsPadding()
        ) {
            Box(contentAlignment = Alignment.Center) {
                // Subtle background track ring
                Canvas(modifier = Modifier.size(214.dp)) {
                    drawCircle(
                        color = Charcoal700.copy(alpha = 0.55f),
                        style = Stroke(width = 3.dp.toPx())
                    )
                    drawArc(
                        brush = Brush.sweepGradient(
                            colors = listOf(AmberPrimary, AmberGlow, AmberLight, AmberPrimary)
                        ),
                        startAngle = -90f,
                        sweepAngle = ringSweep,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                // Secondary inner progress glint
                Canvas(modifier = Modifier.size(226.dp)) {
                    drawArc(
                        color = AmberLight.copy(alpha = 0.24f),
                        startAngle = 90f,
                        sweepAngle = ringSweep * 0.65f,
                        useCenter = false,
                        style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                OfiYaBrandLogo(
                    size = 188.dp,
                    animatedHalo = !reducedMotion,
                    borderWidth = 2.5.dp,
                    modifier = Modifier
                        .scale(logoEntranceScale)
                        .alpha(logoAlpha)
                        .testTag("splash_ofiya_logo")
                )
            }

            Spacer(modifier = Modifier.height(22.dp))

            Text(
                text = "OfiYa",
                style = MaterialTheme.typography.displayLarge.copy(
                    fontSize = 40.sp,
                    letterSpacing = 1.2.sp
                ),
                color = Cream50,
                modifier = Modifier.alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedVisibility(
                visible = visible,
                enter = if (reducedMotion) {
                    fadeIn(tween(0))
                } else {
                    fadeIn(tween(380, delayMillis = 110)) +
                        slideInVertically(tween(380, delayMillis = 110)) { it / 3 }
                }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Charcoal800,
                        border = BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.4f))
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(6.dp)
                                    .background(AmberLight, CircleShape)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "EUROPA",
                                style = MaterialTheme.typography.labelSmall.copy(
                                    letterSpacing = 2.2.sp
                                ),
                                color = AmberGlow,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    Text(
                        text = strings.splashTagline,
                        style = MaterialTheme.typography.bodyLarge,
                        color = Cream200,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(30.dp))

                    Button(
                        onClick = triggerContinue,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = Charcoal950
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.78f)
                            .height(52.dp)
                            .testTag("splash_continue_button")
                    ) {
                        Text(
                            text = strings.exploreOfiYa,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
