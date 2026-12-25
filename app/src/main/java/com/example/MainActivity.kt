package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Dashboard
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.v5.CrashGuard
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.localization.ProvideLocalization
import com.example.model.AppVersionInfo
import com.example.model.Craftsman
import com.example.notifications.NotificationCenter
import com.example.notifications.NotificationTemplateHelper
import com.example.notifications.PushDeepLink
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.components.SpainInteractiveMap
import com.example.ui.screens.AdminPanelScreen
import com.example.ui.screens.AdminV23QueuesScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ChatScreen
import com.example.ui.screens.ClientHomeScreen
import com.example.ui.screens.ClientRequestsScreen
import com.example.ui.screens.ConversationsScreen
import com.example.ui.screens.CraftsmanDashboardScreen
import com.example.ui.screens.CraftsmanProfileScreen
import com.example.ui.screens.CraftsmanSubscriptionScreen
import com.example.ui.screens.CustomerV23HubScreen
import com.example.ui.screens.FavouritesScreen
import com.example.ui.screens.LanguagePickerScreen
import com.example.ui.screens.NewBookingScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProV23HubScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.SupportAndSettingsScreen
import com.example.ui.screens.TradesDirectoryScreen
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream200
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.OfiYaTheme
import com.example.ui.theme.StatusError
import com.example.auth.GoogleAuthHelper
import com.example.model.ServiceRequest
import com.example.update.ApkUpdateState
import kotlinx.coroutines.flow.MutableStateFlow

class MainActivity : ComponentActivity() {

    private val viewModel: OfiYaViewModel by viewModels()
    private val pendingDeepLink = MutableStateFlow<PushDeepLink?>(null)
    private val pendingOAuthUri = MutableStateFlow<String?>(null)

