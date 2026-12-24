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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.LocalStrings
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.Cream200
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
            durationMillis = if (reducedMotion) 0 else 650,
            easing = FastOutSlowInEasing
        ),
        label = "splash_ring_sweep"
    )
    val logoEntranceScale by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0.78f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "splash_logo_entrance"
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (visible || reducedMotion) 1f else 0f,
        animationSpec = tween(if (reducedMotion) 0 else 480, easing = FastOutSlowInEasing),
        label = "splash_logo_alpha"
    )

    val latticeTransition = rememberInfiniteTransition(label = "harfi_lattice")
    val latticeShift by latticeTransition.animateFloat(
        initialValue = 0f,
        targetValue = if (reducedMotion) 0f else 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 6000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "lattice_shift"
    )

    LaunchedEffect(reducedMotion) {
        visible = true
        delay(if (reducedMotion) 80L else 1150L)
        triggerContinue()
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF2A2926), Color(0xFF212123), Charcoal950)
                )
            )
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = triggerContinue
            ),
        contentAlignment = Alignment.Center
    ) {
        // Subtle animated Harfi geometric diamond lattice pattern
        Canvas(modifier = Modifier.fillMaxSize()) {
            val step = 56.dp.toPx()
            val offsetShift = latticeShift * step * 0.25f
            val cols = (size.width / step).toInt() + 2
            val rows = (size.height / step).toInt() + 2
            val strokeColor = AmberPrimary.copy(alpha = 0.06f + (latticeShift * 0.03f))
            val path = Path()
            for (r in -1..rows) {
                for (c in -1..cols) {
                    val cx = c * step + (if (r % 2 == 0) 0f else step / 2f) + offsetShift
                    val cy = r * step
                    val radius = step * 0.34f
                    path.reset()
                    path.moveTo(cx, cy - radius)
                    path.lineTo(cx + radius, cy)
                    path.lineTo(cx, cy + radius)
                    path.lineTo(cx - radius, cy)
                    path.close()
                    drawPath(path, color = strokeColor, style = Stroke(width = 1.dp.toPx()))
                }
            }
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AmberPrimary.copy(alpha = 0.16f), Color.Transparent),
                    center = Offset(size.width / 2f, size.height * 0.42f),
                    radius = size.minDimension * 0.52f
                ),
                radius = size.minDimension * 0.52f,
                center = Offset(size.width / 2f, size.height * 0.42f)
            )
        }

        TextButton(
            onClick = triggerContinue,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(12.dp)
                .testTag("splash_skip_button")
        ) {
            Text(
                text = strings.splashSkipBtn,
                color = Cream200,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(24.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Canvas(modifier = Modifier.size(210.dp)) {
                    drawArc(
                        color = AmberPrimary.copy(alpha = 0.85f),
                        startAngle = -90f,
                        sweepAngle = ringSweep,
                        useCenter = false,
                        style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                OfiYaBrandLogo(
                    size = 188.dp,
                    animatedHalo = !reducedMotion,
                    borderWidth = 2.dp,
                    modifier = Modifier
                        .scale(logoEntranceScale)
                        .alpha(logoAlpha)
                        .testTag("splash_ofiya_logo")
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = "OfiYa",
                fontSize = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                color = AmberLight,
                letterSpacing = 1.sp,
                modifier = Modifier.alpha(logoAlpha)
            )

            Spacer(modifier = Modifier.height(10.dp))

            AnimatedVisibility(
                visible = visible,
                enter = if (reducedMotion) {
                    fadeIn(tween(0))
                } else {
                    fadeIn(tween(420, delayMillis = 120)) +
                        slideInVertically(tween(420, delayMillis = 120)) { it / 2 }
                }
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = Charcoal800
                    ) {
                        Text(
                            text = "EUROPA",
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberLight,
                            letterSpacing = 2.sp,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = strings.splashTagline,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Medium,
                        color = Cream200,
                        textAlign = TextAlign.Center
                    )

                    Spacer(modifier = Modifier.height(28.dp))

                    Button(
                        onClick = triggerContinue,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = Color.White
                        ),
                        modifier = Modifier
                            .fillMaxWidth(0.76f)
                            .height(50.dp)
                            .testTag("splash_continue_button")
                    ) {
                        Text(
                            text = strings.exploreOfiYa,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
