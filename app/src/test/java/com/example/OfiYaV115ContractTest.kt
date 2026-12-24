package com.example

import com.example.data.SpainData
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.FrenchStrings
import com.example.localization.SpanishStrings
import com.example.model.Craftsman
import com.example.supabase.SupabaseConfig
import com.example.update.UpdateManager
import com.example.v5.OfiYaV115Features
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OfiYaV115ContractTest {

    private fun readRepoFile(relativePath: String): String {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        val file = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("File not found: $relativePath (cwd=${File(".").absolutePath})")
        return file.readText()
    }

    @Test
    fun testMigrationSqlContractsAndSafety() {
        val sql = readRepoFile("supabase/migrations/20261224_v1150.sql")
        assertTrue(sql.contains("pgcrypto"))
        assertTrue(sql.contains("is_admin()"))
        assertTrue(sql.contains("craftsmen_public_catalog"))
        assertTrue(sql.contains("admin_duplicate_accounts"))
        assertTrue(sql.contains("prevent_profile_self_promotion"))
        assertTrue(sql.contains("prevent_professional_self_promotion"))
        assertTrue(sql.contains("set_completion_code"))
        assertTrue(sql.contains("verify_completion_code"))
        assertTrue(sql.contains("support_ticket_messages"))
        assertTrue(sql.contains("support_ticket_attachments"))
        assertTrue(sql.contains("rate_limit_events"))
        assertTrue(sql.contains("check_rate_limit"))
        assertTrue(sql.contains("chat-photos"))
        assertTrue(sql.contains("booking-photos"))
        // Must not delete auth users
        assertFalse(sql.contains("DELETE FROM auth.users", ignoreCase = true))
        // Tables exposed in SupabaseConfig must exist in migration/schema contract
        assertEquals("craftsmen_public_catalog", SupabaseConfig.Tables.CRAFTSMEN_PUBLIC_CATALOG)
        assertEquals("support_ticket_messages", SupabaseConfig.Tables.SUPPORT_TICKET_MESSAGES)
        assertEquals("support_ticket_attachments", SupabaseConfig.Tables.SUPPORT_TICKET_ATTACHMENTS)
        assertEquals("rate_limit_events", SupabaseConfig.Tables.RATE_LIMIT_EVENTS)
        assertEquals("admin_duplicate_accounts", SupabaseConfig.Tables.ADMIN_DUPLICATE_ACCOUNTS)
    }

    @Test
    fun testEdgeFunctionUsesEnvSecretOnly() {
        val fn = readRepoFile("supabase/functions/send-fcm-push/index.ts")
        assertTrue(fn.contains("FCM_SERVICE_ACCOUNT_JSON"))
        assertTrue(fn.contains("Deno.env.get"))
        assertTrue(fn.contains("PRIVATE"))
        assertFalse(fn.contains("MIIEv"))
        assertFalse(fn.contains("\"private_key\""))
        val legacyCopy = listOf(File("supabase/functions/send-push/index.ts"), File("..", "supabase/functions/send-push/index.ts"))
        assertTrue(legacyCopy.none { it.exists() })
    }

    @Test
    fun testAuthAndUpdaterSecurityPreserved() {
        assertTrue(SupabaseConfig.GOOGLE_WEB_CLIENT_ID_DEFAULT.endsWith("d8ilnt.apps.googleusercontent.com"))
        assertTrue(UpdateManager.isHttpsUrl("https://github.com/ofiya/releases/OfiYa.apk"))
        assertFalse(UpdateManager.isHttpsUrl("http://example.com/OfiYa.apk"))
    }

    @Test
    fun testCompletionCodeHashingAndConstantTimeVerify() {
        val hash = OfiYaV115Features.hashCompletionCode("4829", "req-salt-1")
        assertEquals(64, hash.length)
        assertTrue(OfiYaV115Features.verifyCompletionCodeHash("4829", "req-salt-1", hash))
        assertFalse(OfiYaV115Features.verifyCompletionCodeHash("4828", "req-salt-1", hash))
        assertFalse(OfiYaV115Features.verifyCompletionCodeHash("4829", "wrong-salt", hash))
        assertFalse(OfiYaV115Features.verifyCompletionCodeHash("", "req-salt-1", hash))
    }

    @Test
    fun testLocationFuzzingStrictlyWithin500To1000Meters() {
        val baseLat = 40.4168
        val baseLng = -3.7038
        val seeds = (1..25).map { "craftsman-seed-$it" }
        seeds.forEach { seed ->
            val fuzzed = OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, seed)
            val distM = OfiYaV115Features.haversineMeters(baseLat, baseLng, fuzzed.latitude, fuzzed.longitude)
            assertTrue("Distance $distM for $seed must be >= 500m", distM >= 500.0)
            assertTrue("Distance $distM for $seed must be <= 1000m", distM <= 1000.0)
            // Deterministic check
            assertEquals(fuzzed, OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, seed))
        }
        assertNotEquals(
            OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, "a"),
            OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, "b")
        )
    }

    @Test
    fun testLocalProblemAssistantAndSafetyWarnings() {
        val gas = OfiYaV115Features.suggestTradesForProblem("Huele a gas en la caldera")
        assertEquals(OfiYaV115Features.SafetyWarning.GAS, gas.safetyWarning)
        assertTrue(gas.tradeIds.contains("hvac"))

        val elec = OfiYaV115Features.suggestTradesForProblem("Hubo un cortocircuito en el enchufe")
        assertEquals(OfiYaV115Features.SafetyWarning.ELECTRIC, elec.safetyWarning)
        assertTrue(elec.tradeIds.contains("electrician"))

        val struct = OfiYaV115Features.suggestTradesForProblem("Hay una grieta grande en la viga")
        assertEquals(OfiYaV115Features.SafetyWarning.STRUCTURAL, struct.safetyWarning)

        val leak = OfiYaV115Features.suggestTradesForProblem("Gotea el grifo de la cocina")
        assertEquals(OfiYaV115Features.SafetyWarning.NONE, leak.safetyWarning)
        assertTrue(leak.tradeIds.contains("plumber"))

        val catalan = OfiYaV115Features.suggestTradesForProblem("Fuita d'aigua a l'aixeta")
        assertTrue(catalan.tradeIds.contains("plumber"))
    }

    @Test
    fun testTransparentRankingSynonymsAndCompareMax3() {
        val pros = listOf(
            Craftsman(id = "p1", name = "A", craft = "plumber", city = "Madrid", rating = 4.2, reviewCount = 2, verified = false, latitude = 40.42, longitude = -3.70),
            Craftsman(id = "p2", name = "B", craft = "plumber", city = "Madrid", rating = 4.9, reviewCount = 25, verified = true, latitude = 40.417, longitude = -3.703)
        )
        val ranked = OfiYaV115Features.rankCraftsmen(pros, query = "lampista", userLat = 40.4168, userLng = -3.7038)
        assertEquals(2, ranked.size)
        assertEquals("p2", ranked.first().craftsman.id)
        assertTrue(ranked.first().explanationKey.contains("verified+"))

        var sel = emptyList<String>()
        sel = OfiYaV115Features.toggleCompareSelection(sel, "1")
        sel = OfiYaV115Features.toggleCompareSelection(sel, "2")
        sel = OfiYaV115Features.toggleCompareSelection(sel, "3")
        sel = OfiYaV115Features.toggleCompareSelection(sel, "4")
        assertEquals(listOf("2", "3", "4"), sel)
        sel = OfiYaV115Features.toggleCompareSelection(sel, "3")
        assertEquals(listOf("2", "4"), sel)
    }

    @Test
    fun testSubscriptionInvoiceTotalsAndTrialReminders() {
        val totals = OfiYaV115Features.computeSubscriptionInvoiceTotals(3.00, 21)
        assertEquals(3.00, totals.grossEur, 0.001)
        assertEquals(2.48, totals.netEur, 0.001)
        assertEquals(0.52, totals.vatEur, 0.001)
        assertEquals("OFI-2026-000042", OfiYaV115Features.formatSequentialInvoiceNumber(42, 2026))
        assertEquals("trial_day_11", OfiYaV115Features.computeTrialReminderDay(11))
        assertEquals("trial_day_13", OfiYaV115Features.computeTrialReminderDay(13))
        assertEquals("trial_expired", OfiYaV115Features.computeTrialReminderDay(14))
        assertNull(OfiYaV115Features.computeTrialReminderDay(5))
        assertEquals(40, OfiYaV115Features.computeDuplicatePaymentCreditDays(10, 1))
    }

    @Test
    fun testWhatsAppAndPhonePrivacyGating() {
        assertEquals("https://wa.me/34604384136", OfiYaV115Features.SUPPORT_WHATSAPP_URL)
        assertTrue(OfiYaV115Features.buildWhatsAppUrl("Hola OfiYa").startsWith("https://wa.me/34604384136?text="))
        assertNull(OfiYaV115Features.buildCraftsmanWhatsAppUrl("+34 600 111 222", consentGranted = true, bookingAccepted = true, isGuest = true))
        assertNull(OfiYaV115Features.buildCraftsmanWhatsAppUrl("+34 600 111 222", consentGranted = true, bookingAccepted = false, isGuest = false))
        assertNotNull(OfiYaV115Features.buildCraftsmanWhatsAppUrl("600111222", consentGranted = true, bookingAccepted = true, isGuest = false))
        assertTrue(SpainData.isValidOptionalSpanishPhone("+34 604 384 136"))
    }

    @Test
    fun testOfflineQueuePasswordRulesAndRateLimit() {
        var queue = emptyList<OfiYaV115Features.QueuedAction>()
        for (i in 1..60) {
            queue = OfiYaV115Features.enqueueOfflineAction(
                queue,
                OfiYaV115Features.QueuedAction(id = "a$i", kind = "message", payloadJson = "{}")
            )
        }
        assertEquals(50, queue.size)
        assertEquals("a11", queue.first().id)
        assertEquals("a60", queue.last().id)

        assertTrue(OfiYaV115Features.evaluatePasswordRules("abc123").isStrong)
        assertTrue(OfiYaV115Features.evaluatePasswordRules("abcdef").isAllowed)
        assertFalse(OfiYaV115Features.evaluatePasswordRules("12345").isAllowed)

        val (allowed1, ts1) = OfiYaV115Features.allowRateLimitedAction(listOf(1000L, 2000L), 3000L, 10_000L, 3)
        assertTrue(allowed1)
        val (allowed2, _) = OfiYaV115Features.allowRateLimitedAction(ts1, 4000L, 10_000L, 3)
        assertFalse(allowed2)
    }

    @Test
    fun testReleaseBuildAbiFiltersAndWorkflowContract() {
        val gradle = readRepoFile("app/build.gradle.kts")
        assertTrue(gradle.contains("versionCode = 19"))
        assertTrue(gradle.contains("""versionName = "1.17.0""""))
        assertTrue(gradle.contains("arm64-v8a"))
        assertTrue(gradle.contains("armeabi-v7a"))
        assertTrue(gradle.contains("isMinifyEnabled = true"))
        assertTrue(gradle.contains("isShrinkResources = true"))
        assertTrue(gradle.contains("isDebuggable = false"))

        val workflow = readRepoFile(".github/workflows/build-apk.yml")
        assertTrue(workflow.contains("assembleRelease"))
        assertTrue(workflow.contains("OFIYA_KEYSTORE_BASE64"))
        assertTrue(workflow.contains("PERMANENT_KEYSTORE_BASE64="))
        assertTrue(workflow.contains("mapping.txt"))
    }

    @Test
    fun testV115LocalizationParity() {
        listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings).forEach { s ->
            assertTrue(s.guestExploreBtn.isNotBlank())
            assertTrue(s.whatsappSupportBtn.contains("+34 604 384 136"))
            assertTrue(s.downloadInvoicePdfBtn.isNotBlank())
            assertTrue(s.safetyWarningGas.contains("112"))
            assertTrue(s.approxLocationBanner.isNotBlank())
            assertTrue(s.legalContactLabel.contains("hola@ofiya.es"))
            assertTrue(s.revokeAllSessionsBtn.isNotBlank())
            assertTrue(s.releaseNotesV1150.contains("1.15.0"))
        }
        assertEquals(listOf(null, 5, 10, 25, 50), com.example.v5.MapClusterHelper.RADIUS_OPTIONS_KM)
        val notifSrc = readRepoFile("app/src/main/java/com/example/notifications/OfiYaFirebaseMessagingService.kt")
        assertTrue(notifSrc.contains("VISIBILITY_PRIVATE"))
    }
}
