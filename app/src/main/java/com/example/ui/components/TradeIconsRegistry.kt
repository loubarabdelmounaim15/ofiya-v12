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
import androidx.compose.material.icons.automirrored.filled.Accessible
import androidx.compose.material.icons.automirrored.filled.DirectionsBike
import androidx.compose.material.icons.filled.AcUnit
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Architecture
import androidx.compose.material.icons.filled.Bathtub
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Brush
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.Carpenter
import androidx.compose.material.icons.filled.Celebration
import androidx.compose.material.icons.filled.Chair
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Construction
import androidx.compose.material.icons.filled.Deck
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.DoorFront
import androidx.compose.material.icons.filled.ElectricalServices
import androidx.compose.material.icons.filled.Elevator
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.EvStation
import androidx.compose.material.icons.filled.Fence
import androidx.compose.material.icons.filled.Fireplace
import androidx.compose.material.icons.filled.FormatPaint
import androidx.compose.material.icons.filled.Garage
import androidx.compose.material.icons.filled.GraphicEq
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
import androidx.compose.material3.MaterialTheme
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
import com.example.localization.LocalLanguage
import com.example.model.CraftType
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.LocalReducedMotion

/**
 * Lightweight, 60fps-friendly glyph registry & animated badge renderer covering all 300 OfiYa trades.
 */
