package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Carpenter
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Deck
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.Fireplace
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.Grass
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Handyman
import androidx.compose.material.icons.filled.Hardware
import androidx.compose.material.icons.filled.HomeRepairService
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Kitchen
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.LocalShipping
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Park
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Plumbing
import androidx.compose.material.icons.filled.Pool
import androidx.compose.material.icons.filled.Print
import androidx.compose.material.icons.filled.Roofing
import androidx.compose.material.icons.filled.Sanitizer
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SettingsInputAntenna
import androidx.compose.material.icons.filled.Shower
import androidx.compose.material.icons.filled.SolarPower
import androidx.compose.material.icons.filled.Spa
import androidx.compose.material.icons.filled.Stairs
import androidx.compose.material.icons.filled.Thermostat
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.filled.Window
import androidx.compose.material.icons.filled.Yard
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.TradeCatalogEntry
import com.example.model.CraftType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.LocalReducedMotion

/**
 * Lightweight, 60fps-friendly glyph registry & animated badge renderer covering all 300 OfiYa trades.
 */
object TradeIconsRegistry {
    fun iconFor(entry: TradeCatalogEntry): ImageVector {
        val id = entry.id.lowercase()
        return when {
            id.contains("solar") -> Icons.Default.SolarPower
            id.contains("ev_charger") -> Icons.Default.EvStation
            id.contains("wifi") -> Icons.Default.Wifi
            id.contains("cctv") -> Icons.Default.Videocam
            id.contains("alarm") || id.contains("security") || id.contains("access_control") -> Icons.Default.Security
            id.contains("antenna") -> Icons.Default.SettingsInputAntenna
            id.contains("smart_home") || id.contains("light") -> Icons.Default.Lightbulb
            id.contains("panel") || id.contains("electric") || id.contains("rewiring") || id.contains("cie") -> Icons.Default.ElectricalServices
            id.contains("generator") || id.contains("lightning") -> Icons.Default.Bolt
            id.contains("pool") || id.contains("salt") -> Icons.Default.Pool
            id.contains("shower") || id.contains("bathtub") -> Icons.Default.Shower
            id.contains("sauna") || id.contains("steam") -> Icons.Default.Spa
            id.contains("leak") || id.contains("water") || id.contains("greywater") || id.contains("rainwater") -> Icons.Default.WaterDrop
            id.contains("toilet") -> Icons.Default.Bathtub
            id.contains("fireplace") || id.contains("pellet") || id.contains("biomass") || id.contains("fire") -> Icons.Default.Fireplace
            id.contains("gas") || id.contains("boiler") || id.contains("chimney") -> Icons.Default.LocalFireDepartment
            id.contains("thermostat") -> Icons.Default.Thermostat
            id.contains("ac") || id.contains("duct") || id.contains("hvac") || id.contains("ventilation") || id.contains("cold") -> Icons.Default.AcUnit
            id.contains("roof") || id.contains("gutter") || id.contains("skylight") -> Icons.Default.Roofing
            id.contains("stair") -> Icons.Default.Stairs
            id.contains("pergola") || id.contains("deck") || id.contains("gazebo") -> Icons.Default.Deck
            id.contains("fence") || id.contains("gate") -> Icons.Default.Fence
            id.contains("door") || id.contains("shutter") || id.contains("blind") -> Icons.Default.DoorFront
            id.contains("window") || id.contains("glass") || id.contains("glazier") || id.contains("mirror") -> Icons.Default.Window
            id.contains("garage") -> Icons.Default.Garage
            id.contains("key") || id.contains("cylinder") || id.contains("master_key") -> Icons.Default.Key
            id.contains("lock") || id.contains("safe") -> Icons.Default.Lock
            id.contains("kitchen") || id.contains("fridge") || id.contains("oven") || id.contains("dishwash") -> Icons.Default.Kitchen
            id.contains("wallpaper") -> Icons.Default.Wallpaper
            id.contains("paint") || id.contains("lacquer") || id.contains("lime") || id.contains("mural") -> Icons.Default.FormatPaint
            id.contains("pest") || id.contains("termite") || id.contains("wasp") -> Icons.Default.BugReport
            id.contains("tree") || id.contains("hedge") -> Icons.Default.Park
            id.contains("lawn") || id.contains("turf") || id.contains("brush") -> Icons.Default.Grass
            id.contains("garden") || id.contains("plant") || id.contains("irrigation") || id.contains("compost") -> Icons.Default.Yard
            id.contains("disinfect") || id.contains("biohazard") || id.contains("mold") -> Icons.Default.Sanitizer
            id.contains("clean") || id.contains("ironing") || id.contains("laundry") || id.contains("sofa") -> Icons.Default.CleaningServices
            id.contains("ebike") || id.contains("scooter") -> Icons.AutoMirrored.Filled.DirectionsBike
            id.contains("car") || id.contains("tire") || id.contains("auto") || id.contains("tow") || id.contains("windshield") -> Icons.Default.DirectionsCar
            id.contains("phone") -> Icons.Default.PhoneAndroid
            id.contains("laptop") || id.contains("data_recovery") -> Icons.Default.Computer
            id.contains("tv") -> Icons.Default.Tv
            id.contains("print") || id.contains("3d_print") -> Icons.Default.Print
            id.contains("photo") || id.contains("drone") -> Icons.Default.CameraAlt
            id.contains("piano") || id.contains("audio") -> Icons.Default.MusicNote
            id.contains("architect") || id.contains("interior") || id.contains("survey") -> Icons.Default.Architecture
            id.contains("engineer") || id.contains("inspector") || id.contains("permit") -> Icons.Default.Engineering
            id.contains("upholster") || id.contains("leather") || id.contains("furniture") -> Icons.Default.Chair
            id.contains("welder") || id.contains("blacksmith") || id.contains("metal") || id.contains("inox") -> Icons.Default.Hardware
            id.contains("carpenter") || id.contains("parquet") || id.contains("wardrobe") || id.contains("wood") -> Icons.Default.Carpenter
            id.contains("moving") || id.contains("packing") || id.contains("rubbish") || id.contains("storage") || id.contains("courier") -> Icons.Default.LocalShipping
            id.contains("office") || id.contains("shop") || id.contains("sign") -> Icons.Default.Business
            id.contains("antique") || id.contains("stone") || id.contains("historic") -> Icons.Default.AccountBalance
            id.contains("tile") || id.contains("mosaic") || id.contains("marble") || id.contains("terrazzo") -> Icons.Default.GridView
            id.contains("mason") || id.contains("concrete") || id.contains("excavation") || id.contains("demolition") -> Icons.Default.Construction
            id.contains("handyman") || id.contains("maintenance") -> Icons.Default.Handyman
            else -> when (entry.baseCraftType) {
                CraftType.PLUMBER -> Icons.Default.Plumbing
                CraftType.ELECTRICIAN -> Icons.Default.ElectricalServices
                CraftType.CARPENTER -> Icons.Default.Carpenter
                CraftType.PAINTER -> Icons.Default.FormatPaint
                CraftType.MASON -> Icons.Default.Construction
                CraftType.TILER -> Icons.Default.GridView
                CraftType.LOCKSMITH -> Icons.Default.Lock
                CraftType.HVAC -> Icons.Default.AcUnit
                CraftType.GARDENER -> Icons.Default.Yard
                CraftType.CLEANER -> Icons.Default.CleaningServices
                CraftType.APPLIANCES -> Icons.Default.HomeRepairService
                CraftType.MOVING -> Icons.Default.LocalShipping
            }
        }
    }

