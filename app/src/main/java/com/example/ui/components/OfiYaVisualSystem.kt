package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.theme.AmberGlow
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.CharcoalBrand
import com.example.ui.theme.Cream200
import com.example.ui.theme.LocalReducedMotion

/**
 * Shared motion tokens tuned for smooth rendering on lower-end hardware (e.g. Huawei POT-LX1).
 * All transitions respect LocalReducedMotion.
 */
object OfiYaMotion {
    const val FAST_MS = 160
    const val STANDARD_MS = 240
    const val EMPHASIZED_MS = 340
    const val MAX_LIST_ITEM_MS = 220

    fun <T> standardSpring() = spring<T>(
        dampingRatio = Spring.DampingRatioNoBouncy,
        stiffness = Spring.StiffnessMediumLow
    )

    fun <T> bouncySpring() = spring<T>(
        dampingRatio = Spring.DampingRatioMediumBouncy,
        stiffness = Spring.StiffnessMedium
    )
}

enum class EmptyIllustrationKind {
    SEARCH,
    FAVOURITES,
    BOOKINGS,
    MESSAGES,
    NOTIFICATIONS,
    OFFLINE,
    QUEUE
}

/**
 * Custom Charcoal / Amber / Cream vector illustrations rendered locally on Canvas.
 * Replaces generic platform icons for empty, loading, and error states while keeping APK tiny.
 */
