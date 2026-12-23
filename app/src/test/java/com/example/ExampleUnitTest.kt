package com.example

import com.example.data.SpainData
import com.example.data.SupabaseOfiYaRepository
import com.example.localization.CatalanStrings
import com.example.localization.EnglishStrings
import com.example.localization.SpanishStrings
import com.example.localization.TranslationStrings
import com.example.model.ChatMessage
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.MessageSendStatus
import com.example.model.ServiceRequest
import com.example.supabase.SupabaseConfig
import com.example.ui.screens.CraftsmanSortOption
import com.example.ui.screens.sortCraftsmen
import com.example.update.RemoteConfigUpdateKeys
import com.example.update.UpdateManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {
    @Test
    fun testApkVersionBump() {
        assertTrue("versionCode must be >= 4 for 1.2.0", BuildConfig.VERSION_CODE >= 4)
        assertEquals("1.2.0", BuildConfig.VERSION_NAME)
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

        val best = UpdateManager.pickBestUpdateCandidate(2, rc, sb)
        assertNotNull(best)
        assertEquals(4, best?.versionCode)
        assertEquals("2.2", best?.versionName)
        assertTrue(best?.isMandatory == true)

        // Verify expected Remote Config key constants remain stable
        assertEquals("ofiya_latest_version_code", RemoteConfigUpdateKeys.LATEST_VERSION_CODE)
        assertEquals("ofiya_apk_download_url", RemoteConfigUpdateKeys.APK_DOWNLOAD_URL)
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
        val implementations: List<TranslationStrings> = listOf(SpanishStrings, CatalanStrings, EnglishStrings)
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
        }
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
}