    fun accentColorFor(categoryEs: String): Color = when (categoryEs) {
        "Agua y Sanitarios" -> Color(0xFF0284C7)
        "Electricidad" -> Color(0xFFD97706)
        "Energía" -> Color(0xFF059669)
        "Climatización" -> Color(0xFF0891B2)
        "Construcción" -> Color(0xFFB45309)
        "Acabados" -> Color(0xFFEA580C)
        "Carpintería" -> Color(0xFF92400E)
        "Seguridad" -> Color(0xFF475569)
        "Cerramientos" -> Color(0xFF334155)
        "Exterior" -> Color(0xFF15803D)
        "Limpieza" -> Color(0xFF0D9488)
        "Tecnología" -> Color(0xFF4F46E5)
        "Logística" -> Color(0xFFC2410C)
        "Automoción" -> Color(0xFFDC2626)
        "Consultoría" -> Color(0xFF1D4ED8)
        else -> AmberPrimary
    }
}

@Composable
fun AnimatedTradeBadgeIcon(
    entry: TradeCatalogEntry,
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
    animate: Boolean = false
) {
    val reducedMotion = LocalReducedMotion.current
    val glyph = remember(entry.id) { TradeIconsRegistry.iconFor(entry) }
    val accent = remember(entry.categoryEs) { TradeIconsRegistry.accentColorFor(entry.categoryEs) }
    val shouldAnimate = animate && !reducedMotion

    val scale: Float
    val tilt: Float
    if (shouldAnimate) {
        val transition = rememberInfiniteTransition(label = "trade_${entry.id}")
        val animScale by transition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.06f,
            animationSpec = infiniteRepeatable(tween(1500, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "s"
        )
        val animTilt by transition.animateFloat(
            initialValue = -5f,
            targetValue = 5f,
            animationSpec = infiniteRepeatable(tween(2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
            label = "t"
        )
        scale = animScale
        tilt = animTilt
    } else {
        scale = 1f
        tilt = 0f
    }

    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(if (animate) AmberContainer else Charcoal800.copy(alpha = 0.08f))
            .border(1.dp, accent.copy(alpha = if (animate) 0.55f else 0.25f), RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = entry.nameEs,
            tint = if (animate) AmberDark else accent,
            modifier = Modifier
                .size(size * 0.56f)
                .scale(scale)
                .rotate(tilt)
        )
    }
}
