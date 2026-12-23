package com.example.data

import androidx.annotation.Keep
import com.example.model.CraftType

@Keep
data class TradeCatalogEntry(
    val id: String,
    val baseCraftType: CraftType,
    val nameEs: String,
    val nameEn: String,
    val nameFr: String,
    val nameCa: String,
    val synonyms: List<String>,
    val categoryEs: String,
    val typicalRateEur: Double
) {
    fun localizedName(langCode: String): String = when (langCode) {
        "fr" -> nameFr
        "en" -> nameEn
        "ca" -> nameCa
        else -> nameEs
    }
}

/**
 * Expanded trade catalog & search synonyms bridging OfiYa's 12 core CraftType rows
 * with European V5.1.0 multi-trade discovery.
 */
object TradeCatalog {
    val ENTRIES: List<TradeCatalogEntry> = listOf(
        TradeCatalogEntry("plumber", CraftType.PLUMBER, "Fontanero", "Plumber", "Plombier", "Lampista", listOf("fuga", "grifo", "tubería", "desatasco", "leak", "pipe", "fuite"), "Agua y Sanitarios", 35.0),
        TradeCatalogEntry("emergency_plumbing", CraftType.PLUMBER, "Desatascos urgentes", "Emergency Drain Clearing", "Débouchage urgent", "Desembussos urgents", listOf("atasco", "fregadero", "alcanta", "drain", "débouchage"), "Agua y Sanitarios", 55.0),
        TradeCatalogEntry("boiler_tech", CraftType.HVAC, "Calderas y calefacción", "Boiler & Heating", "Chaudières & chauffage", "Calderes i calefacció", listOf("caldera", "radiador", "gas", "boiler", "chaudière"), "Climatización", 45.0),
        TradeCatalogEntry("electrician", CraftType.ELECTRICIAN, "Electricista", "Electrician", "Électricien", "Electricista", listOf("enchufe", "luz", "cuadro", "cortocircuito", "wiring", "panne"), "Electricidad", 38.0),
        TradeCatalogEntry("solar_installer", CraftType.ELECTRICIAN, "Placas solares", "Solar Panel Installer", "Panneaux solaires", "Plaques solars", listOf("fotovoltaica", "solar", "autoconsumo", "pv", "solaire"), "Energía", 50.0),
        TradeCatalogEntry("ev_charger", CraftType.ELECTRICIAN, "Cargador coche eléctrico", "EV Charger Installer", "Borne de recharge", "Carregador vehicle elèctric", listOf("wallbox", "ev", "cargador", "borne"), "Energía", 48.0),
        TradeCatalogEntry("carpenter", CraftType.CARPENTER, "Carpintero", "Carpenter", "Menuisier", "Fuster", listOf("puerta", "armario", "madera", "mueble", "wood", "porte"), "Carpintería", 32.0),
        TradeCatalogEntry("kitchen_fitter", CraftType.CARPENTER, "Montaje de cocinas", "Kitchen Fitter", "Cuisiniste / pose", "Muntatge de cuines", listOf("cocina", "encimera", "kitchen", "cuisine"), "Reformas", 38.0),
        TradeCatalogEntry("parquet_flooring", CraftType.CARPENTER, "Tarima y parqué", "Parquet & Flooring", "Parquet & sols", "Tarima i parquet", listOf("suelo", "laminado", "tarima", "floor", "parquet"), "Reformas", 30.0),
        TradeCatalogEntry("painter", CraftType.PAINTER, "Pintor", "Painter", "Peintre", "Pintor", listOf("pintura", "pared", "techo", "fachada", "paint", "peinture"), "Acabados", 25.0),
        TradeCatalogEntry("wallpaper_pro", CraftType.PAINTER, "Papel pintado", "Wallpaper Specialist", "Pose de papier peint", "Paper pintat", listOf("papel", "mural", "wallpaper", "papier peint"), "Acabados", 27.0),
        TradeCatalogEntry("mason", CraftType.MASON, "Albañil", "Mason / Builder", "Maçon", "Paleta", listOf("tabique", "obra", "reforma", "yeso", "brick", "maçonnerie"), "Construcción", 30.0),
        TradeCatalogEntry("roofer", CraftType.MASON, "Tejados y cubiertas", "Roofer", "Couvreur", "Teulades i cobertes", listOf("tejado", "gotera", "impermeabilizar", "roof", "toiture"), "Construcción", 42.0),
        TradeCatalogEntry("tiler", CraftType.TILER, "Alicatador", "Tiler", "Carreleur", "Enrajolador", listOf("azulejo", "baldosa", "baño", "tile", "carrelage"), "Acabados", 28.0),
        TradeCatalogEntry("locksmith", CraftType.LOCKSMITH, "Cerrajero", "Locksmith", "Serrurier", "Serraller", listOf("llave", "cerradura", "puerta blindada", "lock", "serrure"), "Seguridad", 45.0),
        TradeCatalogEntry("blinds_shutters", CraftType.LOCKSMITH, "Persianas y toldos", "Blinds & Shutters", "Volets & stores", "Persianes i tendals", listOf("persiana", "toldo", "motor", "shutter", "volet"), "Cerramientos", 34.0),
        TradeCatalogEntry("hvac", CraftType.HVAC, "Aire acondicionado", "Air Conditioning / HVAC", "Climatisation", "Aire condicionat", listOf("clima", "split", "bomba calor", "ac", "clim"), "Climatización", 40.0),
        TradeCatalogEntry("gardener", CraftType.GARDENER, "Jardinero", "Gardener", "Jardinier", "Jardiner", listOf("poda", "césped", "riego", "jardín", "lawn", "jardin"), "Exterior", 24.0),
        TradeCatalogEntry("pool_maintenance", CraftType.GARDENER, "Mantenimiento piscinas", "Pool Maintenance", "Entretien piscine", "Manteniment piscines", listOf("piscina", "cloro", "depuradora", "pool", "piscine"), "Exterior", 36.0),
        TradeCatalogEntry("cleaner", CraftType.CLEANER, "Limpieza hogar y obra", "Home & Deep Cleaning", "Ménage & nettoyage", "Neteja llar i obra", listOf("limpiar", "fin obra", "desinfección", "clean", "ménage"), "Hogar", 18.0),
        TradeCatalogEntry("appliances", CraftType.APPLIANCES, "Reparación electrodomésticos", "Appliance Repair", "Réparation électroménager", "Reparació electrodomèstics", listOf("lavadora", "nevera", "lavavajillas", "horno", "fridge", "lave-linge"), "Técnico", 35.0),
        TradeCatalogEntry("moving", CraftType.MOVING, "Mudanzas y portes", "Moving & Transport", "Déménagement", "Mudances i ports", listOf("mudanza", "porte", "furgoneta", "搬", "move", "transporte"), "Logística", 42.0),
        TradeCatalogEntry("handyman", CraftType.CARPENTER, "Manitas del hogar", "Handyman", "Bricoleur", "Manetes de la llar", listOf("colgar", "montar muebles", "ikea", "bricolaje", "bricolage"), "Hogar", 26.0),
        TradeCatalogEntry("glazier", CraftType.LOCKSMITH, "Cristalero", "Glazier", "Vitrier", "Vidrier", listOf("cristal", "ventana", "mampara", "glass", "vitre"), "Cerramientos", 38.0)
    )

    fun search(query: String, langCode: String = "es"): List<TradeCatalogEntry> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return ENTRIES
        return ENTRIES.filter { entry ->
            entry.nameEs.lowercase().contains(q) ||
                entry.nameEn.lowercase().contains(q) ||
                entry.nameFr.lowercase().contains(q) ||
                entry.nameCa.lowercase().contains(q) ||
                entry.localizedName(langCode).lowercase().contains(q) ||
                entry.categoryEs.lowercase().contains(q) ||
                entry.synonyms.any { it.lowercase().contains(q) }
        }
    }
}