@Composable
fun OfiYaEmptyStateIllustration(
    kind: EmptyIllustrationKind,
    modifier: Modifier = Modifier,
    size: Dp = 88.dp
) {
    val reducedMotion = LocalReducedMotion.current
    val bob: Float
    if (!reducedMotion) {
        val t = rememberInfiniteTransition(label = "empty_ill_${kind.name}")
        val anim by t.animateFloat(
            initialValue = -2.5f,
            targetValue = 2.5f,
            animationSpec = infiniteRepeatable(
                animation = tween(1900, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "empty_bob"
        )
        bob = anim
    } else {
        bob = 0f
    }

    Box(
        modifier = modifier.size(size),
        contentAlignment = Alignment.Center
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val w = this.size.width
            val h = this.size.height
            val cx = w / 2f
            val cy = h / 2f
            val floatY = bob.dp.toPx() * 0.45f

            // Subtle concentric backdrop in official Charcoal / Amber identity
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(AmberPrimary.copy(alpha = 0.22f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.50f
                ),
                radius = w * 0.50f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = CharcoalBrand,
                radius = w * 0.36f,
                center = Offset(cx, cy)
            )
            drawCircle(
                color = AmberPrimary.copy(alpha = 0.65f),
                radius = w * 0.36f,
                center = Offset(cx, cy),
                style = Stroke(width = 2.dp.toPx())
            )

            val stroke = Stroke(width = 2.6.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            val iconTop = cy + floatY

            when (kind) {
                EmptyIllustrationKind.SEARCH -> {
                    val lensCenter = Offset(cx - w * 0.04f, iconTop - h * 0.04f)
                    drawCircle(color = AmberLight, radius = w * 0.14f, center = lensCenter, style = stroke)
                    drawLine(
                        color = Cream200,
                        start = Offset(lensCenter.x + w * 0.10f, lensCenter.y + h * 0.10f),
                        end = Offset(cx + w * 0.16f, iconTop + h * 0.16f),
                        strokeWidth = 3.2.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                    // Small spark dot inside lens
                    drawCircle(color = AmberGlow, radius = 2.2.dp.toPx(), center = Offset(lensCenter.x - w * 0.04f, lensCenter.y - h * 0.04f))
                }
                EmptyIllustrationKind.FAVOURITES -> {
                    val heart = Path().apply {
                        val s = w * 0.17f
                        moveTo(cx, iconTop + s * 0.85f)
                        cubicTo(cx - s * 1.4f, iconTop + s * 0.05f, cx - s * 1.25f, iconTop - s * 1.15f, cx, iconTop - s * 0.35f)
                        cubicTo(cx + s * 1.25f, iconTop - s * 1.15f, cx + s * 1.4f, iconTop + s * 0.05f, cx, iconTop + s * 0.85f)
                        close()
                    }
                    drawPath(heart, color = AmberPrimary.copy(alpha = 0.25f))
                    drawPath(heart, color = AmberLight, style = stroke)
                }
                EmptyIllustrationKind.BOOKINGS -> {
                    val boxTop = iconTop - h * 0.12f
                    drawRoundRect(
                        color = Cream200,
                        topLeft = Offset(cx - w * 0.16f, boxTop),
                        size = Size(w * 0.32f, h * 0.28f),
                        cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                        style = stroke
                    )
                    drawLine(
                        color = AmberPrimary,
                        start = Offset(cx - w * 0.16f, boxTop + h * 0.09f),
                        end = Offset(cx + w * 0.16f, boxTop + h * 0.09f),
                        strokeWidth = 2.4.dp.toPx()
                    )
                    drawLine(color = AmberLight, start = Offset(cx - w * 0.08f, boxTop - h * 0.05f), end = Offset(cx - w * 0.08f, boxTop + h * 0.02f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(color = AmberLight, start = Offset(cx + w * 0.08f, boxTop - h * 0.05f), end = Offset(cx + w * 0.08f, boxTop + h * 0.02f), strokeWidth = 2.6.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(color = AmberPrimary, radius = 2.6.dp.toPx(), center = Offset(cx, boxTop + h * 0.18f))
                }
                EmptyIllustrationKind.MESSAGES -> {
                    val bubble = Path().apply {
                        val l = cx - w * 0.17f
                        val r = cx + w * 0.17f
                        val t = iconTop - h * 0.12f
                        val b = iconTop + h * 0.09f
                        moveTo(l + 6f, t)
                        lineTo(r - 6f, t)
                        quadraticTo(r, t, r, t + 6f)
                        lineTo(r, b - 6f)
                        quadraticTo(r, b, r - 6f, b)
                        lineTo(cx - w * 0.03f, b)
                        lineTo(cx - w * 0.12f, b + h * 0.07f)
                        lineTo(cx - w * 0.10f, b)
                        lineTo(l + 6f, b)
                        quadraticTo(l, b, l, b - 6f)
                        lineTo(l, t + 6f)
                        quadraticTo(l, t, l + 6f, t)
                        close()
                    }
                    drawPath(bubble, color = Cream200, style = stroke)
                    drawCircle(color = AmberLight, radius = 2.2.dp.toPx(), center = Offset(cx - w * 0.07f, iconTop - h * 0.015f))
                    drawCircle(color = AmberLight, radius = 2.2.dp.toPx(), center = Offset(cx, iconTop - h * 0.015f))
                    drawCircle(color = AmberLight, radius = 2.2.dp.toPx(), center = Offset(cx + w * 0.07f, iconTop - h * 0.015f))
                }
                EmptyIllustrationKind.NOTIFICATIONS -> {
                    val bell = Path().apply {
                        moveTo(cx - w * 0.13f, iconTop + h * 0.08f)
                        lineTo(cx - w * 0.11f, iconTop - h * 0.04f)
                        cubicTo(cx - w * 0.11f, iconTop - h * 0.17f, cx + w * 0.11f, iconTop - h * 0.17f, cx + w * 0.11f, iconTop - h * 0.04f)
                        lineTo(cx + w * 0.13f, iconTop + h * 0.08f)
                        close()
                    }
                    drawPath(bell, color = AmberPrimary.copy(alpha = 0.25f))
                    drawPath(bell, color = AmberLight, style = stroke)
                    drawCircle(color = Cream200, radius = 2.8.dp.toPx(), center = Offset(cx, iconTop + h * 0.13f))
                }
                EmptyIllustrationKind.OFFLINE -> {
                    drawArc(
                        color = Cream200,
                        startAngle = 210f,
                        sweepAngle = 120f,
                        useCenter = false,
                        topLeft = Offset(cx - w * 0.18f, iconTop - h * 0.12f),
                        size = Size(w * 0.36f, h * 0.28f),
                        style = stroke
                    )
                    drawArc(
                        color = AmberLight,
                        startAngle = 215f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(cx - w * 0.11f, iconTop - h * 0.04f),
                        size = Size(w * 0.22f, h * 0.18f),
                        style = stroke
                    )
                    drawCircle(color = AmberPrimary, radius = 3.dp.toPx(), center = Offset(cx, iconTop + h * 0.09f))
                    // Diagonal slash
                    drawLine(
                        color = AmberGlow,
                        start = Offset(cx - w * 0.16f, iconTop - h * 0.13f),
                        end = Offset(cx + w * 0.16f, iconTop + h * 0.14f),
                        strokeWidth = 2.4.dp.toPx(),
                        cap = StrokeCap.Round
                    )
                }
                EmptyIllustrationKind.QUEUE -> {
                    val shield = Path().apply {
                        moveTo(cx, iconTop - h * 0.16f)
                        lineTo(cx + w * 0.14f, iconTop - h * 0.10f)
                        lineTo(cx + w * 0.12f, iconTop + h * 0.05f)
                        quadraticTo(cx + w * 0.06f, iconTop + h * 0.14f, cx, iconTop + h * 0.17f)
                        quadraticTo(cx - w * 0.06f, iconTop + h * 0.14f, cx - w * 0.12f, iconTop + h * 0.05f)
                        lineTo(cx - w * 0.14f, iconTop - h * 0.10f)
                        close()
                    }
                    drawPath(shield, color = AmberPrimary.copy(alpha = 0.22f))
                    drawPath(shield, color = AmberLight, style = stroke)
                    val check = Path().apply {
                        moveTo(cx - w * 0.06f, iconTop)
                        lineTo(cx - w * 0.01f, iconTop + h * 0.05f)
                        lineTo(cx + w * 0.07f, iconTop - h * 0.05f)
                    }
                    drawPath(check, color = Cream200, style = stroke)
                }
            }
        }
    }
}

@Composable
fun OfiYaEmptyStateCard(
    kind: EmptyIllustrationKind,
    message: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onActionClick: (() -> Unit)? = null
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            OfiYaEmptyStateIllustration(kind = kind, size = 86.dp)
            Text(
                text = message,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onActionClick != null) {
                Button(
                    onClick = onActionClick,
                    shape = RoundedCornerShape(12.dp),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AmberPrimary,
                        contentColor = Charcoal950
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = actionLabel,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

@Composable
fun OfiYaKpiTile(
    label: String,
    value: String,
    accentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        shadowElevation = 1.dp
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .width(24.dp)
                    .height(3.dp)
                    .background(accentColor, RoundedCornerShape(2.dp))
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    lineHeight = 13.sp,
                    fontWeight = FontWeight.Medium
                ),
                minLines = 2,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium.copy(fontSize = 22.sp),
                color = accentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun OfiYaStatusDotPill(
    label: String,
    dotColor: Color,
    containerColor: Color,
    contentColor: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = containerColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(6.dp)
                    .background(dotColor, CircleShape)
            )
            Spacer(modifier = Modifier.width(5.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = contentColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun OfiYaAmberDivider(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(
                Brush.horizontalGradient(
                    colors = listOf(
                        Color.Transparent,
                        AmberPrimary.copy(alpha = 0.45f),
                        Color.Transparent
                    )
                )
            )
    )
}
