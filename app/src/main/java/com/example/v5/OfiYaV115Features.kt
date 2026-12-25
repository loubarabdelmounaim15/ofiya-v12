package com.example.v5

import com.example.model.Craftsman
import java.net.URLEncoder
import java.security.MessageDigest
import java.text.Normalizer
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.roundToLong
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-JVM domain, security, ranking, privacy, and compliance helpers for OfiYa v1.15.0.
 */
object OfiYaV115Features {

    // --- Support, First-100 & Legal Constants ---
    const val SUPPORT_WHATSAPP_DISPLAY = "+34 604 384 136"
    const val SUPPORT_WHATSAPP_DIGITS = "34604384136"
    const val SUPPORT_WHATSAPP_URL = "https://wa.me/34604384136"
    const val SUPPORT_EMAIL = "hola@ofiya.es"
    const val LEGAL_OWNER_NAME = "OfiYa"
    const val SUBSCRIPTION_GROSS_EUR = 3.00
    const val TRIAL_DAYS = 14
    const val FREE_CANCEL_WINDOW_MS = 2L * 60L * 60L * 1000L // 2h after acceptance

    fun buildWhatsAppUrl(prefilledMessage: String = ""): String {
        if (prefilledMessage.isBlank()) return SUPPORT_WHATSAPP_URL
        val encoded = URLEncoder.encode(prefilledMessage.trim(), "UTF-8").replace("+", "%20")
        return "$SUPPORT_WHATSAPP_URL?text=$encoded"
    }

    fun buildCraftsmanWhatsAppUrl(
        rawPhone: String,
        consentGranted: Boolean,
        bookingAccepted: Boolean,
        isGuest: Boolean
    ): String? {
        if (isGuest || !bookingAccepted || !consentGranted) return null
        val digits = rawPhone.filter { it.isDigit() }
        if (digits.length < 9) return null
        val normalized = when {
            digits.startsWith("0034") -> digits.removePrefix("00")
            digits.startsWith("34") && digits.length >= 11 -> digits
            digits.length == 9 -> "34$digits"
            else -> digits
        }
        return "https://wa.me/$normalized"
    }

