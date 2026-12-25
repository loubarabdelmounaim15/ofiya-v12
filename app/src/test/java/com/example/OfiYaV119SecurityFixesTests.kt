package com.example

import com.example.data.OfflineCacheStore
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.FrenchStrings
import com.example.localization.SpanishStrings
import com.example.model.ServiceRequest
import com.example.supabase.SupabaseConfig
import com.example.v5.OfiYaCsvExporter
import com.example.v5.OfiYaV115Features
import com.example.v5.OfiYaV116LandingHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

class OfiYaV119SecurityFixesTests {

    private fun readRepoFile(relativePath: String): String {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        val file = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("File not found: $relativePath (cwd=${File(".").absolutePath})")
        return file.readText()
    }

    private fun haversineMeters(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val r = 6_371_000.0
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2) * sin(dLat / 2) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
            sin(dLon / 2) * sin(dLon / 2)
        return r * 2 * atan2(sqrt(a), sqrt(1 - a))
    }

    @Test
    fun testVersion119AndPreservedInvariants() {
        assertEquals(21, BuildConfig.VERSION_CODE)
        assertEquals("1.19.0", BuildConfig.VERSION_NAME)
        assertEquals("com.aistudio.ofiya.kxmpzq", BuildConfig.APPLICATION_ID)
        assertEquals("public_catalog", SupabaseConfig.Tables.PUBLIC_CATALOG)
        assertEquals("public_app_config", SupabaseConfig.Tables.PUBLIC_APP_CONFIG)
        assertEquals("app_admin_config", SupabaseConfig.Tables.APP_ADMIN_CONFIG)

        val workflow = readRepoFile(".github/workflows/build-apk.yml")
        assertTrue(workflow.contains("OfiYa-v1.19.0-Release"))
        assertTrue(workflow.contains("50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42"))
        assertTrue(workflow.contains("d8ilnt.apps.googleusercontent.com"))
    }

    @Test
    fun testDef01AndDef08EdgeFunctionRequiresJwtAndFiltersTrade() {
        val fn = readRepoFile("supabase/functions/send-fcm-push/index.ts")
        assertTrue("Edge Function must require Authorization Bearer header", fn.contains("Authorization"))
        assertTrue("Edge Function must reject missing/anon callers with 401", fn.contains("401"))
        assertTrue("Edge Function must check anon role rejection", fn.contains("anon"))
        assertTrue("Edge Function must verify admin role", fn.contains("callerRole === \"admin\""))
        assertTrue("Edge Function must verify participant job_requests", fn.contains("job_requests"))
        assertTrue("Edge Function must apply trade filter against professionals", fn.contains("trade") && fn.contains("professionals"))
        assertTrue("Edge Function must support self-test flag", fn.contains("isTest"))
    }

    @Test
    fun testDef02AndDef04AndDef10AndDef12AndDef13MigrationContract() {
        val sql = readRepoFile("supabase/migrations/20261225_v1190_security_fixes.sql")
        // DEF-02: private admin config + restricted app_config + safe public view
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.app_admin_config"))
        assertTrue(sql.contains("REVOKE ALL ON public.app_admin_config FROM anon"))
        assertTrue(sql.contains("DROP POLICY IF EXISTS \"Allow public read app_config\""))
        assertTrue(sql.contains("public.public_app_config"))
        assertTrue(sql.contains("'payment_beneficiary'"))
        assertTrue(sql.contains("'payment_iban'"))
        assertTrue(sql.contains("'payment_bic'"))
        assertTrue(sql.contains("'payment_bank'"))
        // SECURITY DEFINER RPC restricted to authenticated craftsman or admin
        assertTrue(sql.contains("CREATE OR REPLACE FUNCTION public.get_payment_details()"))
        assertTrue(sql.contains("SECURITY DEFINER"))
        assertTrue(sql.contains("auth.uid()"))
        assertTrue(sql.contains("public.is_admin()"))
        assertTrue(sql.contains("'craftsman'"))
        assertTrue(sql.contains("REVOKE ALL ON FUNCTION public.get_payment_details() FROM PUBLIC, anon"))
        assertTrue(sql.contains("GRANT EXECUTE ON FUNCTION public.get_payment_details() TO authenticated"))
        // DEF-04: allow client <-> craftsman while blocking admin escalation
        assertTrue(sql.contains("prevent_profile_self_promotion"))
        assertTrue(sql.contains("client") && sql.contains("craftsman"))
        assertTrue(sql.contains("is_seed"))
        // DEF-10: real live columns on professionals (exact_lat/exact_lng) and guarded craftsmen fuzzing
        assertTrue(sql.contains("ofiya_fuzz_lat") && sql.contains("ofiya_fuzz_lng"))
        assertTrue(sql.contains("exact_lat") && sql.contains("exact_lng"))
        assertTrue(sql.contains("approx_lat") && sql.contains("approx_lng"))
        assertTrue(sql.contains("table_name = 'craftsmen'"))
        assertTrue(sql.contains("column_name = 'latitude'"))
        assertTrue(sql.contains("column_name = 'longitude'"))
        // Must NOT reference invented professionals columns or recreate public_catalog
        assertFalse("Migration must not reference p.avatar_url", sql.contains("p.avatar_url"))
        assertFalse("Migration must not reference p.full_name", sql.contains("p.full_name"))
        assertFalse("Migration must not reference p.neighbourhood", sql.contains("p.neighbourhood"))
        assertFalse("Migration must not reference p.lat", sql.contains("p.lat"))
        assertFalse("Migration must not reference p.lng", sql.contains("p.lng"))
        assertFalse("Migration must NOT drop/recreate existing safe public_catalog view", sql.contains("CREATE OR REPLACE VIEW public.public_catalog"))
        assertFalse("Migration must NOT drop public_catalog", sql.contains("DROP VIEW IF EXISTS public.public_catalog"))
        // DEF-12: drop duplicate view only
        assertTrue(sql.contains("DROP VIEW IF EXISTS public.craftsmen_public_catalog"))
        // DEF-13: scrub legacy plaintext completion codes
        assertTrue(sql.contains("completion_code = NULL"))
    }

    @Test
    fun testPaymentDetailsRpcOnlyAndNoHardcodedIban() {
        val v23 = readRepoFile("app/src/main/java/com/example/data/SupabaseV23Client.kt")
        assertTrue(v23.contains("""client.rpcResult("get_payment_details""""))
        assertTrue(v23.contains("fetchPaymentDetailsRpc"))
        assertTrue(v23.contains("fetchAdminPaymentDetails"))
        assertTrue(v23.contains("saveAdminPaymentDetails"))

        val subScreen = readRepoFile("app/src/main/java/com/example/ui/screens/CraftsmanSubscriptionScreen.kt")
        assertTrue(subScreen.contains("canViewPaymentDetails"))
        assertTrue(subScreen.contains("onFetchPaymentDetails"))
        assertTrue(subScreen.contains("strings.paymentBeneficiaryLabel"))
        assertTrue(subScreen.contains("strings.paymentBicLabel"))
        assertTrue(subScreen.contains("strings.paymentReferenceLabel"))
        assertFalse("Subscription screen must never read app_admin_config directly", subScreen.contains("APP_ADMIN_CONFIG"))
        assertFalse("Subscription screen must never read app_admin_config directly", subScreen.contains("app_admin_config"))

        val mainAct = readRepoFile("app/src/main/java/com/example/MainActivity.kt")
        assertTrue(mainAct.contains("fetchPaymentDetailsRpc"))
        assertTrue(mainAct.contains("canViewPaymentDetails = canSeePaymentDetails"))

        // Ensure no Spanish IBAN literal is hardcoded in migration or production code
        val ibanRegex = Regex("""\b[A-Z]{2}\d{2}[A-Z0-9]{10,28}\b""")
        val filesToCheck = listOf(
            "supabase/migrations/20261225_v1190_security_fixes.sql",
            "app/src/main/java/com/example/data/SupabaseV23Client.kt",
            "app/src/main/java/com/example/ui/screens/CraftsmanSubscriptionScreen.kt",
            "app/src/main/java/com/example/ui/screens/AdminPanelScreen.kt",
            "app/src/main/java/com/example/ui/screens/AdminExpandedSections.kt"
        )
        filesToCheck.forEach { path ->
            val txt = readRepoFile(path)
            assertFalse("Found hardcoded IBAN-like literal in $path", ibanRegex.containsMatchIn(txt))
        }
    }

    @Test
    fun testDef03PendingMessagesQueueFlushAndDedup() {
        val repo = readRepoFile("app/src/main/java/com/example/data/OfiYaRepository.kt")
        assertTrue(repo.contains("suspend fun flushPendingMessages"))
        assertTrue(repo.contains("persistMessagesCache"))
        assertTrue(repo.contains("inFlightMessageIds"))
        assertTrue(repo.contains("distinctBy { it.id }"))
    }

    @Test
    fun testDef04AuthManagerNoOptimisticRoleMutation() {
        val auth = readRepoFile("app/src/main/java/com/example/auth/AuthManager.kt")
        val fnBlock = auth.substringAfter("suspend fun updateUserRole").substringBefore("suspend fun ")
        assertFalse("Must block direct admin escalation client-side", fnBlock.isEmpty())
        assertTrue(fnBlock.contains("admin"))
        assertTrue(fnBlock.contains("fetchAuthoritativeProfile"))
        assertTrue(fnBlock.contains("previousUser"))
    }

    @Test
    fun testDef05AndDef11LocalizationCleanCopyAndParity() {
        val allStrings = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        val forbiddenTechnicalTerms = listOf(
            "Mod-97", "app_versions", "push_campaigns", "send-fcm-push",
            "FCM_SERVICE_ACCOUNT_JSON", "landing_base_url", "Supabase"
        )
        allStrings.forEach { s ->
            assertTrue(s.adminMandatoryBadge.isNotBlank())
            assertTrue(s.offlineSeedDemoBanner.isNotBlank())
            assertTrue(s.completionCodeExpiredError.isNotBlank())
            assertTrue(s.completionCodeLockedError.isNotBlank())
            assertTrue(s.adminIbanSectionTitle.isNotBlank())
            assertTrue(s.adminIbanMaskedHint.isNotBlank())
            assertTrue(s.adminIbanRevealBtn.isNotBlank())
            assertTrue(s.adminIbanHideBtn.isNotBlank())
            assertTrue(s.adminIbanSavedMsg.isNotBlank())
            assertTrue(s.adminIbanClearedMsg.isNotBlank())
            assertTrue(s.landingBlockedPlaceholderNote.isNotBlank())

            val checkedValues = listOf(
                s.errorInvalidIban,
                s.adminAppVersionsEmpty,
                s.adminSubRlsReadOnlyNote,
                s.adminComposerQueuedMsg,
                s.testPushEdgeResultPrefix,
                s.notifMarketingCapNote,
                s.adminRoleReadOnlyNote,
                s.landingConfigWarningBanner,
                s.landingBlockedPlaceholderNote,
                s.offlineSeedDemoBanner,
                s.completionCodeExpiredError,
                s.completionCodeLockedError
            )
            checkedValues.forEach { txt ->
                forbiddenTechnicalTerms.forEach { term ->
                    assertFalse("Technical term '$term' leaked into localized string: $txt", txt.contains(term, ignoreCase = true))
                }
            }
        }
        val adminUi = readRepoFile("app/src/main/java/com/example/ui/screens/AdminExpandedSections.kt")
        assertFalse("Must not hardcode OBLIGATORIA in UI", adminUi.contains("· OBLIGATORIA"))
    }

    @Test
    fun testDef06LandingPlaceholderBlocksSharingAndQr() {
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl(OfiYaV116LandingHelper.DEFAULT_PLACEHOLDER_URL))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://CONFIGURE_LANDING_URL.invalid/app"))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl("http://insecure.example.com"))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl(""))
        assertTrue(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://descarga.mi-dominio-real.es"))

        val adminPanel = readRepoFile("app/src/main/java/com/example/ui/screens/AdminPanelScreen.kt")
        assertTrue(adminPanel.contains("if (!isBaseConfigured) return@OutlinedButton"))
        assertTrue(adminPanel.contains("if (!isBaseConfigured) return@Button"))
        assertTrue(adminPanel.contains("OfiYaV116LandingHelper.isValidLandingBaseUrl(landingBaseUrl)"))
        assertTrue(adminPanel.contains("strings.landingBlockedPlaceholderNote"))
    }

    @Test
    fun testDef07PaidStatusTreatedAsActive() {
        val adminUi = readRepoFile("app/src/main/java/com/example/ui/screens/AdminExpandedSections.kt")
        val subUi = readRepoFile("app/src/main/java/com/example/ui/screens/CraftsmanSubscriptionScreen.kt")
        val paidPro = com.example.model.Craftsman(
            id = "p-paid",
            name = "Paid Pro",
            hasActiveSubscription = true,
            subscriptionStatus = "paid"
        )
        assertTrue(paidPro.isProAccessAllowed())
        assertTrue(adminUi.contains("""craftsman.subscriptionStatus == "paid""""))
        assertTrue(subUi.contains("""craftsman.subscriptionStatus == "paid""""))
    }

    @Test
    fun testDef08bIbanMaskingAndBlankDefault() {
        assertEquals("", OfiYaV115Features.maskIban(""))
        assertEquals("", OfiYaV115Features.maskIban("   "))
        val masked = OfiYaV115Features.maskIban("ES9121000418450200051332")
        assertTrue(masked.startsWith("ES"))
        assertTrue(masked.endsWith("1332"))
        assertTrue(masked.contains("•"))
        assertFalse("Masked IBAN must not expose middle digits", masked.contains("21000418"))
    }

    @Test
    fun testDef09SeedFallbackDistinctBanner() {
        val repo = readRepoFile("app/src/main/java/com/example/data/OfiYaRepository.kt")
        val home = readRepoFile("app/src/main/java/com/example/ui/screens/ClientHomeScreen.kt")
        assertTrue(repo.contains("isUsingSeedFallback"))
        assertTrue(home.contains("isUsingSeedFallback"))
        assertTrue(home.contains("strings.offlineSeedDemoBanner"))
    }

    @Test
    fun testDef10DeterministicFuzzCoordinatesRange() {
        val baseLat = 40.4168
        val baseLng = -3.7038
        val p1 = OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001")
        val p2 = OfiYaV115Features.fuzzCoordinates(baseLat, baseLng, "a0eebc99-9c0b-4ef8-bb6d-6bb9bd380001")
        assertEquals(p1.latitude, p2.latitude, 0.0)
        assertEquals(p1.longitude, p2.longitude, 0.0)
        val distMeters = haversineMeters(baseLat, baseLng, p1.latitude, p1.longitude)
        assertTrue("Expected fuzz distance between 450m and 1100m, got $distMeters m", distMeters in 450.0..1100.0)
    }

    @Test
    fun testDef13CompletionCodeExcludedFromCsvCacheAndClientComparison() {
        val req = ServiceRequest(
            id = "req-1",
            clientId = "c-1",
            clientName = "Ana",
            craftsmanId = "p-1",
            craftsmanName = "Carlos",
            craft = "plumber",
            city = "Madrid",
            postalCode = "28001",
            address = "Calle Mayor 1",
            description = "Fuga",
            urgency = "normal",
            estimatedPrice = 60.0,
            status = "accepted",
            completionCode = "9876",
            createdAtMillis = 1000L
        )
        val csv = OfiYaCsvExporter.exportRequestsToCsv(listOf(req))
        assertFalse("CSV header must not contain completion_code", csv.contains("completion_code"))
        assertFalse("CSV row must not leak completion code digits", csv.contains("9876"))

        val cached = OfflineCacheStore.serializeRequests(listOf(req))
        assertFalse("Offline cache must not store plaintext completion_code", cached.contains("completion_code"))
        assertFalse("Offline cache must not store plaintext code digits", cached.contains("9876"))
        val restored = OfflineCacheStore.deserializeRequests(cached)
        assertEquals(1, restored.size)
        assertEquals("", restored[0].completionCode)

        val repo = readRepoFile("app/src/main/java/com/example/data/OfiYaRepository.kt")
        assertFalse("Repository must never compare completion codes client-side", repo.contains("target.completionCode == "))
        assertTrue("Repository must map expired completion code", repo.contains("completion_code_expired"))
        assertTrue("Repository must map locked completion code", repo.contains("completion_code_locked"))

        val dash = readRepoFile("app/src/main/java/com/example/ui/screens/CraftsmanDashboardScreen.kt")
        assertTrue(dash.contains("strings.completionCodeExpiredError"))
        assertTrue(dash.contains("strings.completionCodeLockedError"))
    }
}
