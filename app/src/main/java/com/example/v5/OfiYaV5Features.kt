package com.example.v5

import androidx.annotation.Keep
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure JVM domain features matching OfiYa V5.1.0:
 * - Spanish DNI / NIE / CIF verification checksum
 * - Interactive work timer state & billable estimate
 * - Offer-expiry countdown formatting
 * - Cash confirmation verification helper
 */
object OfiYaV5Features {

    private const val DNI_LETTERS = "TRWAGMYFPDXBNJZSQVHLCKE"

    enum class TaxIdValidationType {
        DNI, NIE, CIF, EU_GENERIC, INVALID
    }

    @Keep
    data class TaxIdValidationResult(
        val normalized: String,
        val type: TaxIdValidationType,
        val isValid: Boolean
    )

    /**
     * Validates Spanish DNI (8 digits + control letter), NIE (X/Y/Z + 7 digits + letter),
     * and CIF (letter + 7 digits + control char) using official Spanish checksum rules.
     */
    fun validateSpanishTaxId(raw: String): TaxIdValidationResult {
        val id = raw.trim().uppercase(Locale.ROOT).replace("-", "").replace(" ", "")
        if (id.isEmpty()) return TaxIdValidationResult("", TaxIdValidationType.INVALID, false)

        // DNI: 8 digits + letter
        if (Regex("^\\d{8}[A-Z]$").matches(id)) {
            val number = id.substring(0, 8).toIntOrNull()
                ?: return TaxIdValidationResult(id, TaxIdValidationType.DNI, false)
            val expected = DNI_LETTERS[number % 23]
            return TaxIdValidationResult(id, TaxIdValidationType.DNI, id[8] == expected)
        }

        // NIE: X/Y/Z + 7 digits + letter
        if (Regex("^[XYZ]\\d{7}[A-Z]$").matches(id)) {
            val prefixDigit = when (id[0]) {
                'X' -> '0'
                'Y' -> '1'
                'Z' -> '2'
                else -> return TaxIdValidationResult(id, TaxIdValidationType.NIE, false)
            }
            val number = (prefixDigit + id.substring(1, 8)).toIntOrNull()
                ?: return TaxIdValidationResult(id, TaxIdValidationType.NIE, false)
            val expected = DNI_LETTERS[number % 23]
            return TaxIdValidationResult(id, TaxIdValidationType.NIE, id[8] == expected)
        }

        // CIF: organization letter + 7 digits + digit/letter control
        if (Regex("^[ABCDEFGHJNPQRSUVW]\\d{7}[0-9A-J]$").matches(id)) {
            val digits = id.substring(1, 8)
            var evenSum = 0
            var oddSum = 0
            for (i in 0 until 7) {
                val d = digits[i] - '0'
                if (i % 2 == 0) {
                    val doubled = d * 2
                    oddSum += (doubled / 10) + (doubled % 10)
                } else {
                    evenSum += d
                }
            }
            val total = evenSum + oddSum
            val unit = (10 - (total % 10)) % 10
            val controlLetters = "JABCDEFGHI"
            val expectedDigit = ('0' + unit)
            val expectedLetter = controlLetters[unit]
            val actual = id[8]
            val org = id[0]
            val isValid = when (org) {
                'P', 'Q', 'R', 'S', 'W', 'N' -> actual == expectedLetter
                'A', 'B', 'E', 'H' -> actual == expectedDigit
                else -> actual == expectedDigit || actual == expectedLetter
            }
            return TaxIdValidationResult(id, TaxIdValidationType.CIF, isValid)
        }

        return TaxIdValidationResult(id, TaxIdValidationType.INVALID, false)
    }

    /**
     * Validates either Spanish DNI/NIE/CIF or a non-empty European VAT/business ID (SIRET, NIF, USt-IdNr, etc.).
     */
    fun validateEuTaxId(raw: String, countryCode: String): TaxIdValidationResult {
        val code = countryCode.trim().uppercase(Locale.ROOT)
        if (code == "ES") return validateSpanishTaxId(raw)
        val cleaned = raw.trim().uppercase(Locale.ROOT).replace(" ", "").replace("-", "")
        val valid = Regex("^[A-Z0-9]{8,16}$").matches(cleaned)
        return TaxIdValidationResult(
            normalized = cleaned,
            type = if (valid) TaxIdValidationType.EU_GENERIC else TaxIdValidationType.INVALID,
            isValid = valid
        )
    }

    @Keep
    data class IbanValidationResult(
        val normalized: String,
        val isEmptyDraft: Boolean,
        val isValid: Boolean,
        val countryCode: String = ""
    )

    private val IBAN_LENGTH_BY_COUNTRY = mapOf(
        "ES" to 24, "FR" to 27, "PT" to 25, "IT" to 27, "DE" to 22, "BE" to 16, "NL" to 18
    )

