package com.example.ui.components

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
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.model.CraftType
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal850
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream50
import com.example.ui.theme.LocalReducedMotion
import kotlin.math.cos
import kotlin.math.sin

/**
 * Animated icon for every trade category in Harfi style:
 * Warm Charcoal, Amber, and Cream palette with distinct continuous animations for all 12 crafts.
 */
@Composable
fun AnimatedCraftIcon(
    craftType: CraftType,
    modifier: Modifier = Modifier,
    size: Dp = 52.dp,
    isSelected: Boolean = false,
    useDarkContainer: Boolean = false
) {
    val reducedMotion = LocalReducedMotion.current
    val pulseFloat: Float
    val rotateFloat: Float
    val spinFloat: Float
    val shiftFloat: Float
    if (reducedMotion) {
        pulseFloat = 1f
        rotateFloat = 0f
        spinFloat = 0f
        shiftFloat = 0.25f
    } else {
        val infiniteTransition = rememberInfiniteTransition(label = "craft_anim_${craftType.id}")
        val rawPulse by infiniteTransition.animateFloat(
            initialValue = 0.92f,
            targetValue = 1.08f,
            animationSpec = infiniteRepeatable(
                animation = tween(1350, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "pulse"
        )
        pulseFloat = rawPulse

        val rawRotate by infiniteTransition.animateFloat(
            initialValue = -10f,
            targetValue = 10f,
            animationSpec = infiniteRepeatable(
                animation = tween(1150, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "rotate"
        )
        rotateFloat = rawRotate

        val rawSpin by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = infiniteRepeatable(
                animation = tween(4200, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "spin"
        )
        spinFloat = rawSpin

        val rawShift by infiniteTransition.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1600, easing = LinearEasing),
                repeatMode = RepeatMode.Restart
            ),
            label = "shift"
        )
        shiftFloat = rawShift
    }

    val selectionScale by animateFloatAsState(
        targetValue = if (isSelected) 1.06f else 1.0f,
        animationSpec = if (reducedMotion) tween(0) else spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "selection_scale"
    )

    val targetBg = if (useDarkContainer) {
        if (isSelected) Charcoal800 else Charcoal900
    } else {
        if (isSelected) Cream200 else Cream100
    }
    val containerBg by animateColorAsState(
        targetValue = targetBg,
        animationSpec = tween(220),
        label = "container_bg"
    )

    val targetBorder = if (isSelected) AmberPrimary else if (useDarkContainer) Charcoal700 else Cream200
    val borderColor by animateColorAsState(
        targetValue = targetBorder,
        animationSpec = tween(220),
        label = "border_color"
    )

    // Ensure main structural ink stays crisp on both cream and dark charcoal backgrounds
    val primaryInk = if (useDarkContainer) Cream100 else Charcoal850
    val secondaryInk = if (useDarkContainer) Cream200 else Charcoal800

    Box(
        modifier = modifier
            .size(size)
            .scale(selectionScale)
            .clip(RoundedCornerShape(16.dp))
            .background(containerBg)
            .border(
                width = if (isSelected) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            ),
        contentAlignment = Alignment.Center
    ) {
        Canvas(
            modifier = Modifier.size(size * 0.66f)
        ) {
            val w = this.size.width
            val h = this.size.height

            when (craftType) {
                CraftType.PLUMBER -> drawPlumberIcon(w, h, shiftFloat, primaryInk)
                CraftType.ELECTRICIAN -> drawElectricianIcon(w, h, pulseFloat)
                CraftType.CARPENTER -> drawCarpenterIcon(w, h, rotateFloat, primaryInk)
                CraftType.PAINTER -> drawPainterIcon(w, h, shiftFloat, primaryInk)
                CraftType.MASON -> drawMasonIcon(w, h, rotateFloat, primaryInk, secondaryInk)
                CraftType.TILER -> drawTilerIcon(w, h, shiftFloat, secondaryInk)
                CraftType.LOCKSMITH -> drawLocksmithIcon(w, h, rotateFloat, primaryInk)
                CraftType.HVAC -> drawHvacIcon(w, h, spinFloat, secondaryInk)
                CraftType.GARDENER -> drawGardenerIcon(w, h, rotateFloat, primaryInk)
                CraftType.CLEANER -> drawCleanerIcon(w, h, pulseFloat, shiftFloat, primaryInk)
                CraftType.APPLIANCES -> drawAppliancesIcon(w, h, spinFloat, primaryInk)
                CraftType.MOVING -> drawMovingIcon(w, h, pulseFloat, primaryInk)
            }
        }
    }
}

private fun DrawScope.drawPlumberIcon(w: Float, h: Float, shift: Float, ink: Color) {
    val amber = AmberPrimary

    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.14f, h * 0.35f),
        size = Size(w * 0.72f, h * 0.16f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = amber,
        topLeft = Offset(w * 0.42f, h * 0.22f),
        size = Size(w * 0.16f, h * 0.40f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = amber,
        topLeft = Offset(w * 0.34f, h * 0.13f),
        size = Size(w * 0.32f, h * 0.10f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    val dropY = h * 0.62f + (shift * (h * 0.28f))
    val dropAlpha = (1f - shift * 0.85f).coerceIn(0f, 1f)
    val dropPath = Path().apply {
        moveTo(w * 0.5f, dropY - (h * 0.09f))
        cubicTo(
            w * 0.59f, dropY - (h * 0.02f),
            w * 0.59f, dropY + (h * 0.07f),
            w * 0.5f, dropY + (h * 0.07f)
        )
        cubicTo(
            w * 0.41f, dropY + (h * 0.07f),
            w * 0.41f, dropY - (h * 0.02f),
            w * 0.5f, dropY - (h * 0.09f)
        )
        close()
    }
    drawPath(dropPath, color = AmberLight.copy(alpha = dropAlpha))
}

private fun DrawScope.drawElectricianIcon(w: Float, h: Float, pulse: Float) {
    val boltPath = Path().apply {
        moveTo(w * 0.55f, h * 0.08f)
        lineTo(w * 0.26f, h * 0.52f)
        lineTo(w * 0.51f, h * 0.52f)
        lineTo(w * 0.43f, h * 0.92f)
        lineTo(w * 0.74f, h * 0.44f)
        lineTo(w * 0.50f, h * 0.44f)
        close()
    }

    drawPath(
        path = boltPath,
        color = AmberLight.copy(alpha = 0.38f),
        style = Stroke(width = 8f * pulse, join = StrokeJoin.Round)
    )
    drawPath(path = boltPath, color = AmberPrimary)
    drawCircle(
        color = Cream50,
        radius = 3.5f * pulse,
        center = Offset(w * 0.5f, h * 0.5f)
    )
}

private fun DrawScope.drawCarpenterIcon(w: Float, h: Float, rotateAngle: Float, ink: Color) {
    rotate(degrees = rotateAngle * 1.15f, pivot = Offset(w * 0.22f, h * 0.40f)) {
        val sawPath = Path().apply {
            moveTo(w * 0.16f, h * 0.30f)
            lineTo(w * 0.86f, h * 0.50f)
            lineTo(w * 0.81f, h * 0.62f)
            lineTo(w * 0.16f, h * 0.45f)
            close()
        }
        drawPath(sawPath, color = ink)

        drawRoundRect(
            color = AmberPrimary,
            topLeft = Offset(w * 0.08f, h * 0.24f),
            size = Size(w * 0.20f, h * 0.28f),
            cornerRadius = CornerRadius(6f, 6f)
        )

        val teethPath = Path().apply {
            var x = w * 0.24f
            val baseY = h * 0.46f
            while (x < w * 0.80f) {
                moveTo(x, baseY + (x - w * 0.24f) * 0.24f)
                lineTo(x + 4f, baseY + (x - w * 0.24f) * 0.24f + 5f)
                lineTo(x + 8f, baseY + (x - w * 0.24f) * 0.24f + 2f)
                x += 8f
            }
        }
        drawPath(teethPath, color = AmberLight, style = Stroke(width = 2.2f))
    }
}

private fun DrawScope.drawPainterIcon(w: Float, h: Float, shift: Float, ink: Color) {
    val rollOffset = kotlin.math.sin(shift * Math.PI * 2.0).toFloat() * (h * 0.04f)
    drawRoundRect(
        color = AmberPrimary,
        topLeft = Offset(w * 0.22f, h * 0.16f + rollOffset),
        size = Size(w * 0.54f, h * 0.22f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    val rodPath = Path().apply {
        moveTo(w * 0.76f, h * 0.27f + rollOffset)
        lineTo(w * 0.84f, h * 0.27f + rollOffset)
        lineTo(w * 0.84f, h * 0.50f)
        lineTo(w * 0.52f, h * 0.50f)
        lineTo(w * 0.52f, h * 0.86f)
    }
    drawPath(
        path = rodPath,
        color = ink,
        style = Stroke(width = 4f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    )
    drawRoundRect(
        color = AmberDark,
        topLeft = Offset(w * 0.46f, h * 0.65f),
        size = Size(w * 0.12f, h * 0.24f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    val dripLen = shift * (h * 0.18f)
    drawCircle(
        color = AmberLight.copy(alpha = (1f - shift * 0.7f).coerceIn(0f, 1f)),
        radius = 3.5f,
        center = Offset(w * 0.34f, h * 0.41f + dripLen)
    )
}

private fun DrawScope.drawMasonIcon(w: Float, h: Float, tilt: Float, ink: Color, secondaryInk: Color) {
    drawRoundRect(
        color = secondaryInk,
        topLeft = Offset(w * 0.10f, h * 0.56f),
        size = Size(w * 0.36f, h * 0.15f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = secondaryInk,
        topLeft = Offset(w * 0.52f, h * 0.56f),
        size = Size(w * 0.38f, h * 0.15f),
        cornerRadius = CornerRadius(3f, 3f)
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.24f, h * 0.74f),
        size = Size(w * 0.52f, h * 0.15f),
        cornerRadius = CornerRadius(3f, 3f)
    )

    rotate(degrees = tilt * 1.4f, pivot = Offset(w * 0.32f, h * 0.44f)) {
        val trowelPath = Path().apply {
            moveTo(w * 0.52f, h * 0.12f)
            lineTo(w * 0.78f, h * 0.36f)
            lineTo(w * 0.36f, h * 0.44f)
            close()
        }
        drawPath(trowelPath, color = AmberPrimary)
        drawLine(
            color = AmberLight,
            start = Offset(w * 0.36f, h * 0.44f),
            end = Offset(w * 0.20f, h * 0.48f),
            strokeWidth = 4.5f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawTilerIcon(w: Float, h: Float, shift: Float, secondaryInk: Color) {
    val tileSize = w * 0.34f
    val pad = w * 0.08f
    val tiles = listOf(
        Offset(pad, pad),
        Offset(pad + tileSize + pad * 0.5f, pad),
        Offset(pad, pad + tileSize + pad * 0.5f),
        Offset(pad + tileSize + pad * 0.5f, pad + tileSize + pad * 0.5f)
    )

    tiles.forEachIndexed { index, offset ->
        val isAmber = (index == 0 || index == 3)
        val wave = 0.68f + 0.32f * kotlin.math.abs(
            kotlin.math.sin((shift + index * 0.25f) * Math.PI).toFloat()
        )
        val color = if (isAmber) AmberPrimary.copy(alpha = wave) else secondaryInk
        drawRoundRect(
            color = color,
            topLeft = offset,
            size = Size(tileSize, tileSize),
            cornerRadius = CornerRadius(4f, 4f)
        )
        drawCircle(
            color = Cream100,
            radius = 2.8f,
            center = Offset(offset.x + tileSize / 2f, offset.y + tileSize / 2f)
        )
    }
}

private fun DrawScope.drawLocksmithIcon(w: Float, h: Float, angle: Float, ink: Color) {
    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.24f, h * 0.45f),
        size = Size(w * 0.52f, h * 0.45f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    val shacklePath = Path().apply {
        moveTo(w * 0.35f, h * 0.45f)
        lineTo(w * 0.35f, h * 0.27f)
        cubicTo(w * 0.35f, h * 0.14f, w * 0.65f, h * 0.14f, w * 0.65f, h * 0.27f)
        lineTo(w * 0.65f, h * 0.45f)
    }
    drawPath(
        path = shacklePath,
        color = AmberPrimary,
        style = Stroke(width = 5f, cap = StrokeCap.Round)
    )
    // Rotating keyhole / turner in AmberLight
    rotate(degrees = angle * 1.8f, pivot = Offset(w * 0.5f, h * 0.64f)) {
        drawCircle(
            color = AmberLight,
            radius = 4.2f,
            center = Offset(w * 0.5f, h * 0.62f)
        )
        drawLine(
            color = AmberLight,
            start = Offset(w * 0.5f, h * 0.62f),
            end = Offset(w * 0.5f, h * 0.77f),
            strokeWidth = 3.2f,
            cap = StrokeCap.Round
        )
    }
}

private fun DrawScope.drawHvacIcon(w: Float, h: Float, spin: Float, secondaryInk: Color) {
    val cx = w * 0.5f
    val cy = h * 0.5f
    val r = w * 0.25f

    drawCircle(
        color = secondaryInk,
        radius = w * 0.35f,
        center = Offset(cx, cy),
        style = Stroke(width = 3f)
    )
    for (i in 0..2) {
        val rad = Math.toRadians(spin + (i * 120.0))
        val bx = cx + (r * cos(rad)).toFloat()
        val by = cy + (r * sin(rad)).toFloat()
        drawLine(
            color = AmberPrimary,
            start = Offset(cx, cy),
            end = Offset(bx, by),
            strokeWidth = 6f,
            cap = StrokeCap.Round
        )
    }
    drawCircle(
        color = Cream50,
        radius = 5f,
        center = Offset(cx, cy)
    )
}

private fun DrawScope.drawGardenerIcon(w: Float, h: Float, angle: Float, ink: Color) {
    rotate(degrees = angle * 0.9f, pivot = Offset(w * 0.5f, h * 0.88f)) {
        val stemPath = Path().apply {
            moveTo(w * 0.5f, h * 0.88f)
            quadraticTo(w * 0.52f, h * 0.55f, w * 0.48f, h * 0.25f)
        }
        drawPath(
            path = stemPath,
            color = ink,
            style = Stroke(width = 4f, cap = StrokeCap.Round)
        )
        val leaf1 = Path().apply {
            moveTo(w * 0.49f, h * 0.56f)
            cubicTo(w * 0.18f, h * 0.45f, w * 0.20f, h * 0.27f, w * 0.48f, h * 0.35f)
            close()
        }
        drawPath(leaf1, color = AmberPrimary)
        val leaf2 = Path().apply {
            moveTo(w * 0.50f, h * 0.42f)
            cubicTo(w * 0.80f, h * 0.32f, w * 0.77f, h * 0.16f, w * 0.50f, h * 0.22f)
            close()
        }
        drawPath(leaf2, color = AmberLight)
    }
}

private fun DrawScope.drawCleanerIcon(w: Float, h: Float, pulse: Float, shift: Float, ink: Color) {
    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.35f, h * 0.42f),
        size = Size(w * 0.36f, h * 0.48f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawRoundRect(
        color = AmberPrimary,
        topLeft = Offset(w * 0.28f, h * 0.25f),
        size = Size(w * 0.44f, h * 0.18f),
        cornerRadius = CornerRadius(4f, 4f)
    )

    val starX = w * 0.20f - (shift * w * 0.04f)
    val starY = h * 0.20f
    val r = 7.5f * pulse
    drawLine(
        color = AmberLight,
        start = Offset(starX - r, starY),
        end = Offset(starX + r, starY),
        strokeWidth = 2.8f,
        cap = StrokeCap.Round
    )
    drawLine(
        color = AmberLight,
        start = Offset(starX, starY - r),
        end = Offset(starX, starY + r),
        strokeWidth = 2.8f,
        cap = StrokeCap.Round
    )
}

private fun DrawScope.drawAppliancesIcon(w: Float, h: Float, spin: Float, ink: Color) {
    val drumCenter = Offset(w * 0.5f, h * 0.58f)
    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.2f, h * 0.16f),
        size = Size(w * 0.6f, h * 0.70f),
        cornerRadius = CornerRadius(6f, 6f)
    )
    drawCircle(
        color = AmberPrimary,
        radius = w * 0.20f,
        center = drumCenter,
        style = Stroke(width = 4f)
    )
    drawCircle(
        color = Cream200.copy(alpha = 0.45f),
        radius = w * 0.15f,
        center = drumCenter
    )
    // Spinning drum agitator fins
    rotate(degrees = spin, pivot = drumCenter) {
        drawArc(
            color = AmberLight,
            startAngle = 0f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(drumCenter.x - w * 0.10f, drumCenter.y - w * 0.10f),
            size = Size(w * 0.20f, w * 0.20f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
        drawArc(
            color = AmberPrimary,
            startAngle = 180f,
            sweepAngle = 110f,
            useCenter = false,
            topLeft = Offset(drumCenter.x - w * 0.10f, drumCenter.y - w * 0.10f),
            size = Size(w * 0.20f, w * 0.20f),
            style = Stroke(width = 3.2f, cap = StrokeCap.Round)
        )
    }
    drawCircle(
        color = AmberLight,
        radius = 3.5f,
        center = Offset(w * 0.32f, h * 0.26f)
    )
}

private fun DrawScope.drawMovingIcon(w: Float, h: Float, bounce: Float, ink: Color) {
    val yOffset = (bounce - 1f) * 8f

    drawRoundRect(
        color = AmberPrimary,
        topLeft = Offset(w * 0.12f, h * 0.32f + yOffset),
        size = Size(w * 0.52f, h * 0.38f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawRoundRect(
        color = ink,
        topLeft = Offset(w * 0.62f, h * 0.44f + yOffset),
        size = Size(w * 0.24f, h * 0.26f),
        cornerRadius = CornerRadius(4f, 4f)
    )
    drawCircle(
        color = Charcoal900,
        radius = 7f,
        center = Offset(w * 0.28f, h * 0.72f + yOffset)
    )
    drawCircle(
        color = Cream50,
        radius = 3f,
        center = Offset(w * 0.28f, h * 0.72f + yOffset)
    )
    drawCircle(
        color = Charcoal900,
        radius = 7f,
        center = Offset(w * 0.72f, h * 0.72f + yOffset)
    )
    drawCircle(
        color = Cream50,
        radius = 3f,
        center = Offset(w * 0.72f, h * 0.72f + yOffset)
    )
}
