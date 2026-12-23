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
 * Full 300-trade European catalog uniting TradeCatalogSeed + ExtendedA + ExtendedB.
 */
object TradeCatalog {
    val ALL_300: List<TradeCatalogEntry> by lazy {
        TradeCatalogSeed.TRADES + TradeCatalogExtendedA.TRADES + TradeCatalogExtendedB.TRADES
    }

    /** Backwards-compatible alias pointing to the full 300-trade catalog. */
    val ENTRIES: List<TradeCatalogEntry>
        get() = ALL_300

    val CATEGORIES: List<String> by lazy {
        ALL_300.map { it.categoryEs }.distinct().sorted()
    }

    fun localizedCategory(categoryEs: String, langCode: String): String {
        val code = langCode.lowercase()
        if (code == "es") return categoryEs
        return CATEGORY_TRANSLATIONS[categoryEs]?.get(code) ?: categoryEs
    }

    private val CATEGORY_TRANSLATIONS: Map<String, Map<String, String>> = mapOf(
        "Acabados" to mapOf("en" to "Finishes", "fr" to "Finitions", "ca" to "Acabats"),
        "Accesibilidad" to mapOf("en" to "Accessibility", "fr" to "Accessibilité", "ca" to "Accessibilitat"),
        "Agua y Sanitarios" to mapOf("en" to "Water & Plumbing", "fr" to "Eau & Sanitaire", "ca" to "Aigua i Sanitaris"),
        "Arte y Diseño" to mapOf("en" to "Art & Design", "fr" to "Art & Design", "ca" to "Art i Disseny"),
        "Automoción" to mapOf("en" to "Automotive", "fr" to "Automobile", "ca" to "Automoció"),
        "Carpintería" to mapOf("en" to "Carpentry", "fr" to "Menuiserie", "ca" to "Fusteria"),
        "Cerramientos" to mapOf("en" to "Enclosures", "fr" to "Fermetures", "ca" to "Tancaments"),
        "Climatización" to mapOf("en" to "HVAC", "fr" to "Climatisation", "ca" to "Climatització"),
        "Comercial" to mapOf("en" to "Commercial", "fr" to "Commercial", "ca" to "Comercial"),
        "Comunidades" to mapOf("en" to "HOA & Buildings", "fr" to "Copropriétés", "ca" to "Comunitats"),
        "Construcción" to mapOf("en" to "Construction", "fr" to "Construction", "ca" to "Construcció"),
        "Consultoría" to mapOf("en" to "Consulting", "fr" to "Conseil", "ca" to "Consultoria"),
        "Decoración" to mapOf("en" to "Decor", "fr" to "Décoration", "ca" to "Decoració"),
        "Electricidad" to mapOf("en" to "Electrical", "fr" to "Électricité", "ca" to "Electricitat"),
        "Energía" to mapOf("en" to "Energy", "fr" to "Énergie", "ca" to "Energia"),
        "Especializado" to mapOf("en" to "Specialized", "fr" to "Spécialisé", "ca" to "Especialitzat"),
        "Eventos" to mapOf("en" to "Events", "fr" to "Événements", "ca" to "Esdeveniments"),
        "Exterior" to mapOf("en" to "Outdoor", "fr" to "Extérieur", "ca" to "Exterior"),
        "Hogar" to mapOf("en" to "Home", "fr" to "Maison", "ca" to "Llar"),
        "Industrial" to mapOf("en" to "Industrial", "fr" to "Industriel", "ca" to "Industrial"),
        "Limpieza" to mapOf("en" to "Cleaning", "fr" to "Nettoyage", "ca" to "Neteja"),
        "Logística" to mapOf("en" to "Logistics", "fr" to "Logistique", "ca" to "Logística"),
        "Metalurgia" to mapOf("en" to "Metalwork", "fr" to "Métallurgie", "ca" to "Metal·lúrgia"),
        "Movilidad" to mapOf("en" to "Mobility", "fr" to "Mobilité", "ca" to "Mobilitat"),
        "Multimedia" to mapOf("en" to "Multimedia", "fr" to "Multimédia", "ca" to "Multimèdia"),
        "Reformas" to mapOf("en" to "Renovations", "fr" to "Rénovations", "ca" to "Reformes"),
        "Salud y Hogar" to mapOf("en" to "Health & Home", "fr" to "Santé & Maison", "ca" to "Salut i Llar"),
        "Seguridad" to mapOf("en" to "Security", "fr" to "Sécurité", "ca" to "Seguretat"),
        "Tecnología" to mapOf("en" to "Technology", "fr" to "Technologie", "ca" to "Tecnologia"),
        "Técnico" to mapOf("en" to "Technical", "fr" to "Technique", "ca" to "Tècnic")
    )

