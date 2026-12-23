package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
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
import androidx.compose.ui.graphics.drawscope.scale
import com.example.data.TradeCatalogEntry
import com.example.model.CraftType
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/**
 * Semantic bespoke Canvas glyph families matching all 300 OfiYa trades across 30 categories.
 */
enum class TradeGlyphMotif {
    SOLAR_PANEL,
    EV_PLUG,
    WIFI_DOMOTIC,
    CCTV_CAMERA,
    SECURITY_SHIELD,
    ANTENNA_SIGNAL,
    SMART_LIGHTBULB,
    LIGHTNING_BOLT,
    ELEVATOR_ARROWS,
    ACCESSIBILITY_RAMP,
    AUDIO_WAVES,
    POOL_WAVES,
    SHOWER_SPRAY,
    WATER_DROPLET,
    GAS_FLAME,
    THERMOMETER_HVAC,
    SNOWFLAKE_AC,
    ROOF_PITCH,
    STAIRS_STEPS,
    PERGOLA_DECK,
    FENCE_GATE,
    WINDOW_PANE,
    KEY_LOCK,
    KITCHEN_APPLIANCE,
    PAINT_ROLLER,
    ART_BRUSH,
    LEAF_GARDEN,
    SPARKLE_CLEAN,
    CAR_WHEEL,
    TECH_SCREEN,
    PHOTO_LENS,
    DELIVERY_TRUCK,
    TILES_GRID,
    TROWEL_MASON,
    SAW_CARPENTER,
    WRENCH_PLUMBER,
    COMPASS_BLUEPRINT
}

