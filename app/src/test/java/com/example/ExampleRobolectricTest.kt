package com.example

import android.content.Context
import android.content.Intent
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToIndex
import androidx.test.core.app.ApplicationProvider
import com.example.auth.AuthErrorKey
import com.example.auth.AuthManager
import com.example.auth.SessionTokenStore
import com.example.localization.AppLanguage
import com.example.localization.ProvideLocalization
import com.example.localization.SpanishStrings
import com.example.model.ChatConversation
import com.example.model.ChatMessage
import com.example.model.MessageSendStatus
import com.example.notifications.NotificationCenter
import com.example.notifications.OfiYaNotification
import com.example.supabase.SupabaseClient
import com.example.supabase.SupabaseConfig
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.SupportAndSettingsScreen
import com.example.ui.theme.OfiYaTheme
import com.example.update.ManualUpdateCheckStatus
import com.google.firebase.FirebaseOptions
import kotlinx.coroutines.runBlocking
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun `app name and spanish default language on first launch`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        assertEquals("OfiYa", context.getString(R.string.app_name))

        context.getSharedPreferences("ofiya_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val store = SessionTokenStore(context)
        assertEquals(AppLanguage.ES.code, store.languageCode)

        val supabase = SupabaseClient(accessTokenProvider = { store.accessToken })
        val auth = AuthManager(context, store, supabase)
        assertEquals(AppLanguage.ES, auth.currentLanguage.value)

        // Language switch persists across restarts
        auth.setLanguage(AppLanguage.CA)
        assertEquals(AppLanguage.CA.code, store.languageCode)
        val restoredAuth = AuthManager(context, SessionTokenStore(context), supabase)
        assertEquals(AppLanguage.CA, restoredAuth.currentLanguage.value)
    }

    @Test
    fun `email signup and signin succeed without server key error`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("ofiya_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val store = SessionTokenStore(context)

        val mockInterceptor = Interceptor { chain ->
            val req = chain.request()
            val url = req.url.toString()
            val jsonType = "application/json".toMediaType()
            val payload = when {
                url.contains("/auth/v1/signup") || url.contains("/auth/v1/token") -> {
                    """
                    {
                      "access_token": "jwt.header.sig",
                      "refresh_token": "refresh_123",
                      "expires_in": 3600,
                      "user": {
                        "id": "user-uuid-1",
                        "email": "carlos@ofiya.es",
                        "user_metadata": {
                          "display_name": "Carlos Ruiz",
                          "role": "client",
                          "city": "Madrid",
                          "postal_code": "28001"
                        }
                      }
                    }
                    """.trimIndent()
                }
                url.contains("/rest/v1/profiles") && req.method == "GET" -> {
                    """
                    [
                      {
                        "id": "user-uuid-1",
                        "email": "carlos@ofiya.es",
                        "display_name": "Carlos Ruiz",
                        "role": "client",
                        "city": "Madrid",
                        "postal_code": "28001",
                        "notifications_enabled": true
                      }
                    ]
                    """.trimIndent()
                }
                else -> "[]"
            }
            Response.Builder()
                .request(req)
                .protocol(Protocol.HTTP_1_1)
                .code(200)
                .message("OK")
                .body(payload.toResponseBody(jsonType))
                .build()
        }

        val okHttp = OkHttpClient.Builder().addInterceptor(mockInterceptor).build()
        val client = SupabaseClient(accessTokenProvider = { store.accessToken }, client = okHttp)
        val auth = AuthManager(context, store, client)

        assertTrue(SupabaseConfig.isConfigured)

        val signupRes = auth.signUpWithEmail(
            role = "client",
            fullName = "Carlos Ruiz",
            email = "carlos@ofiya.es",
            password = "Password123",
            phone = "+34600111222",
            city = "Madrid",
            postalCode = "28001"
        )
        assertTrue("SignUp should succeed", signupRes.isSuccess)
        assertEquals(AuthErrorKey.NONE, auth.authError.value)
        assertEquals("carlos@ofiya.es", signupRes.getOrNull()?.email)

        val signinRes = auth.signInWithEmail("carlos@ofiya.es", "Password123")
        assertTrue("SignIn should succeed", signinRes.isSuccess)
        assertEquals(AuthErrorKey.NONE, auth.authError.value)
        assertNotNull(store.accessToken)
    }

    @Test
    fun `google signin passes supabase config check`() = runBlocking {
        val context = ApplicationProvider.getApplicationContext<Context>()
        context.getSharedPreferences("ofiya_prefs", Context.MODE_PRIVATE).edit().clear().commit()
        val store = SessionTokenStore(context)
        val client = SupabaseClient(accessTokenProvider = { store.accessToken })
        val auth = AuthManager(context, store, client)

        val activity = Robolectric.buildActivity(MainActivity::class.java).create().get()
        auth.signInWithGoogle(activity, role = "client")
        assertNotEquals(
            "Google Sign-In must never fail with SUPABASE_NOT_CONFIGURED",
            AuthErrorKey.SUPABASE_NOT_CONFIGURED,
            auth.authError.value
        )
    }

    @Test
    fun `notification deep link parser supports message and request extras`() {
        val msgIntent = Intent().apply {
            putExtra(NotificationCenter.EXTRA_PUSH_TYPE, "message")
            putExtra(NotificationCenter.EXTRA_REQUEST_ID, "req-42")
            putExtra(NotificationCenter.EXTRA_SENDER_NAME, "Lucía")
        }
        val parsed = NotificationCenter.parseDeepLink(msgIntent)
        assertNotNull(parsed)
        assertEquals("message", parsed?.type)
        assertEquals("req-42", parsed?.requestId)
        assertEquals("Lucía", parsed?.senderName)
    }

    @Test
    fun `messenger conversations screen renders unread count and opens thread`() {
        var clickedConvId = ""
        val convs = listOf(
            ChatConversation(
                requestId = "req-100",
                peerId = "pro-1",
                peerName = "Pedro Fontanería",
                craft = "plumber",
                lastMessage = "Voy para allá",
                lastTimestampMillis = 1_700_000_000_000L,
                unreadCount = 3,
                requestTitle = "Reparación tubería"
            )
        )

        composeRule.setContent {
            ProvideLocalization(currentLanguage = AppLanguage.ES) {
                OfiYaTheme {
                    ConversationsScreen(
                        conversations = convs,
                        isRealtimeConnected = true,
                        onConversationClick = { clickedConvId = it.requestId },
                        onBackClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Pedro Fontanería").assertIsDisplayed()
        composeRule.onNodeWithText("3").assertIsDisplayed()
        composeRule.onNodeWithTag("conversation_card_req-100").performClick()
        assertEquals("req-100", clickedConvId)
    }

    @Test
    fun `chat screen supports older pagination and failed message retry`() {
        var retriedMsgId = ""
        var loadedOlder = false
        val msgs = listOf(
            ChatMessage(
                id = "msg-failed-1",
                requestId = "req-100",
                senderId = "me",
                receiverId = "pro-1",
                senderName = "Yo",
                text = "Hola Pedro",
                timestampMillis = 1_700_000_005_000L,
                sendStatus = MessageSendStatus.FAILED
            )
        )

        composeRule.setContent {
            ProvideLocalization(currentLanguage = AppLanguage.ES) {
                OfiYaTheme {
                    ChatScreen(
                        chatTitle = "Pedro Fontanería",
                        chatSubtitle = "Chat",
                        phoneNumber = "+34600000000",
                        messages = msgs,
                        currentUserId = "me",
                        currentUserName = "Yo",
                        hasMoreMessages = true,
                        isRealtimeConnected = true,
                        onBackClick = {},
                        onSendMessage = {},
                        onLoadOlderMessages = { loadedOlder = true },
                        onRetryMessage = { retriedMsgId = it }
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("chat_load_older_button").performClick()
        assertTrue(loadedOlder)
        composeRule.onNodeWithTag("chat_retry_msg-failed-1").performClick()
        assertEquals("msg-failed-1", retriedMsgId)
    }

    @Test
    fun `notifications card click triggers handler`() {
        var clickedNotifId = ""
        val sampleNotif = OfiYaNotification(
            id = "notif-1",
            title = "Nuevo mensaje",
            body = "Tienes una respuesta",
            type = "message",
            requestId = "req-1",
            read = false
        )

        composeRule.setContent {
            ProvideLocalization(currentLanguage = AppLanguage.ES) {
                OfiYaTheme {
                    NotificationsScreen(
                        notifications = listOf(sampleNotif),
                        onNotificationClick = { clickedNotifId = it.id },
                        onBackClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("notification_card_notif-1").performClick()
        assertEquals("notif-1", clickedNotifId)
    }

    @Test
    fun `settings manual update check displays status and triggers check`() {
        var updateCheckClicked = false

        composeRule.setContent {
            ProvideLocalization(currentLanguage = AppLanguage.ES) {
                OfiYaTheme {
                    SupportAndSettingsScreen(
                        currentUser = null,
                        manualUpdateStatus = ManualUpdateCheckStatus.UP_TO_DATE,
                        onCheckUpdates = { updateCheckClicked = true },
                        onLanguageChange = {},
                        onSubmitTicket = {},
                        onSignOut = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("settings_list").performScrollToIndex(5)
        composeRule.waitForIdle()
        composeRule.onNodeWithText(SpanishStrings.appUpToDateMsg).assertIsDisplayed()
        composeRule.onNodeWithTag("settings_check_updates_button").performClick()
        assertTrue(updateCheckClicked)
    }

    @Test
    fun `firebase options from google-services json are valid and initFcm is safe`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val options = FirebaseOptions.fromResource(context)
        assertNotNull("google-services.json resources must produce FirebaseOptions", options)
        assertEquals("ofiya-48d4e", options?.projectId)
        assertEquals("1:1029874944668:android:efefcde7b0fc2b9ba1f9a9", options?.applicationId)
        assertEquals("1029874944668", options?.gcmSenderId)
        assertTrue("apiKey must not be blank", !options?.apiKey.isNullOrBlank())
        assertTrue(NotificationCenter.hasValidFirebaseOptions(options))

        // Must never crash in emulator/preview or JVM/Robolectric
        NotificationCenter.initFcm(context)
    }
}
