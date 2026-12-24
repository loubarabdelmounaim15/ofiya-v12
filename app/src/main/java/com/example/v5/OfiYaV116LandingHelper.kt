package com.example.v5

import java.net.URI
import java.net.URLEncoder
import java.text.Normalizer
import java.util.Locale

/**
 * Domain helper for OfiYa v1.16.0 Admin Landing-Share Panel ("Páginas de descarga").
 * Generates exact localized download landing links across ES/CA/EN/FR x Client/Craftsman
 * with optional slugified City & Trade campaign tags and crafted titles/share copy.
 */
object OfiYaV116LandingHelper {

    const val DEFAULT_PLACEHOLDER_URL = "https://CONFIGURE_LANDING_URL.invalid"
    const val KEY_LANDING_BASE_URL = "landing_base_url"

    val LANGUAGES: List<String> = listOf("es", "ca", "en", "fr")
    val AUDIENCES: List<String> = listOf("client", "craftsman")

    data class LandingVariant(
        val langCode: String,
        val audience: String,
        val url: String,
        val craftedTitle: String,
        val shareMessage: String,
        val qrCaption: String,
        val languageChipLabel: String,
        val audienceChipLabel: String
    )

    fun normalizeBaseUrl(rawUrl: String): String =
        rawUrl.trim().trimEnd('/')

    fun isValidLandingBaseUrl(rawUrl: String): Boolean {
        val clean = normalizeBaseUrl(rawUrl)
        if (clean.isBlank()) return false
        val lower = clean.lowercase(Locale.ROOT)
        if (lower.contains(".invalid") ||
            lower.contains("configure_landing") ||
            lower.contains("your_") ||
            lower.contains("example.com") ||
            lower.contains("example.org") ||
            clean.any { it.isWhitespace() }
        ) {
            return false
        }
        return runCatching {
            val uri = URI(clean)
            val scheme = uri.scheme?.lowercase(Locale.ROOT)
            val host = uri.host?.lowercase(Locale.ROOT).orEmpty()
            (scheme == "http" || scheme == "https") &&
                host.isNotBlank() &&
                host.contains('.') &&
                !host.endsWith(".invalid")
        }.getOrDefault(false)
    }

    fun slugifyTag(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isEmpty()) return ""
        val decomposed = Normalizer.normalize(trimmed.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        val ascii = decomposed.replace(Regex("\\p{M}+"), "")
        return ascii
            .replace(Regex("[^a-z0-9]+"), "-")
            .trim('-')
            .take(40)
            .trim('-')
    }

    private fun urlEncode(value: String): String =
        URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    fun buildLandingUrl(
        baseUrl: String,
        langCode: String,
        audience: String,
        cityTag: String = "",
        tradeTag: String = ""
    ): String {
        val cleanBase = normalizeBaseUrl(baseUrl).ifBlank { DEFAULT_PLACEHOLDER_URL }
        val safeLang = langCode.trim().lowercase(Locale.ROOT).takeIf { it in LANGUAGES } ?: "es"
        val safeAudience = audience.trim().lowercase(Locale.ROOT).takeIf { it in AUDIENCES } ?: "client"
        val citySlug = slugifyTag(cityTag)
        val tradeSlug = slugifyTag(tradeTag)

        val params = buildList {
            add("lang=${urlEncode(safeLang)}")
            add("audience=${urlEncode(safeAudience)}")
            if (citySlug.isNotEmpty()) add("city=${urlEncode(citySlug)}")
            if (tradeSlug.isNotEmpty()) add("trade=${urlEncode(tradeSlug)}")
            add("utm_source=admin")
        }.joinToString("&")

        return "$cleanBase/index.html?$params"
    }

