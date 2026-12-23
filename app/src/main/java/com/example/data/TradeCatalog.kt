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

    fun byId(id: String): TradeCatalogEntry? =
        ALL_300.firstOrNull { it.id.equals(id.trim(), ignoreCase = true) }

    fun search(
        query: String,
        langCode: String = "es",
        category: String? = null
    ): List<TradeCatalogEntry> {
        val base = if (category.isNullOrBlank()) ALL_300 else ALL_300.filter { it.categoryEs == category }
        val q = query.trim().lowercase()
        if (q.isEmpty()) return base
        return base.filter { entry ->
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
