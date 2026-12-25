package com.example

import com.example.auth.GoogleAuthHelper
import com.example.data.EuCountries
import com.example.data.OfflineCacheStore
import com.example.data.SpainData
import com.example.data.SpainData.RegistrationValidationError
import com.example.data.SupabaseOfiYaRepository
import com.example.data.TradeCatalog
import com.example.localization.AppLanguage
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.FrenchStrings
import com.example.localization.SpanishStrings
import com.example.localization.TranslationStrings
import com.example.localization.resolveAppLanguage
import com.example.model.ChatMessage
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.MessageSendStatus
import com.example.model.ModerationReport
import com.example.model.SavedSearch
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.SupportTicketReply
import com.example.model.UserAccount
import com.example.notifications.FcmTokenState
import com.example.notifications.NotificationCenter
import com.example.supabase.SupabaseConfig
import com.example.ui.components.CustomTradeGlyphMapper
import com.example.ui.components.TradeIconsRegistry
import com.example.ui.screens.CraftsmanSortOption
import com.example.ui.screens.computeCraftsmanRelevanceScore
import com.example.ui.screens.sortCraftsmen
import com.example.update.RemoteConfigUpdateKeys
import com.example.update.UpdateManager
import com.example.v5.AdminAnalyticsAggregator
import com.example.v5.ChatAttachmentHelper
import com.example.v5.CrashGuard
import com.example.v5.ErrorReporter
import com.example.v5.MapClusterHelper
import com.example.v5.OfiYaCsvExporter
import com.example.v5.OfiYaPdfGenerator
import com.example.v5.OfiYaPrivacyExporter
import com.example.v5.OfiYaV5Features
import com.example.v5.SupportTicketHelper
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testApkVersionBump() {
        assertEquals(21, BuildConfig.VERSION_CODE)
        assertEquals("1.19.0", BuildConfig.VERSION_NAME)
        assertEquals("com.aistudio.ofiya.kxmpzq", BuildConfig.APPLICATION_ID)
    }

    @Test
    fun testSpainCitiesDirectory() {
        assertTrue("Spain cities should cover >= 40 cities", SpainData.SPANISH_CITIES.size >= 40)

        val madrid = SpainData.SPANISH_CITIES.firstOrNull { it.name == "Madrid" }
        assertNotNull(madrid)
        assertTrue(madrid?.postalCodePrefix?.startsWith("28") == true)

        val barcelona = SpainData.SPANISH_CITIES.firstOrNull { it.name == "Barcelona" }
        assertNotNull(barcelona)

        // Distance between Madrid and Barcelona should be around 500km
        val distance = SpainData.calculateDistanceKm(
            madrid!!.latitude, madrid.longitude,
            barcelona!!.latitude, barcelona.longitude
        )
        assertTrue(distance in 480.0..530.0)
    }

    @Test
    fun testSpanishPostalCodeValidation() {
        assertTrue(SpainData.isValidSpanishPostalCode("28001"))
        assertTrue(SpainData.isValidSpanishPostalCode("08001"))
        assertTrue(SpainData.isValidSpanishPostalCode("46001"))
        assertTrue(SpainData.isValidSpanishPostalCode("52001"))
        assertFalse(SpainData.isValidSpanishPostalCode("00001"))
        assertFalse(SpainData.isValidSpanishPostalCode("53000"))
        assertFalse(SpainData.isValidSpanishPostalCode("2800"))
        assertFalse(SpainData.isValidSpanishPostalCode("ABCDE"))
    }

    @Test
    fun testCraftTypeFromId() {
        assertEquals(CraftType.PLUMBER, CraftType.fromId("plumber"))
        assertEquals(CraftType.ELECTRICIAN, CraftType.fromId("electrician"))
        assertEquals(CraftType.LOCKSMITH, CraftType.fromId("locksmith"))
    }

    @Test
    fun testSupabaseConfigDefaultsAndFallback() {
        assertEquals("knmbcwufwrbholirzlxa", SupabaseConfig.PROJECT_REF)
        assertEquals("https://knmbcwufwrbholirzlxa.supabase.co", SupabaseConfig.SUPABASE_URL)
        assertEquals("profiles", SupabaseConfig.Tables.PROFILES)
        assertEquals("service_requests", SupabaseConfig.Tables.SERVICE_REQUESTS)
        assertEquals("app_versions", SupabaseConfig.Tables.APP_VERSIONS)

        assertTrue("SupabaseConfig must be configured by default", SupabaseConfig.isConfigured)
        assertEquals(
            "sb_publishable_sdDPzUr17IYQOle_soJJ6g_5Wg3W1xp",
            SupabaseConfig.SUPABASE_ANON_KEY
        )
        assertEquals(
            SupabaseConfig.DEFAULT_PUBLISHABLE_KEY,
            SupabaseConfig.resolveAnonKey("YOUR_SUPABASE_ANON_KEY")
        )
        assertEquals(
            SupabaseConfig.DEFAULT_PUBLISHABLE_KEY,
            SupabaseConfig.resolveAnonKey("")
        )
        assertEquals(
            "custom_secret_override_key",
            SupabaseConfig.resolveAnonKey("custom_secret_override_key")
        )
    }

    @Test
    fun testSupabaseClientHeadersWithPublishableKey() {
        val client = com.example.supabase.SupabaseClient()
        val anonKey = "sb_publishable_sdDPzUr17IYQOle_soJJ6g_5Wg3W1xp"

        val publicHeaders = client.buildPostgrestHeaders(anonKey, jwtToken = null, requireAuth = false)
        assertEquals(anonKey, publicHeaders["apikey"])
        assertFalse(
            "Publishable key must not be sent as Authorization Bearer JWT",
            publicHeaders.containsKey("Authorization")
        )

        val authHeaders = client.buildPostgrestHeaders(anonKey, jwtToken = "header.payload.sig", requireAuth = true)
        assertEquals(anonKey, authHeaders["apikey"])
        assertEquals("Bearer header.payload.sig", authHeaders["Authorization"])
    }

    @Test
    fun testSubscriptionAccessEnforcement() {
        val now = 1_700_000_000_000L
        val oneDay = 86_400_000L

        val activeTrial = Craftsman(
            id = "pro-1",
            hasActiveSubscription = true,
            subscriptionStatus = "trial",
            trialEndsAtMillis = now + 5 * oneDay
        )
        assertTrue(activeTrial.isProAccessAllowed(now))

        val expiredTrial = Craftsman(
            id = "pro-2",
            hasActiveSubscription = true,
            subscriptionStatus = "trial",
            trialEndsAtMillis = now - 1_000L
        )
        assertFalse(expiredTrial.isProAccessAllowed(now))

        val paidActive = Craftsman(
            id = "pro-3",
            hasActiveSubscription = true,
            subscriptionStatus = "active"
        )
        assertTrue(paidActive.isProAccessAllowed(now))

        val cancelled = Craftsman(
            id = "pro-4",
            hasActiveSubscription = false,
            subscriptionStatus = "cancelled",
            trialEndsAtMillis = now + 5 * oneDay
        )
        assertFalse(cancelled.isProAccessAllowed(now))

        val expired = Craftsman(
            id = "pro-5",
            hasActiveSubscription = false,
            subscriptionStatus = "expired"
        )
        assertFalse(expired.isProAccessAllowed(now))
    }

    @Test
    fun testServiceRequestCompletionCodeField() {
        val req = ServiceRequest(
            id = "req-uuid-1",
            clientId = "client-uuid-1",
            craftsmanId = "craftsman-uuid-1",
            completionCode = "4821"
        )
        assertEquals("4821", req.completionCode)
    }

    @Test
    fun testUpdateManagerCandidateAndMerging() {
        assertNull(
            UpdateManager.buildUpdateCandidate(
                currentVersionCode = 2,
                remoteVersionCode = 2,
                remoteVersionName = "2.0",
                downloadUrl = "https://example.com/ofiya.apk",
                releaseNotesEs = "Notas",
                releaseNotesCa = "Notes",
                releaseNotesEn = "Notes",
                isMandatory = false
            )
        )
        assertNull(
            UpdateManager.buildUpdateCandidate(
                currentVersionCode = 2,
                remoteVersionCode = 3,
                remoteVersionName = "2.1",
                downloadUrl = "",
                releaseNotesEs = "Notas",
                releaseNotesCa = "Notes",
                releaseNotesEn = "Notes",
                isMandatory = false
            )
        )

        val rc = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 2,
            remoteVersionCode = 4,
            remoteVersionName = "2.2",
            downloadUrl = "https://example.com/ofiya-2.2.apk",
            releaseNotesEs = "Novedades 2.2",
            releaseNotesCa = "Novetats 2.2",
            releaseNotesEn = "Release 2.2",
            isMandatory = true
        )
        val sb = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 2,
            remoteVersionCode = 3,
            remoteVersionName = "2.1",
            downloadUrl = "https://example.com/ofiya-2.1.apk",
            releaseNotesEs = "Novedades 2.1",
            releaseNotesCa = "Novetats 2.1",
            releaseNotesEn = "Release 2.1",
            isMandatory = false
        )

        val appUpdates = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 2,
            remoteVersionCode = 5,
            remoteVersionName = "2.3",
            downloadUrl = "https://example.com/ofiya-2.3.apk",
            releaseNotesEs = "Novedades 2.3",
            releaseNotesCa = "Novetats 2.3",
            releaseNotesEn = "Release 2.3",
            isMandatory = false
        )

        val bestTwo = UpdateManager.pickBestUpdateCandidate(2, rc, sb)
        assertNotNull(bestTwo)
        assertEquals(4, bestTwo?.versionCode)
        assertEquals("2.2", bestTwo?.versionName)
        assertTrue(bestTwo?.isMandatory == true)

        val bestThree = UpdateManager.pickBestUpdateCandidate(2, rc, sb, appUpdates)
        assertNotNull(bestThree)
        assertEquals(5, bestThree?.versionCode)
        assertEquals("2.3", bestThree?.versionName)

        // Verify expected Remote Config key constants & reference aliases remain stable
        assertEquals("ofiya_latest_version_code", RemoteConfigUpdateKeys.LATEST_VERSION_CODE)
        assertEquals("ofiya_apk_download_url", RemoteConfigUpdateKeys.APK_DOWNLOAD_URL)
        assertEquals("latest_version_code", RemoteConfigUpdateKeys.ALIAS_LATEST_VERSION_CODE)
        assertEquals("apk_url", RemoteConfigUpdateKeys.ALIAS_APK_URL)
        assertEquals("force_update", RemoteConfigUpdateKeys.ALIAS_FORCE_UPDATE)
        assertEquals("release_notes", RemoteConfigUpdateKeys.ALIAS_RELEASE_NOTES)

        // Verify APK ZIP/PK magic byte validation helper
        val validApk = File.createTempFile("ofiya-valid", ".apk")
        val invalidApk = File.createTempFile("ofiya-invalid", ".apk")
        try {
            val validBytes = ByteArray(2048).also {
                it[0] = 0x50
                it[1] = 0x4B
                it[2] = 0x03
                it[3] = 0x04
            }
            validApk.writeBytes(validBytes)
            assertTrue(UpdateManager.verifyApkMagicBytes(validApk))

            invalidApk.writeBytes("<html>404 Not Found</html>".toByteArray())
            assertFalse(UpdateManager.verifyApkMagicBytes(invalidApk))
        } finally {
            validApk.delete()
            invalidApk.delete()
        }
    }

    @Test
    fun testMessengerConversationsUnreadAndOrdering() {
        val clientUid = "client-1"
        val messages = listOf(
            ChatMessage(
                id = "m1",
                requestId = "req-1",
                senderId = "pro-1",
                receiverId = clientUid,
                senderName = "Juan Fontanero",
                text = "Buenos días, llego a las 10:00",
                timestampMillis = 1000L,
                isRead = false,
                sendStatus = MessageSendStatus.SENT
            ),
            ChatMessage(
                id = "m2",
                requestId = "req-1",
                senderId = "pro-1",
                receiverId = clientUid,
                senderName = "Juan Fontanero",
                text = "Estoy en camino",
                timestampMillis = 2000L,
                isRead = false,
                sendStatus = MessageSendStatus.SENT
            ),
            ChatMessage(
                id = "m3",
                requestId = "req-2",
                senderId = clientUid,
                receiverId = "pro-2",
                senderName = "Cliente",
                text = "Gracias por el arreglo",
                timestampMillis = 5000L,
                isRead = false,
                sendStatus = MessageSendStatus.SENT
            )
        )
        val requests = listOf(
            ServiceRequest(
                id = "req-1",
                clientId = clientUid,
                craftsmanId = "pro-1",
                craftsmanName = "Juan Fontanero",
                craft = "plumber",
                title = "Fuga grifo",
                createdAtMillis = 900L
            ),
            ServiceRequest(
                id = "req-2",
                clientId = clientUid,
                craftsmanId = "pro-2",
                craftsmanName = "Ana Electricista",
                craft = "electrician",
                title = "Cuadro eléctrico",
                createdAtMillis = 800L
            )
        )

        val conversations = SupabaseOfiYaRepository.buildConversationsList(
            currentUserId = clientUid,
            messages = messages,
            requests = requests,
            craftsmen = emptyList()
        )

        assertEquals(2, conversations.size)
        // Newest message (req-2 at 5000ms) appears first
        assertEquals("req-2", conversations[0].requestId)
        assertEquals(0, conversations[0].unreadCount)
        assertEquals("Ana Electricista", conversations[0].peerName)

        // req-1 has 2 unread incoming messages
        assertEquals("req-1", conversations[1].requestId)
        assertEquals(2, conversations[1].unreadCount)
        assertEquals("Estoy en camino", conversations[1].lastMessage)
    }

    @Test
    fun testTranslationStringsCompletenessAcrossLanguages() {
        val implementations: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        assertEquals(AppLanguage.ES, AppLanguage.entries.first())
        implementations.forEach { strings ->
            assertTrue(strings.conversationsTitle.isNotBlank())
            assertTrue(strings.loadOlderMessagesBtn.isNotBlank())
            assertTrue(strings.retrySendBtn.isNotBlank())
            assertTrue(strings.errorGoogleNoAccount.isNotBlank())
            assertTrue(strings.errorGoogleClientIdMissing.isNotBlank())
            assertTrue(strings.errorGoogleProviderDisabled.isNotBlank())
            assertTrue(strings.checkUpdatesTitle.isNotBlank())
            assertTrue(strings.openInstallSettingsBtn.isNotBlank())
            assertTrue(strings.openSystemNotificationSettingsBtn.isNotBlank())
            assertTrue(strings.downloadingUpdateProgress.isNotBlank())
            assertTrue(strings.errorInvalidEmail.isNotBlank())
            assertTrue(strings.sortByLabel.isNotBlank())
            assertTrue(strings.sortRecommended.isNotBlank())
            assertTrue(strings.sortTopRated.isNotBlank())
            assertTrue(strings.sortLowestPrice.isNotBlank())
            assertTrue(strings.sortNearest.isNotBlank())
            assertTrue(strings.mapPermissionDeniedHint.isNotBlank())
            assertTrue(strings.mapLoadingError.isNotBlank())
            assertTrue(strings.emptyMapCraftsmen.isNotBlank())
            assertTrue(strings.readReceiptRead.isNotBlank())
            assertTrue(strings.readReceiptSent.isNotBlank())
            assertTrue(strings.signatureMismatchHint.isNotBlank())
            assertTrue(strings.apkIntegrityError.isNotBlank())
            assertTrue(strings.tradesDirectoryTitle.isNotBlank())
            assertTrue(strings.tradesSearchPlaceholder.isNotBlank())
            assertTrue(strings.viewAllTradesBtn.isNotBlank())
            assertTrue(strings.customerToolsTitle.isNotBlank())
            assertTrue(strings.savedSearchesTab.isNotBlank())
            assertTrue(strings.maintenanceTab.isNotBlank())
            assertTrue(strings.successStoriesTab.isNotBlank())
            assertTrue(strings.privacyRequestsTab.isNotBlank())
            assertTrue(strings.proToolsHubTitle.isNotBlank())
            assertTrue(strings.jobDiaryTab.isNotBlank())
            assertTrue(strings.quoteTemplatesTab.isNotBlank())
            assertTrue(strings.referralsTab.isNotBlank())
            assertTrue(strings.seasonalCampaignsTab.isNotBlank())
            assertTrue(strings.verifyIdentityTab.isNotBlank())
            assertTrue(strings.pdfExportTab.isNotBlank())
            assertTrue(strings.adminQueuesTitle.isNotBlank())
            assertTrue(strings.disputesQueueTab.isNotBlank())
            assertTrue(strings.pushCampaignsTab.isNotBlank())
            assertTrue(strings.partnersTab.isNotBlank())
            assertTrue(strings.auditLogsTab.isNotBlank())
            assertTrue(strings.dueDateLabel.isNotBlank())
            assertTrue(strings.privacyTypeExport.isNotBlank())
            assertTrue(strings.privacyTypeDelete.isNotBlank())
            assertTrue(strings.privacyTypeRectify.isNotBlank())
            assertTrue(strings.hoursLabel.isNotBlank())
            assertTrue(strings.materialEurLabel.isNotBlank())
            assertTrue(strings.codePrefixLabel.isNotBlank())
            assertTrue(strings.promoPrefixLabel.isNotBlank())
            assertTrue(strings.vatIncludedLabel.isNotBlank())
            assertTrue(strings.exportPdfShortBtn.isNotBlank())
            assertTrue(strings.audienceAllLabel.isNotBlank())
            assertTrue(strings.audienceClientsLabel.isNotBlank())
            assertTrue(strings.audienceCraftsmenLabel.isNotBlank())
            assertTrue(strings.markSentBtn.isNotBlank())
            assertTrue(strings.statusApprovedLabel.isNotBlank())
            assertTrue(strings.statusRejectedLabel.isNotBlank())
            assertTrue(strings.statusPendingLabel.isNotBlank())
            assertTrue(strings.statusResolvedLabel.isNotBlank())
            assertTrue(strings.statusDraftLabel.isNotBlank())
            assertTrue(strings.statusSentLabel.isNotBlank())
            assertTrue(strings.errorInvalidDocTypeMismatch.isNotBlank())
            assertTrue(strings.errorInvalidIban.isNotBlank())
            assertTrue(strings.errorInvalidPostalCode.isNotBlank())
            assertTrue(strings.errorSaveFailed.isNotBlank())
            assertTrue(strings.profileNotFoundLabel.isNotBlank())
            assertTrue(strings.emptyUsersLabel.isNotBlank())
            assertTrue(strings.emptyReportsLabel.isNotBlank())
            assertTrue(strings.euCountriesLabel.isNotBlank())
            assertTrue(strings.catalogTradesLabel.isNotBlank())
            assertTrue(strings.coreCategoriesLabel.isNotBlank())
            assertTrue(strings.releaseNotesV160.contains("1.6.0"))
            assertTrue(strings.ratingStarSingular.isNotBlank())
            assertTrue(strings.ratingStarPlural.isNotBlank())
            assertTrue(strings.dateOptionToday.isNotBlank())
            assertTrue(strings.dateOptionTomorrow.isNotBlank())
            assertTrue(strings.dateOptionSoon.isNotBlank())
            assertTrue(strings.dateOptionWeekend.isNotBlank())
            assertTrue(strings.offerExpiredLabel.isNotBlank())
            assertTrue(strings.offerExpiresInPrefix.isNotBlank())
            assertTrue(strings.workTimerTitle.isNotBlank())
            assertTrue(strings.liveEstimateLabel.isNotBlank())
            assertTrue(strings.timerStartLabel.isNotBlank())
            assertTrue(strings.timerPauseLabel.isNotBlank())
            assertTrue(strings.timerResetLabel.isNotBlank())
            assertTrue(strings.taxIdCheckTitle.isNotBlank())
            assertTrue(strings.taxIdValidFormat.isNotBlank())
            assertTrue(strings.taxIdInvalidFormat.isNotBlank())
            assertTrue(strings.csvExportTitle.isNotBlank())
            assertTrue(strings.csvExportSubtitleSuffix.isNotBlank())
            assertTrue(strings.csvExportButtonLabel.isNotBlank())
            assertTrue(strings.csvExportEmptyMsg.isNotBlank())
            assertTrue(strings.inviteEmailLabel.isNotBlank())
            assertTrue(strings.referralCodeInputLabel.isNotBlank())
            assertTrue(strings.createReferralBtn.isNotBlank())
            assertTrue(strings.markCompletedLabel.isNotBlank())
            assertTrue(strings.deleteActionLabel.isNotBlank())
            assertTrue(strings.partnerActiveLabel.isNotBlank())
            assertTrue(strings.partnerInactiveLabel.isNotBlank())
            assertTrue(strings.releaseNotesV170.contains("1.7.0"))
            assertTrue(strings.retryDownloadBtn.isNotBlank())
            assertTrue(strings.verifyIdentityBannerTitle.isNotBlank())
            assertTrue(strings.verifyIdentityBannerDesc.isNotBlank())
            assertTrue(strings.verifyNowBtn.isNotBlank())
            assertTrue(strings.reviewSubmittedBadge.isNotBlank())
            assertTrue(strings.shareQuotePdfBtn.isNotBlank())
            assertTrue(strings.relevanceSortNote.isNotBlank())
            assertTrue(strings.gdprDeleteAccountBtn.isNotBlank())
            assertTrue(strings.gdprDeleteConfirmTitle.isNotBlank())
            assertTrue(strings.gdprDeleteConfirmDesc.isNotBlank())
            assertTrue(strings.gdprDeleteSubmittedMsg.isNotBlank())
            assertTrue(strings.autoDetectedDocLabel.isNotBlank())
            assertTrue(strings.releaseNotesV180.contains("1.8.0"))
        }
        assertTrue(SpanishStrings.faqA4.contains("francés", ignoreCase = true))
        assertTrue(EnglishStrings.faqA4.contains("French", ignoreCase = true))
        assertTrue(CatalanStrings.faqA4.contains("francès", ignoreCase = true))
        assertFalse(
            "French IBAN placeholder must not contain sample account digits",
            FrenchStrings.ibanPlaceholder.any { it.isDigit() }
        )
    }

    @Test
    fun testSortCraftsmenOptions() {
        val madrid = SpainData.SPANISH_CITIES.first { it.name == "Madrid" }
        val pros = listOf(
            Craftsman(
                id = "c-unverified-cheap-far",
                name = "Carlos",
                city = "Barcelona",
                latitude = 41.3874,
                longitude = 2.1686,
                verified = false,
                rating = 4.2,
                pricePerHour = 25.0
            ),
            Craftsman(
                id = "c-verified-mid-near",
                name = "Lucía",
                city = "Madrid",
                latitude = 40.4168,
                longitude = -3.7038,
                verified = true,
                rating = 4.7,
                pricePerHour = 45.0
            ),
            Craftsman(
                id = "c-unverified-top-mid",
                name = "Mateo",
                city = "Valencia",
                latitude = 39.4699,
                longitude = -0.3763,
                verified = false,
                rating = 4.9,
                pricePerHour = 60.0
            )
        )

        val recommended = sortCraftsmen(pros, CraftsmanSortOption.RECOMMENDED, madrid)
        assertEquals("c-verified-mid-near", recommended.first().id)

        val topRated = sortCraftsmen(pros, CraftsmanSortOption.TOP_RATED, madrid)
        assertEquals("c-unverified-top-mid", topRated.first().id)

        val lowestPrice = sortCraftsmen(pros, CraftsmanSortOption.LOWEST_PRICE, madrid)
        assertEquals("c-unverified-cheap-far", lowestPrice.first().id)

        val nearest = sortCraftsmen(pros, CraftsmanSortOption.NEAREST, madrid)
        assertEquals("c-verified-mid-near", nearest.first().id)
        assertEquals("c-unverified-top-mid", nearest[1].id)
        assertEquals("c-unverified-cheap-far", nearest[2].id)
    }

    @Test
    fun testGoogleServicesJsonPresentAndMatchesApp() {
        val file = listOf(File("google-services.json"), File("app/google-services.json"))
            .firstOrNull { it.exists() }
        assertNotNull("app/google-services.json must be present in project checkout", file)
        val raw = file!!.readText(Charsets.UTF_8)
        assertTrue(raw.contains("\"project_id\": \"ofiya-48d4e\""))
        assertTrue(raw.contains("\"package_name\": \"com.aistudio.ofiya.kxmpzq\""))
        assertTrue(raw.contains("\"mobilesdk_app_id\": \"1:737874273671:android:6af7e9c2b8593818339f22\""))
        assertTrue(raw.contains("\"project_number\": \"737874273671\""))
    }

    @Test
    fun testV5SpanishTaxIdAndEuValidation() {
        assertTrue(OfiYaV5Features.validateSpanishTaxId("12345678Z").isValid)
        assertFalse(OfiYaV5Features.validateSpanishTaxId("12345678A").isValid)
        assertTrue(OfiYaV5Features.validateSpanishTaxId("X1234567L").isValid)
        assertTrue(OfiYaV5Features.validateSpanishTaxId("A58818501").isValid)
        assertFalse(OfiYaV5Features.validateSpanishTaxId("INVALID").isValid)
        assertTrue(OfiYaV5Features.validateEuTaxId("12345678901234", "FR").isValid)
        assertFalse(OfiYaV5Features.validateEuTaxId("12", "FR").isValid)
    }

    @Test
    fun testV5WorkTimerOfferExpiryAndCashCode() {
        var timer = OfiYaV5Features.WorkTimerState()
        timer = timer.start(1_000L)
        assertEquals(3_600_000L, timer.elapsedMillis(3_601_000L))
        assertEquals("01:00:00", OfiYaV5Features.formatDurationHms(timer.elapsedMillis(3_601_000L)))
        assertEquals(40.0, timer.billableEstimateEur(40.0, 3_601_000L), 0.01)
        timer = timer.pause(1_801_000L)
        assertFalse(timer.isRunning)
        assertEquals(1_800_000L, timer.elapsedMillis(9_999_000L))
        assertEquals(0L, timer.reset().elapsedMillis(9_999_000L))

        val active = OfiYaV5Features.computeOfferExpiry(0L, 1_000L * 60L * 60L * 10L)
        assertFalse(active.isExpired)
        assertEquals("38h 00m", active.formatted)
        val expired = OfiYaV5Features.computeOfferExpiry(0L, 1_000L * 60L * 60L * 49L)
        assertTrue(expired.isExpired)

        assertTrue(OfiYaV5Features.verifyCashConfirmationCode("4821", "4821"))
        assertFalse(OfiYaV5Features.verifyCashConfirmationCode("4821", "0000"))
    }

    @Test
    fun testV5CsvExporterAndCatalogAndEuCountries() {
        assertTrue(EuCountries.ALL.size >= 7)
        assertEquals("FR", EuCountries.byCode("fr").code)
        assertTrue(TradeCatalog.search("fuga", "es").any { it.id == "plumber" })
        assertTrue(TradeCatalog.search("solaire", "fr").any { it.id == "solar_installer" })
        assertEquals("admin_audit_logs", SupabaseConfig.Tables.ADMIN_AUDIT_LOGS)
        assertEquals("verification_submissions", SupabaseConfig.Tables.VERIFICATION_SUBMISSIONS)

        val csv = OfiYaCsvExporter.exportRequestsToCsv(
            listOf(
                ServiceRequest(
                    id = "req-1",
                    status = "completed",
                    craft = "plumber",
                    city = "Madrid, Centro",
                    postalCode = "28001",
                    clientName = "Ana \"A.\"",
                    craftsmanName = "Juan",
                    urgency = "normal",
                    estimatedPrice = 75.5,
                    completionCode = "4821",
                    createdAtMillis = 1_700_000_000_000L
                )
            )
        )
        assertTrue(csv.contains("\"Madrid, Centro\""))
        assertTrue(csv.contains("\"Ana \"\"A.\"\"\""))
        assertTrue(csv.contains("75.50"))
    }

    @Test
    fun testFull300TradeCatalogCountUniquenessAndMultilingualSearch() {
        assertEquals(300, TradeCatalog.ALL_300.size)
        assertEquals(300, TradeCatalog.ALL_300.map { it.id }.distinct().size)
        assertTrue(TradeCatalog.CATEGORIES.isNotEmpty())
        TradeCatalog.ALL_300.forEach { entry ->
            assertTrue("ES name blank for ${entry.id}", entry.nameEs.isNotBlank())
            assertTrue("EN name blank for ${entry.id}", entry.nameEn.isNotBlank())
            assertTrue("FR name blank for ${entry.id}", entry.nameFr.isNotBlank())
            assertTrue("CA name blank for ${entry.id}", entry.nameCa.isNotBlank())
        }
        assertTrue(TradeCatalog.search("fuga", "es").any { it.id == "plumber" })
        assertTrue(TradeCatalog.search("solaire", "fr").any { it.id == "solar_installer" })
    }

    @Test
    fun testAuthEmailValidation() {
        assertTrue(com.example.auth.AuthManager.isValidEmail("usuario@ofiya.es"))
        assertTrue(com.example.auth.AuthManager.isValidEmail("  nombre.apellido+tag@sub.dominio.com "))
        assertFalse(com.example.auth.AuthManager.isValidEmail(""))
        assertFalse(com.example.auth.AuthManager.isValidEmail("sin-arroba.com"))
        assertFalse(com.example.auth.AuthManager.isValidEmail("usuario@"))
        assertFalse(com.example.auth.AuthManager.isValidEmail("@ofiya.es"))
        assertFalse(com.example.auth.AuthManager.isValidEmail("usuario@dominio"))
    }

    @Test
    fun testNotificationDedupDeterministicIdAndBadConfigDetection() {
        val key = "fcm:test-msg-unique-1"
        assertFalse(com.example.notifications.NotificationCenter.shouldSuppressDuplicate(key, nowMs = 1_000L))
        assertTrue(com.example.notifications.NotificationCenter.shouldSuppressDuplicate(key, nowMs = 5_000L))
        assertFalse(com.example.notifications.NotificationCenter.shouldSuppressDuplicate(key, nowMs = 15_000L))

        val id1 = com.example.notifications.NotificationCenter.notificationIdFor("message", "req-42", "Hola", "Texto")
        val id2 = com.example.notifications.NotificationCenter.notificationIdFor("message", "req-42", "Otro", "Texto 2")
        val id3 = com.example.notifications.NotificationCenter.notificationIdFor("message", "req-99", "Hola", "Texto")
        assertEquals(id1, id2)
        assertTrue(id1 > 0 && id1 != id3)

        assertTrue(com.example.notifications.NotificationCenter.isBadConfigMessage("HTTP 403 FIS_AUTH_ERROR"))
        assertTrue(com.example.notifications.NotificationCenter.isBadConfigMessage("Firebase Installations BAD_CONFIG"))
        assertFalse(com.example.notifications.NotificationCenter.isBadConfigMessage("Socket timeout"))
    }

    @Test
    fun testMessagesAndNotificationsSchemaFallbackParsing() {
        val msgJson = """
            [
              {
                "id": "m-alt",
                "request_id": null,
                "job_request_id": "req-alt-1",
                "sender_id": "u1",
                "receiver_id": "u2",
                "sender_name": "Carlos",
                "text": null,
                "body": "Hola desde columna body",
                "is_read": null,
                "read": true,
                "created_at": "2026-12-01T10:15:00Z"
              }
            ]
        """.trimIndent()
        val parsedMsgs = SupabaseOfiYaRepository.parseMessagesJsonInternal(msgJson, "")
        assertEquals(1, parsedMsgs.size)
        assertEquals("req-alt-1", parsedMsgs[0].requestId)
        assertEquals("Hola desde columna body", parsedMsgs[0].text)
        assertTrue(parsedMsgs[0].isRead)

        val notifJson = """
            [
              {
                "id": "n-alt",
                "user_id": "u2",
                "title": "Aviso",
                "body": null,
                "message": "Texto desde columna message",
                "type": "message",
                "request_id": null,
                "job_request_id": "req-alt-1",
                "read": null,
                "is_read": true,
                "created_at": "2026-12-01T10:16:00Z"
              }
            ]
        """.trimIndent()
        val parsedNotifs = SupabaseOfiYaRepository.parseNotificationsJsonInternal(notifJson)
        assertEquals(1, parsedNotifs.size)
        assertEquals("Texto desde columna message", parsedNotifs[0].body)
        assertEquals("req-alt-1", parsedNotifs[0].requestId)
        assertTrue(parsedNotifs[0].read)
    }

    @Test
    fun testSupabaseAndRealtimeRetryBackoff() {
        assertTrue(com.example.supabase.SupabaseClient.isTransientStatus(429))
        assertTrue(com.example.supabase.SupabaseClient.isTransientStatus(502))
        assertTrue(com.example.supabase.SupabaseClient.isTransientStatus(503))
        assertTrue(com.example.supabase.SupabaseClient.isTransientStatus(504))
        assertFalse(com.example.supabase.SupabaseClient.isTransientStatus(400))
        assertFalse(com.example.supabase.SupabaseClient.isTransientStatus(404))
        assertEquals(400L, com.example.supabase.SupabaseClient.backoffDelayMs(1))
        assertEquals(900L, com.example.supabase.SupabaseClient.backoffDelayMs(2))

        assertEquals(2_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(0))
        assertEquals(4_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(1))
        assertEquals(8_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(2))
        assertEquals(16_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(3))
        assertEquals(30_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(4))
        assertEquals(30_000L, com.example.supabase.SupabaseRealtimeClient.computeReconnectDelayMs(10))
    }

    @Test
    fun testIbanValidationAndPostalCodeAndTimerGuards() {
        // Blank draft is allowed so pros can defer payout setup
        val blank = OfiYaV5Features.validateIban("   ")
        assertTrue(blank.isValid)
        assertEquals("", blank.normalized)

        // Official test IBANs (ISO 13616 Mod-97)
        val validEs = OfiYaV5Features.validateIban("es91 2100 0418 4502 0005 1332")
        assertTrue(validEs.isValid)
        assertEquals("ES9121000418450200051332", validEs.normalized)
        assertEquals("ES", validEs.countryCode)

        val validFr = OfiYaV5Features.validateIban("FR76 3000 6000 0112 3456 7890 189")
        assertTrue(validFr.isValid)
        assertEquals("FR", validFr.countryCode)

        val validDe = OfiYaV5Features.validateIban("DE89370400440532013000")
        assertTrue(validDe.isValid)
        assertEquals("DE", validDe.countryCode)

        // Invalid checksum, wrong length, garbage
        assertFalse(OfiYaV5Features.validateIban("ES9221000418450200051332").isValid)
        assertFalse(OfiYaV5Features.validateIban("ES9121000418").isValid)
        assertFalse(OfiYaV5Features.validateIban("NOT_AN_IBAN").isValid)

        // Spanish postal codes (01000..52999)
        assertTrue(OfiYaV5Features.isValidSpanishPostalCode("28001"))
        assertTrue(OfiYaV5Features.isValidSpanishPostalCode("08001"))
        assertTrue(OfiYaV5Features.isValidSpanishPostalCode("52001"))
        assertFalse(OfiYaV5Features.isValidSpanishPostalCode("00999"))
        assertFalse(OfiYaV5Features.isValidSpanishPostalCode("53000"))
        assertFalse(OfiYaV5Features.isValidSpanishPostalCode("2800"))
        assertFalse(OfiYaV5Features.isValidSpanishPostalCode("ABCDE"))

        // Non-finite or negative hourly rates must yield 0.0 instead of NaN/negative totals
        val timer = OfiYaV5Features.WorkTimerState().start(0L)
        assertEquals(0.0, timer.billableEstimateEur(Double.NaN, 3_600_000L), 0.001)
        assertEquals(0.0, timer.billableEstimateEur(Double.NEGATIVE_INFINITY, 3_600_000L), 0.001)
        assertEquals(0.0, timer.billableEstimateEur(Double.POSITIVE_INFINITY, 3_600_000L), 0.001)
        assertEquals(0.0, timer.billableEstimateEur(-25.0, 3_600_000L), 0.001)
    }

    @Test
    fun testUpdateCandidateTieBreakingPrefersMandatoryAndNotes() {
        val optionalNoNotes = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 7,
            remoteVersionCode = 8,
            remoteVersionName = "1.6.0",
            downloadUrl = "https://example.com/a.apk",
            releaseNotesEs = "",
            releaseNotesCa = "",
            releaseNotesEn = "",
            isMandatory = false
        )
        val optionalWithNotes = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 7,
            remoteVersionCode = 8,
            remoteVersionName = "1.6.0",
            downloadUrl = "https://example.com/b.apk",
            releaseNotesEs = "Notas 1.6.0",
            releaseNotesCa = "",
            releaseNotesEn = "Notes 1.6.0",
            isMandatory = false
        )
        val mandatory = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 7,
            remoteVersionCode = 8,
            remoteVersionName = "1.6.0",
            downloadUrl = "https://example.com/c.apk",
            releaseNotesEs = "",
            releaseNotesCa = "",
            releaseNotesEn = "",
            isMandatory = true
        )

        val pickedNotes = UpdateManager.pickBestUpdateCandidate(7, optionalNoNotes, optionalWithNotes)
        assertEquals("https://example.com/b.apk", pickedNotes?.downloadUrl)

        val pickedMandatory = UpdateManager.pickBestUpdateCandidate(7, optionalWithNotes, mandatory)
        assertEquals("https://example.com/c.apk", pickedMandatory?.downloadUrl)
        assertTrue(pickedMandatory?.isMandatory == true)
    }

    private fun findRepoFile(relativePath: String): Pair<File?, List<String>> {
        val candidates = linkedSetOf<File>()
        var current: File? = File(System.getProperty("user.dir") ?: ".").absoluteFile
        repeat(7) {
            val dir = current
            if (dir != null) {
                candidates += File(dir, relativePath)
                current = dir.parentFile
            }
        }
        candidates += File(relativePath)
        candidates += File("../$relativePath")
        candidates += File("../../$relativePath")
        candidates += File("../../../$relativePath")

        val searched = candidates.map { it.path }.distinct()
        val found = candidates.firstOrNull { it.exists() && it.isFile }
        return found to searched
    }

    private fun sha256Hex(bytes: ByteArray): String {
        val digest = java.security.MessageDigest.getInstance("SHA-256").digest(bytes)
        return digest.joinToString("") { "%02x".format(it) }
    }

    @Test
    fun testWorkflowUsesPermanentKeystoreAndExpectedShaCheck() {
        val (workflow, searchedWorkflowPaths) = findRepoFile(".github/workflows/build-apk.yml")
        assertNotNull(
            ".github/workflows/build-apk.yml must exist; searched: ${searchedWorkflowPaths.joinToString()}",
            workflow
        )
        val raw = workflow!!.readText(Charsets.UTF_8)
        assertTrue(raw.contains("DEBUG_KEYSTORE_BASE64"))
        assertTrue(raw.contains("PERMANENT_KEYSTORE_BASE64="))
        assertTrue(raw.contains("EXPECTED_SHA1: \"50:8F:4A:D1:81:36:C3:20:9B:64:00:1C:84:F2:A8:60:D3:F2:7E:42\""))
        assertTrue(raw.contains("EXPECTED_SHA256: \"BE:71:F2:63:86:38:79:4D:F9:53:D9:A8:45:95:3E:5C:88:BF:08:30:89:07:69:9A:83:F5:7F:FA:FF:72:77:FC\""))
        assertTrue(raw.contains("apksigner"))
        assertTrue(raw.contains("google-services.json"))
        assertTrue(raw.contains("737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com"))
        assertTrue(raw.contains("v1.19.0"))
        assertFalse("CI must never generate a throwaway keystore", raw.contains("keytool -genkeypair"))
        assertFalse("CI must not rely on evictable keystore cache", raw.contains("ofiya-debug-keystore"))

        val embeddedLine = raw.lineSequence()
            .firstOrNull { it.contains("PERMANENT_KEYSTORE_BASE64='") }
        assertNotNull("PERMANENT_KEYSTORE_BASE64 must be embedded in workflow", embeddedLine)
        val extracted = embeddedLine!!
            .substringAfter("PERMANENT_KEYSTORE_BASE64='")
            .substringBefore("'")
        val decodedKeystoreBytes = java.util.Base64.getDecoder().decode(extracted)
        val decodedKeystoreSha256 = sha256Hex(decodedKeystoreBytes)
        assertEquals(
            "2a6f4ea4b87317fda673ec538c4243c3a03099dd858d047d3349d8a0c53aa522",
            decodedKeystoreSha256
        )

        val (debugKeystoreFile, searchedKeystorePaths) = findRepoFile("debug.keystore")
        assertNotNull(
            "debug.keystore must exist at repo root; searched: ${searchedKeystorePaths.joinToString()}",
            debugKeystoreFile
        )
        assertEquals(decodedKeystoreSha256, sha256Hex(debugKeystoreFile!!.readBytes()))

        val (base64File, _) = findRepoFile("debug.keystore.base64")
        if (base64File != null) {
            assertEquals(base64File.readText(Charsets.UTF_8).trim(), extracted)
        }
    }

    @Test
    fun testTradeCatalogLocalizedCategoriesAndRegistryCoverage() {
        assertEquals(30, TradeCatalog.CATEGORIES.size)
        val langCodes = listOf("es", "en", "fr", "ca")
        val enCognates = setOf("Industrial", "Multimedia")
        TradeCatalog.CATEGORIES.forEach { catEs ->
            langCodes.forEach { code ->
                val localized = TradeCatalog.localizedCategory(catEs, code)
                assertTrue("Category translation blank for $catEs ($code)", localized.isNotBlank())
                if (code == "en" && catEs !in enCognates) {
                    assertFalse("Expected localized translation for $catEs in $code", localized == catEs)
                }
            }
            assertNotNull(TradeIconsRegistry.accentColorFor(catEs))
        }
        TradeCatalog.ALL_300.forEach { entry ->
            assertNotNull("Icon vector missing for ${entry.id}", TradeIconsRegistry.iconFor(entry))
        }
        assertTrue(TradeCatalog.search("Plumbing", "en").any { it.categoryEs == "Agua y Sanitarios" })
        assertTrue(TradeCatalog.search("Nettoyage", "fr").any { it.categoryEs == "Limpieza" })
    }

    @Test
    fun testUpdateManagerIntegrityShaAndFrenchNotes() {
        val candidate = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 9,
            remoteVersionCode = 10,
            remoteVersionName = "1.8.0",
            downloadUrl = "https://example.com/OfiYa-v1.8.0.apk",
            releaseNotesEs = "Notas ES",
            releaseNotesCa = "Notes CA",
            releaseNotesEn = "Notes EN",
            releaseNotesFr = "Notes FR",
            isMandatory = false,
            apkSha256 = "AA:BB CC"
        )
        assertNotNull(candidate)
        assertEquals("Notes FR", candidate?.releaseNotesFr)
        assertEquals("aabbcc", candidate?.apkSha256)

        val tempApk = File.createTempFile("ofiya-sha", ".apk")
        try {
            val payload = ByteArray(2048).also {
                it[0] = 0x50
                it[1] = 0x4B
                it[2] = 0x03
                it[3] = 0x04
                it[4] = 0x14
            }
            tempApk.writeBytes(payload)
            val realSha = UpdateManager.computeFileSha256Hex(tempApk)
            assertNotNull(realSha)
            assertEquals(64, realSha!!.length)
            assertTrue(UpdateManager.verifyApkIntegrity(tempApk, ""))
            assertTrue(UpdateManager.verifyApkIntegrity(tempApk, realSha.uppercase()))
            assertFalse(
                UpdateManager.verifyApkIntegrity(
                    tempApk,
                    "0000000000000000000000000000000000000000000000000000000000000000"
                )
            )
        } finally {
            tempApk.delete()
        }
    }

    @Test
    fun testCustomTradeGlyphsCoverageAndPdfQuoteTotals() {
        TradeCatalog.ALL_300.forEach { entry ->
            val motif = CustomTradeGlyphMapper.motifFor(entry)
            assertNotNull("Custom Canvas glyph motif missing for ${entry.id}", motif)
        }

        val quote = OfiYaPdfGenerator.computeQuoteTotals(100.0, vatPercent = 21)
        assertEquals(100.0, quote.netEur, 0.001)
        assertEquals(21, quote.vatPercent)
        assertEquals(21.0, quote.vatEur, 0.001)
        assertEquals(121.0, quote.totalEur, 0.001)

        val guardNegative = OfiYaPdfGenerator.computeQuoteTotals(-50.0, vatPercent = 21)
        assertEquals(0.0, guardNegative.netEur, 0.001)
        assertEquals(0.0, guardNegative.totalEur, 0.001)
    }

    @Test
    fun testQueryAwareCraftsmanRelevanceScoring() {
        val madrid = SpainData.SPANISH_CITIES.first { it.name == "Madrid" }
        val plumberVerifiedMadrid = Craftsman(
            id = "p-madrid",
            name = "Sergio",
            craft = "plumber",
            city = "Madrid",
            latitude = madrid.latitude,
            longitude = madrid.longitude,
            verified = true,
            availability = "available",
            rating = 4.6
        )
        val carpenterUnverifiedFar = Craftsman(
            id = "c-far",
            name = "David",
            craft = "carpenter",
            city = "Sevilla",
            latitude = 37.3891,
            longitude = -5.9845,
            verified = false,
            availability = "busy",
            rating = 4.9
        )

        val matchedCrafts = setOf("plumber")
        val plumberScore = computeCraftsmanRelevanceScore(
            plumberVerifiedMadrid,
            query = "fuga",
            matchedBaseCrafts = matchedCrafts,
            referenceCity = madrid
        )
        val farScore = computeCraftsmanRelevanceScore(
            carpenterUnverifiedFar,
            query = "fuga",
            matchedBaseCrafts = matchedCrafts,
            referenceCity = madrid
        )
        assertTrue(plumberScore > farScore)

        val ranked = sortCraftsmen(
            listOf(carpenterUnverifiedFar, plumberVerifiedMadrid),
            CraftsmanSortOption.RECOMMENDED,
            madrid,
            query = "fuga",
            matchedBaseCrafts = matchedCrafts
        )
        assertEquals("p-madrid", ranked.first().id)
    }

    @Test
    fun testOfflineCacheStoreRoundtripStaleCheckAndSavedSearchMatching() {
        val craftsmen = listOf(
            Craftsman(
                id = "c-1",
                userId = "u-1",
                name = "Laura Plomberie",
                craft = "plumber",
                city = "Madrid",
                postalCode = "28001",
                pricePerHour = 40.0,
                verified = true,
                portfolioImages = listOf("https://cdn.example.com/p1.jpg"),
                hasActiveSubscription = true,
                subscriptionStatus = "active"
            ),
            Craftsman(
                id = "c-2",
                userId = "u-2",
                name = "Pedro Electricidad",
                craft = "electrician",
                city = "Valencia",
                postalCode = "46001",
                pricePerHour = 85.0,
                verified = false,
                hasActiveSubscription = false,
                subscriptionStatus = "expired"
            )
        )
        val rawCraftsmen = OfflineCacheStore.serializeCraftsmen(craftsmen)
        val decodedCraftsmen = OfflineCacheStore.deserializeCraftsmen(rawCraftsmen)
        assertEquals(2, decodedCraftsmen.size)
        assertEquals("Laura Plomberie", decodedCraftsmen[0].name)
        assertEquals(listOf("https://cdn.example.com/p1.jpg"), decodedCraftsmen[0].portfolioImages)
        assertEquals("expired", decodedCraftsmen[1].subscriptionStatus)

        val requests = listOf(
            ServiceRequest(
                id = "req-100",
                clientId = "cli-1",
                craftsmanId = "c-1",
                craft = "plumber",
                title = "Reparar caldera",
                city = "Madrid",
                postalCode = "28001",
                status = "accepted",
                completionCode = "7712",
                estimatedPrice = 120.5
            )
        )
        val decodedRequests = OfflineCacheStore.deserializeRequests(OfflineCacheStore.serializeRequests(requests))
        assertEquals(1, decodedRequests.size)
        // DEF-13: plaintext completion codes must never be stored in offline cache
        assertEquals("", decodedRequests[0].completionCode)
        assertEquals(120.5, decodedRequests[0].estimatedPrice, 0.001)

        val messages = listOf(
            ChatMessage(
                id = "msg-9",
                requestId = "req-100",
                senderId = "cli-1",
                receiverId = "u-1",
                text = "Adjunto foto",
                attachmentUrl = "https://cdn.example.com/chat.jpg",
                attachmentName = "chat.jpg",
                timestampMillis = 9999L,
                isRead = true,
                sendStatus = MessageSendStatus.SENT
            )
        )
        val decodedMessages = OfflineCacheStore.deserializeMessages(OfflineCacheStore.serializeMessages(messages))
        assertEquals(1, decodedMessages.size)
        assertEquals("https://cdn.example.com/chat.jpg", decodedMessages[0].attachmentUrl)
        assertEquals("chat.jpg", decodedMessages[0].attachmentName)
        assertTrue(decodedMessages[0].isRead)

        assertTrue(OfflineCacheStore.isCacheStale(0L, nowMillis = 10_000L))
        assertFalse(OfflineCacheStore.isCacheStale(100_000L, nowMillis = 150_000L, ttlMillis = 60_000L))
        assertTrue(OfflineCacheStore.isCacheStale(100_000L, nowMillis = 200_000L, ttlMillis = 60_000L))

        val savedSearch = SavedSearch(
            id = "ss-1",
            userId = "cli-1",
            query = "fontanero",
            city = "Madrid",
            trade = "plumber",
            maxPrice = 50.0
        )
        assertEquals(1, OfflineCacheStore.countMatchingCraftsmen(savedSearch, craftsmen, "es"))
        assertEquals(0, OfflineCacheStore.countMatchingCraftsmen(savedSearch.copy(maxPrice = 30.0), craftsmen, "es"))
    }

    @Test
    fun testChatAttachmentHelperValidationAndFormatting() {
        assertTrue(ChatAttachmentHelper.validateChatAttachment(1024L, "image/jpeg").isValid)
        assertTrue(ChatAttachmentHelper.validateChatAttachment(512_000L, "IMAGE/PNG").isValid)
        assertTrue(ChatAttachmentHelper.validateChatAttachment(200_000L, "image/webp").isValid)

        val empty = ChatAttachmentHelper.validateChatAttachment(0L, "image/jpeg")
        assertFalse(empty.isValid)
        assertEquals("empty", empty.errorReason)

        val tooLarge = ChatAttachmentHelper.validateChatAttachment(ChatAttachmentHelper.MAX_UPLOAD_BYTES + 1L, "image/jpeg")
        assertFalse(tooLarge.isValid)
        assertEquals("too_large", tooLarge.errorReason)

        val badMime = ChatAttachmentHelper.validateChatAttachment(1024L, "application/pdf")
        assertFalse(badMime.isValid)
        assertEquals("unsupported_mime", badMime.errorReason)

        val gif = ChatAttachmentHelper.validateChatAttachment(1024L, "image/gif")
        assertFalse(gif.isValid)
        assertEquals("unsupported_mime", gif.errorReason)

        assertEquals("512 B", ChatAttachmentHelper.formatFileSizeLabel(512L))
        assertEquals("2 KB", ChatAttachmentHelper.formatFileSizeLabel(2048L))
        assertEquals("1.5 MB", ChatAttachmentHelper.formatFileSizeLabel(1_572_864L))
    }

    @Test
    fun testAdminAnalyticsAggregatorComputeMetrics() {
        val now = System.currentTimeMillis()
        val users = listOf(UserAccount(id = "u1"), UserAccount(id = "u2"), UserAccount(id = "u3"))
        val pros = listOf(
            Craftsman(id = "p1", verified = true, hasActiveSubscription = true, subscriptionStatus = "active"),
            Craftsman(id = "p2", verified = false, hasActiveSubscription = true, subscriptionStatus = "trial", trialEndsAtMillis = now + 86_400_000L),
            Craftsman(id = "p3", verified = false, hasActiveSubscription = false, subscriptionStatus = "expired")
        )
        val requests = listOf(
            ServiceRequest(id = "r1", status = "pending", estimatedPrice = 50.0),
            ServiceRequest(id = "r2", status = "in_progress", estimatedPrice = 90.0),
            ServiceRequest(id = "r3", status = "completed", estimatedPrice = 120.0),
            ServiceRequest(id = "r4", status = "completed", estimatedPrice = 80.5)
        )
        val tickets = listOf(
            SupportTicket(id = "t1", status = "open"),
            SupportTicket(id = "t2", status = "resolved")
        )
        val reports = listOf(
            ModerationReport(id = "rep1", status = "pending")
        )

        val summary = AdminAnalyticsAggregator.compute(
            users = users,
            craftsmen = pros,
            requests = requests,
            tickets = tickets,
            reports = reports,
            openDisputesCount = 2
        )
        assertEquals(3, summary.totalUsers)
        assertEquals(3, summary.totalPros)
        assertEquals(1, summary.verifiedPros)
        assertEquals(33, summary.verifiedPercent)
        assertEquals(1, summary.activePaidPros)
        assertEquals(1, summary.trialPros)
        assertEquals(1, summary.inactivePros)
        assertEquals(4, summary.totalRequests)
        assertEquals(1, summary.pendingRequests)
        assertEquals(1, summary.activeRequests)
        assertEquals(2, summary.completedRequests)
        assertEquals(50, summary.completionRatePercent)
        assertEquals(200.5, summary.estimatedCompletedRevenueEur, 0.001)
        assertEquals(1, summary.openTickets)
        assertEquals(1, summary.openReports)
        assertEquals(2, summary.openDisputes)
    }

    @Test
    fun testPrivacyExporterJsonCsvAndFormulaInjectionGuard() {
        val user = UserAccount(
            id = "usr-42",
            displayName = "Elena Gómez",
            email = "elena@ofiya.es",
            role = "client",
            city = "Sevilla",
            postalCode = "41001"
        )
        val reqs = listOf(
            ServiceRequest(
                id = "req-x",
                title = "=CMD|' /C calc'!A0",
                city = "Sevilla",
                postalCode = "41001",
                status = "completed",
                estimatedPrice = 65.0
            )
        )
        val json = OfiYaPrivacyExporter.buildUserDataJson(user, reqs, setOf("pro-7", "pro-2"))
        assertTrue(json.contains("\"export_schema\": \"ofiya_rgpd_v1\""))
        assertTrue(json.contains("elena@ofiya.es"))
        assertTrue(json.contains("\"pro-2\""))

        val csv = OfiYaPrivacyExporter.buildUserDataCsv(user, reqs, setOf("pro-7"))
        assertTrue(csv.contains("section,field_or_id,value_or_title"))
        assertTrue(csv.contains("\"'=CMD|' /C calc'!A0\""))
        assertFalse(csv.contains("\"=CMD"))
        assertTrue(csv.contains("65.00"))
    }

    @Test
    fun testMessagesAttachmentColumnAndInlineMarkerFallbackParsing() {
        val json = """
            [
              {
                "id": "m-col",
                "request_id": "req-1",
                "sender_id": "u1",
                "receiver_id": "u2",
                "sender_name": "Marta",
                "text": "Mira la tubería",
                "attachment_url": "https://cdn.example.com/pipe.jpg",
                "attachment_name": "pipe.jpg",
                "is_read": false,
                "created_at": "2026-12-20T10:00:00Z"
              },
              {
                "id": "m-inline",
                "request_id": "req-1",
                "sender_id": "u2",
                "receiver_id": "u1",
                "sender_name": "Lucas",
                "text": "Recibido\n[IMG:https://cdn.example.com/quote.jpg]",
                "is_read": true,
                "created_at": "2026-12-20T10:01:00Z"
              }
            ]
        """.trimIndent()
        val parsed = SupabaseOfiYaRepository.parseMessagesJsonInternal(json, "")
        assertEquals(2, parsed.size)
        assertEquals("https://cdn.example.com/pipe.jpg", parsed[0].attachmentUrl)
        assertEquals("pipe.jpg", parsed[0].attachmentName)
        assertEquals("Mira la tubería", parsed[0].text)

        assertEquals("https://cdn.example.com/quote.jpg", parsed[1].attachmentUrl)
        assertEquals("Recibido", parsed[1].text)
    }

    @Test
    fun testV190StringsCompletenessAndParity() {
        val langs: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        langs.forEach { s ->
            assertTrue(s.offlineCachedBanner.isNotBlank())
            assertTrue(s.offlineLastUpdatedPrefix.isNotBlank())
            assertTrue(s.attachPhotoBtn.isNotBlank())
            assertTrue(s.photoPreviewLabel.isNotBlank())
            assertTrue(s.photoTooLargeError.isNotBlank())
            assertTrue(s.photoUnsupportedFormatError.isNotBlank())
            assertTrue(s.photoUploadError.isNotBlank())
            assertTrue(s.photoViewFullDesc.isNotBlank())
            assertTrue(s.uploadPortfolioPhotoBtn.isNotBlank())
            assertTrue(s.removePortfolioPhotoDesc.isNotBlank())
            assertTrue(s.portfolioPhotosLabel.isNotBlank())
            assertTrue(s.searchAlertsToggle.isNotBlank())
            assertTrue(s.matchingProsSuffix.isNotBlank())
            assertTrue(s.runSearchBtn.isNotBlank())
            assertTrue(s.shareReferralBtn.isNotBlank())
            assertTrue(s.shareReferralMessagePrefix.isNotBlank())
            assertTrue(s.exploreCampaignBtn.isNotBlank())
            assertTrue(s.fileDisputeBtn.isNotBlank())
            assertTrue(s.disputeReasonLabel.isNotBlank())
            assertTrue(s.disputeSubmittedMsg.isNotBlank())
            assertTrue(s.filterAllLabel.isNotBlank())
            assertTrue(s.filterPendingLabel.isNotBlank())
            assertTrue(s.filterResolvedLabel.isNotBlank())
            assertTrue(s.adminAnalyticsTitle.isNotBlank())
            assertTrue(s.adminVerifiedPctLabel.isNotBlank())
            assertTrue(s.adminPaidSubsLabel.isNotBlank())
            assertTrue(s.adminTrialSubsLabel.isNotBlank())
            assertTrue(s.adminCompletedJobsLabel.isNotBlank())
            assertTrue(s.adminEstGmvLabel.isNotBlank())
            assertTrue(s.adminOpenDisputesLabel.isNotBlank())
            assertTrue(s.privacyExportTitle.isNotBlank())
            assertTrue(s.exportDataJsonBtn.isNotBlank())
            assertTrue(s.exportDataCsvBtn.isNotBlank())
            assertTrue(s.privacyExportError.isNotBlank())
            assertTrue(s.releaseNotesV190.contains("1.9.0"))
            assertTrue(s.releaseNotesV190.contains("11"))
        }
        assertFalse(SpanishStrings.offlineCachedBanner == EnglishStrings.offlineCachedBanner)
        assertFalse(SpanishStrings.fileDisputeBtn == EnglishStrings.fileDisputeBtn)
        assertFalse(SpanishStrings.exportDataJsonBtn == FrenchStrings.exportDataJsonBtn)
    }

    @Test
    fun testCrashGuardFormattingAndSafeJsonParsing() {
        val summary = CrashGuard.formatCrashSummary("main", NullPointerException("Missing token"))
        assertTrue(summary.contains("NullPointerException"))
        assertTrue(summary.contains("main"))
        assertTrue(summary.contains("Missing token"))

        assertNull(CrashGuard.safeParseJsonObject(null))
        assertNull(CrashGuard.safeParseJsonObject(""))
        assertNull(CrashGuard.safeParseJsonObject("not-json"))
        val jsonObj = CrashGuard.safeParseJsonObject("{\"status\": \"ok\", \"count\": 42}")
        assertNotNull(jsonObj)
        assertEquals("ok", jsonObj?.optString("status"))
        assertEquals(42, jsonObj?.optInt("count"))

        val emptyArr = CrashGuard.safeParseJsonArray("invalid")
        assertEquals(0, emptyArr.length())
        val validArr = CrashGuard.safeParseJsonArray("[\"madrid\", \"barcelona\", \"valencia\"]")
        assertEquals(3, validArr.length())
        assertEquals("barcelona", validArr.getString(1))
    }

    @Test
    fun testMapClusterHelperClusteringAndRadiusDistance() {
        val c1 = Craftsman(id = "c1", name = "Juan", city = "Madrid", latitude = 40.4168, longitude = -3.7038)
        val c2 = Craftsman(id = "c2", name = "Pedro", city = "Madrid", latitude = 40.4170, longitude = -3.7040)
        val c3 = Craftsman(id = "c3", name = "Luis", city = "Toledo", latitude = 39.8628, longitude = -4.0273)

        // At low zoom, c1 and c2 should cluster together
        val clustersLowZoom = MapClusterHelper.clusterCraftsmen(listOf(c1, c2, c3), zoomLevel = 5.0)
        assertTrue(clustersLowZoom.size <= 2)

        // At high zoom, they should be distinct individual markers
        val clustersHighZoom = MapClusterHelper.clusterCraftsmen(listOf(c1, c2, c3), zoomLevel = 15.0)
        assertEquals(3, clustersHighZoom.size)

        // Radius distance calculation
        val distToledo = MapClusterHelper.distanceKm(40.4168, -3.7038, 39.8628, -4.0273)
        assertTrue("Madrid to Toledo should be ~65-75 km", distToledo in 60.0..80.0)

        // Radius filter
        val within25 = MapClusterHelper.filterByRadius(listOf(c1, c2, c3), 40.4168, -3.7038, radiusKm = 25.0)
        assertEquals(2, within25.size)
        assertTrue(within25.none { it.id == "c3" })

        val within100 = MapClusterHelper.filterByRadius(listOf(c1, c2, c3), 40.4168, -3.7038, radiusKm = 100.0)
        assertEquals(3, within100.size)
    }

    @Test
    fun testSpanishColloquialSynonymsExpansion() {
        val expandedGotera = TradeCatalog.expandSpanishSynonyms("gotera")
        assertTrue(expandedGotera.contains("fontanero") || expandedGotera.contains("tuberias"))

        val expandedCaldera = TradeCatalog.expandSpanishSynonyms("caldera")
        assertTrue(expandedCaldera.contains("calefaccion") || expandedCaldera.contains("climatizacion"))

        val expandedCerradura = TradeCatalog.expandSpanishSynonyms("bombín")
        assertTrue(expandedCerradura.contains("cerrajero"))

        // Search with colloquial slang term finds matching trade entries
        val searchGotera = TradeCatalog.search("gotera", "es")
        assertTrue("Searching gotera should match plumbing/roofing trades", searchGotera.isNotEmpty())
        assertTrue(searchGotera.any { it.categoryEs == "Agua y Sanitarios" || it.id.contains("plumb") || it.id.contains("roof") })
    }

    @Test
    fun testOfiYaPdfGeneratorInvoiceNumberingAndTotals() {
        val invNumber = OfiYaPdfGenerator.generateInvoiceNumber("abc12345")
        assertTrue(invNumber.startsWith("Nº "))
        assertTrue(invNumber.contains("-ABC123"))

        val totals = OfiYaPdfGenerator.computeQuoteTotals(100.0, vatPercent = 21)
        assertEquals(100.0, totals.netEur, 0.001)
        assertEquals(21, totals.vatPercent)
        assertEquals(21.0, totals.vatEur, 0.001)
        assertEquals(121.0, totals.totalEur, 0.001)
    }

    @Test
    fun testV1100StringsCompletenessAndParity() {
        val langs: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        langs.forEach { s ->
            assertTrue(s.crashRecoveredBanner.isNotBlank())
            assertTrue(s.mapRadiusAllLabel.isNotBlank())
            assertTrue(s.mapClusterGroupLabel.isNotBlank())
            assertTrue(s.proScheduleTitle.isNotBlank())
            assertTrue(s.proScheduleSubtitle.isNotBlank())
            assertTrue(s.slotMorningLabel.isNotBlank())
            assertTrue(s.slotAfternoonLabel.isNotBlank())
            assertTrue(s.slotEmergencyLabel.isNotBlank())
            assertTrue(s.sendReminderBtn.isNotBlank())
            assertTrue(s.reminderSentMsg.isNotBlank())
            assertTrue(s.reminderMessageTemplate.isNotBlank())
            assertTrue(s.attachReviewPhotoBtn.isNotBlank())
            assertTrue(s.invoiceNumberPrefix.isNotBlank())
            assertTrue(s.pushScheduleLabel.isNotBlank())
            assertTrue(s.pushScheduleNow.isNotBlank())
            assertTrue(s.pushSchedule1h.isNotBlank())
            assertTrue(s.pushScheduleTomorrow.isNotBlank())
            assertTrue(s.pushPreviewTitle.isNotBlank())
            assertTrue(s.releaseNotesV1100.contains("1.10.0"))
            assertTrue(s.releaseNotesV1100.contains("12"))
        }
        assertFalse(SpanishStrings.crashRecoveredBanner == EnglishStrings.crashRecoveredBanner)
        assertFalse(SpanishStrings.proScheduleTitle == EnglishStrings.proScheduleTitle)
        assertFalse(SpanishStrings.sendReminderBtn == FrenchStrings.sendReminderBtn)
    }

    @Test
    fun testGoogleWebClientIdFormatAndResolution() {
        val clientId = SupabaseConfig.GOOGLE_WEB_CLIENT_ID_DEFAULT
        assertTrue("Google Web Client ID must end with .apps.googleusercontent.com", clientId.endsWith(".apps.googleusercontent.com"))
        assertTrue("Google Web Client ID must start with project number digits", clientId.startsWith("737874273671-"))
        assertEquals("737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com", clientId)
        assertTrue(GoogleAuthHelper.isValidGoogleWebClientId(clientId))
        assertFalse(GoogleAuthHelper.isValidGoogleWebClientId(""))
        assertFalse(GoogleAuthHelper.isValidGoogleWebClientId("YOUR_WEB_CLIENT_ID"))
        assertFalse(GoogleAuthHelper.isValidGoogleWebClientId("not-a-client-id"))
    }

    @Test
    fun testGoogleNonceGenerationAndSha256Hex() {
        val pair = GoogleAuthHelper.generateNoncePair()
        assertTrue(pair.rawNonce.length >= 32)
        assertEquals(64, pair.hashedNonce.length)
        assertTrue(pair.hashedNonce.matches(Regex("^[0-9a-f]{64}$")))
        assertEquals(GoogleAuthHelper.sha256Hex(pair.rawNonce), pair.hashedNonce)
        assertFalse(pair.rawNonce == pair.hashedNonce)

        val second = GoogleAuthHelper.generateNoncePair()
        assertFalse("Each sign-in must use a fresh random nonce", pair.rawNonce == second.rawNonce)
        assertFalse(pair.hashedNonce == second.hashedNonce)
        // Known SHA-256 vector for "abc"
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            GoogleAuthHelper.sha256Hex("abc")
        )
    }

    @Test
    fun testGooglePkceAndAuthorizeUrlBuilder() {
        val pkce = GoogleAuthHelper.generatePkcePair()
        assertTrue(pkce.codeVerifier.length >= 43)
        assertEquals(GoogleAuthHelper.computePkceChallenge(pkce.codeVerifier), pkce.codeChallenge)
        assertFalse(pkce.codeChallenge.contains("="))
        assertFalse(pkce.codeChallenge.contains("+"))
        assertFalse(pkce.codeChallenge.contains("/"))

        val url = GoogleAuthHelper.buildSupabaseGoogleAuthorizeUrl(
            supabaseUrl = "https://knmbcwufwrbholirzlxa.supabase.co/",
            redirectTo = GoogleAuthHelper.OAUTH_REDIRECT_URI,
            codeChallenge = pkce.codeChallenge
        )
        assertTrue(url.startsWith("https://knmbcwufwrbholirzlxa.supabase.co/auth/v1/authorize?"))
        assertTrue(url.contains("provider=google"))
        assertTrue(url.contains("redirect_to=ofiya%3A%2F%2Fauth"))
        assertTrue(url.contains("prompt=select_account"))
        assertTrue(url.contains("code_challenge_method=S256"))
        assertTrue(url.contains("code_challenge=${pkce.codeChallenge}"))
        assertFalse("Supabase does not echo custom state back to redirect_to", url.contains("state="))
    }

    @Test
    fun testOAuthCallbackUriParsingAndStateVerification() {
        val implicit = GoogleAuthHelper.parseOAuthCallbackUri(
            "ofiya://auth#access_token=tok_abc&refresh_token=ref_xyz&expires_in=3600&token_type=bearer"
        )
        assertTrue(
            "Implicit #access_token flow must be rejected in v1.14.0",
            implicit is GoogleAuthHelper.OAuthCallbackResult.Error
        )
        val impErr = implicit as GoogleAuthHelper.OAuthCallbackResult.Error
        assertEquals("implicit_flow_rejected", impErr.errorCode)

        val codeRes = GoogleAuthHelper.parseOAuthCallbackUri(
            "ofiya://auth?code=pkce_code_99"
        )
        assertTrue(codeRes is GoogleAuthHelper.OAuthCallbackResult.AuthorizationCode)
        val ac = codeRes as GoogleAuthHelper.OAuthCallbackResult.AuthorizationCode
        assertEquals("pkce_code_99", ac.code)
        assertNull(ac.state)

        val errRes = GoogleAuthHelper.parseOAuthCallbackUri(
            "ofiya://auth?error=server_error&error_code=unexpected_failure&error_description=Bad+ID+token+access_token%3Dsecret123"
        )
        assertTrue(errRes is GoogleAuthHelper.OAuthCallbackResult.Error)
        val er = errRes as GoogleAuthHelper.OAuthCallbackResult.Error
        assertEquals("server_error", er.error)
        assertEquals("unexpected_failure", er.errorCode)
        assertTrue(er.errorDescription.orEmpty().contains("[redacted]"))
        assertFalse(er.errorDescription.orEmpty().contains("secret123"))

        assertTrue(
            GoogleAuthHelper.parseOAuthCallbackUri("https://evil.example/auth#access_token=bad")
                is GoogleAuthHelper.OAuthCallbackResult.Ignored
        )
        assertTrue(
            GoogleAuthHelper.parseOAuthCallbackUri("ofiya://other?code=123")
                is GoogleAuthHelper.OAuthCallbackResult.Ignored
        )
        assertTrue(
            GoogleAuthHelper.parseOAuthCallbackUri(null)
                is GoogleAuthHelper.OAuthCallbackResult.Ignored
        )

        assertTrue(GoogleAuthHelper.isValidStateMatch("abc123", "abc123"))
        assertFalse(GoogleAuthHelper.isValidStateMatch("abc123", "xyz789"))
        assertFalse(GoogleAuthHelper.isValidStateMatch("abc123", null))
        assertTrue(GoogleAuthHelper.isValidStateMatch(null, null))
    }

    @Test
    fun testGoogleAuthErrorFormattingAndScrubbing() {
        assertTrue(GoogleAuthHelper.isDeveloperConsoleMisconfig("DEVELOPER_ERROR: 10:"))
        assertTrue(GoogleAuthHelper.isDeveloperConsoleMisconfig("SHA-1 mismatch in developer console"))
        assertTrue(GoogleAuthHelper.isDeveloperConsoleMisconfig("Error 28444: app not set up correctly"))
        assertFalse(GoogleAuthHelper.isDeveloperConsoleMisconfig("Network timeout"))

        val fakeJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.signature123"
        val formatted = GoogleAuthHelper.formatDetailedAuthError(
            exceptionType = "Supabase",
            errorCode = "HTTP 400/bad_jwt",
            detail = "Invalid token $fakeJwt access_token=topsecret"
        )
        assertTrue(formatted.startsWith("Supabase [HTTP 400/bad_jwt]:"))
        assertTrue(formatted.contains("[redacted_jwt]"))
        assertTrue(formatted.contains("access_token=[redacted]"))
        assertFalse(formatted.contains("signature123"))
        assertFalse(formatted.contains("topsecret"))
    }

    @Test
    fun testManifestAndGoogleServicesIncludeOAuthConfig() {
        val (manifest, searchedM) = findRepoFile("app/src/main/AndroidManifest.xml")
        assertNotNull("AndroidManifest.xml must exist; searched: ${searchedM.joinToString()}", manifest)
        val manifestText = manifest!!.readText(Charsets.UTF_8)
        assertTrue(manifestText.contains("android:scheme=\"ofiya\""))
        assertTrue(manifestText.contains("android:host=\"auth\""))
        assertTrue(manifestText.contains("android.intent.category.BROWSABLE"))

        val (gsFile, searchedGs) = findRepoFile("app/google-services.json")
        assertNotNull("app/google-services.json must exist; searched: ${searchedGs.joinToString()}", gsFile)
        val gsText = gsFile!!.readText(Charsets.UTF_8)
        assertTrue(gsText.contains("\"project_id\": \"ofiya-48d4e\""))
        assertTrue(gsText.contains("\"package_name\": \"com.aistudio.ofiya.kxmpzq\""))
        assertTrue(gsText.contains("737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com"))
        assertTrue(gsText.contains("\"client_type\": 3"))
    }

    @Test
    fun testV1110StringsCompletenessAndParity() {
        val langs: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        langs.forEach { s ->
            assertTrue(s.errorGoogleDeveloperConfig.isNotBlank())
            assertTrue(s.errorGoogleCancelled.isNotBlank())
            assertTrue(s.errorGoogleNonceMismatch.isNotBlank())
            assertTrue(s.googleBrowserFallbackBtn.isNotBlank())
            assertTrue(s.googleRetryBtn.isNotBlank())
            assertTrue(s.authErrorDetailPrefix.isNotBlank())
            assertTrue(s.reviewPhotoAttachedLabel.isNotBlank())
            assertTrue(s.releaseNotesV1110.contains("1.11.0"))
            assertTrue(s.releaseNotesV1110.contains("13"))
        }
        assertFalse(SpanishStrings.googleBrowserFallbackBtn == EnglishStrings.googleBrowserFallbackBtn)
        assertFalse(SpanishStrings.errorGoogleNonceMismatch == FrenchStrings.errorGoogleNonceMismatch)
        assertFalse(SpanishStrings.googleRetryBtn == EnglishStrings.googleRetryBtn)
    }

    @Test
    fun testFcmBackoffAndErrorClassification() {
        assertEquals(2_000L, NotificationCenter.computeRetryBackoffMs(0))
        assertEquals(4_000L, NotificationCenter.computeRetryBackoffMs(1))
        assertEquals(8_000L, NotificationCenter.computeRetryBackoffMs(2))
        assertEquals(16_000L, NotificationCenter.computeRetryBackoffMs(3))
        assertEquals(30_000L, NotificationCenter.computeRetryBackoffMs(4))
        assertEquals(30_000L, NotificationCenter.computeRetryBackoffMs(9))

        assertEquals(
            FcmTokenState.CONFIG_ERROR to "BAD_CONFIG",
            NotificationCenter.classifyFcmError("FIS_AUTH_ERROR: BAD_CONFIG")
        )
        assertEquals(
            FcmTokenState.PLAY_SERVICES_MISSING to "PLAY_SERVICES_MISSING",
            NotificationCenter.classifyFcmError("GOOGLE_PLAY_SERVICES not available")
        )
        assertEquals(
            FcmTokenState.NETWORK_ERROR to "NETWORK_ERROR",
            NotificationCenter.classifyFcmError("SERVICE_NOT_AVAILABLE timeout")
        )
        assertEquals(
            FcmTokenState.PERMISSION_DENIED to "PERMISSION_DENIED",
            NotificationCenter.classifyFcmError("POST_NOTIFICATIONS permission denied")
        )
        assertEquals(
            FcmTokenState.UNAVAILABLE to "FCM_ERROR",
            NotificationCenter.classifyFcmError("")
        )
    }

    @Test
    fun testFcmTokenMasking() {
        assertEquals("", NotificationCenter.maskTokenForDisplay("   "))
        assertEquals("••••••", NotificationCenter.maskTokenForDisplay("short123"))
        assertEquals("abcdef…uvwxyz", NotificationCenter.maskTokenForDisplay("abcdef1234567890uvwxyz"))
    }

    @Test
    fun testSupportTicketValidationAndFiltering() {
        assertFalse(SupportTicketHelper.validateTicket("unknown", "Valid subject", "Long enough message").isValid)
        assertEquals("empty_subject", SupportTicketHelper.validateTicket("technical", "  ", "Long enough message").errorKey)
        assertEquals("subject_too_short", SupportTicketHelper.validateTicket("technical", "Hi", "Long enough message").errorKey)
        assertEquals("message_too_short", SupportTicketHelper.validateTicket("booking", "Reserva", "Corto").errorKey)
        assertTrue(SupportTicketHelper.validateTicket("payments", "Duda factura", "Necesito ayuda con mi factura IVA.").isValid)

        assertFalse(SupportTicketHelper.validateReply("a").isValid)
        assertTrue(SupportTicketHelper.validateReply("Ok").isValid)

        val tickets = listOf(
            SupportTicket(id = "1", status = "open", subject = "A"),
            SupportTicket(id = "2", status = "resolved", subject = "B"),
            SupportTicket(id = "3", status = "in_review", subject = "C")
        )
        assertEquals(3, SupportTicketHelper.filterTickets(tickets, "all").size)
        assertEquals(listOf("1", "3"), SupportTicketHelper.filterTickets(tickets, "open").map { it.id })
        assertEquals(listOf("2"), SupportTicketHelper.filterTickets(tickets, "resolved").map { it.id })
    }

    @Test
    fun testSupportTicketMessageEncodingAndRoundtrip() {
        val reply = SupportTicketReply(
            id = "r1",
            authorName = "Soporte OfiYa",
            authorRole = "admin",
            body = "Estamos revisando tu caso.",
            createdAtMillis = 1_700_000_000_000L
        )
        val encoded = SupportTicketHelper.encodeTicketMessage(
            body = "La app no muestra mi factura.",
            photoUrl = "https://example.com/support/photo.jpg",
            replies = listOf(reply)
        )
        val decoded = SupportTicketHelper.decodeTicketMessage(encoded)
        assertEquals("La app no muestra mi factura.", decoded.body)
        assertEquals("https://example.com/support/photo.jpg", decoded.photoUrl)
        assertEquals(1, decoded.replies.size)
        assertEquals("admin", decoded.replies.first().authorRole)
        assertEquals("Estamos revisando tu caso.", decoded.replies.first().body)

        // Ensure unsafe schemes are stripped on encode
        val unsafeEncoded = SupportTicketHelper.encodeTicketMessage("Hola soporte", "javascript:alert(1)")
        assertEquals("", SupportTicketHelper.decodeTicketMessage(unsafeEncoded).photoUrl)

        val ticket = SupportTicket(
            id = "t1",
            userId = "u1",
            userName = "Ana",
            userEmail = "ana@example.com",
            category = "booking",
            subject = "Cambio de hora",
            message = "Necesito mover la cita.",
            status = "open",
            photoUrl = "https://example.com/p.jpg",
            replies = listOf(reply),
            pendingSync = true,
            createdAtMillis = 1_700_000_000_000L
        )
        val roundtrip = SupportTicketHelper.deserializeTickets(
            SupportTicketHelper.serializeTickets(listOf(ticket))
        )
        assertEquals(1, roundtrip.size)
        assertEquals("booking", roundtrip.first().category)
        assertTrue(roundtrip.first().pendingSync)
        assertEquals("https://example.com/p.jpg", roundtrip.first().photoUrl)
        assertEquals(1, roundtrip.first().replies.size)
    }

    @Test
    fun testMapClusterCoordValidationZoomAndAccuracy() {
        assertTrue(MapClusterHelper.isValidCoordinate(40.4168, -3.7038))
        assertFalse(MapClusterHelper.isValidCoordinate(Double.NaN, -3.7038))
        assertFalse(MapClusterHelper.isValidCoordinate(95.0, 0.0))
        assertFalse(MapClusterHelper.isValidCoordinate(40.0, -190.0))

        assertNull(MapClusterHelper.formatAccuracyLabel(null))
        assertNull(MapClusterHelper.formatAccuracyLabel(0f))
        assertEquals("±18 m", MapClusterHelper.formatAccuracyLabel(18.4f))
        assertEquals("±1.5 km", MapClusterHelper.formatAccuracyLabel(1500f))

        val mixed = listOf(
            Craftsman(id = "ok1", name = "A", latitude = 40.4168, longitude = -3.7038),
            Craftsman(id = "ok2", name = "B", latitude = 40.4200, longitude = -3.7050),
            Craftsman(id = "bad1", name = "C", latitude = Double.NaN, longitude = -3.7),
            Craftsman(id = "bad2", name = "D", latitude = 200.0, longitude = 0.0)
        )
        val clustered = MapClusterHelper.clusterCraftsmen(mixed, zoomLevel = 6.0)
        assertEquals(1, clustered.size)
        assertTrue(clustered.first().isCluster)
        assertEquals(2, clustered.first().count)
        assertTrue(MapClusterHelper.nextZoomForCluster(clustered.first(), 6.0) > 8.0)

        val zoomedOutPins = MapClusterHelper.clusterCraftsmen(mixed, zoomLevel = 10.0)
        assertEquals(2, zoomedOutPins.size)
        assertTrue(zoomedOutPins.none { it.isCluster })
    }

    @Test
    fun testV1120StringsCompletenessAndParity() {
        val langs: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        langs.forEach { s ->
            assertTrue(s.errorGoogleTimeout.isNotBlank())
            assertTrue(s.cancelLoadingBtn.isNotBlank())
            assertTrue(s.fcmDiagnosticsTitle.isNotBlank())
            assertTrue(s.fcmPermissionGranted.isNotBlank())
            assertTrue(s.fcmPermissionDenied.isNotBlank())
            assertTrue(s.fcmStateIdle.isNotBlank())
            assertTrue(s.fcmStateFetching.isNotBlank())
            assertTrue(s.fcmStateReady.isNotBlank())
            assertTrue(s.fcmStatePlayServicesMissing.isNotBlank())
            assertTrue(s.fcmStateConfigError.isNotBlank())
            assertTrue(s.fcmStateNetworkError.isNotBlank())
            assertTrue(s.fcmStateUnavailable.isNotBlank())
            assertTrue(s.fcmSyncSynced.isNotBlank())
            assertTrue(s.fcmSyncSyncing.isNotBlank())
            assertTrue(s.fcmSyncFailed.isNotBlank())
            assertTrue(s.fcmSyncIdle.isNotBlank())
            assertTrue(s.fcmRetryBtn.isNotBlank())
            assertTrue(s.supportCategoryLabel.isNotBlank())
            assertTrue(s.supportCatTechnical.isNotBlank())
            assertTrue(s.supportCatBooking.isNotBlank())
            assertTrue(s.supportCatPayments.isNotBlank())
            assertTrue(s.supportCatAccount.isNotBlank())
            assertTrue(s.supportCatAbuse.isNotBlank())
            assertTrue(s.supportCatOther.isNotBlank())
            assertTrue(s.supportMyTicketsTitle.isNotBlank())
            assertTrue(s.supportEmptyTickets.isNotBlank())
            assertTrue(s.supportOfflineQueuedMsg.isNotBlank())
            assertTrue(s.supportRetryPendingBtn.isNotBlank())
            assertTrue(s.supportPendingBadge.isNotBlank())
            assertTrue(s.supportInReviewBadge.isNotBlank())
            assertTrue(s.supportReplyPlaceholder.isNotBlank())
            assertTrue(s.supportReplyBtn.isNotBlank())
            assertTrue(s.supportRepliesLabel.isNotBlank())
            assertTrue(s.supportValidationSubjectShort.isNotBlank())
            assertTrue(s.supportValidationMessageShort.isNotBlank())
            assertTrue(s.supportValidationReplyEmpty.isNotBlank())
            assertTrue(s.supportPhotoAttachedBadge.isNotBlank())
            assertTrue(s.supportRemovePhotoBtn.isNotBlank())
            assertTrue(s.mapGpsSearching.isNotBlank())
            assertTrue(s.mapGpsDisabled.isNotBlank())
            assertTrue(s.mapGpsUnavailable.isNotBlank())
            assertTrue(s.mapOpenLocationSettingsBtn.isNotBlank())
            assertTrue(s.mapClusterZoomInBtn.isNotBlank())
            assertTrue(s.releaseNotesV1120.contains("1.12.0"))
            assertTrue(s.releaseNotesV1120.contains("14"))
        }
        assertFalse(SpanishStrings.fcmDiagnosticsTitle == EnglishStrings.fcmDiagnosticsTitle)
        assertFalse(SpanishStrings.supportMyTicketsTitle == FrenchStrings.supportMyTicketsTitle)
        assertFalse(SpanishStrings.mapOpenLocationSettingsBtn == CatalanStrings.mapOpenLocationSettingsBtn)
    }

    @Test
    fun testGoogleAuthFallbackDecisionLogic() {
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH,
            GoogleAuthHelper.decideInitialGoogleStep(isPlayServicesAvailable = false)
        )
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.USE_CREDENTIAL_MANAGER,
            GoogleAuthHelper.decideInitialGoogleStep(isPlayServicesAvailable = true)
        )

        val cancelKind = GoogleAuthHelper.classifyCredentialException(
            exceptionClassName = "GetCredentialCancellationException",
            exceptionType = "android.credentials.GetCredentialException.TYPE_USER_CANCELED",
            message = "activity is cancelled by the user."
        )
        assertEquals(GoogleAuthHelper.GoogleCredentialFailureKind.CANCELLATION, cancelKind)

        val noCredKind = GoogleAuthHelper.classifyCredentialException(
            exceptionClassName = "NoCredentialException",
            exceptionType = "TYPE_NO_CREDENTIAL",
            message = "No credentials available"
        )
        assertEquals(GoogleAuthHelper.GoogleCredentialFailureKind.NO_CREDENTIAL, noCredKind)

        val gmsKind = GoogleAuthHelper.classifyCredentialException(
            exceptionClassName = "ApiException",
            exceptionType = null,
            message = "Google Play Services SERVICE_VERSION_UPDATE_REQUIRED"
        )
        assertEquals(GoogleAuthHelper.GoogleCredentialFailureKind.PLAY_SERVICES_UNAVAILABLE, gmsKind)

        val otherKind = GoogleAuthHelper.classifyCredentialException(
            exceptionClassName = "IllegalStateException",
            exceptionType = null,
            message = "Unexpected failure"
        )
        assertEquals(GoogleAuthHelper.GoogleCredentialFailureKind.OTHER_ERROR, otherKind)

        // First failure/cancel must auto-fallback to browser OAuth without showing error
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.LAUNCH_BROWSER_OAUTH,
            GoogleAuthHelper.decideAfterCredentialResult(
                succeeded = false,
                failureKind = cancelKind,
                alreadyUsedBrowserFallback = false
            )
        )
        // Fallback-once guard: if browser fallback already used, show calm error (no loop)
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.SHOW_ERROR,
            GoogleAuthHelper.decideAfterCredentialResult(
                succeeded = false,
                failureKind = cancelKind,
                alreadyUsedBrowserFallback = true
            )
        )
        // Success completes cleanly with no fallback
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.DONE,
            GoogleAuthHelper.decideAfterCredentialResult(
                succeeded = true,
                failureKind = null,
                alreadyUsedBrowserFallback = false
            )
        )
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.DONE,
            GoogleAuthHelper.decideAfterBrowserOAuthResult(succeeded = true)
        )
        assertEquals(
            GoogleAuthHelper.GoogleAuthNextStep.SHOW_ERROR,
            GoogleAuthHelper.decideAfterBrowserOAuthResult(succeeded = false)
        )
    }

    @Test
    fun testUserFacingAuthAndFcmStringsHaveNoTechnicalJargon() {
        val locales = listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings)
        locales.forEach { s ->
            val messages = listOf(
                s.errorGoogleUnavailable,
                s.errorGoogleNoAccount,
                s.errorGoogleClientIdMissing,
                s.errorGoogleProviderDisabled,
                s.errorGoogleDeveloperConfig,
                s.errorGoogleCancelled,
                s.errorGoogleNonceMismatch,
                s.errorGoogleTimeout,
                s.fcmStateIdle,
                s.fcmStateFetching,
                s.fcmStateReady,
                s.fcmStatePlayServicesMissing,
                s.fcmStateConfigError,
                s.fcmStateNetworkError,
                s.fcmStateUnavailable,
                s.errorCityRequired,
                s.errorInvalidPhone
            )
            messages.forEach { msg ->
                assertTrue("Expected non-blank user message", msg.isNotBlank())
                assertFalse(
                    "User-facing message must not contain technical jargon: '$msg'",
                    GoogleAuthHelper.containsTechnicalJargon(msg)
                )
            }
        }
    }

    @Test
    fun testSpanishDefaultLocaleResolution() {
        // First launch / blank / unknown must ALWAYS resolve to Spanish regardless of device locale
        assertEquals(AppLanguage.ES, resolveAppLanguage(savedLanguageCode = null, deviceLocaleTag = "en-US"))
        assertEquals(AppLanguage.ES, resolveAppLanguage(savedLanguageCode = "", deviceLocaleTag = "fr-FR"))
        assertEquals(AppLanguage.ES, resolveAppLanguage(savedLanguageCode = "   ", deviceLocaleTag = "ca-ES"))
        assertEquals(AppLanguage.ES, resolveAppLanguage(savedLanguageCode = "unknown", deviceLocaleTag = "en-GB"))

        // Explicit user-saved preference is honored regardless of device locale
        assertEquals(AppLanguage.EN, resolveAppLanguage(savedLanguageCode = "en", deviceLocaleTag = "es-ES"))
        assertEquals(AppLanguage.FR, resolveAppLanguage(savedLanguageCode = "fr", deviceLocaleTag = "es-ES"))
        assertEquals(AppLanguage.CA, resolveAppLanguage(savedLanguageCode = "ca", deviceLocaleTag = "en-US"))
        assertEquals(AppLanguage.ES, resolveAppLanguage(savedLanguageCode = "es", deviceLocaleTag = "en-US"))
    }

    @Test
    fun testRegistrationValidationAndSpanishPhoneNormalization() {
        assertEquals("+34 ", SpainData.normalizeSpanishPhoneInput(""))
        assertEquals("+34 612345678", SpainData.normalizeSpanishPhoneInput("+34 +34 612345678"))
        assertEquals("+34 612345678", SpainData.normalizeSpanishPhoneInput("+34 0034 612345678"))
        assertEquals("+34 612345678", SpainData.normalizeSpanishPhoneInput("612345678"))
        assertEquals("+33612345678", SpainData.normalizeSpanishPhoneInput("+33612345678"))

        assertEquals(
            RegistrationValidationError.MISSING_FIELDS,
            SpainData.validateRegistrationForm("", "a@b.es", "123456", "+34 ", "Madrid", "28001")
        )
        assertEquals(
            RegistrationValidationError.INVALID_EMAIL,
            SpainData.validateRegistrationForm("Ana", "bad", "123456", "+34 ", "Madrid", "28001")
        )
        assertEquals(
            RegistrationValidationError.WEAK_PASSWORD,
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123", "+34 ", "Madrid", "28001")
        )
        assertEquals(
            RegistrationValidationError.INVALID_CITY,
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123456", "+34 ", "M", "28001")
        )
        assertEquals(
            RegistrationValidationError.INVALID_POSTAL_CODE,
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123456", "+34 ", "Madrid", "280")
        )
        assertEquals(
            RegistrationValidationError.INVALID_PHONE,
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123456", "+34 612", "Madrid", "28001")
        )
        // Optional blank phone is valid
        assertNull(
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123456", "+34 ", "Madrid", "28001")
        )
        assertNull(
            SpainData.validateRegistrationForm("Ana", "a@b.es", "123456", "+34 612345678", "Madrid", "28001")
        )
    }

    @Test
    fun testV1130StringsCompletenessAndParity() {
        listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings).forEach { s ->
            assertTrue(s.errorCityRequired.isNotBlank())
            assertTrue(s.errorInvalidPhone.isNotBlank())
            assertTrue(s.releaseNotesV1130.contains("1.13.0"))
            assertTrue(s.releaseNotesV1130.contains("15"))
        }
        assertEquals("Nombre completo", SpanishStrings.fullNameLabel)
        assertEquals("Correo electrónico", SpanishStrings.emailLabel)
        assertEquals("Contraseña", SpanishStrings.passwordLabel)
        assertEquals("Teléfono", SpanishStrings.phoneLabel)
        assertEquals("Ciudad", SpanishStrings.cityLabel)
        assertEquals("Código postal", SpanishStrings.postalCodeLabel)
    }

    @Test
    fun testErrorReporterScrubbingFingerprintDedupAndQueueCap() {
        val fakeJwt = "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.sigXYZ123"
        val raw = "Failed for user@example.com phone +34 612345678 iban ES91 2100 0418 4502 0005 1332 " +
            "Bearer abcdefghijklmno key sb_publishable_123456789 jwt $fakeJwt"
        val scrubbed = ErrorReporter.scrubPii(raw)
        assertFalse(scrubbed.contains("user@example.com"))
        assertFalse(scrubbed.contains("612345678"))
        assertFalse(scrubbed.contains("2100 0418"))
        assertFalse(scrubbed.contains("abcdefghijklmno"))
        assertFalse(scrubbed.contains("sb_publishable_123456789"))
        assertFalse(scrubbed.contains("sigXYZ123"))
        assertTrue(scrubbed.contains("[redacted_email]"))
        assertTrue(scrubbed.contains("[redacted_phone]"))
        assertTrue(scrubbed.contains("[redacted_iban]"))
        assertTrue(scrubbed.contains("[redacted_jwt]"))

        val fp1 = ErrorReporter.computeFingerprint("http", "ERR_404", "HTTP_404", "home")
        val fp2 = ErrorReporter.computeFingerprint("HTTP", "err_404", "http_404", "HOME")
        assertEquals(fp1, fp2)
        assertEquals(6, ErrorReporter.shortReference(fp1).length)

        val now = 10_000_000L
        assertTrue(ErrorReporter.shouldEnqueue(fp1, emptyMap(), now))
        assertFalse(ErrorReporter.shouldEnqueue(fp1, mapOf(fp1 to (now - 1_000L)), now))
        assertTrue(ErrorReporter.shouldEnqueue(fp1, mapOf(fp1 to (now - ErrorReporter.DEDUP_WINDOW_MS)), now))

        val capped = ErrorReporter.capQueue((1..80).toList(), maxSize = 50)
        assertEquals(50, capped.size)
        assertEquals(31, capped.first())
        assertEquals(80, capped.last())
    }

    @Test
    fun testV1140GoogleAuthJwtShapeUriDedupeAndLanguageMigration() {
        val validJwt = "eyJhbGciOiJSUzI1NiJ9.eyJzdWIiOiIxMjM0NTY3ODkwIn0.sig_part_123"
        assertTrue(GoogleAuthHelper.isValidJwtShape(validJwt))
        assertFalse(GoogleAuthHelper.isValidJwtShape("aaa.bbb.ccc"))
        assertFalse(GoogleAuthHelper.isValidJwtShape(""))
        assertFalse(GoogleAuthHelper.isValidJwtShape("only.two"))
        assertFalse(GoogleAuthHelper.isValidJwtShape("a.b.c.d"))
        assertFalse(GoogleAuthHelper.isValidJwtShape("a..c"))

        val uri = "ofiya://auth?code=abc123"
        val (firstShould, firstHash) = GoogleAuthHelper.checkAndHashOAuthUri(uri, null)
        assertTrue(firstShould)
        assertNotNull(firstHash)
        val (secondShould, secondHash) = GoogleAuthHelper.checkAndHashOAuthUri(uri, firstHash)
        assertFalse(secondShould)
        assertEquals(firstHash, secondHash)

        // One-time migration resets pre-v1.14 "en" to "es", but preserves choices made after migration
        assertEquals("es", GoogleAuthHelper.migrateLanguageV114("en", migrationAlreadyDone = false))
        assertEquals("ca", GoogleAuthHelper.migrateLanguageV114("ca", migrationAlreadyDone = false))
        assertEquals("en", GoogleAuthHelper.migrateLanguageV114("en", migrationAlreadyDone = true))
    }

    @Test
    fun testV1140UpdateManagerHttpsSnoozeAndFailClosedSha() {
        assertTrue(UpdateManager.isHttpsUrl("https://example.com/app.apk"))
        assertFalse(UpdateManager.isHttpsUrl("http://example.com/app.apk"))
        assertFalse(UpdateManager.isHttpsUrl(""))
        assertNull(
            UpdateManager.buildUpdateCandidate(
                currentVersionCode = 15,
                remoteVersionCode = 16,
                remoteVersionName = "1.14.0",
                downloadUrl = "http://insecure.example.com/ofiya.apk",
                releaseNotesEs = "",
                releaseNotesCa = "",
                releaseNotesEn = "",
                isMandatory = false
            )
        )

        val now = 1_000_000L
        assertTrue(UpdateManager.isVersionSnoozed(17, now + 60_000L, 17, now))
        assertFalse(UpdateManager.isVersionSnoozed(17, now - 1L, 17, now))
        assertFalse(UpdateManager.isVersionSnoozed(17, now + 60_000L, 18, now))

        val optional = UpdateManager.buildUpdateCandidate(
            currentVersionCode = 15,
            remoteVersionCode = 16,
            remoteVersionName = "1.14.0",
            downloadUrl = "https://example.com/ofiya.apk",
            releaseNotesEs = "Notas",
            releaseNotesCa = "",
            releaseNotesEn = "",
            isMandatory = false
        )
        assertFalse(UpdateManager.shouldShowUpdateDialog(optional, isSnoozed = true, manualCheck = false))
        assertTrue(UpdateManager.shouldShowUpdateDialog(optional, isSnoozed = true, manualCheck = true))
        val mandatory = optional?.copy(isMandatory = true)
        assertTrue(UpdateManager.shouldShowUpdateDialog(mandatory, isSnoozed = true, manualCheck = false))
    }

    @Test
    fun testV1140CompletionCodeRejectsBlank() {
        assertFalse(SupabaseOfiYaRepository.isCompletionCodeValid("", ""))
        assertFalse(SupabaseOfiYaRepository.isCompletionCodeValid("1234", ""))
        assertFalse(SupabaseOfiYaRepository.isCompletionCodeValid("", "1234"))
        assertFalse(SupabaseOfiYaRepository.isCompletionCodeValid("1234", "9999"))
        assertTrue(SupabaseOfiYaRepository.isCompletionCodeValid("1234", " 1234 "))
    }

    @Test
    fun testV1140StringsCompletenessAndParity() {
        listOf(SpanishStrings, CatalanStrings, EnglishStrings, FrenchStrings).forEach { s ->
            assertTrue(s.bookingSubmittingLabel.isNotBlank())
            assertTrue(s.bookingSubmitError.isNotBlank())
            assertTrue(s.subscriptionPendingApprovalStatus.isNotBlank())
            assertTrue(s.subscriptionPendingApprovalNote.isNotBlank())
            assertTrue(s.updateCheckOfflineMsg.isNotBlank())
            assertTrue(s.adminTabErrors.isNotBlank())
            assertTrue(s.adminErrorsTitle.isNotBlank())
            assertTrue(s.adminErrorsEmpty.isNotBlank())
            assertTrue(s.adminErrorsLoadFailed.isNotBlank())
            assertTrue(s.releaseNotesV1140.contains("1.14.0"))
            assertTrue(s.releaseNotesV1140.contains("16"))
        }
    }
}