    fun generateVariants(
        baseUrl: String,
        cityInput: String = "",
        tradeInput: String = ""
    ): List<LandingVariant> {
        val cleanCity = cityInput.trim()
        val cleanTrade = tradeInput.trim()
        val variants = ArrayList<LandingVariant>(LANGUAGES.size * AUDIENCES.size)
        for (lang in LANGUAGES) {
            for (audience in AUDIENCES) {
                val url = buildLandingUrl(baseUrl, lang, audience, cleanCity, cleanTrade)
                val title = craftedVariantTitle(lang, audience, cleanCity, cleanTrade)
                val shareMsg = "$title\n$url"
                val qrCaption = craftedQrCaption(lang, audience, cleanCity, cleanTrade)
                variants += LandingVariant(
                    langCode = lang,
                    audience = audience,
                    url = url,
                    craftedTitle = title,
                    shareMessage = shareMsg,
                    qrCaption = qrCaption,
                    languageChipLabel = languageDisplayName(lang),
                    audienceChipLabel = audienceLabel(lang, audience)
                )
            }
        }
        return variants
    }

    fun languageDisplayName(langCode: String): String = when (langCode) {
        "es" -> "Español"
        "ca" -> "Català"
        "en" -> "English"
        "fr" -> "Français"
        else -> "Español"
    }

    private fun audienceLabel(langCode: String, audience: String): String = when (langCode) {
        "ca" -> if (audience == "craftsman") "Professionals" else "Clients"
        "en" -> if (audience == "craftsman") "Tradespeople" else "Clients"
        "fr" -> if (audience == "craftsman") "Artisans & Pros" else "Clients"
        else -> if (audience == "craftsman") "Profesionales" else "Clientes"
    }

    fun craftedVariantTitle(
        langCode: String,
        audience: String,
        cityInput: String = "",
        tradeInput: String = ""
    ): String {
        val city = cityInput.trim()
        val trade = tradeInput.trim()
        val focus = when {
            trade.isNotEmpty() && city.isNotEmpty() -> "$trade · $city"
            trade.isNotEmpty() -> trade
            city.isNotEmpty() -> city
            else -> ""
        }
        return when (langCode) {
            "ca" -> if (audience == "craftsman") {
                if (focus.isNotEmpty()) "OfiYa Professionals ($focus) — 14 dies gratis"
                else "OfiYa Professionals en Català — 14 dies gratis i 3 €/mes"
            } else {
                if (focus.isNotEmpty()) "OfiYa Clients ($focus) — Troba ofici de confiança"
                else "OfiYa Clients en Català — Descarrega l'app oficial"
            }
            "en" -> if (audience == "craftsman") {
                if (focus.isNotEmpty()) "OfiYa Pros ($focus) — 14-day free trial"
                else "OfiYa for Tradespeople (EN) — 14 days free, then €3/mo"
            } else {
                if (focus.isNotEmpty()) "OfiYa Clients ($focus) — Find verified local pros"
                else "OfiYa Client App (EN) — Download & book trusted trades"
            }
            "fr" -> if (audience == "craftsman") {
                if (focus.isNotEmpty()) "OfiYa Artisans ($focus) — 14 jours gratuits"
                else "OfiYa Artisans & Pros (FR) — 14 jours gratuits puis 3 €/mois"
            } else {
                if (focus.isNotEmpty()) "OfiYa Clients ($focus) — Trouvez un artisan fiable"
                else "OfiYa Clients (FR) — Téléchargez l'application officielle"
            }
            else -> if (audience == "craftsman") {
                if (focus.isNotEmpty()) "OfiYa Profesionales ($focus) — 14 días gratis"
                else "OfiYa Profesionales en Español — 14 días gratis y 3 €/mes"
            } else {
                if (focus.isNotEmpty()) "OfiYa Clientes ($focus) — Profesionales verificados"
                else "OfiYa Clientes en Español — Descarga la app oficial"
            }
        }
    }

    fun craftedQrCaption(
        langCode: String,
        audience: String,
        cityInput: String = "",
        tradeInput: String = ""
    ): String {
        val baseTitle = craftedVariantTitle(langCode, audience, cityInput, tradeInput)
        val scanPrompt = when (langCode) {
            "ca" -> "Escaneja amb la càmera per obrir la pàgina de descàrrega"
            "en" -> "Scan with your phone camera to open the download page"
            "fr" -> "Scannez avec votre caméra pour ouvrir la page de téléchargement"
            else -> "Escanea con tu móvil para abrir la página de descarga"
        }
        return "$baseTitle\n$scanPrompt"
    }
}
