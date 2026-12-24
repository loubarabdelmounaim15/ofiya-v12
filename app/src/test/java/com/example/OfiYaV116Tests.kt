package com.example

import com.example.data.SupabaseOfiYaRepository
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.FrenchStrings
import com.example.localization.SpanishStrings
import com.example.notifications.DeliveryDecision
import com.example.notifications.NotificationCategory
import com.example.notifications.NotificationPolicyEngine
import com.example.notifications.NotificationPreferences
import com.example.notifications.NotificationTemplateHelper
import com.example.notifications.OfiYaNotificationTypes
import com.example.supabase.SupabaseConfig
import com.example.v5.OfiYaV116LandingHelper
import com.example.v5.QrCodeEncoder
import java.io.File
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfiYaV116Tests {

    private fun readRepoFile(relativePath: String): String {
        val candidates = listOf(File(relativePath), File("..", relativePath))
        val file = candidates.firstOrNull { it.exists() }
            ?: throw AssertionError("File not found: $relativePath (cwd=${File(".").absolutePath})")
        return file.readText()
    }

    @Test
    fun testLandingBaseUrlValidationAndNormalization() {
        assertEquals(
            "https://descarga.ofiya.es",
            OfiYaV116LandingHelper.normalizeBaseUrl("  https://descarga.ofiya.es///  ")
        )
        assertTrue(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://descarga.ofiya.es"))
        assertTrue(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://ofiya.app/download/"))

        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl(""))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl(OfiYaV116LandingHelper.DEFAULT_PLACEHOLDER_URL))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://example.com/landing"))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl("ftp://descarga.ofiya.es"))
        assertFalse(OfiYaV116LandingHelper.isValidLandingBaseUrl("https://descarga.ofiya.es/with space"))
    }

    @Test
    fun testLandingTagSlugificationAndEmptyTagOmission() {
        assertEquals("alcazar-de-san-juan", OfiYaV116LandingHelper.slugifyTag("  Alcázar de San Juan  "))
        assertEquals("fontaneria-urgente", OfiYaV116LandingHelper.slugifyTag("Fontanería & Urgente!"))
        assertEquals("", OfiYaV116LandingHelper.slugifyTag("   ---   "))
        assertTrue(OfiYaV116LandingHelper.slugifyTag("a".repeat(80)).length <= 40)

        val cleanUrl = OfiYaV116LandingHelper.buildLandingUrl(
            baseUrl = "https://descarga.ofiya.es/",
            langCode = "ca",
            audience = "craftsman",
            cityTag = "   ",
            tradeTag = "---"
        )
        assertEquals(
            "https://descarga.ofiya.es/index.html?lang=ca&audience=craftsman&utm_source=admin",
            cleanUrl
        )
        assertFalse(cleanUrl.contains("city="))
        assertFalse(cleanUrl.contains("trade="))

        val taggedUrl = OfiYaV116LandingHelper.buildLandingUrl(
            baseUrl = "https://descarga.ofiya.es/",
            langCode = "es",
            audience = "client",
            cityTag = "L'Hospitalet de Llobregat",
            tradeTag = "Electricidad 24h"
        )
        assertEquals(
            "https://descarga.ofiya.es/index.html?lang=es&audience=client&city=l-hospitalet-de-llobregat&trade=electricidad-24h&utm_source=admin",
            taggedUrl
        )
    }

    @Test
    fun testLandingGeneratesEightLocalizedVariantsAndCaptions() {
        val variants = OfiYaV116LandingHelper.generateVariants(
            baseUrl = "https://descarga.ofiya.es",
            cityInput = "Valencia",
            tradeInput = "Fontanero"
        )
        assertEquals(8, variants.size)
        assertEquals(8, variants.map { "${it.langCode}_${it.audience}" }.distinct().size)
        assertEquals(8, variants.map { it.url }.distinct().size)

        variants.forEach { v ->
            assertTrue(v.craftedTitle.contains("Valencia"))
            assertTrue(v.craftedTitle.contains("Fontanero"))
            assertTrue(v.shareMessage.contains(v.url))
            assertTrue(v.qrCaption.contains(v.craftedTitle))
            assertTrue(v.languageChipLabel.isNotBlank())
            assertTrue(v.audienceChipLabel.isNotBlank())
        }
    }

    @Test
    fun testPureKotlinQrCodeEncoderValidityAndFinderPatterns() {
        val shortUrl = "https://descarga.ofiya.es/index.html?lang=es&audience=client&utm_source=admin"
        val longUrl = OfiYaV116LandingHelper.buildLandingUrl(
            baseUrl = "https://descarga.ofiya.es",
            langCode = "fr",
            audience = "craftsman",
            cityTag = "Castellón de la Plana",
            tradeTag = "Climatización y Bomba Calor"
        )
        val matrix = QrCodeEncoder.encode(shortUrl)
        assertTrue(matrix.version in 1..10)
        assertEquals(17 + matrix.version * 4, matrix.size)
        assertEquals(matrix.size * matrix.size, matrix.modules.size)

        // Determinism
        assertEquals(matrix, QrCodeEncoder.encode(shortUrl))
        assertNotEquals(matrix, QrCodeEncoder.encode(longUrl))

        // Verify all 3 finder patterns (outer ring dark, inner center 3x3 dark, 1px border ring light)
        fun assertFinderAt(ox: Int, oy: Int, m: com.example.v5.QrCodeMatrix) {
            for (dy in 0..6) {
                for (dx in 0..6) {
                    val dark = m.get(ox + dx, oy + dy)
                    val shouldBeDark = dx == 0 || dx == 6 || dy == 0 || dy == 6 || (dx in 2..4 && dy in 2..4)
                    assertEquals("Finder module ($ox+$dx,$oy+$dy)", shouldBeDark, dark)
                }
            }
        }
        assertFinderAt(0, 0, matrix)
        assertFinderAt(matrix.size - 7, 0, matrix)
        assertFinderAt(0, matrix.size - 7, matrix)
        // Always-dark module at (8, size - 8)
        assertTrue(matrix.get(8, matrix.size - 8))

        val longMatrix = QrCodeEncoder.encode(longUrl)
        assertTrue(longMatrix.version in 1..10)
        assertFinderAt(0, 0, longMatrix)
        assertFinderAt(longMatrix.size - 7, 0, longMatrix)
        assertFinderAt(0, longMatrix.size - 7, longMatrix)
        assertTrue(longMatrix.get(8, longMatrix.size - 8))
    }

    @Test(expected = IllegalArgumentException::class)
    fun testQrEncoderRejectsOversizedPayloadCleanly() {
        QrCodeEncoder.encode("x".repeat(300))
    }

    @Test
    fun testV116AppConfigMigrationAndSignerPreservation() {
        assertEquals("app_config", SupabaseConfig.Tables.APP_CONFIG)
        val sql = readRepoFile("supabase/migrations/20261224_v1160_app_config.sql")
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.app_config"))
        assertTrue(sql.contains("ENABLE ROW LEVEL SECURITY"))
        assertTrue(sql.contains("DROP POLICY IF EXISTS"))
        assertTrue(sql.contains("public.is_admin()"))
        assertTrue(sql.contains("'landing_base_url'"))
        assertTrue(sql.contains("CONFIGURE_LANDING_URL.invalid"))
        assertTrue(sql.contains("ON CONFLICT (key) DO NOTHING"))

        val gradle = readRepoFile("app/build.gradle.kts")
        assertTrue(gradle.contains("versionCode = 19"))
        assertTrue(gradle.contains("""versionName = "1.17.0""""))
        assertTrue(gradle.contains("""applicationId = "com.aistudio.ofiya.kxmpzq""""))

        val workflow = readRepoFile(".github/workflows/build-apk.yml")
        assertTrue(workflow.contains("50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42"))
        assertTrue(workflow.contains("d8ilnt.apps.googleusercontent.com"))
    }

    @Test
    fun testV116LocalizationParityAcrossAllFourLanguages() {
        listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings).forEach { s ->
            assertTrue(s.langPickerTitle.isNotBlank())
            assertTrue(s.langPickerContinueBtn.isNotBlank())
            assertTrue(s.splashSkipBtn.isNotBlank())
            assertTrue(s.splashTagline.isNotBlank())
            assertTrue(s.guestRequestsTitle.isNotBlank())
            assertTrue(s.guestModeBadge.isNotBlank())
            assertTrue(s.reducedMotionTitle.isNotBlank())
            assertTrue(s.reducedMotionDesc.isNotBlank())
            assertTrue(s.stepPendingLabel.isNotBlank())
            assertTrue(s.stepAcceptedLabel.isNotBlank())
            assertTrue(s.stepInProgressLabel.isNotBlank())
            assertTrue(s.stepCompletedLabel.isNotBlank())
            assertTrue(s.adminTabLandingPages.isNotBlank())
            assertTrue(s.landingBaseUrlLabel.isNotBlank())
            assertTrue(s.landingConfigWarningBanner.isNotBlank())
            assertTrue(s.landingCopyBtn.isNotBlank())
            assertTrue(s.landingWhatsappBtn.isNotBlank())
            assertTrue(s.landingQrBtn.isNotBlank())
            assertTrue(s.releaseNotesV1160.contains("1.16.0"))

            // Owner Additions keys parity
            assertTrue(s.testPushBtn.isNotBlank())
            assertTrue(s.testPushCardTitle.isNotBlank())
            assertTrue(s.notifPrefsTitle.isNotBlank())
            assertTrue(s.notifQuietHoursTitle.isNotBlank())
            assertTrue(s.notifMarketingCapNote.isNotBlank())
            assertTrue(s.fcmSyncGuestPending.isNotBlank())
            assertTrue(s.gmsAvailableLabel.isNotBlank())
            assertTrue(s.gmsMissingFallbackLabel.isNotBlank())
            assertTrue(s.adminTabBookings.isNotBlank())
            assertTrue(s.adminTabMarketing.isNotBlank())
            assertTrue(s.adminTabConfig.isNotBlank())
            assertTrue(s.adminRoleReadOnlyNote.isNotBlank())
            assertTrue(s.adminSubRlsReadOnlyNote.isNotBlank())
            assertTrue(s.adminComposerTitle.isNotBlank())
            assertTrue(s.adminComposerPreparedNotice.isNotBlank())
            assertTrue(s.langPickerSubEs.isNotBlank())
            assertTrue(s.langPickerSubCa.isNotBlank())
            assertTrue(s.langPickerSubEn.isNotBlank())
            assertTrue(s.langPickerSubFr.isNotBlank())
            assertTrue(s.genericUserFallback.isNotBlank())
        }
    }

    @Test
    fun testDeviceTokenUpsertPayloadUsesFcmTokenConflictAndExcludesLegacyTokenColumn() {
        assertEquals("fcm_token", SupabaseOfiYaRepository.DEVICE_TOKENS_CONFLICT_COLUMN)
        assertEquals("send-fcm-push", SupabaseOfiYaRepository.CANONICAL_PUSH_FUNCTION)

        val fullRaw = SupabaseOfiYaRepository.buildDeviceTokenUpsertJson(
            userId = "user-123",
            fcmToken = "fcm_tok_abc123",
            locale = "ca-ES",
            appVersion = "1.16.0",
            deviceModel = "POT-LX1",
            deviceManufacturer = "HUAWEI",
            nowIso = "2026-12-24T12:00:00Z"
        )
        val full = JSONObject(fullRaw)
        assertEquals("user-123", full.getString("user_id"))
        assertEquals("fcm_tok_abc123", full.getString("fcm_token"))
        assertFalse("Legacy 'token' column must NOT be sent", full.has("token"))
        assertEquals("android", full.getString("platform"))
        assertEquals("POT-LX1", full.getString("device_model"))
        assertEquals("HUAWEI", full.getString("device_manufacturer"))
        assertEquals("1.16.0", full.getString("app_version"))
        assertEquals("ca", full.getString("locale"))
        assertTrue(full.getBoolean("is_active"))

        val minimal = JSONObject(
            SupabaseOfiYaRepository.buildMinimalDeviceTokenUpsertJson(
                userId = "user-123",
                fcmToken = "fcm_tok_abc123",
                nowIso = "2026-12-24T12:00:00Z"
            )
        )
        assertEquals("fcm_tok_abc123", minimal.getString("fcm_token"))
        assertFalse(minimal.has("token"))
    }

    @Test
    fun testNotificationPolicyCategoriesCapsQuietHoursAndCraftsmanOnlyGate() {
        // 21 canonical types map cleanly to the 6 channels
        assertEquals(21, OfiYaNotificationTypes.ALL_CANONICAL_TYPES.distinct().size)
        OfiYaNotificationTypes.ALL_CANONICAL_TYPES.forEach { t ->
            val cat = NotificationPolicyEngine.categoryForType(t)
            assertEquals(cat.channelId, NotificationPolicyEngine.channelIdForType(t))
        }
        assertEquals(NotificationCategory.MESSAGES, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.MESSAGE))
        assertEquals(NotificationCategory.BOOKINGS, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.BOOKING_OFFER))
        assertEquals(NotificationCategory.SUBSCRIPTIONS, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING))
        assertEquals(NotificationCategory.SUPPORT, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.DISPUTE))
        assertEquals(NotificationCategory.ALERTS, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.ERROR_ADMIN_ALERT))
        assertEquals(NotificationCategory.MARKETING, NotificationPolicyEngine.categoryForType(OfiYaNotificationTypes.SAVED_SEARCH_MATCH))

        val dayMillis = 1_766_570_400_000L
        val prefs = NotificationPreferences()

        // Global opt-out blocks everything except explicit test notifications
        assertTrue(
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.MESSAGE,
                recipientRole = "client",
                prefs = prefs.copy(globalEnabled = false),
                nowMillis = dayMillis,
                hourOfDay = 14
            ) is DeliveryDecision.Suppress
        )
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.MARKETING,
                recipientRole = "client",
                prefs = prefs.copy(globalEnabled = false),
                nowMillis = dayMillis,
                hourOfDay = 23,
                isTest = true
            )
        )

        // first_100_seats_remaining suppressed for clients, allowed for craftsmen
        assertTrue(
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING,
                recipientRole = "client",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 14
            ) is DeliveryDecision.Suppress
        )
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING,
                recipientRole = "craftsman",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 14
            )
        )

        // Marketing weekly cap <= 2
        val twoRecent = listOf(dayMillis - 3_600_000L, dayMillis - 86_400_000L)
        assertTrue(
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.LAUNCH_COUNTDOWN,
                recipientRole = "client",
                prefs = prefs.copy(marketingSentTimestampsMs = twoRecent),
                nowMillis = dayMillis,
                hourOfDay = 12
            ) is DeliveryDecision.Suppress
        )
        // Older timestamps (>7 days) do not block
        val expiredTs = listOf(dayMillis - 9L * 24 * 60 * 60 * 1000L, dayMillis - 10L * 24 * 60 * 60 * 1000L)
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.LAUNCH_COUNTDOWN,
                recipientRole = "client",
                prefs = prefs.copy(marketingSentTimestampsMs = expiredTs),
                nowMillis = dayMillis,
                hourOfDay = 12
            )
        )

        // Quiet hours 22:00-08:00 defers marketing/review/update but exempts urgent booking/chat/admin error alerts
        assertTrue(
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.PRICE_DROP_OFFER,
                recipientRole = "client",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 23
            ) is DeliveryDecision.DeferQuietHours
        )
        assertTrue(
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.REVIEW,
                recipientRole = "craftsman",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 3
            ) is DeliveryDecision.DeferQuietHours
        )
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.MESSAGE,
                recipientRole = "client",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 23
            )
        )
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.BOOKING_REQUEST,
                recipientRole = "craftsman",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 2
            )
        )
        assertEquals(
            DeliveryDecision.Deliver,
            NotificationPolicyEngine.evaluateDelivery(
                type = OfiYaNotificationTypes.ERROR_ADMIN_ALERT,
                recipientRole = "admin",
                prefs = prefs,
                nowMillis = dayMillis,
                hourOfDay = 1
            )
        )
    }

    @Test
    fun testNotificationTemplatesAndDeepLinkDestinations() {
        listOf("es", "ca", "en", "fr").forEach { lang ->
            assertTrue(NotificationTemplateHelper.testNotificationTitle(lang).isNotBlank())
            assertTrue(NotificationTemplateHelper.testNotificationBody(lang).isNotBlank())
            assertTrue(NotificationTemplateHelper.supportTeamAuthorName(lang).isNotBlank())
            val created = NotificationTemplateHelper.bookingCreatedNotification(lang, "Ana", "Fuga", "Madrid")
            assertTrue(created.first.isNotBlank() && created.second.contains("Ana"))
        }

        assertEquals(
            "chat",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.MESSAGE, "client", requestId = "r1").routeKey
        )
        assertEquals(
            3,
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.BOOKING_ACCEPTED, "craftsman", requestId = "r1").tabIndex
        )
        assertEquals(
            "subscription",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING, "craftsman").routeKey
        )
        assertEquals(
            "admin",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.ERROR_ADMIN_ALERT, "admin").routeKey
        )
        assertEquals(
            "notifications",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.ERROR_ADMIN_ALERT, "client").routeKey
        )
        assertEquals(
            "search",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.SAVED_SEARCH_MATCH, "client", searchQuery = "fontanero").routeKey
        )
        assertEquals(
            "update",
            NotificationTemplateHelper.resolveDestination(OfiYaNotificationTypes.UPDATE_AVAILABLE, "client").routeKey
        )
    }

    @Test
    fun testPreparedV1160NotificationsAdminSqlAndCanonicalEdgeFunction() {
        val sql = readRepoFile("supabase/migrations/20261224_v1160_notifications_admin.sql")
        assertTrue(sql.contains("ALTER TABLE IF EXISTS public.profiles"))
        assertTrue(sql.contains("notifications_opt_out"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.device_tokens"))
        assertTrue(sql.contains("device_tokens_fcm_token_key"))
        assertTrue(sql.contains("ENABLE ROW LEVEL SECURITY"))
        assertTrue(sql.contains("auth.uid() = user_id"))
        assertTrue(sql.contains("ALTER TABLE IF EXISTS public.notifications"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.push_campaigns"))
        assertTrue(sql.contains("title_es"))
        assertTrue(sql.contains("target_city"))
        assertTrue(sql.contains("deep_link"))
        assertTrue(sql.contains("CREATE TABLE IF NOT EXISTS public.admin_audit_logs"))
        assertFalse(sql.contains("DELETE FROM auth.users", ignoreCase = true))

        val fn = readRepoFile("supabase/functions/send-fcm-push/index.ts")
        assertTrue(fn.contains("FCM_SERVICE_ACCOUNT_JSON"))
        assertTrue(fn.contains("first_100_seats_remaining"))
        assertTrue(fn.contains("ofiya_channel_marketing"))
        assertTrue(fn.contains("VISIBILITY_PRIVATE") || fn.contains("\"PRIVATE\""))
        assertTrue(fn.contains("res.status === 404 || res.status === 410"))
        assertTrue(fn.contains("is_active: false"))
        assertFalse(fn.contains("\"private_key\""))
    }
}