object CustomTradeGlyphMapper {
    fun motifFor(entry: TradeCatalogEntry): TradeGlyphMotif {
        val id = entry.id.lowercase()
        return when {
            id.contains("solar") || id.contains("photovoltaic") -> TradeGlyphMotif.SOLAR_PANEL
            id.contains("ev_charger") -> TradeGlyphMotif.EV_PLUG
            id.contains("wifi") || id.contains("network") || id.contains("fiber") || id.contains("domotic") -> TradeGlyphMotif.WIFI_DOMOTIC
            id.contains("cctv") || id.contains("intercom") -> TradeGlyphMotif.CCTV_CAMERA
            id.contains("alarm") || id.contains("security") || id.contains("access_control") -> TradeGlyphMotif.SECURITY_SHIELD
            id.contains("antenna") || id.contains("satellite") -> TradeGlyphMotif.ANTENNA_SIGNAL
            id.contains("smart_home") || id.contains("light") || id.contains("led") -> TradeGlyphMotif.SMART_LIGHTBULB
            id.contains("panel") || id.contains("electric") || id.contains("rewiring") || id.contains("cie") || id.contains("generator") || id.contains("lightning") -> TradeGlyphMotif.LIGHTNING_BOLT
            id.contains("elevator") || id.contains("lift") || id.contains("stairlift") -> TradeGlyphMotif.ELEVATOR_ARROWS
            id.contains("ramp") || id.contains("braille") || id.contains("accessib") || id.contains("wheelchair") -> TradeGlyphMotif.ACCESSIBILITY_RAMP
            id.contains("acousti") || id.contains("sound") || id.contains("studio") || id.contains("piano") || id.contains("audio") || id.contains("event") -> TradeGlyphMotif.AUDIO_WAVES
            id.contains("pool") || id.contains("salt") -> TradeGlyphMotif.POOL_WAVES
            id.contains("shower") || id.contains("bathtub") || id.contains("sauna") || id.contains("steam") -> TradeGlyphMotif.SHOWER_SPRAY
            id.contains("leak") || id.contains("water") || id.contains("greywater") || id.contains("rainwater") || id.contains("well") || id.contains("pump") || id.contains("toilet") -> TradeGlyphMotif.WATER_DROPLET
            id.contains("fireplace") || id.contains("pellet") || id.contains("biomass") || id.contains("fire") || id.contains("gas") || id.contains("boiler") || id.contains("chimney") -> TradeGlyphMotif.GAS_FLAME
            id.contains("thermostat") || id.contains("radiator") || id.contains("underfloor") -> TradeGlyphMotif.THERMOMETER_HVAC
            id.contains("ac") || id.contains("duct") || id.contains("hvac") || id.contains("ventilation") || id.contains("cold") -> TradeGlyphMotif.SNOWFLAKE_AC
            id.contains("roof") || id.contains("gutter") || id.contains("skylight") -> TradeGlyphMotif.ROOF_PITCH
            id.contains("stair") -> TradeGlyphMotif.STAIRS_STEPS
            id.contains("pergola") || id.contains("deck") || id.contains("gazebo") || id.contains("awning") -> TradeGlyphMotif.PERGOLA_DECK
            id.contains("fence") || id.contains("gate") || id.contains("door") || id.contains("shutter") || id.contains("blind") -> TradeGlyphMotif.FENCE_GATE
            id.contains("window") || id.contains("glass") || id.contains("glazier") || id.contains("mirror") -> TradeGlyphMotif.WINDOW_PANE
            id.contains("key") || id.contains("cylinder") || id.contains("master_key") || id.contains("lock") || id.contains("safe") -> TradeGlyphMotif.KEY_LOCK
            id.contains("kitchen") || id.contains("fridge") || id.contains("oven") || id.contains("dishwash") -> TradeGlyphMotif.KITCHEN_APPLIANCE
            id.contains("mural") || id.contains("gilding") || id.contains("fresco") || id.contains("stained") -> TradeGlyphMotif.ART_BRUSH
            id.contains("paint") || id.contains("lacquer") || id.contains("lime") || id.contains("wallpaper") -> TradeGlyphMotif.PAINT_ROLLER
            id.contains("tree") || id.contains("hedge") || id.contains("lawn") || id.contains("turf") || id.contains("garden") || id.contains("plant") || id.contains("irrigation") || id.contains("compost") -> TradeGlyphMotif.LEAF_GARDEN
            id.contains("disinfect") || id.contains("biohazard") || id.contains("mold") || id.contains("asbestos") || id.contains("clean") || id.contains("ironing") || id.contains("laundry") || id.contains("sofa") || id.contains("pest") -> TradeGlyphMotif.SPARKLE_CLEAN
            id.contains("ebike") || id.contains("scooter") || id.contains("bike") || id.contains("car") || id.contains("tire") || id.contains("auto") || id.contains("tow") || id.contains("windshield") -> TradeGlyphMotif.CAR_WHEEL
            id.contains("phone") || id.contains("mobile") || id.contains("laptop") || id.contains("data_recovery") || id.contains("pc") || id.contains("tv") || id.contains("projector") || id.contains("cinema") || id.contains("print") -> TradeGlyphMotif.TECH_SCREEN
            id.contains("photo") || id.contains("drone") -> TradeGlyphMotif.PHOTO_LENS
            id.contains("moving") || id.contains("packing") || id.contains("rubbish") || id.contains("storage") || id.contains("courier") -> TradeGlyphMotif.DELIVERY_TRUCK
            id.contains("architect") || id.contains("interior") || id.contains("survey") || id.contains("engineer") || id.contains("inspector") || id.contains("permit") || id.contains("energy_audit") -> TradeGlyphMotif.COMPASS_BLUEPRINT
            id.contains("tile") || id.contains("mosaic") || id.contains("marble") || id.contains("terrazzo") -> TradeGlyphMotif.TILES_GRID
            id.contains("mason") || id.contains("concrete") || id.contains("excavation") || id.contains("demolition") || id.contains("stone") -> TradeGlyphMotif.TROWEL_MASON
            id.contains("carpenter") || id.contains("parquet") || id.contains("wardrobe") || id.contains("wood") || id.contains("upholster") || id.contains("furniture") -> TradeGlyphMotif.SAW_CARPENTER
            else -> when (entry.baseCraftType) {
                CraftType.PLUMBER -> TradeGlyphMotif.WRENCH_PLUMBER
                CraftType.ELECTRICIAN -> TradeGlyphMotif.LIGHTNING_BOLT
                CraftType.CARPENTER -> TradeGlyphMotif.SAW_CARPENTER
                CraftType.PAINTER -> TradeGlyphMotif.PAINT_ROLLER
                CraftType.MASON -> TradeGlyphMotif.TROWEL_MASON
                CraftType.TILER -> TradeGlyphMotif.TILES_GRID
                CraftType.LOCKSMITH -> TradeGlyphMotif.KEY_LOCK
                CraftType.HVAC -> TradeGlyphMotif.SNOWFLAKE_AC
                CraftType.GARDENER -> TradeGlyphMotif.LEAF_GARDEN
                CraftType.CLEANER -> TradeGlyphMotif.SPARKLE_CLEAN
                CraftType.APPLIANCES -> TradeGlyphMotif.KITCHEN_APPLIANCE
                CraftType.MOVING -> TradeGlyphMotif.DELIVERY_TRUCK
            }
        }
    }
}