object TradeIconsRegistry {
    fun iconFor(entry: TradeCatalogEntry): ImageVector {
        val id = entry.id.lowercase()
        return when {
            id.contains("solar") || id.contains("photovoltaic") -> Icons.Default.SolarPower
            id.contains("ev_charger") -> Icons.Default.EvStation
            id.contains("wifi") || id.contains("network") || id.contains("fiber") || id.contains("domotic") -> Icons.Default.Wifi
            id.contains("cctv") || id.contains("intercom") -> Icons.Default.Videocam
            id.contains("alarm") || id.contains("security") || id.contains("access_control") -> Icons.Default.Security
            id.contains("antenna") || id.contains("satellite") -> Icons.Default.SettingsInputAntenna
            id.contains("smart_home") || id.contains("light") || id.contains("led") -> Icons.Default.Lightbulb
            id.contains("panel") || id.contains("electric") || id.contains("rewiring") || id.contains("cie") -> Icons.Default.ElectricalServices
            id.contains("generator") || id.contains("lightning") -> Icons.Default.Bolt
            id.contains("elevator") || id.contains("lift") || id.contains("stairlift") -> Icons.Default.Elevator
            id.contains("ramp") || id.contains("braille") || id.contains("accessib") || id.contains("wheelchair") -> Icons.AutoMirrored.Filled.Accessible
            id.contains("acousti") || id.contains("sound") || id.contains("studio") -> Icons.Default.GraphicEq
            id.contains("pool") || id.contains("salt") -> Icons.Default.Pool
            id.contains("shower") || id.contains("bathtub") -> Icons.Default.Shower
            id.contains("sauna") || id.contains("steam") -> Icons.Default.Spa
            id.contains("leak") || id.contains("water") || id.contains("greywater") || id.contains("rainwater") || id.contains("well") || id.contains("pump") -> Icons.Default.WaterDrop
            id.contains("toilet") -> Icons.Default.Bathtub
            id.contains("fireplace") || id.contains("pellet") || id.contains("biomass") || id.contains("fire") -> Icons.Default.Fireplace
            id.contains("gas") || id.contains("boiler") || id.contains("chimney") -> Icons.Default.LocalFireDepartment
            id.contains("thermostat") || id.contains("radiator") || id.contains("underfloor") -> Icons.Default.Thermostat
            id.contains("ac") || id.contains("duct") || id.contains("hvac") || id.contains("ventilation") || id.contains("cold") -> Icons.Default.AcUnit
            id.contains("roof") || id.contains("gutter") || id.contains("skylight") -> Icons.Default.Roofing
            id.contains("stair") -> Icons.Default.Stairs
            id.contains("pergola") || id.contains("deck") || id.contains("gazebo") || id.contains("awning") -> Icons.Default.Deck
            id.contains("fence") || id.contains("gate") -> Icons.Default.Fence
            id.contains("door") || id.contains("shutter") || id.contains("blind") -> Icons.Default.DoorFront
            id.contains("window") || id.contains("glass") || id.contains("glazier") || id.contains("mirror") -> Icons.Default.Window
            id.contains("garage") -> Icons.Default.Garage
            id.contains("key") || id.contains("cylinder") || id.contains("master_key") -> Icons.Default.Key
            id.contains("lock") || id.contains("safe") -> Icons.Default.Lock
            id.contains("kitchen") || id.contains("fridge") || id.contains("oven") || id.contains("dishwash") -> Icons.Default.Kitchen
            id.contains("wallpaper") -> Icons.Default.Wallpaper
            id.contains("mural") || id.contains("gilding") || id.contains("fresco") || id.contains("stained") -> Icons.Default.Brush
            id.contains("paint") || id.contains("lacquer") || id.contains("lime") -> Icons.Default.FormatPaint
            id.contains("pest") || id.contains("termite") || id.contains("wasp") -> Icons.Default.BugReport
            id.contains("tree") || id.contains("hedge") -> Icons.Default.Park
            id.contains("lawn") || id.contains("turf") || id.contains("brush") -> Icons.Default.Grass
            id.contains("garden") || id.contains("plant") || id.contains("irrigation") || id.contains("compost") -> Icons.Default.Yard
            id.contains("disinfect") || id.contains("biohazard") || id.contains("mold") || id.contains("asbestos") -> Icons.Default.Sanitizer
            id.contains("clean") || id.contains("ironing") || id.contains("laundry") || id.contains("sofa") -> Icons.Default.CleaningServices
            id.contains("ebike") || id.contains("scooter") || id.contains("bike") -> Icons.AutoMirrored.Filled.DirectionsBike
            id.contains("car") || id.contains("tire") || id.contains("auto") || id.contains("tow") || id.contains("windshield") -> Icons.Default.DirectionsCar
            id.contains("phone") || id.contains("mobile") -> Icons.Default.PhoneAndroid
            id.contains("laptop") || id.contains("data_recovery") || id.contains("pc") -> Icons.Default.Computer
            id.contains("tv") || id.contains("projector") || id.contains("cinema") -> Icons.Default.Tv
            id.contains("print") || id.contains("3d_print") -> Icons.Default.Print
            id.contains("photo") || id.contains("drone") -> Icons.Default.CameraAlt
            id.contains("piano") || id.contains("audio") -> Icons.Default.MusicNote
            id.contains("event") || id.contains("stage") || id.contains("tent") -> Icons.Default.Celebration
            id.contains("architect") || id.contains("interior") || id.contains("survey") -> Icons.Default.Architecture
            id.contains("engineer") || id.contains("inspector") || id.contains("permit") || id.contains("energy_audit") -> Icons.Default.Engineering
            id.contains("upholster") || id.contains("leather") || id.contains("furniture") || id.contains("curtain") -> Icons.Default.Chair
            id.contains("welder") || id.contains("blacksmith") || id.contains("metal") || id.contains("inox") -> Icons.Default.Hardware
            id.contains("carpenter") || id.contains("parquet") || id.contains("wardrobe") || id.contains("wood") -> Icons.Default.Carpenter
            id.contains("moving") || id.contains("packing") || id.contains("rubbish") || id.contains("storage") || id.contains("courier") -> Icons.Default.LocalShipping
            id.contains("office") || id.contains("shop") || id.contains("sign") || id.contains("hoa") -> Icons.Default.Business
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
        "Acabados" -> Color(0xFFEA580C)
        "Accesibilidad" -> Color(0xFF0369A1)
        "Agua y Sanitarios" -> Color(0xFF0284C7)
        "Arte y Diseño" -> Color(0xFF9333EA)
        "Automoción" -> Color(0xFFDC2626)
        "Carpintería" -> Color(0xFF92400E)
        "Cerramientos" -> Color(0xFF334155)
        "Climatización" -> Color(0xFF0891B2)
        "Comercial" -> Color(0xFF2563EB)
        "Comunidades" -> Color(0xFF6366F1)
        "Construcción" -> Color(0xFFB45309)
        "Consultoría" -> Color(0xFF1D4ED8)
        "Decoración" -> Color(0xFFDB2777)
        "Electricidad" -> Color(0xFFD97706)
        "Energía" -> Color(0xFF059669)
        "Especializado" -> Color(0xFF7C3AED)
        "Eventos" -> Color(0xFFE11D48)
        "Exterior" -> Color(0xFF15803D)
        "Hogar" -> Color(0xFFD97706)
        "Industrial" -> Color(0xFF4B5563)
        "Limpieza" -> Color(0xFF0D9488)
        "Logística" -> Color(0xFFC2410C)
        "Metalurgia" -> Color(0xFF52525B)
        "Movilidad" -> Color(0xFF059669)
        "Multimedia" -> Color(0xFF7C3AED)
        "Reformas" -> Color(0xFFB45309)
        "Salud y Hogar" -> Color(0xFF16A34A)
        "Seguridad" -> Color(0xFF475569)
        "Tecnología" -> Color(0xFF4F46E5)
        "Técnico" -> Color(0xFF0F766E)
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
    val language = LocalLanguage.current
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

    val containerBg = if (animate) AmberContainer else MaterialTheme.colorScheme.surfaceVariant
    val borderColor = if (animate) accent.copy(alpha = 0.65f) else accent.copy(alpha = 0.35f)
    Box(
        modifier = modifier
            .size(size)
            .clip(RoundedCornerShape(12.dp))
            .background(containerBg)
            .border(1.dp, borderColor, RoundedCornerShape(12.dp)),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = glyph,
            contentDescription = entry.localizedName(language.code),
            tint = if (animate) AmberDark else accent,
            modifier = Modifier
                .size(size * 0.56f)
                .scale(scale)
                .rotate(tilt)
        )
    }
}