    /**
     * Validates an IBAN using ISO 13616 Mod-97 checksum rules.
     * Blank strings are treated as an allowed empty draft so pros are never forced to enter bank data yet.
     */
    fun validateIban(raw: String): IbanValidationResult {
        val cleaned = raw.trim().uppercase(Locale.ROOT).replace(" ", "").replace("-", "")
        if (cleaned.isEmpty()) {
            return IbanValidationResult(normalized = "", isEmptyDraft = true, isValid = true, countryCode = "")
        }
        val detectedCountry = if (cleaned.length >= 2 && cleaned[0] in 'A'..'Z' && cleaned[1] in 'A'..'Z') {
            cleaned.substring(0, 2)
        } else {
            ""
        }
        if (cleaned.length !in 15..34 || !Regex("^[A-Z]{2}\\d{2}[A-Z0-9]+$").matches(cleaned)) {
            return IbanValidationResult(normalized = cleaned, isEmptyDraft = false, isValid = false, countryCode = detectedCountry)
        }
        val expectedLen = IBAN_LENGTH_BY_COUNTRY[detectedCountry]
        if (expectedLen != null && cleaned.length != expectedLen) {
            return IbanValidationResult(normalized = cleaned, isEmptyDraft = false, isValid = false, countryCode = detectedCountry)
        }
        val rearranged = cleaned.substring(4) + cleaned.substring(0, 4)
        var remainder = 0
        for (ch in rearranged) {
            val value = if (ch in '0'..'9') (ch - '0').toString() else ((ch - 'A') + 10).toString()
            for (digit in value) {
                remainder = (remainder * 10 + (digit - '0')) % 97
            }
        }
        return IbanValidationResult(
            normalized = cleaned,
            isEmptyDraft = false,
            isValid = remainder == 1,
            countryCode = detectedCountry
        )
    }

    fun isValidSpanishPostalCode(raw: String): Boolean {
        val cleaned = raw.trim()
        if (!Regex("^\\d{5}$").matches(cleaned)) return false
        val code = cleaned.toIntOrNull() ?: return false
        return code in 1000..52999
    }

    @Keep
    data class WorkTimerState(
        val isRunning: Boolean = false,
        val accumulatedMillis: Long = 0L,
        val startedAtMillis: Long = 0L
    ) {
        fun elapsedMillis(nowMillis: Long): Long {
            val runningDelta = if (isRunning && nowMillis > startedAtMillis) {
                nowMillis - startedAtMillis
            } else {
                0L
            }
            return max(0L, accumulatedMillis + runningDelta)
        }

        fun start(nowMillis: Long): WorkTimerState =
            if (isRunning) this else copy(isRunning = true, startedAtMillis = nowMillis)

        fun pause(nowMillis: Long): WorkTimerState =
            if (!isRunning) this else copy(
                isRunning = false,
                accumulatedMillis = elapsedMillis(nowMillis),
                startedAtMillis = 0L
            )

        fun reset(): WorkTimerState = WorkTimerState()

        fun billableEstimateEur(hourlyRate: Double, nowMillis: Long): Double {
            val safeRate = hourlyRate.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
            val hours = elapsedMillis(nowMillis) / 3_600_000.0
            return ((hours * safeRate) * 100.0).roundToInt() / 100.0
        }
    }

    fun formatDurationHms(elapsedMillis: Long): String {
        val totalSeconds = max(0L, elapsedMillis / 1000L)
        val hours = totalSeconds / 3600L
        val minutes = (totalSeconds % 3600L) / 60L
        val seconds = totalSeconds % 60L
        return String.format(Locale.ROOT, "%02d:%02d:%02d", hours, minutes, seconds)
    }

    @Keep
    data class OfferExpiryInfo(
        val isExpired: Boolean,
        val remainingMillis: Long,
        val formatted: String
    )

    const val DEFAULT_OFFER_TTL_MILLIS: Long = 48L * 60L * 60L * 1000L // 48 hours

    fun computeOfferExpiry(
        createdAtMillis: Long,
        nowMillis: Long,
        ttlMillis: Long = DEFAULT_OFFER_TTL_MILLIS
    ): OfferExpiryInfo {
        val expiresAt = createdAtMillis + max(0L, ttlMillis)
        val remaining = expiresAt - nowMillis
        if (remaining <= 0L) {
            return OfferExpiryInfo(isExpired = true, remainingMillis = 0L, formatted = "00h 00m")
        }
        val totalMinutes = remaining / 60_000L
        val hours = totalMinutes / 60L
        val minutes = totalMinutes % 60L
        return OfferExpiryInfo(
            isExpired = false,
            remainingMillis = remaining,
            formatted = String.format(Locale.ROOT, "%02dh %02dm", hours, minutes)
        )
    }

    fun verifyCashConfirmationCode(expectedCode: String, enteredCode: String): Boolean {
        val expected = expectedCode.trim()
        val entered = enteredCode.trim()
        return expected.isNotEmpty() && expected == entered
    }
}