    private fun handleIncomingIntent(incoming: Intent?) {
        if (incoming == null) return
        val dataStr = incoming.dataString
        if (GoogleAuthHelper.parseOAuthCallbackUri(dataStr) !is GoogleAuthHelper.OAuthCallbackResult.Ignored) {
            pendingOAuthUri.value = dataStr
            incoming.data = null
            return
        }
        pendingDeepLink.value = NotificationCenter.parseDeepLink(incoming)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        enableEdgeToEdge()

        handleIncomingIntent(intent)

        setContent {
            val currentLanguage by viewModel.currentLanguage.collectAsState()
            val reducedMotionEnabled by viewModel.reducedMotionEnabled.collectAsState()
            val deepLink by pendingDeepLink.collectAsState()
            val oauthUri by pendingOAuthUri.collectAsState()

            ProvideLocalization(currentLanguage = currentLanguage) {
                OfiYaTheme(
                    darkTheme = isSystemInDarkTheme(),
                    userReducedMotion = reducedMotionEnabled
                ) {
                    OfiYaApp(
                        viewModel = viewModel,
                        pendingDeepLink = deepLink,
                        onDeepLinkConsumed = { pendingDeepLink.value = null },
                        pendingOAuthUri = oauthUri,
                        onOAuthUriConsumed = { pendingOAuthUri.value = null }
                    )
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleIncomingIntent(intent)
    }
}

@Composable
fun OfiYaApp(
    viewModel: OfiYaViewModel,
    pendingDeepLink: PushDeepLink?,
    onDeepLinkConsumed: () -> Unit,
    pendingOAuthUri: String? = null,
    onOAuthUriConsumed: () -> Unit = {}
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current

    val currentUser by viewModel.currentUser.collectAsState()
    val currentRoute by viewModel.currentRoute.collectAsState()
    val selectedTab by viewModel.selectedTab.collectAsState()
    val authLoading by viewModel.authLoading.collectAsState()
    val authError by viewModel.authError.collectAsState()
    val authErrorDetail by viewModel.authErrorDetail.collectAsState()
    val authNeedsEmailCheck by viewModel.authInfoNeedsEmailCheck.collectAsState()
    val isGuestMode by viewModel.isGuestMode.collectAsState()

    val tokenStore = remember { com.example.auth.SessionTokenStore(context) }
    val user = currentUser
    var showPostLoginRoleChoice by remember(user?.id) {
        mutableStateOf(user != null && !tokenStore.hasCompletedRoleChoice(user.id))
    }
    if (showPostLoginRoleChoice && user != null) {
        PostSignInRoleChoiceDialog(
            onSelectRole = { chosenRole ->
                viewModel.updateUserRole(chosenRole)
                tokenStore.setRoleChoiceCompleted(user.id, true)
                showPostLoginRoleChoice = false
                if (chosenRole == "craftsman") {
                    viewModel.selectTab(3)
                    viewModel.navigateTo(NavRoute.ProV23Hub(initialTab = "verify"))
                }
            }
        )
    }

    val isCatalogLoading by viewModel.isCatalogLoading.collectAsState()
    val hasCatalogError by viewModel.hasCatalogError.collectAsState()
    val isShowingCachedData by viewModel.isShowingCachedData.collectAsState()
    val isUsingSeedFallback by viewModel.isUsingSeedFallback.collectAsState()
    val actionErrorKey by viewModel.actionErrorKey.collectAsState()

    val appUpdateInfo by viewModel.appUpdateInfo.collectAsState()
    val updateDismissed by viewModel.updateDismissed.collectAsState()
    val downloadState by viewModel.downloadState.collectAsState()
    val manualUpdateCheckStatus by viewModel.manualUpdateCheckStatus.collectAsState()
    val isRealtimeConnected by viewModel.isRealtimeConnected.collectAsState()
    val pendingTradeSearch by viewModel.pendingTradeSearch.collectAsState()
    val reducedMotionEnabled by viewModel.reducedMotionEnabled.collectAsState()
    val landingBaseUrl by viewModel.landingBaseUrl.collectAsState()
    val landingSaving by viewModel.landingSaving.collectAsState()
    val notificationPrefs by viewModel.notificationPrefs.collectAsState()
    val testPushFeedback by viewModel.testPushFeedback.collectAsState()

    val recoveredCrashNotice = remember { CrashGuard.consumePendingCrashNotice(context) }
    var showCrashBanner by remember { mutableStateOf(recoveredCrashNotice != null) }

    val fcmToken by NotificationCenter.fcmToken.collectAsState()
    val notifications by NotificationCenter.notifications.collectAsState()
    val unreadNotificationsCount = notifications.count { !it.read }

    val uid = currentUser?.id.orEmpty()
    val unreadMessagesCount by viewModel.repository.observeTotalUnreadMessages(uid)
        .collectAsState(initial = 0)
    val conversations by viewModel.repository.observeConversations(uid)
        .collectAsState(initial = emptyList())

    val craftsmen by viewModel.repository.observeCraftsmen().collectAsState(initial = emptyList())
    val requests by viewModel.repository.observeAllRequests().collectAsState(initial = emptyList())
    val users by viewModel.repository.observeUsers().collectAsState(initial = emptyList())
    val supportTickets by viewModel.repository.observeSupportTickets().collectAsState(initial = emptyList())
    val supportLoading by viewModel.repository.observeSupportLoading().collectAsState(initial = false)
    val supportLoadError by viewModel.repository.observeSupportLoadError().collectAsState(initial = false)
    val moderationReports by viewModel.repository.observeModerationReports().collectAsState(initial = emptyList())
    val favouriteIds by viewModel.repository.observeFavourites().collectAsState(initial = emptySet())
    val allReviews by viewModel.repository.observeAllReviews().collectAsState(initial = emptyList())
    val reviewedRequestIds = remember(allReviews) {
        allReviews.mapNotNull { it.requestId.takeIf { id -> id.isNotBlank() } }.toSet()
    }
    var adminOpenDisputesCount by remember { mutableStateOf(0) }
    LaunchedEffect(selectedTab, currentUser?.role) {
        if (currentUser?.role == "admin" && selectedTab == 3) {
            adminOpenDisputesCount = viewModel.fetchOpenDisputesCountForAdmin()
        }
    }

    val currentDownloadState by rememberUpdatedState(downloadState)
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                if (currentDownloadState is ApkUpdateState.NeedsInstallPermission &&
                    Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                    context.packageManager.canRequestPackageInstalls()
                ) {
                    viewModel.retryInstallIfPermitted()
                }
                viewModel.checkForUpdatesOnResume()
                if (currentUser != null) {
                    viewModel.pollNotificationsNow()
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val snackbarHostState = remember { SnackbarHostState() }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            NotificationCenter.initFcm(context)
        }
    }

    val requestPushPermissionIfNeeded: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    // Sync FCM token to the logged-in user's profile (Supabase profiles table)
    LaunchedEffect(fcmToken, currentUser?.id) {
        if (fcmToken.isNotBlank() && currentUser != null) {
            viewModel.syncFcmTokenIfNeeded(fcmToken)
        }
    }

    // Handle browser OAuth deep-link callback (`ofiya://auth`)
    LaunchedEffect(pendingOAuthUri) {
        if (!pendingOAuthUri.isNullOrBlank()) {
            viewModel.handleOAuthCallbackUri(pendingOAuthUri)
            onOAuthUriConsumed()
        }
    }

    // Handle FCM notification tap deep-link once authenticated
    LaunchedEffect(pendingDeepLink, currentUser?.id) {
        if (pendingDeepLink != null && currentUser != null) {
            viewModel.handleDeepLink(pendingDeepLink)
            onDeepLinkConsumed()
        }
    }

    // Request notification permission once user enters main marketplace
    LaunchedEffect(currentRoute) {
        if (currentRoute is NavRoute.Main) {
            requestPushPermissionIfNeeded()
        }
    }

    // Display localized action errors (e.g. subscription blocked, network failure)
    LaunchedEffect(actionErrorKey) {
        val key = actionErrorKey ?: return@LaunchedEffect
        val message = when (key) {
            "subscription_required" -> strings.subscriptionBlockedAcceptError
            "save_failed" -> strings.errorSaveFailed
            else -> strings.errorNetwork
        }
        snackbarHostState.showSnackbar(message)
        viewModel.clearActionError()
    }

    val reducedMotion = LocalReducedMotion.current

    val resolveSafePeerPhone: (requestId: String, peerId: String) -> String = remember(requests, craftsmen, uid) {
        { reqId, peerId ->
            if (uid.isBlank()) {
                ""
            } else {
                val allowedStatuses = setOf("accepted", "in_progress", "completed")
                val matchingReq = requests.firstOrNull { it.id == reqId }
                    ?: requests.firstOrNull { req ->
                        req.status in allowedStatuses &&
                            ((req.clientId == uid && (req.craftsmanId == peerId || craftsmen.any { c -> c.id == req.craftsmanId && c.userId == peerId })) ||
                                (req.clientId == peerId && (req.craftsmanId == uid || craftsmen.any { c -> c.id == req.craftsmanId && c.userId == uid })))
                    }
                if (matchingReq == null || matchingReq.status !in allowedStatuses) {
                    ""
                } else if (matchingReq.clientId == uid) {
                    craftsmen.firstOrNull { it.id == matchingReq.craftsmanId || it.userId == matchingReq.craftsmanId }
                        ?.phone.orEmpty()
                } else {
                    matchingReq.clientPhone
                }
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AnimatedContent(
            targetState = currentRoute,
            transitionSpec = {
                if (reducedMotion) {
                    fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                } else {
                    (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 12 }) togetherWith
                        (fadeOut(tween(180)) + slideOutHorizontally(tween(180)) { -it / 16 })
                }
            },
            label = "screen_transition"
        ) { route ->
            when (route) {
                is NavRoute.Splash -> {
                    SplashScreen(
                        onContinue = { viewModel.onSplashFinished() }
                    )
                }

                is NavRoute.LanguagePicker -> {
                    LanguagePickerScreen(
                        initialLanguage = currentLanguage,
                        onPreviewLanguage = { lang -> viewModel.setLanguage(lang) },
                        onConfirmLanguage = { lang -> viewModel.completeLanguagePicker(lang) }
                    )
                }

                is NavRoute.Onboarding -> {
                    OnboardingScreen(
                        onFinish = { viewModel.onOnboardingFinished() }
                    )
                }

                is NavRoute.Auth -> {
                    AuthScreen(
                        isLoading = authLoading,
                        authError = authError,
                        authErrorDetail = authErrorDetail,
                        needsEmailCheck = authNeedsEmailCheck,
                        onClearFeedback = { viewModel.authManager.clearAuthFeedback() },
                        onGoogleSignIn = { activity, role, clearStateFirst ->
                            viewModel.signInWithGoogle(activity, role, clearStateFirst = clearStateFirst)
                        },
                        onGoogleBrowserSignIn = { activity, role ->
                            viewModel.launchGoogleBrowserOAuth(activity, role)
                        },
                        onEmailLogin = { email, password ->
                            viewModel.signInWithEmail(email, password)
                        },
                        onEmailSignUp = { role, fullName, email, password, phone, city, postalCode, craft, hourlyRate ->
                            viewModel.signUpWithEmail(
                                role = role,
                                fullName = fullName,
                                email = email,
                                password = password,
                                phone = phone,
                                city = city,
                                postalCode = postalCode,
                                craft = craft,
                                hourlyRate = hourlyRate
                            )
                        },
                        onLanguageChange = { lang ->
                            viewModel.setLanguage(lang)
                        },
                        onCancelAuth = {
                            viewModel.cancelActiveAuth()
                        },
                        onExploreAsGuest = {
                            viewModel.enterGuestMode()
                        }
                    )
                }

                is NavRoute.Main -> {
                    val isCraftsman = currentUser?.role == "craftsman"
                    val isAdmin = currentUser?.role == "admin"

                    Scaffold(
                        modifier = Modifier.fillMaxSize(),
                        snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                        bottomBar = {
                            Surface(
                                color = Charcoal900,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, Charcoal800)
                            ) {
                                NavigationBar(
                                    containerColor = Charcoal900,
                                    contentColor = Cream200,
                                    tonalElevation = 0.dp,
                                    modifier = Modifier.navigationBarsPadding()
                                ) {
                                    NavigationBarItem(
                                        selected = selectedTab == 0,
                                        onClick = { viewModel.selectTab(0) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Home,
                                                contentDescription = strings.navHome,
                                                tint = if (selectedTab == 0) AmberPrimary else Cream200
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = strings.navHome,
                                                fontSize = 10.sp,
                                                color = if (selectedTab == 0) AmberPrimary else Cream200,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                    )

                                    NavigationBarItem(
                                        selected = selectedTab == 1,
                                        onClick = { viewModel.selectTab(1) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Map,
                                                contentDescription = strings.navMap,
                                                tint = if (selectedTab == 1) AmberPrimary else Cream200
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = strings.navMap,
                                                fontSize = 10.sp,
                                                color = if (selectedTab == 1) AmberPrimary else Cream200,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                    )

                                    NavigationBarItem(
                                        selected = selectedTab == 2,
                                        onClick = { viewModel.selectTab(2) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Assignment,
                                                contentDescription = strings.navRequests,
                                                tint = if (selectedTab == 2) AmberPrimary else Cream200
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = strings.navRequests,
                                                fontSize = 10.sp,
                                                color = if (selectedTab == 2) AmberPrimary else Cream200,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                    )

                                    if (isCraftsman) {
                                        NavigationBarItem(
                                            selected = selectedTab == 3,
                                            onClick = { viewModel.selectTab(3) },
                                            icon = {
                                                Icon(
                                                    imageVector = Icons.Default.Dashboard,
                                                    contentDescription = strings.navProPanel,
                                                    tint = if (selectedTab == 3) AmberPrimary else Cream200
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = strings.navProPanel,
                                                    fontSize = 10.sp,
                                                    color = if (selectedTab == 3) AmberPrimary else Cream200,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                        )
                                    } else if (isAdmin) {
                                        NavigationBarItem(
                                            selected = selectedTab == 3,
                                            onClick = { viewModel.selectTab(3) },
                                            icon = {
                                                Icon(
                                                    imageVector = Icons.Default.AdminPanelSettings,
                                                    contentDescription = strings.navAdmin,
                                                    tint = if (selectedTab == 3) AmberPrimary else Cream200
                                                )
                                            },
                                            label = {
                                                Text(
                                                    text = strings.navAdmin,
                                                    fontSize = 10.sp,
                                                    color = if (selectedTab == 3) AmberPrimary else Cream200,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            },
                                            colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                        )
                                    }

                                    NavigationBarItem(
                                        selected = selectedTab == 4,
                                        onClick = { viewModel.selectTab(4) },
                                        icon = {
                                            Icon(
                                                imageVector = Icons.Default.Settings,
                                                contentDescription = strings.navProfile,
                                                tint = if (selectedTab == 4) AmberPrimary else Cream200
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = strings.navProfile,
                                                fontSize = 10.sp,
                                                color = if (selectedTab == 4) AmberPrimary else Cream200,
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(indicatorColor = Charcoal800)
                                    )
                                }
                            }
                        }
                    ) { innerPadding ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(innerPadding)
                        ) {
                            if (showCrashBanner) {
                                Surface(
                                    color = Charcoal900,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 8.dp)
                                        .testTag("crash_recovered_banner")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Info,
                                            contentDescription = null,
                                            tint = AmberPrimary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(
                                            text = if (!recoveredCrashNotice.isNullOrBlank()) {
                                                "${strings.crashRecoveredBanner} (Ref: $recoveredCrashNotice)"
                                            } else {
                                                strings.crashRecoveredBanner
                                            },
                                            fontSize = 12.sp,
                                            color = Color.White,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        TextButton(
                                            onClick = { showCrashBanner = false },
                                            modifier = Modifier.testTag("dismiss_crash_banner_btn")
                                        ) {
                                            Text(
                                                text = strings.close,
                                                color = AmberPrimary,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 12.sp
                                            )
                                        }
                                    }
                                }
                            }

                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                            ) {
                                AnimatedContent(
                                    targetState = selectedTab,
                                    transitionSpec = {
                                        if (reducedMotion) {
                                            fadeIn(tween(0)) togetherWith fadeOut(tween(0))
                                        } else {
                                            fadeIn(tween(180)) togetherWith fadeOut(tween(140))
                                        }
                                    },
                                    label = "main_tab_transition"
                                ) { activeTab ->
                                    when (activeTab) {
                                        0 -> {
                                            ClientHomeScreen(
                                                craftsmen = craftsmen,
                                                userCity = currentUser?.city ?: "Madrid",
                                                isGuest = isGuestMode || currentUser == null,
                                                unreadNotificationCount = unreadNotificationsCount,
                                                unreadMessageCount = unreadMessagesCount,
                                                isLoading = isCatalogLoading,
                                                hasError = hasCatalogError,
                                                isShowingCachedData = isShowingCachedData,
                                                isUsingSeedFallback = isUsingSeedFallback,
                                                onRefresh = { viewModel.refreshAll() },
                                                onLanguageChange = { lang -> viewModel.setLanguage(lang) },
                                                onSignInClick = { viewModel.exitGuestModeToAuth() },
                                                onCraftsmanClick = { craftsman ->
                                                    viewModel.navigateTo(NavRoute.CraftsmanDetail(craftsman.id))
                                                },
                                        onBookServiceClick = { craftsman ->
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.navigateTo(NavRoute.NewBooking(craftsman.id))
                                            }
                                        },
                                        onOpenNotifications = {
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.navigateTo(NavRoute.Notifications)
                                            }
                                        },
                                        onOpenMessages = {
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.navigateTo(NavRoute.Conversations)
                                            }
                                        },
                                        onOpenFavourites = {
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.navigateTo(NavRoute.Favourites)
                                            }
                                        },
                                        onOpenTradesDirectory = {
                                            viewModel.navigateTo(NavRoute.TradesDirectory)
                                        },
                                        onOpenCustomerHub = {
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.navigateTo(NavRoute.CustomerV23Hub)
                                            }
                                        },
                                        favouriteIds = favouriteIds,
                                        onToggleFavourite = { craftsmanId ->
                                            if (isGuestMode || currentUser == null) {
                                                viewModel.exitGuestModeToAuth()
                                            } else {
                                                viewModel.toggleFavourite(craftsmanId)
                                            }
                                        },
                                        pendingTradeSearch = pendingTradeSearch,
                                        onPendingTradeSearchConsumed = {
                                            viewModel.consumePendingTradeSearch()
                                        }
                                    )
                                }

                                1 -> {
                                    SpainInteractiveMap(
                                        craftsmen = craftsmen.filter { it.isProAccessAllowed() },
                                        onCraftsmanClick = { craftsman ->
                                            viewModel.navigateTo(NavRoute.CraftsmanDetail(craftsman.id))
                                        }
                                    )
                                }

                                2 -> {
                                    if (isGuestMode || currentUser == null) {
                                        GuestRequestsGateCard(
                                            title = strings.guestRequestsTitle,
                                            description = strings.guestRequestsDesc,
                                            ctaLabel = strings.guestSignInCta,
                                            onSignInClick = { viewModel.exitGuestModeToAuth() }
                                        )
                                    } else {
                                        val myCraftsmanId = craftsmen.firstOrNull {
                                            it.userId == uid || it.id == uid
                                        }?.id ?: uid

                                        val userRequests = if (isCraftsman) {
                                            requests.filter { it.craftsmanId == myCraftsmanId || it.clientId == uid }
                                        } else {
                                            requests.filter { it.clientId == uid }
                                        }

                                        ClientRequestsScreen(
                                            requests = userRequests,
                                            reviewedRequestIds = reviewedRequestIds,
                                            unreadMessageCount = unreadMessagesCount,
                                            isShowingCachedData = isShowingCachedData,
                                            onRefresh = { viewModel.refreshAll() },
                                            onOpenMessages = {
                                                viewModel.navigateTo(NavRoute.Conversations)
                                            },
                                            onOpenChat = { req ->
                                                val peerTitle = if (req.clientId == uid) req.craftsmanName else req.clientName
                                                val peerId = if (req.clientId == uid) req.craftsmanId else req.clientId
                                                viewModel.navigateTo(
                                                    NavRoute.Chat(
                                                        reqId = req.id,
                                                        title = peerTitle,
                                                        phone = resolveSafePeerPhone(req.id, peerId),
                                                        peerId = peerId
                                                    )
                                                )
                                            },
                                            onSubmitReview = { rev ->
                                                viewModel.addReview(rev)
                                            },
                                            onSubmitDispute = { reqId, reason, details ->
                                                viewModel.submitDispute(reqId, reason, details)
                                            }
                                        )
                                    }
                                }

                                3 -> {
                                    if (isCraftsman) {
                                        val uid = currentUser?.id.orEmpty()
                                        val currentCraftsman = craftsmen.firstOrNull {
                                            it.userId == uid || it.id == uid
                                        }
                                        if (currentCraftsman != null) {
                                            val proRequests = requests.filter { it.craftsmanId == currentCraftsman.id }
                                            CraftsmanDashboardScreen(
                                                craftsman = currentCraftsman,
                                                requests = proRequests,
                                                unreadMessageCount = unreadMessagesCount,
                                                onOpenMessages = {
                                                    viewModel.navigateTo(NavRoute.Conversations)
                                                },
                                                onRequestStatusChange = { reqId, status ->
                                                    viewModel.updateRequestStatus(reqId, status)
                                                },
                                                onCompleteWithCode = { reqId, code ->
                                                    viewModel.completeRequestWithCode(reqId, code)
                                                },
                                                onOpenSubscriptionClick = {
                                                    viewModel.navigateTo(NavRoute.CraftsmanSubscription)
                                                },
                                                onOpenChatClick = { req ->
                                                    viewModel.navigateTo(
                                                        NavRoute.Chat(
                                                            reqId = req.id,
                                                            title = req.clientName,
                                                            phone = req.clientPhone,
                                                            peerId = req.clientId
                                                        )
                                                    )
                                                },
                                                onOpenServiceAreaMap = {
                                                    viewModel.selectTab(1)
                                                },
                                                onOpenProHub = {
                                                    viewModel.navigateTo(NavRoute.ProV23Hub())
                                                },
                                                onOpenVerifyIdentity = {
                                                    viewModel.navigateTo(NavRoute.ProV23Hub(initialTab = "verify"))
                                                },
                                                onUpdateProfile = { bio, rate, city, cp, radius, avail, portfolioUrl ->
                                                    viewModel.updateCraftsmanProfile(
                                                        craftsmanId = currentCraftsman.id,
                                                        bio = bio,
                                                        pricePerHour = rate,
                                                        city = city,
                                                        postalCode = cp,
                                                        serviceRadiusKm = radius,
                                                        availability = avail,
                                                        newPortfolioUrl = portfolioUrl
                                                    )
                                                },
                                                onUploadPortfolioPhoto = { photo ->
                                                    viewModel.uploadPortfolioPhoto(currentCraftsman.id, photo)
                                                },
                                                onRemovePortfolioImage = { imageUrl ->
                                                    viewModel.removePortfolioImage(currentCraftsman.id, imageUrl)
                                                }
                                            )
                                        } else if (isCatalogLoading) {
                                            Box(
                                                modifier = Modifier.fillMaxSize(),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                CircularProgressIndicator(color = AmberPrimary)
                                            }
                                        } else {
                                            MissingEntityState(
                                                message = strings.profileNotFoundLabel,
                                                retryLabel = strings.retryBtn,
                                                backLabel = strings.back,
                                                onRetry = { viewModel.refreshAll() },
                                                onBack = { viewModel.selectTab(0) }
                                            )
                                        }
                                    } else if (isAdmin) {
                                        AdminPanelScreen(
                                            craftsmen = craftsmen,
                                            users = users,
                                            supportTickets = supportTickets,
                                            moderationReports = moderationReports,
                                            allRequests = requests,
                                            openDisputesCount = adminOpenDisputesCount,
                                            landingBaseUrl = landingBaseUrl,
                                            landingSaving = landingSaving,
                                            onRefreshLandingConfig = { viewModel.loadLandingBaseUrl() },
                                            onSaveLandingBaseUrl = { url, onDone ->
                                                viewModel.saveLandingBaseUrl(url, onDone)
                                            },
                                            onVerifyCraftsman = { id, verified ->
                                                viewModel.verifyCraftsman(id, verified)
                                            },
                                            onResolveTicket = { ticketId ->
                                                viewModel.resolveSupportTicket(ticketId)
                                            },
                                            onReplyToTicket = { ticketId, body ->
                                                viewModel.replyToSupportTicket(ticketId, body)
                                            },
                                            onResolveReport = { reportId ->
                                                viewModel.resolveModerationReport(reportId)
                                            },
                                            onOpenAdminQueues = {
                                                viewModel.navigateTo(NavRoute.AdminV23Queues)
                                            },
                                            onFetchErrorReports = {
                                                when (val res = viewModel.v23Client.fetchErrorReports()) {
                                                    is com.example.data.V23Result.Ok -> Result.success(res.data)
                                                    is com.example.data.V23Result.Err -> Result.failure(IllegalStateException(res.message))
                                                }
                                            },
                                            onUpdateErrorStatus = { fp, status ->
                                                when (val res = viewModel.v23Client.updateErrorReportStatusByFingerprint(fp, status)) {
                                                    is com.example.data.V23Result.Ok -> Result.success(Unit)
                                                    is com.example.data.V23Result.Err -> Result.failure(IllegalStateException(res.message))
                                                }
                                            },
                                            v23Client = viewModel.v23Client,
                                            currentUserId = uid,
                                            testPushFeedback = testPushFeedback,
                                            onSendTestPush = { viewModel.sendTestNotification() },
                                            onFetchAdminSubscriptions = { viewModel.fetchAdminSubscriptionsForAdmin() },
                                            onUpdateAdminSubscription = { entry, newStatus ->
                                                viewModel.updateAdminSubscriptionForAdmin(entry, newStatus)
                                            },
                                            onFetchAdminAppVersions = { viewModel.fetchAdminAppVersionsForAdmin() }
                                        )
                                    } else {
                                        SpainInteractiveMap(
                                            craftsmen = craftsmen.filter { it.isProAccessAllowed() },
                                            onCraftsmanClick = { craftsman ->
                                                viewModel.navigateTo(NavRoute.CraftsmanDetail(craftsman.id))
                                            }
                                        )
                                    }
                                }

                                4 -> {
                                    val userRequests = requests.filter { it.clientId == uid || it.craftsmanId == uid }
                                    SupportAndSettingsScreen(
                                        currentUser = currentUser,
                                        userRequests = userRequests,
                                        favouriteIds = favouriteIds,
                                        supportTickets = supportTickets,
                                        isSupportLoading = supportLoading,
                                        hasSupportLoadError = supportLoadError,
                                        manualUpdateStatus = manualUpdateCheckStatus,
                                        reducedMotionEnabled = reducedMotionEnabled,
                                        onToggleReducedMotion = { enabled ->
                                            viewModel.setReducedMotion(enabled)
                                        },
                                        onSignInClick = { viewModel.exitGuestModeToAuth() },
                                        onCheckUpdates = { viewModel.checkUpdatesManually() },
                                        onLanguageChange = { lang ->
                                            viewModel.setLanguage(lang)
                                        },
                                        onUpdateUserProfile = { name, city, cp, phone ->
                                            viewModel.authManager.updateUserProfile(name, city, cp, phone)
                                        },
                                        onUpdateUserRole = { role ->
                                            viewModel.updateUserRole(role)
                                        },
                                        onToggleNotifications = { enabled ->
                                            viewModel.authManager.toggleNotifications(enabled)
                                            viewModel.updateNotificationPreferences(notificationPrefs.copy(globalEnabled = enabled))
                                            if (enabled) requestPushPermissionIfNeeded()
                                        },
                                        notificationPrefs = notificationPrefs,
                                        onUpdateNotificationPrefs = { newPrefs ->
                                            viewModel.updateNotificationPreferences(newPrefs)
                                            if (currentUser?.notificationsEnabled != newPrefs.globalEnabled) {
                                                viewModel.authManager.toggleNotifications(newPrefs.globalEnabled)
                                            }
                                            if (newPrefs.globalEnabled) requestPushPermissionIfNeeded()
                                        },
                                        testPushFeedback = testPushFeedback,
                                        onSendTestNotification = {
                                            viewModel.sendTestNotification()
                                        },
                                        onSubmitTicket = { ticket ->
                                            viewModel.submitSupportTicket(ticket)
                                        },
                                        onRefreshSupportTickets = {
                                            viewModel.refreshSupportTickets()
                                        },
                                        onRetryPendingTickets = {
                                            viewModel.retryPendingSupportTickets()
                                        },
                                        onUploadSupportPhoto = { photo ->
                                            viewModel.uploadSupportPhoto(photo)
                                        },
                                        onReplyToTicket = { ticketId, body ->
                                            viewModel.replyToSupportTicket(ticketId, body)
                                        },
                                        onRequestAccountDeletion = { reason ->
                                            viewModel.submitAccountDeletionRequest(reason)
                                        },
                                        onSignOut = {
                                            viewModel.signOut()
                                        },
                                        onSignOutAllSessions = {
                                            viewModel.signOutAllSessions()
                                        }
                                    )
                                }
                                    }
                                }
                            }
                        }
                    }
                }

                is NavRoute.CraftsmanDetail -> {
                    BackHandler { viewModel.navigateBack() }
                    LaunchedEffect(route.craftsmanId) {
                        viewModel.loadCraftsmanReviews(route.craftsmanId)
                    }
                    val detailCraftsman = craftsmen.firstOrNull { it.id == route.craftsmanId }
                    if (detailCraftsman == null) {
                        if (isCatalogLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AmberPrimary)
                            }
                        } else {
                            MissingEntityState(
                                message = strings.profileNotFoundLabel,
                                retryLabel = strings.retryBtn,
                                backLabel = strings.back,
                                onRetry = { viewModel.refreshAll() },
                                onBack = { viewModel.navigateBack() }
                            )
                        }
                    } else {
                        val reviews by viewModel.repository.observeReviewsForCraftsman(detailCraftsman.id)
                            .collectAsState(initial = emptyList())
                        val hasAcceptedBooking = remember(requests, uid, detailCraftsman.id) {
                            uid.isNotBlank() && requests.any { req ->
                                req.clientId == uid &&
                                    req.craftsmanId == detailCraftsman.id &&
                                    req.status in setOf("accepted", "in_progress", "completed")
                            }
                        }

                        CraftsmanProfileScreen(
                            craftsman = detailCraftsman,
                            reviews = reviews,
                            isFavourite = favouriteIds.contains(detailCraftsman.id),
                            isGuest = isGuestMode || currentUser == null,
                            hasAcceptedBooking = hasAcceptedBooking,
                            onToggleFavourite = {
                                if (isGuestMode || currentUser == null) {
                                    viewModel.exitGuestModeToAuth()
                                } else {
                                    viewModel.toggleFavourite(detailCraftsman.id)
                                }
                            },
                            onBackClick = { viewModel.navigateBack() },
                            onChatClick = { c ->
                                if (isGuestMode || currentUser == null) {
                                    viewModel.exitGuestModeToAuth()
                                } else {
                                    viewModel.navigateTo(
                                        NavRoute.Chat(
                                            reqId = "direct_${c.id}_${currentUser?.id.orEmpty()}",
                                            title = c.name,
                                            phone = if (hasAcceptedBooking) c.phone else "",
                                            peerId = c.userId.ifBlank { c.id }
                                        )
                                    )
                                }
                            },
                            onBookServiceClick = { c ->
                                if (isGuestMode || currentUser == null) {
                                    viewModel.exitGuestModeToAuth()
                                } else {
                                    viewModel.navigateTo(NavRoute.NewBooking(c.id))
                                }
                            },
                            onOpenMapClick = {
                                viewModel.selectTab(1)
                                viewModel.navigateTo(NavRoute.Main)
                            }
                        )
                    }
                }

                is NavRoute.NewBooking -> {
                    BackHandler { viewModel.navigateBack() }
                    val bookingCraftsman = craftsmen.firstOrNull { it.id == route.craftsmanId }
                    val user = currentUser
                    if (bookingCraftsman == null || user == null) {
                        if (isCatalogLoading) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(color = AmberPrimary)
                            }
                        } else {
                            MissingEntityState(
                                message = strings.profileNotFoundLabel,
                                retryLabel = strings.retryBtn,
                                backLabel = strings.back,
                                onRetry = { viewModel.refreshAll() },
                                onBack = { viewModel.navigateBack() }
                            )
                        }
                    } else {
                        NewBookingScreen(
                            craftsman = bookingCraftsman,
                            clientId = user.id,
                            clientName = user.displayName,
                            clientPhone = user.phoneNumber,
                            onBackClick = { viewModel.navigateBack() },
                            onSubmitBooking = { req, photos ->
                                viewModel.submitBookingWithPhotos(req, photos)
                            }
                        )
                    }
                }

                is NavRoute.Chat -> {
                    BackHandler { viewModel.navigateBack() }
                    val messages by viewModel.repository.observeChatMessages(route.reqId)
                        .collectAsState(initial = emptyList())
                    val hasMoreMessages by viewModel.repository.observeHasMoreMessages(route.reqId)
                        .collectAsState(initial = false)
                    val isChatLoading by viewModel.repository.observeChatLoading(route.reqId)
                        .collectAsState(initial = false)
                    val chatUid = currentUser?.id.orEmpty()
                    val uname = currentUser?.displayName.orEmpty()

                    LaunchedEffect(route.reqId, messages.size, chatUid) {
                        if (chatUid.isNotBlank()) {
                            viewModel.markConversationRead(route.reqId)
                        }
                    }

                    ChatScreen(
                        chatTitle = route.title.ifBlank { strings.navChat },
                        chatSubtitle = strings.chatSubtitle,
                        phoneNumber = route.phone,
                        messages = messages,
                        currentUserId = chatUid,
                        currentUserName = uname,
                        hasMoreMessages = hasMoreMessages,
                        isLoading = isChatLoading,
                        isRealtimeConnected = isRealtimeConnected,
                        onBackClick = { viewModel.navigateBack() },
                        onSendMessage = { text ->
                            viewModel.sendMessage(
                                requestId = route.reqId,
                                receiverId = route.peerId,
                                text = text
                            )
                        },
                        onSendPhotoMessage = { caption, photo ->
                            viewModel.uploadChatPhotoAndSend(
                                requestId = route.reqId,
                                receiverId = route.peerId,
                                caption = caption,
                                photo = photo
                            )
                        },
                        onLoadOlderMessages = {
                            viewModel.loadOlderChatMessages(route.reqId)
                        },
                        onRetryMessage = { msgId ->
                            viewModel.retryFailedMessage(route.reqId, msgId)
                        }
                    )
                }

                is NavRoute.Conversations -> {
                    BackHandler { viewModel.navigateBack() }
                    LaunchedEffect(uid) {
                        if (uid.isNotBlank()) {
                            viewModel.repository.refreshConversations(uid)
                        }
                    }
                    ConversationsScreen(
                        conversations = conversations,
                        isRealtimeConnected = isRealtimeConnected,
                        onConversationClick = { conv ->
                            viewModel.navigateTo(
                                NavRoute.Chat(
                                    reqId = conv.requestId,
                                    title = conv.peerName,
                                    phone = resolveSafePeerPhone(conv.requestId, conv.peerId),
                                    peerId = conv.peerId
                                )
                            )
                        },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.CraftsmanSubscription -> {
                    BackHandler { viewModel.navigateBack() }
                    val proUid = currentUser?.id.orEmpty()
                    val currentCraftsman = craftsmen.firstOrNull {
                        it.userId == proUid || it.id == proUid
                    } ?: Craftsman(
                        id = proUid,
                        userId = proUid,
                        name = currentUser?.displayName.orEmpty(),
                        hasActiveSubscription = false,
                        subscriptionStatus = "expired",
                        trialUsed = true,
                        trialDaysRemaining = 0
                    )

                    val canSeePaymentDetails = !isGuestMode && currentUser != null && (
                        currentUser?.role.equals("craftsman", ignoreCase = true) ||
                            currentUser?.role.equals("admin", ignoreCase = true)
                        )
                    val paymentRef = if (currentCraftsman.id.isNotBlank()) {
                        "OFIYA-PRO-${currentCraftsman.id.filter { it.isLetterOrDigit() }.takeLast(8).uppercase()}"
                    } else ""
                    CraftsmanSubscriptionScreen(
                        craftsman = currentCraftsman,
                        canViewPaymentDetails = canSeePaymentDetails,
                        paymentReference = paymentRef,
                        onFetchPaymentDetails = {
                            when (val r = viewModel.v23Client.fetchPaymentDetailsRpc()) {
                                is com.example.data.V23Result.Ok -> Result.success(r.data)
                                is com.example.data.V23Result.Err -> Result.failure(IllegalStateException(r.message))
                            }
                        },
                        onBackClick = { viewModel.navigateBack() },
                        onSaveIban = { iban ->
                            viewModel.saveCraftsmanIban(currentCraftsman.id, iban)
                        },
                        onCancelSubscription = {
                            viewModel.cancelSubscription(currentCraftsman.id)
                        },
                        onActivatePaidPlan = {
                            viewModel.activatePaidSubscription(currentCraftsman.id)
                        }
                    )
                }

                is NavRoute.Notifications -> {
                    BackHandler { viewModel.navigateBack() }
                    NotificationsScreen(
                        notifications = notifications,
                        onNotificationClick = { notif ->
                            viewModel.markSingleNotificationRead(notif.id)
                            val dest = NotificationTemplateHelper.resolveDestination(
                                type = notif.type,
                                userRole = currentUser?.role ?: "client",
                                requestId = notif.requestId
                            )
                            if (dest.routeKey == "chat" && notif.requestId.isNotBlank()) {
                                val matchConv = conversations.firstOrNull { it.requestId == notif.requestId }
                                val peerId = matchConv?.peerId.orEmpty()
                                viewModel.navigateTo(
                                    NavRoute.Chat(
                                        reqId = notif.requestId,
                                        title = matchConv?.peerName ?: notif.title.ifBlank { strings.navChat },
                                        phone = resolveSafePeerPhone(notif.requestId, peerId),
                                        peerId = peerId
                                    )
                                )
                            } else {
                                viewModel.navigateToNotificationDestination(
                                    dest = dest,
                                    fallbackName = notif.title
                                )
                            }
                        },
                        onMarkAllRead = { viewModel.markAllNotificationsRead() },
                        onRequestPushPermission = requestPushPermissionIfNeeded,
                        onRetryFcm = { viewModel.retryFcmTokenFetch() },
                        notificationPreferences = notificationPrefs,
                        onUpdateNotificationPreferences = { newPrefs ->
                            viewModel.updateNotificationPreferences(newPrefs)
                        },
                        testPushFeedback = testPushFeedback,
                        onSendTestPush = { viewModel.sendTestNotification() },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.Favourites -> {
                    BackHandler { viewModel.navigateBack() }
                    val favCraftsmen = craftsmen.filter {
                        favouriteIds.contains(it.id) && it.isProAccessAllowed()
                    }
                    FavouritesScreen(
                        favouriteCraftsmen = favCraftsmen,
                        onCraftsmanClick = { c ->
                            viewModel.navigateTo(NavRoute.CraftsmanDetail(c.id))
                        },
                        onBookServiceClick = { c ->
                            viewModel.navigateTo(NavRoute.NewBooking(c.id))
                        },
                        onToggleFavourite = { id ->
                            viewModel.toggleFavourite(id)
                        },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.TradesDirectory -> {
                    BackHandler { viewModel.navigateBack() }
                    TradesDirectoryScreen(
                        onTradeSelected = { entry ->
                            viewModel.openTradeSearch(entry.localizedName(currentLanguage.code))
                        },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.CustomerV23Hub -> {
                    BackHandler { viewModel.navigateBack() }
                    val userRequests = requests.filter { it.clientId == uid || it.craftsmanId == uid }
                    CustomerV23HubScreen(
                        currentUser = currentUser,
                        v23Client = viewModel.v23Client,
                        craftsmen = craftsmen,
                        userRequests = userRequests,
                        favouriteIds = favouriteIds,
                        onRunSearch = { query ->
                            viewModel.openTradeSearch(query)
                        },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.ProV23Hub -> {
                    BackHandler { viewModel.navigateBack() }
                    val uid = currentUser?.id.orEmpty()
                    val currentCraftsman = craftsmen.firstOrNull {
                        it.userId == uid || it.id == uid
                    }
                    val proRequests = if (currentCraftsman != null) {
                        requests.filter { it.craftsmanId == currentCraftsman.id }
                    } else emptyList()
                    ProV23HubScreen(
                        currentUser = currentUser,
                        craftsman = currentCraftsman,
                        requests = proRequests,
                        v23Client = viewModel.v23Client,
                        initialTab = route.initialTab,
                        onExploreCampaign = { query ->
                            viewModel.openTradeSearch(query)
                        },
                        onBackClick = { viewModel.navigateBack() }
                    )
                }

                is NavRoute.AdminV23Queues -> {
                    BackHandler { viewModel.navigateBack() }
                    if (currentUser?.role != "admin") {
                        LaunchedEffect(Unit) {
                            viewModel.navigateTo(NavRoute.Main, clearBackStack = true)
                        }
                    } else {
                        AdminV23QueuesScreen(
                            v23Client = viewModel.v23Client,
                            currentUserId = currentUser?.id.orEmpty(),
                            onBackClick = { viewModel.navigateBack() }
                        )
                    }
                }
            }
        }

        // In-App Update Prompt (Firebase Remote Config + app_versions table + APK Downloader)
        val updateInfo = appUpdateInfo
        if (updateInfo != null && (updateInfo.isMandatory || !updateDismissed)) {
            AppUpdateDialog(
                info = updateInfo,
                language = currentLanguage,
                downloadState = downloadState,
                onDownloadAndInstall = { viewModel.downloadAndInstallUpdate() },
                onOpenInstallSettings = { viewModel.openInstallUnknownAppsSettings() },
                onRetryInstall = { viewModel.retryInstallIfPermitted() },
                onOpenBrowserFallback = {
                    val url = updateInfo.downloadUrl.trim()
                    if (com.example.update.UpdateManager.isHttpsUrl(url)) {
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                },
                onCancelDownload = { viewModel.cancelUpdateDownload() },
                onDismissOptional = { viewModel.dismissOptionalUpdate() }
            )
        }
    }
}

@Composable
private fun GuestRequestsGateCard(
    title: String,
    description: String,
    ctaLabel: String,
    onSignInClick: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            contentAlignment = Alignment.Center
        ) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guest_requests_gate_card")
            ) {
                Column(
                    modifier = Modifier.padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OfiYaBrandLogo(size = 64.dp, borderWidth = 1.5.dp)
                    Text(
                        text = title,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = description,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 19.sp
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Button(
                        onClick = onSignInClick,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("guest_requests_signin_button")
                    ) {
                        Text(
                            text = ctaLabel,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MissingEntityState(
    message: String,
    retryLabel: String,
    backLabel: String,
    onRetry: () -> Unit,
    onBack: () -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            OfiYaBrandLogo(size = 56.dp, borderWidth = 1.5.dp)
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                fontSize = 15.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onBackground
            )
            Spacer(modifier = Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                TextButton(onClick = onBack, modifier = Modifier.height(48.dp)) {
                    Text(text = backLabel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Button(
                    onClick = onRetry,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(text = retryLabel, color = Color.White, fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun AppUpdateDialog(
    info: AppVersionInfo,
    language: AppLanguage,
    downloadState: ApkUpdateState,
    onDownloadAndInstall: () -> Unit,
    onOpenInstallSettings: () -> Unit,
    onRetryInstall: () -> Unit,
    onOpenBrowserFallback: () -> Unit,
    onCancelDownload: () -> Unit = {},
    onDismissOptional: () -> Unit
) {
    val strings = LocalStrings.current
    val notes = when (language) {
        AppLanguage.ES -> info.releaseNotesEs
        AppLanguage.CA -> info.releaseNotesCa
        AppLanguage.EN -> info.releaseNotesEn
        AppLanguage.FR -> info.releaseNotesFr.ifBlank { info.releaseNotesEn }
    }.ifBlank { info.releaseNotesEs.ifBlank { info.releaseNotesEn } }

    AlertDialog(
        onDismissRequest = {
            if (!info.isMandatory && downloadState !is ApkUpdateState.Downloading) {
                onDismissOptional()
            }
        },
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                OfiYaBrandLogo(
                    size = 40.dp,
                    borderWidth = 1.5.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = "${strings.updateAvailableTitle} (v${info.versionName})",
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = if (info.isMandatory) strings.updateMandatoryDesc else strings.updateOptionalDesc,
                    fontSize = 13.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    lineHeight = 18.sp
                )
                if (notes.isNotBlank()) {
                    Text(
                        text = strings.releaseNotesTitle,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = notes,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                }

                when (downloadState) {
                    is ApkUpdateState.Downloading -> {
                        Spacer(modifier = Modifier.height(4.dp))
                        LinearProgressIndicator(
                            progress = { (downloadState.progressPercent / 100f).coerceIn(0f, 1f) },
                            color = AmberPrimary,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "${strings.downloadingUpdateProgress} ${downloadState.progressPercent}%",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = AmberPrimary
                        )
                    }
                    is ApkUpdateState.NeedsInstallPermission -> {
                        Text(
                            text = strings.installPermissionNeededDesc,
                            fontSize = 12.sp,
                            color = AmberPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    is ApkUpdateState.Error -> {
                        Text(
                            text = if (downloadState.isIntegrityError) {
                                strings.apkIntegrityError
                            } else {
                                strings.downloadErrorFallback
                            },
                            fontSize = 12.sp,
                            color = StatusError,
                            fontWeight = FontWeight.Medium
                        )
                    }
                    else -> Unit
                }
            }
        },
        confirmButton = {
            when (downloadState) {
                is ApkUpdateState.Downloading -> Unit
                is ApkUpdateState.NeedsInstallPermission -> {
                    Button(
                        onClick = onOpenInstallSettings,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                    ) {
                        Text(
                            text = strings.openInstallSettingsBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                is ApkUpdateState.ReadyToInstall -> {
                    Button(
                        onClick = onRetryInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                    ) {
                        Text(
                            text = strings.installUpdateBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                is ApkUpdateState.Error -> {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TextButton(onClick = onOpenBrowserFallback) {
                            Text(
                                text = strings.openInBrowserBtn,
                                color = AmberPrimary,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                        Button(
                            onClick = onDownloadAndInstall,
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                        ) {
                            Text(
                                text = strings.retryDownloadBtn,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
                is ApkUpdateState.Idle -> {
                    Button(
                        onClick = onDownloadAndInstall,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                    ) {
                        Text(
                            text = strings.updateNowBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        dismissButton = {
            when {
                downloadState is ApkUpdateState.Downloading -> {
                    TextButton(
                        onClick = onCancelDownload,
                        modifier = Modifier.testTag("update_cancel_download_btn")
                    ) {
                        Text(text = strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                downloadState is ApkUpdateState.NeedsInstallPermission -> {
                    TextButton(onClick = onRetryInstall) {
                        Text(text = strings.installUpdateBtn, color = AmberPrimary, fontWeight = FontWeight.Bold)
                    }
                }
                !info.isMandatory -> {
                    TextButton(onClick = onDismissOptional) {
                        Text(text = strings.updateLaterBtn, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    )
}

@Composable
fun PostSignInRoleChoiceDialog(
    onSelectRole: (String) -> Unit
) {
    val strings = LocalStrings.current
    var selected by remember { mutableStateOf("client") }
    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.example.ui.components.OfiYaBrandLogo(size = 32.dp, borderWidth = 1.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = strings.postLoginRolePromptTitle,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(strings.postLoginRolePromptDesc, fontSize = 13.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected == "client") AmberPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(if (selected == "client") 2.dp else 1.dp, if (selected == "client") AmberPrimary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = "client" }
                        .testTag("role_client_dialog_card")
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected == "client", onClick = { selected = "client" })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(strings.roleClientTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(strings.roleClientDesc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (selected == "craftsman") AmberPrimary.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant,
                    border = BorderStroke(if (selected == "craftsman") 2.dp else 1.dp, if (selected == "craftsman") AmberPrimary else MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { selected = "craftsman" }
                        .testTag("role_craftsman_dialog_card")
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = selected == "craftsman", onClick = { selected = "craftsman" })
                        Spacer(modifier = Modifier.width(8.dp))
                        Column {
                            Text(strings.roleCraftsmanTitle, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                            Text(strings.roleCraftsmanDesc, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSelectRole(selected) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = com.example.ui.theme.Charcoal950
                ),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .height(48.dp)
                    .testTag("confirm_role_choice_btn")
            ) {
                Text(strings.onboardingStart, color = com.example.ui.theme.Charcoal950, fontWeight = FontWeight.Bold)
            }
        }
    )
}