@Composable
fun CustomTradeCanvasGlyph(
    entry: TradeCatalogEntry,
    tint: Color,
    scaleFactor: Float = 1f,
    tiltDeg: Float = 0f,
    modifier: Modifier = Modifier
) {
    val motif = remember(entry.id) { CustomTradeGlyphMapper.motifFor(entry) }
    Canvas(modifier = modifier) {
        val center = Offset(size.width / 2f, size.height / 2f)
        scale(scaleFactor, pivot = center) {
            rotate(tiltDeg, pivot = center) {
                drawMotif(motif, tint)
            }
        }
    }
}

private fun DrawScope.drawMotif(motif: TradeGlyphMotif, tint: Color) {
    val w = size.width
    val h = size.height
    val strokeW = (w * 0.095f).coerceAtLeast(1.8f)
    val stroke = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val secondary = tint.copy(alpha = 0.22f)

    when (motif) {
        TradeGlyphMotif.SOLAR_PANEL -> {
            // Sun in top right + tilted PV grid
            drawCircle(color = tint, radius = w * 0.13f, center = Offset(w * 0.78f, h * 0.22f))
            val panel = Path().apply {
                moveTo(w * 0.14f, h * 0.80f)
                lineTo(w * 0.28f, h * 0.38f)
                lineTo(w * 0.82f, h * 0.38f)
                lineTo(w * 0.68f, h * 0.80f)
                close()
            }
            drawPath(panel, color = secondary)
            drawPath(panel, color = tint, style = stroke)
            drawLine(tint, Offset(w * 0.21f, h * 0.59f), Offset(w * 0.75f, h * 0.59f), strokeWidth = strokeW * 0.8f)
            drawLine(tint, Offset(w * 0.55f, h * 0.38f), Offset(w * 0.41f, h * 0.80f), strokeWidth = strokeW * 0.8f)
        }

        TradeGlyphMotif.EV_PLUG -> {
            // Electric plug with lightning prong
            drawRoundRect(
                color = secondary,
                topLeft = Offset(w * 0.22f, h * 0.34f),
                size = Size(w * 0.56f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.14f)
            )
            drawRoundRect(
                color = tint,
                topLeft = Offset(w * 0.22f, h * 0.34f),
                size = Size(w * 0.56f, h * 0.44f),
                cornerRadius = CornerRadius(w * 0.14f),
                style = stroke
            )
            drawLine(tint, Offset(w * 0.38f, h * 0.16f), Offset(w * 0.38f, h * 0.34f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.62f, h * 0.16f), Offset(w * 0.62f, h * 0.34f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.50f, h * 0.78f), Offset(w * 0.50f, h * 0.90f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawCircle(tint, radius = w * 0.07f, center = Offset(w * 0.50f, h * 0.56f))
        }

        TradeGlyphMotif.WIFI_DOMOTIC -> {
            drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.78f))
            listOf(0.28f, 0.48f, 0.68f).forEach { r ->
                drawArc(
                    color = tint,
                    startAngle = -140f,
                    sweepAngle = 100f,
                    useCenter = false,
                    topLeft = Offset(w * (0.5f - r / 2f), h * (0.78f - r / 2f)),
                    size = Size(w * r, h * r),
                    style = stroke
                )
            }
        }

        TradeGlyphMotif.CCTV_CAMERA -> {
            val cam = Path().apply {
                moveTo(w * 0.18f, h * 0.44f)
                lineTo(w * 0.68f, h * 0.28f)
                lineTo(w * 0.80f, h * 0.54f)
                lineTo(w * 0.28f, h * 0.68f)
                close()
            }
            drawPath(cam, secondary)
            drawPath(cam, tint, style = stroke)
            drawLine(tint, Offset(w * 0.42f, h * 0.64f), Offset(w * 0.32f, h * 0.84f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.20f, h * 0.84f), Offset(w * 0.44f, h * 0.84f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.SECURITY_SHIELD -> {
            val shield = Path().apply {
                moveTo(w * 0.50f, h * 0.12f)
                lineTo(w * 0.82f, h * 0.24f)
                lineTo(w * 0.78f, h * 0.60f)
                lineTo(w * 0.50f, h * 0.88f)
                lineTo(w * 0.22f, h * 0.60f)
                lineTo(w * 0.18f, h * 0.24f)
                close()
            }
            drawPath(shield, secondary)
            drawPath(shield, tint, style = stroke)
            val check = Path().apply {
                moveTo(w * 0.36f, h * 0.50f)
                lineTo(w * 0.47f, h * 0.62f)
                lineTo(w * 0.66f, h * 0.38f)
            }
            drawPath(check, tint, style = stroke)
        }

        TradeGlyphMotif.ANTENNA_SIGNAL -> {
            drawLine(tint, Offset(w * 0.50f, h * 0.34f), Offset(w * 0.50f, h * 0.86f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.32f, h * 0.86f), Offset(w * 0.68f, h * 0.86f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.50f, h * 0.30f))
            drawArc(tint, -45f, 90f, false, Offset(w * 0.26f, h * 0.12f), Size(w * 0.48f, h * 0.38f), style = stroke)
            drawArc(tint, 135f, 90f, false, Offset(w * 0.26f, h * 0.12f), Size(w * 0.48f, h * 0.38f), style = stroke)
        }

        TradeGlyphMotif.SMART_LIGHTBULB -> {
            drawCircle(secondary, radius = w * 0.26f, center = Offset(w * 0.50f, h * 0.42f))
            drawCircle(tint, radius = w * 0.26f, center = Offset(w * 0.50f, h * 0.42f), style = stroke)
            drawLine(tint, Offset(w * 0.40f, h * 0.72f), Offset(w * 0.60f, h * 0.72f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.43f, h * 0.84f), Offset(w * 0.57f, h * 0.84f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.LIGHTNING_BOLT -> {
            val bolt = Path().apply {
                moveTo(w * 0.56f, h * 0.10f)
                lineTo(w * 0.24f, h * 0.54f)
                lineTo(w * 0.50f, h * 0.54f)
                lineTo(w * 0.42f, h * 0.90f)
                lineTo(w * 0.76f, h * 0.44f)
                lineTo(w * 0.50f, h * 0.44f)
                close()
            }
            drawPath(bolt, secondary)
            drawPath(bolt, tint, style = stroke)
        }

        TradeGlyphMotif.ELEVATOR_ARROWS -> {
            drawRoundRect(secondary, Offset(w * 0.18f, h * 0.14f), Size(w * 0.64f, h * 0.72f), CornerRadius(w * 0.10f))
            drawRoundRect(tint, Offset(w * 0.18f, h * 0.14f), Size(w * 0.64f, h * 0.72f), CornerRadius(w * 0.10f), style = stroke)
            val up = Path().apply {
                moveTo(w * 0.36f, h * 0.44f); lineTo(w * 0.46f, h * 0.30f); lineTo(w * 0.56f, h * 0.44f); close()
            }
            val down = Path().apply {
                moveTo(w * 0.44f, h * 0.56f); lineTo(w * 0.54f, h * 0.70f); lineTo(w * 0.64f, h * 0.56f); close()
            }
            drawPath(up, tint)
            drawPath(down, tint)
        }

        TradeGlyphMotif.ACCESSIBILITY_RAMP -> {
            val ramp = Path().apply {
                moveTo(w * 0.14f, h * 0.80f)
                lineTo(w * 0.86f, h * 0.80f)
                lineTo(w * 0.86f, h * 0.38f)
                close()
            }
            drawPath(ramp, secondary)
            drawPath(ramp, tint, style = stroke)
            drawCircle(tint, radius = w * 0.11f, center = Offset(w * 0.44f, h * 0.34f), style = stroke)
        }

        TradeGlyphMotif.AUDIO_WAVES -> {
            val bars = listOf(0.22f to 0.35f, 0.40f to 0.65f, 0.58f to 0.80f, 0.76f to 0.48f)
            bars.forEach { (x, len) ->
                val half = len * 0.42f
                drawLine(tint, Offset(w * x, h * (0.5f - half)), Offset(w * x, h * (0.5f + half)), strokeWidth = strokeW * 1.15f, cap = StrokeCap.Round)
            }
        }

        TradeGlyphMotif.POOL_WAVES -> {
            listOf(0.46f, 0.66f, 0.82f).forEach { y ->
                val wave = Path().apply {
                    moveTo(w * 0.14f, h * y)
                    quadraticTo(w * 0.32f, h * (y - 0.10f), w * 0.50f, h * y)
                    quadraticTo(w * 0.68f, h * (y + 0.10f), w * 0.86f, h * y)
                }
                drawPath(wave, tint, style = stroke)
            }
            drawLine(tint, Offset(w * 0.30f, h * 0.16f), Offset(w * 0.30f, h * 0.38f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.62f, h * 0.16f), Offset(w * 0.62f, h * 0.38f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.SHOWER_SPRAY -> {
            drawArc(tint, 180f, 180f, false, Offset(w * 0.24f, h * 0.20f), Size(w * 0.52f, h * 0.36f), style = stroke)
            drawLine(tint, Offset(w * 0.24f, h * 0.38f), Offset(w * 0.76f, h * 0.38f), strokeWidth = strokeW, cap = StrokeCap.Round)
            listOf(0.32f, 0.50f, 0.68f).forEach { x ->
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * x, h * 0.58f))
                drawCircle(tint, radius = w * 0.045f, center = Offset(w * x, h * 0.76f))
            }
        }

        TradeGlyphMotif.WATER_DROPLET -> {
            val drop = Path().apply {
                moveTo(w * 0.50f, h * 0.14f)
                cubicTo(w * 0.20f, h * 0.48f, w * 0.20f, h * 0.86f, w * 0.50f, h * 0.86f)
                cubicTo(w * 0.80f, h * 0.86f, w * 0.80f, h * 0.48f, w * 0.50f, h * 0.14f)
                close()
            }
            drawPath(drop, secondary)
            drawPath(drop, tint, style = stroke)
        }

        TradeGlyphMotif.GAS_FLAME -> {
            val flame = Path().apply {
                moveTo(w * 0.52f, h * 0.12f)
                cubicTo(w * 0.84f, h * 0.40f, w * 0.82f, h * 0.86f, w * 0.50f, h * 0.86f)
                cubicTo(w * 0.18f, h * 0.86f, w * 0.18f, h * 0.46f, w * 0.42f, h * 0.28f)
                cubicTo(w * 0.40f, h * 0.44f, w * 0.52f, h * 0.42f, w * 0.52f, h * 0.12f)
                close()
            }
            drawPath(flame, secondary)
            drawPath(flame, tint, style = stroke)
        }

        TradeGlyphMotif.THERMOMETER_HVAC -> {
            drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.68f), strokeWidth = strokeW * 1.4f, cap = StrokeCap.Round)
            drawCircle(secondary, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.72f))
            drawCircle(tint, radius = w * 0.18f, center = Offset(w * 0.50f, h * 0.72f), style = stroke)
            drawLine(tint, Offset(w * 0.66f, h * 0.26f), Offset(w * 0.78f, h * 0.26f), strokeWidth = strokeW * 0.8f, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.66f, h * 0.44f), Offset(w * 0.78f, h * 0.44f), strokeWidth = strokeW * 0.8f, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.SNOWFLAKE_AC -> {
            val c = Offset(w * 0.50f, h * 0.50f)
            val rad = w * 0.36f
            for (k in 0 until 3) {
                val a = k * PI / 3.0
                val dx = (cos(a) * rad).toFloat()
                val dy = (sin(a) * rad).toFloat()
                drawLine(tint, Offset(c.x - dx, c.y - dy), Offset(c.x + dx, c.y + dy), strokeWidth = strokeW, cap = StrokeCap.Round)
            }
            drawCircle(tint, radius = w * 0.10f, center = c)
        }

        TradeGlyphMotif.ROOF_PITCH -> {
            val roof = Path().apply {
                moveTo(w * 0.12f, h * 0.56f)
                lineTo(w * 0.50f, h * 0.20f)
                lineTo(w * 0.88f, h * 0.56f)
            }
            drawPath(roof, tint, style = stroke)
            drawRect(secondary, Offset(w * 0.24f, h * 0.54f), Size(w * 0.52f, h * 0.28f))
            drawRect(tint, Offset(w * 0.24f, h * 0.54f), Size(w * 0.52f, h * 0.28f), style = stroke)
        }

        TradeGlyphMotif.STAIRS_STEPS -> {
            val steps = Path().apply {
                moveTo(w * 0.16f, h * 0.82f)
                lineTo(w * 0.36f, h * 0.82f)
                lineTo(w * 0.36f, h * 0.60f)
                lineTo(w * 0.58f, h * 0.60f)
                lineTo(w * 0.58f, h * 0.38f)
                lineTo(w * 0.84f, h * 0.38f)
                lineTo(w * 0.84f, h * 0.18f)
            }
            drawPath(steps, tint, style = stroke)
        }

        TradeGlyphMotif.PERGOLA_DECK -> {
            drawLine(tint, Offset(w * 0.14f, h * 0.24f), Offset(w * 0.86f, h * 0.24f), strokeWidth = strokeW * 1.2f, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.26f, h * 0.24f), Offset(w * 0.26f, h * 0.82f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.74f, h * 0.24f), Offset(w * 0.74f, h * 0.82f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.14f, h * 0.82f), Offset(w * 0.86f, h * 0.82f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.FENCE_GATE -> {
            listOf(0.24f, 0.50f, 0.76f).forEach { x ->
                drawLine(tint, Offset(w * x, h * 0.20f), Offset(w * x, h * 0.82f), strokeWidth = strokeW * 1.2f, cap = StrokeCap.Round)
            }
            drawLine(tint, Offset(w * 0.14f, h * 0.42f), Offset(w * 0.86f, h * 0.42f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.14f, h * 0.66f), Offset(w * 0.86f, h * 0.66f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.WINDOW_PANE -> {
            drawRoundRect(secondary, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), CornerRadius(w * 0.08f))
            drawRoundRect(tint, Offset(w * 0.18f, h * 0.18f), Size(w * 0.64f, h * 0.64f), CornerRadius(w * 0.08f), style = stroke)
            drawLine(tint, Offset(w * 0.50f, h * 0.18f), Offset(w * 0.50f, h * 0.82f), strokeWidth = strokeW * 0.85f)
            drawLine(tint, Offset(w * 0.18f, h * 0.50f), Offset(w * 0.82f, h * 0.50f), strokeWidth = strokeW * 0.85f)
        }

        TradeGlyphMotif.KEY_LOCK -> {
            drawArc(tint, 180f, 180f, false, Offset(w * 0.30f, h * 0.16f), Size(w * 0.40f, h * 0.38f), style = stroke)
            drawRoundRect(secondary, Offset(w * 0.22f, h * 0.40f), Size(w * 0.56f, h * 0.44f), CornerRadius(w * 0.10f))
            drawRoundRect(tint, Offset(w * 0.22f, h * 0.40f), Size(w * 0.56f, h * 0.44f), CornerRadius(w * 0.10f), style = stroke)
            drawCircle(tint, radius = w * 0.065f, center = Offset(w * 0.50f, h * 0.60f))
        }

        TradeGlyphMotif.KITCHEN_APPLIANCE -> {
            drawRoundRect(secondary, Offset(w * 0.24f, h * 0.14f), Size(w * 0.52f, h * 0.72f), CornerRadius(w * 0.08f))
            drawRoundRect(tint, Offset(w * 0.24f, h * 0.14f), Size(w * 0.52f, h * 0.72f), CornerRadius(w * 0.08f), style = stroke)
            drawLine(tint, Offset(w * 0.24f, h * 0.40f), Offset(w * 0.76f, h * 0.40f), strokeWidth = strokeW * 0.85f)
            drawLine(tint, Offset(w * 0.64f, h * 0.24f), Offset(w * 0.64f, h * 0.32f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.64f, h * 0.50f), Offset(w * 0.64f, h * 0.64f), strokeWidth = strokeW, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.PAINT_ROLLER -> {
            drawRoundRect(secondary, Offset(w * 0.18f, h * 0.18f), Size(w * 0.54f, h * 0.22f), CornerRadius(w * 0.07f))
            drawRoundRect(tint, Offset(w * 0.18f, h * 0.18f), Size(w * 0.54f, h * 0.22f), CornerRadius(w * 0.07f), style = stroke)
            val handle = Path().apply {
                moveTo(w * 0.72f, h * 0.29f)
                lineTo(w * 0.82f, h * 0.29f)
                lineTo(w * 0.82f, h * 0.50f)
                lineTo(w * 0.50f, h * 0.54f)
                lineTo(w * 0.50f, h * 0.84f)
            }
            drawPath(handle, tint, style = stroke)
        }

        TradeGlyphMotif.ART_BRUSH -> {
            drawLine(tint, Offset(w * 0.22f, h * 0.80f), Offset(w * 0.64f, h * 0.36f), strokeWidth = strokeW * 1.2f, cap = StrokeCap.Round)
            val tip = Path().apply {
                moveTo(w * 0.62f, h * 0.34f)
                cubicTo(w * 0.70f, h * 0.16f, w * 0.86f, h * 0.14f, w * 0.82f, h * 0.32f)
                cubicTo(w * 0.78f, h * 0.42f, w * 0.68f, h * 0.40f, w * 0.62f, h * 0.34f)
                close()
            }
            drawPath(tip, secondary)
            drawPath(tip, tint, style = stroke)
        }

        TradeGlyphMotif.LEAF_GARDEN -> {
            val leaf = Path().apply {
                moveTo(w * 0.22f, h * 0.78f)
                cubicTo(w * 0.16f, h * 0.34f, w * 0.50f, h * 0.16f, w * 0.82f, h * 0.20f)
                cubicTo(w * 0.82f, h * 0.58f, w * 0.60f, h * 0.82f, w * 0.22f, h * 0.78f)
                close()
            }
            drawPath(leaf, secondary)
            drawPath(leaf, tint, style = stroke)
            drawLine(tint, Offset(w * 0.20f, h * 0.82f), Offset(w * 0.66f, h * 0.36f), strokeWidth = strokeW * 0.85f, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.SPARKLE_CLEAN -> {
            fun starPath(cx: Float, cy: Float, r: Float): Path = Path().apply {
                moveTo(cx, cy - r)
                quadraticTo(cx, cy, cx + r, cy)
                quadraticTo(cx, cy, cx, cy + r)
                quadraticTo(cx, cy, cx - r, cy)
                quadraticTo(cx, cy, cx, cy - r)
                close()
            }
            val main = starPath(w * 0.44f, h * 0.52f, w * 0.30f)
            drawPath(main, secondary)
            drawPath(main, tint, style = stroke)
            val mini = starPath(w * 0.76f, h * 0.26f, w * 0.13f)
            drawPath(mini, tint, style = stroke)
        }

        TradeGlyphMotif.CAR_WHEEL -> {
            val c = Offset(w * 0.50f, h * 0.50f)
            drawCircle(secondary, radius = w * 0.34f, center = c)
            drawCircle(tint, radius = w * 0.34f, center = c, style = stroke)
            drawCircle(tint, radius = w * 0.11f, center = c, style = stroke)
            drawLine(tint, Offset(w * 0.50f, h * 0.16f), Offset(w * 0.50f, h * 0.39f), strokeWidth = strokeW * 0.8f)
            drawLine(tint, Offset(w * 0.20f, h * 0.64f), Offset(w * 0.40f, h * 0.54f), strokeWidth = strokeW * 0.8f)
            drawLine(tint, Offset(w * 0.80f, h * 0.64f), Offset(w * 0.60f, h * 0.54f), strokeWidth = strokeW * 0.8f)
        }

        TradeGlyphMotif.TECH_SCREEN -> {
            drawRoundRect(secondary, Offset(w * 0.14f, h * 0.22f), Size(w * 0.72f, h * 0.48f), CornerRadius(w * 0.08f))
            drawRoundRect(tint, Offset(w * 0.14f, h * 0.22f), Size(w * 0.72f, h * 0.48f), CornerRadius(w * 0.08f), style = stroke)
            drawLine(tint, Offset(w * 0.34f, h * 0.80f), Offset(w * 0.66f, h * 0.80f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.50f, h * 0.70f), Offset(w * 0.50f, h * 0.80f), strokeWidth = strokeW)
        }

        TradeGlyphMotif.PHOTO_LENS -> {
            drawRoundRect(secondary, Offset(w * 0.14f, h * 0.28f), Size(w * 0.72f, h * 0.50f), CornerRadius(w * 0.10f))
            drawRoundRect(tint, Offset(w * 0.14f, h * 0.28f), Size(w * 0.72f, h * 0.50f), CornerRadius(w * 0.10f), style = stroke)
            drawCircle(tint, radius = w * 0.15f, center = Offset(w * 0.50f, h * 0.53f), style = stroke)
        }

        TradeGlyphMotif.DELIVERY_TRUCK -> {
            drawRoundRect(secondary, Offset(w * 0.12f, h * 0.26f), Size(w * 0.48f, h * 0.40f), CornerRadius(w * 0.06f))
            drawRoundRect(tint, Offset(w * 0.12f, h * 0.26f), Size(w * 0.48f, h * 0.40f), CornerRadius(w * 0.06f), style = stroke)
            drawRoundRect(tint, Offset(w * 0.60f, h * 0.38f), Size(w * 0.26f, h * 0.28f), CornerRadius(w * 0.06f), style = stroke)
            drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.28f, h * 0.74f), style = stroke)
            drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.72f, h * 0.74f), style = stroke)
        }

        TradeGlyphMotif.TILES_GRID -> {
            val s = w * 0.28f
            val r = CornerRadius(w * 0.05f)
            listOf(Offset(w * 0.16f, h * 0.16f), Offset(w * 0.54f, h * 0.16f), Offset(w * 0.16f, h * 0.54f), Offset(w * 0.54f, h * 0.54f)).forEach { p ->
                drawRoundRect(secondary, p, Size(s, s), r)
                drawRoundRect(tint, p, Size(s, s), r, style = stroke)
            }
        }

        TradeGlyphMotif.TROWEL_MASON -> {
            val blade = Path().apply {
                moveTo(w * 0.16f, h * 0.56f)
                lineTo(w * 0.46f, h * 0.22f)
                lineTo(w * 0.64f, h * 0.70f)
                close()
            }
            drawPath(blade, secondary)
            drawPath(blade, tint, style = stroke)
            drawLine(tint, Offset(w * 0.55f, h * 0.46f), Offset(w * 0.84f, h * 0.78f), strokeWidth = strokeW * 1.15f, cap = StrokeCap.Round)
        }

        TradeGlyphMotif.SAW_CARPENTER -> {
            val blade = Path().apply {
                moveTo(w * 0.14f, h * 0.72f)
                lineTo(w * 0.66f, h * 0.20f)
                lineTo(w * 0.80f, h * 0.34f)
                lineTo(w * 0.28f, h * 0.84f)
                close()
            }
            drawPath(blade, secondary)
            drawPath(blade, tint, style = stroke)
            drawCircle(tint, radius = w * 0.08f, center = Offset(w * 0.72f, h * 0.28f), style = stroke)
        }

        TradeGlyphMotif.WRENCH_PLUMBER -> {
            drawLine(tint, Offset(w * 0.24f, h * 0.76f), Offset(w * 0.62f, h * 0.38f), strokeWidth = strokeW * 1.35f, cap = StrokeCap.Round)
            drawArc(
                color = tint,
                startAngle = 45f,
                sweepAngle = 250f,
                useCenter = false,
                topLeft = Offset(w * 0.48f, h * 0.14f),
                size = Size(w * 0.36f, h * 0.36f),
                style = stroke
            )
        }

        TradeGlyphMotif.COMPASS_BLUEPRINT -> {
            drawCircle(tint, radius = w * 0.09f, center = Offset(w * 0.50f, h * 0.24f), style = stroke)
            drawLine(tint, Offset(w * 0.46f, h * 0.32f), Offset(w * 0.24f, h * 0.84f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawLine(tint, Offset(w * 0.54f, h * 0.32f), Offset(w * 0.76f, h * 0.84f), strokeWidth = strokeW, cap = StrokeCap.Round)
            drawArc(tint, 20f, 140f, false, Offset(w * 0.28f, h * 0.48f), Size(w * 0.44f, h * 0.26f), style = stroke)
        }
    }
}