    fun byId(id: String): TradeCatalogEntry? =
        ALL_300.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

    fun expandSpanishSynonyms(query: String): Set<String> {
        val norm = normalizeQuery(query)
        if (norm.isEmpty()) return emptySet()
        val expanded = linkedSetOf(norm)
        SPANISH_COLLOQUIAL_SYNONYMS.forEach { (trigger, targets) ->
            if (norm.contains(trigger) || trigger.contains(norm)) {
                expanded.addAll(targets)
            }
        }
        return expanded
    }

    private fun normalizeQuery(raw: String): String {
        return raw.trim()
            .lowercase()
            .replace('á', 'a')
            .replace('é', 'e')
            .replace('í', 'i')
            .replace('ó', 'o')
            .replace('ú', 'u')
            .replace('ü', 'u')
            .replace('ñ', 'n')
    }

    private val SPANISH_COLLOQUIAL_SYNONYMS: Map<String, List<String>> = mapOf(
        "gotera" to listOf("tejado", "cubierta", "impermeabil", "fuga", "fontanero", "tuberia"),
        "goteras" to listOf("tejado", "cubierta", "impermeabil", "fuga", "fontanero", "tuberia"),
        "cisterna" to listOf("fontanero", "inodoro", "wc"),
        "grifo" to listOf("fontanero", "monomando", "fuga"),
        "atasco" to listOf("desatasco", "fontanero", "tuberia"),
        "desatasco" to listOf("desatascos", "fontanero"),
        "caldera" to listOf("calefaccion", "gas", "termo"),
        "termo" to listOf("calentador", "boiler", "agua"),
        "enchufe" to listOf("electricista", "cuadro", "cable"),
        "apagon" to listOf("averias electricas", "diferencial", "electricista"),
        "cortocircuito" to listOf("averias electricas", "electricista"),
        "cuadro electrico" to listOf("cuadros electricos", "diferencial", "electricista"),
        "persiana" to listOf("persianista", "toldo", "cerramiento"),
        "bombin" to listOf("cerrajero", "cerradura", "puerta"),
        "cerradura" to listOf("cerrajero", "llave", "puerta"),
        "pintar piso" to listOf("pintor", "pintura", "alisar"),
        "gotele" to listOf("pintor", "yesaire", "alisar"),
        "mudanza" to listOf("portes", "transporte", "embalaje"),
        "aire" to listOf("aire acondicionado", "climatizacion", "split"),
        "pladur" to listOf("tabiqueria", "falso techo", "albañil"),
        "azulejo" to listOf("alicatador", "solador", "baldosa"),
        "cargador coche" to listOf("wallbox", "vehiculo electrico"),
        "placas solares" to listOf("fotovoltaica", "solar", "autoconsumo"),
        "deshollinar" to listOf("chimenea", "deshollinador"),
        "mampara" to listOf("ducha", "fontanero")
    )

    fun search(
        query: String,
        langCode: String = "es",
        category: String? = null
    ): List<TradeCatalogEntry> {
        val base = if (category.isNullOrBlank()) ALL_300 else ALL_300.filter { it.categoryEs == category }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        val terms = expandSpanishSynonyms(q)
        return base.filter { entry ->
            val fields = listOf(
                normalizeQuery(entry.nameEs),
                normalizeQuery(entry.nameEn),
                normalizeQuery(entry.nameFr),
                normalizeQuery(entry.nameCa),
                normalizeQuery(entry.localizedName(langCode)),
                normalizeQuery(entry.categoryEs),
                normalizeQuery(localizedCategory(entry.categoryEs, langCode))
            ) + entry.synonyms.map { normalizeQuery(it) }
            terms.any { term -> fields.any { field -> field.contains(term) } }
        }
    }
}