    // --- Completion Code Hashing Contract (never store/log/print plaintext) ---
    fun hashCompletionCode(plainCode: String, salt: String): String {
        val cleanCode = plainCode.trim()
        val cleanSalt = salt.trim()
        if (cleanCode.isEmpty() || cleanSalt.isEmpty()) return ""
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("$cleanSalt:$cleanCode".toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }

    fun verifyCompletionCodeHash(plainCode: String, salt: String, expectedHexHash: String): Boolean {
        val cleanCode = plainCode.trim()
        val cleanExpected = expectedHexHash.trim().lowercase(Locale.ROOT)
        if (cleanCode.isEmpty() || salt.isBlank() || cleanExpected.length != 64) return false
        val actual = hashCompletionCode(cleanCode, salt)
        return MessageDigest.isEqual(
            actual.toByteArray(Charsets.UTF_8),
            cleanExpected.toByteArray(Charsets.UTF_8)
        )
    }

    // --- Deterministic Public Location Fuzzing (strictly 500m - 1000m) ---
    data class GeoPoint(val latitude: Double, val longitude: Double)

    fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val earthRadiusM = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0) * sin(dLat / 2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2.0) * sin(dLon / 2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt(1.0 - a))
        return earthRadiusM * c
    }

    fun haversineKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double =
        haversineMeters(lat1, lon1, lat2, lon2) / 1000.0

    /**
     * Offsets public coordinates deterministically by 550m..950m using SHA-256 of the seed ID
     * so public pins never reveal a craftsman's exact home address before booking acceptance.
     */
    fun fuzzCoordinates(latitude: Double, longitude: Double, seedId: String): GeoPoint {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest("ofiya_fuzz:${seedId.trim()}".toByteArray(Charsets.UTF_8))
        val angleFrac = ((digest[0].toInt() and 0xFF) shl 8 or (digest[1].toInt() and 0xFF)) / 65535.0
        val distFrac = ((digest[2].toInt() and 0xFF) shl 8 or (digest[3].toInt() and 0xFF)) / 65535.0
        val bearingRad = angleFrac * 2.0 * PI
        val distanceMeters = 550.0 + distFrac * 400.0 // Guaranteed inside [550m, 950m] ⊂ [500m, 1000m]

        val dLat = (distanceMeters * cos(bearingRad)) / 111_320.0
        val safeCosLat = cos(Math.toRadians(latitude)).coerceAtLeast(0.1)
        val dLon = (distanceMeters * sin(bearingRad)) / (111_320.0 * safeCosLat)
        return GeoPoint(latitude + dLat, longitude + dLon)
    }

    // --- Local Problem-to-Trade Assistant (NO Gemini / NO API key) ---
    enum class SafetyWarning {
        NONE,
        GAS,
        ELECTRIC,
        STRUCTURAL
    }

    data class ProblemSuggestion(
        val tradeIds: List<String>,
        val safetyWarning: SafetyWarning,
        val matchedKeywords: List<String>
    )

    private val GAS_KEYWORDS = listOf("gas", "butano", "propano", "caldera", "fuga de gas", "huele a gas", "olor a gas", "gasos")
    private val ELECTRIC_KEYWORDS = listOf("chispazo", "cortocircuito", "corriente", "electrocut", "cuadro electrico", "cuadro eléctrico", "diferencial", "cable pelado", "humo enchufe", "curtcircuit", "electricitat")
    private val STRUCTURAL_KEYWORDS = listOf("grieta grande", "techo cae", "viga", "derrumbe", "muro carga", "esquerd")

    private val PROBLEM_SYNONYMS_ES_CA: Map<String, List<String>> = mapOf(
        "plumber" to listOf("fuga", "gotea", "grifo", "tuberia", "tubería", "desague", "desagüe", "atasco", "inodoro", "cisterna", "agua", "humedad", "fontanero", "lampista", "aigua", "aixeta", "canonada"),
        "electrician" to listOf("luz", "enchufe", "interruptor", "cuadro", "diferencial", "apagon", "apagón", "bombilla", "cortocircuito", "electricista", "llum", "endoll"),
        "locksmith" to listOf("llave", "cerradura", "puerta bloqueada", "cerrajero", "bombín", "bombin", "clau", "pany", "manyà"),
        "hvac" to listOf("aire acondicionado", "calefaccion", "calefacción", "caldera", "radiador", "termostato", "frio", "calor", "clima"),
        "painter" to listOf("pintar", "pintura", "pared", "techo", "gotele", "gotelé", "mancha", "pintor"),
        "carpenter" to listOf("puerta", "armario", "mueble", "madera", "parquet", "tarima", "carpintero", "fuster"),
        "appliance" to listOf("lavadora", "nevera", "frigorifico", "frigorífico", "horno", "lavavajillas", "vitro", "electrodomestico", "rentadora"),
        "masonry" to listOf("baldosa", "azulejo", "ladrillo", "yeso", "pladur", "grieta", "albañil", "paleta")
    )

    private fun normText(input: String): String {
        val decomposed = Normalizer.normalize(input.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        return decomposed.replace(Regex("\\p{M}+"), "").trim()
    }

    fun suggestTradesForProblem(rawDescription: String): ProblemSuggestion {
        val q = normText(rawDescription)
        if (q.isBlank()) return ProblemSuggestion(emptyList(), SafetyWarning.NONE, emptyList())

        val warning = when {
            GAS_KEYWORDS.any { q.contains(normText(it)) } -> SafetyWarning.GAS
            ELECTRIC_KEYWORDS.any { q.contains(normText(it)) } -> SafetyWarning.ELECTRIC
            STRUCTURAL_KEYWORDS.any { q.contains(normText(it)) } -> SafetyWarning.STRUCTURAL
            else -> SafetyWarning.NONE
        }

        val scored = mutableListOf<Pair<String, Int>>()
        val matched = mutableListOf<String>()
        PROBLEM_SYNONYMS_ES_CA.forEach { (tradeId, keywords) ->
            var hits = 0
            keywords.forEach { kw ->
                val nk = normText(kw)
                if (q.contains(nk)) {
                    hits++
                    if (kw !in matched) matched += kw
                }
            }
            if (hits > 0) scored += tradeId to hits
        }
        val trades = scored.sortedByDescending { it.second }.map { it.first }.take(3)
        return ProblemSuggestion(trades, warning, matched.take(5))
    }

    // --- Transparent Search Ranking (NOT pay-to-rank) & Comparison (2-3 pros) ---
    data class RankedCraftsman(
        val craftsman: Craftsman,
        val score: Double,
        val distanceKm: Double?,
        val explanationKey: String
    )

    fun expandSearchSynonyms(rawQuery: String): Set<String> {
        val q = normText(rawQuery)
        if (q.isBlank()) return emptySet()
        val out = mutableSetOf(q)
        PROBLEM_SYNONYMS_ES_CA.forEach { (tradeId, words) ->
            val normWords = words.map { normText(it) }
            if (tradeId == q || normWords.any { q.contains(it) || it.contains(q) }) {
                out += tradeId
                out += normWords
            }
        }
        return out
    }

    fun rankCraftsmen(
        craftsmen: List<Craftsman>,
        query: String = "",
        userLat: Double? = null,
        userLng: Double? = null,
        maxRadiusKm: Double? = null
    ): List<RankedCraftsman> {
        val terms = expandSearchSynonyms(query)
        return craftsmen.mapNotNull { c ->
            val distKm = if (userLat != null && userLng != null) {
                haversineKm(userLat, userLng, c.latitude, c.longitude)
            } else null
            if (maxRadiusKm != null && distKm != null && distKm > maxRadiusKm) return@mapNotNull null

            val hay = normText("${c.name} ${c.craft} ${c.city} ${c.province} ${c.bio}")
            val matchesQuery = terms.isEmpty() || terms.any { hay.contains(it) }
            if (!matchesQuery) return@mapNotNull null

            // Transparent non-paid formula: rating (0..50) + verified (+20) + proximity (0..20) + review depth (0..10)
            val ratingPts = (c.rating.coerceIn(0.0, 5.0)) * 10.0
            val verifiedPts = if (c.verified) 20.0 else 0.0
            val distPts = if (distKm != null) (20.0 - (distKm / 2.5)).coerceIn(0.0, 20.0) else 0.0
            val reviewPts = (c.reviewCount.coerceAtMost(20)) * 0.5
            val total = ratingPts + verifiedPts + distPts + reviewPts

            val exp = buildString {
                if (c.verified) append("verified+")
                append("rating:${String.format(Locale.ROOT, "%.1f", c.rating)}")
                if (distKm != null) append("+${distKm.roundToLong()}km")
            }
            RankedCraftsman(c, total, distKm, exp)
        }.sortedByDescending { it.score }
    }

    fun toggleCompareSelection(currentIds: List<String>, craftsmanId: String, maxCompare: Int = 3): List<String> {
        if (craftsmanId in currentIds) return currentIds.filterNot { it == craftsmanId }
        if (currentIds.size >= maxCompare) return currentIds.drop(1) + craftsmanId
        return currentIds + craftsmanId
    }

    // --- Subscription Legal Invoice Totals (3.00 EUR IVA 21% included) ---
    data class SubscriptionInvoiceTotals(
        val grossEur: Double,
        val netEur: Double,
        val vatPercent: Int,
        val vatEur: Double
    )

    fun computeSubscriptionInvoiceTotals(
        grossEur: Double = SUBSCRIPTION_GROSS_EUR,
        vatPercent: Int = 21
    ): SubscriptionInvoiceTotals {
        val safeGross = (grossEur.coerceAtLeast(0.0) * 100.0).roundToLong() / 100.0
        val divisor = 1.0 + (vatPercent.coerceIn(0, 100) / 100.0)
        val net = ((safeGross / divisor) * 100.0).roundToLong() / 100.0
        val vat = ((safeGross - net) * 100.0).roundToLong() / 100.0
        return SubscriptionInvoiceTotals(
            grossEur = safeGross,
            netEur = net,
            vatPercent = vatPercent.coerceIn(0, 100),
            vatEur = vat
        )
    }

    fun formatSequentialInvoiceNumber(sequence: Int, year: Int): String =
        "OFI-$year-${sequence.coerceAtLeast(1).toString().padStart(6, '0')}"

    fun computeTrialReminderDay(daysElapsed: Int): String? = when (daysElapsed) {
        11 -> "trial_day_11"
        13 -> "trial_day_13"
        in 14..Int.MAX_VALUE -> "trial_expired"
        else -> null
    }

    fun computeDuplicatePaymentCreditDays(existingDaysRemaining: Int, extraMonths: Int = 1): Int =
        existingDaysRemaining.coerceAtLeast(0) + (extraMonths.coerceAtLeast(1) * 30)

    // --- Booking Cancellation Rules & Price Offer States ---
    fun isFreeCancellationAllowed(status: String, acceptedAtMillis: Long, nowMillis: Long): Boolean {
        return when (status.lowercase(Locale.ROOT)) {
            "pending", "requested" -> true
            "accepted" -> acceptedAtMillis <= 0L || (nowMillis - acceptedAtMillis) <= FREE_CANCEL_WINDOW_MS
            else -> false
        }
    }

    fun isValidPriceOfferTransition(currentStatus: String, nextStatus: String): Boolean {
        val cur = currentStatus.lowercase(Locale.ROOT)
        val next = nextStatus.lowercase(Locale.ROOT)
        return when (cur) {
            "none", "" -> next == "offered"
            "offered", "countered" -> next in setOf("accepted", "countered", "rejected")
            else -> false
        }
    }

    // --- Offline Action Queue (pure-JVM bounded FIFO) ---
    data class QueuedAction(
        val id: String,
        val kind: String, // "message" | "booking" | "support" | "error"
        val payloadJson: String,
        val retries: Int = 0,
        val createdAtMillis: Long = 0L
    )

    fun enqueueOfflineAction(
        existing: List<QueuedAction>,
        action: QueuedAction,
        maxSize: Int = 50
    ): List<QueuedAction> {
        val deduped = existing.filterNot { it.id == action.id } + action
        return if (deduped.size <= maxSize) deduped else deduped.takeLast(maxSize)
    }

    // --- Password Strength Rules (matches Supabase min 6) ---
    data class PasswordRuleStatus(
        val hasMinLength: Boolean,
        val hasLetter: Boolean,
        val hasDigit: Boolean
    ) {
        val isAllowed: Boolean get() = hasMinLength
        val isStrong: Boolean get() = hasMinLength && hasLetter && hasDigit
    }

    fun evaluatePasswordRules(password: String): PasswordRuleStatus = PasswordRuleStatus(
        hasMinLength = password.length >= 6,
        hasLetter = password.any { it.isLetter() },
        hasDigit = password.any { it.isDigit() }
    )

    // --- IBAN Masking (DEF-08b: never expose full IBAN by default or in logs/exports) ---
    fun maskIban(raw: String): String {
        val compact = raw.filter { !it.isWhitespace() }.uppercase(Locale.ROOT)
        if (compact.isEmpty()) return ""
        if (compact.length <= 4) return "•".repeat(compact.length)
        val suffix = compact.takeLast(4)
        val prefix = if (compact.length >= 8) compact.take(2) else ""
        val maskedLen = (compact.length - prefix.length - suffix.length).coerceAtLeast(4)
        val grouped = (prefix + "•".repeat(maskedLen) + suffix).chunked(4).joinToString(" ")
        return grouped
    }

    // --- Anti-fake Client Rate Limiter ---
    fun allowRateLimitedAction(
        timestampsMs: List<Long>,
        nowMs: Long,
        windowMs: Long,
        maxActions: Int
    ): Pair<Boolean, List<Long>> {
        val recent = timestampsMs.filter { (nowMs - it) < windowMs }
        return if (recent.size >= maxActions) {
            false to recent
        } else {
            true to (recent + nowMs)
        }
    }
}
