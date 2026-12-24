package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CardGiftcard
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Gavel
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Payment
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.example.localization.LocalStrings
import com.example.notifications.FcmTokenState
import com.example.notifications.NotificationCenter
import com.example.notifications.NotificationPreferences
import com.example.notifications.OfiYaNotification
import com.example.notifications.OfiYaNotificationTypes
import com.example.ui.components.NotificationPreferencesCard
import com.example.ui.components.NotificationTestActionCard
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationsScreen(
    notifications: List<OfiYaNotification>,
    onNotificationClick: (OfiYaNotification) -> Unit = {},
    onMarkAllRead: () -> Unit = { NotificationCenter.markAllAsRead() },
    onRequestPushPermission: () -> Unit = {},
    onRetryFcm: () -> Unit = {},
    notificationPreferences: NotificationPreferences = NotificationPreferences(),
    onUpdateNotificationPreferences: (NotificationPreferences) -> Unit = {},
    testPushFeedback: String? = null,
    onSendTestPush: () -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val fcmToken by NotificationCenter.fcmToken.collectAsState()
    val fcmDiagnostics by NotificationCenter.fcmDiagnostics.collectAsState()

    val hasNotificationPermission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    } else {
        true
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(
                        text = strings.notificationsTitle,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = Color.White
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onMarkAllRead) {
                        Icon(
                            imageVector = Icons.Default.DoneAll,
                            contentDescription = strings.markAllReadDesc,
                            tint = AmberPrimary
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Charcoal900)
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // FCM Status, Diagnostics & Android 13+ permission banner
            item {
                val tokenStateLabel = when (fcmDiagnostics.state) {
                    FcmTokenState.IDLE -> strings.fcmStateIdle
                    FcmTokenState.FETCHING -> strings.fcmStateFetching
                    FcmTokenState.READY -> strings.fcmStateReady
                    FcmTokenState.PERMISSION_DENIED -> strings.fcmPermissionDenied
                    FcmTokenState.PLAY_SERVICES_MISSING -> strings.fcmStatePlayServicesMissing
                    FcmTokenState.CONFIG_ERROR -> strings.fcmStateConfigError
                    FcmTokenState.NETWORK_ERROR -> strings.fcmStateNetworkError
                    FcmTokenState.UNAVAILABLE -> strings.fcmStateUnavailable
                }
                val syncLabel = when (fcmDiagnostics.backendSyncState) {
                    "synced" -> strings.fcmSyncSynced
                    "syncing" -> strings.fcmSyncSyncing
                    "guest_pending" -> strings.fcmSyncGuestPending
                    "failed" -> strings.fcmSyncFailed
                    else -> strings.fcmSyncIdle
                }
                val gmsAvailable = remember(context) { NotificationCenter.isPlayServicesAvailable(context) }
                val lastSyncFormatted = remember(fcmDiagnostics.lastSyncedAtMillis) {
                    if (fcmDiagnostics.lastSyncedAtMillis > 0L) {
                        SimpleDateFormat("dd/MM HH:mm:ss", Locale.getDefault())
                            .format(Date(fcmDiagnostics.lastSyncedAtMillis))
                    } else ""
                }
                val maskedToken = NotificationCenter.maskTokenForDisplay(fcmToken)
                val statusColor = when (fcmDiagnostics.state) {
                    FcmTokenState.READY -> StatusSuccess
                    FcmTokenState.CONFIG_ERROR,
                    FcmTokenState.PLAY_SERVICES_MISSING,
                    FcmTokenState.PERMISSION_DENIED,
                    FcmTokenState.NETWORK_ERROR -> StatusError
                    else -> AmberDark
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("notifications_fcm_diagnostics_card")
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Surface(
                                shape = CircleShape,
                                color = AmberContainer,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Notifications,
                                        contentDescription = null,
                                        tint = AmberDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.fcmDiagnosticsTitle,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (fcmToken.isNotBlank() && hasNotificationPermission) {
                                        strings.pushReadyStatus
                                    } else {
                                        strings.pushPermissionNotice
                                    },
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "• ${if (hasNotificationPermission) strings.fcmPermissionGranted else strings.fcmPermissionDenied}",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (hasNotificationPermission) StatusSuccess else StatusError
                                )
                                Text(
                                    text = "• $tokenStateLabel",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = statusColor
                                )
                                if (maskedToken.isNotBlank()) {
                                    Text(
                                        text = "• Token: $maskedToken",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = "• ${if (gmsAvailable) strings.gmsAvailableLabel else strings.gmsMissingFallbackLabel}",
                                    fontSize = 11.sp,
                                    color = if (gmsAvailable) StatusSuccess else AmberDark
                                )
                                Text(
                                    text = "• $syncLabel",
                                    fontSize = 11.sp,
                                    color = when (fcmDiagnostics.backendSyncState) {
                                        "synced" -> StatusSuccess
                                        "failed" -> StatusError
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    }
                                )
                                if (lastSyncFormatted.isNotBlank()) {
                                    Text(
                                        text = "• ${strings.fcmLastSyncedPrefix}: $lastSyncFormatted",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (fcmDiagnostics.backendSyncDetail.isNotBlank() && fcmDiagnostics.backendSyncState == "failed") {
                                    Text(
                                        text = "• ${fcmDiagnostics.backendSyncDetail}",
                                        fontSize = 10.sp,
                                        color = StatusError
                                    )
                                }
                            }
                        }

                        if (!hasNotificationPermission) {
                            Button(
                                onClick = onRequestPushPermission,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("notifications_enable_push_button")
                            ) {
                                Text(
                                    text = strings.enablePushBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                            OutlinedButton(
                                onClick = {
                                    runCatching {
                                        val intent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                            Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                            }
                                        } else {
                                            Intent(
                                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                                Uri.parse("package:${context.packageName}")
                                            )
                                        }
                                        context.startActivity(intent)
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("notifications_system_settings_button")
                            ) {
                                Text(
                                    text = strings.openSystemNotificationSettingsBtn,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }

                        OutlinedButton(
                            onClick = onRetryFcm,
                            enabled = fcmDiagnostics.state != FcmTokenState.FETCHING,
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("notifications_retry_fcm_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.fcmRetryBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberPrimary
                            )
                        }
                    }
                }
            }

            item {
                NotificationTestActionCard(
                    testFeedback = testPushFeedback,
                    onSendTestPush = onSendTestPush
                )
            }

            item {
                NotificationPreferencesCard(
                    preferences = notificationPreferences,
                    onPreferencesChange = onUpdateNotificationPreferences
                )
            }

            if (notifications.isEmpty()) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 40.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        OfiYaBrandLogo(size = 72.dp, borderWidth = 2.dp)
                        Spacer(modifier = Modifier.height(14.dp))
                        Text(
                            text = strings.emptyNotifications,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            } else {
                items(notifications, key = { it.id }) { notif ->
                    NotificationCard(
                        notification = notif,
                        onClick = { onNotificationClick(notif) }
                    )
                }
            }
        }
    }
}

@Composable
fun NotificationCard(
    notification: OfiYaNotification,
    onClick: () -> Unit = {}
) {
    val normalizedType = notification.type.trim().lowercase(Locale.ROOT)
    val (icon, tint) = when (normalizedType) {
        OfiYaNotificationTypes.MESSAGE -> Icons.AutoMirrored.Filled.Chat to AmberPrimary
        OfiYaNotificationTypes.BOOKING_REQUEST,
        OfiYaNotificationTypes.BOOKING_OFFER,
        OfiYaNotificationTypes.REQUEST -> Icons.AutoMirrored.Filled.Assignment to AmberPrimary
        OfiYaNotificationTypes.BOOKING_ACCEPTED,
        OfiYaNotificationTypes.BOOKING_COMPLETED -> Icons.Default.CheckCircle to StatusSuccess
        OfiYaNotificationTypes.BOOKING_CANCELLED -> Icons.Default.Warning to StatusError
        OfiYaNotificationTypes.REVIEW -> Icons.Default.Star to AmberDark
        OfiYaNotificationTypes.PAYMENT_APPROVED -> Icons.Default.Payment to StatusSuccess
        OfiYaNotificationTypes.PAYMENT_PENDING,
        OfiYaNotificationTypes.TRIAL_REMINDER,
        OfiYaNotificationTypes.SUBSCRIPTION,
        OfiYaNotificationTypes.FIRST_100_SEATS_REMAINING -> Icons.Default.CardGiftcard to AmberDark
        OfiYaNotificationTypes.SUPPORT_REPLY,
        OfiYaNotificationTypes.SUPPORT -> Icons.Default.SupportAgent to AmberDark
        OfiYaNotificationTypes.DISPUTE -> Icons.Default.Gavel to StatusError
        OfiYaNotificationTypes.ERROR_ADMIN_ALERT -> Icons.Default.Warning to StatusError
        OfiYaNotificationTypes.UPDATE_AVAILABLE -> Icons.Default.SystemUpdate to AmberPrimary
        OfiYaNotificationTypes.NEW_CRAFTSMAN_NEARBY -> Icons.Default.Build to AmberPrimary
        OfiYaNotificationTypes.SAVED_SEARCH_MATCH -> Icons.Default.Search to AmberPrimary
        OfiYaNotificationTypes.PRICE_DROP_OFFER -> Icons.Default.LocalOffer to AmberDark
        OfiYaNotificationTypes.MARKETING,
        OfiYaNotificationTypes.LAUNCH_COUNTDOWN,
        OfiYaNotificationTypes.RE_ENGAGEMENT -> Icons.Default.Campaign to AmberPrimary
        else -> Icons.Default.Info to MaterialTheme.colorScheme.onSurfaceVariant
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (notification.read) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.surfaceVariant
        ),
        border = androidx.compose.foundation.BorderStroke(
            width = if (notification.read) 1.dp else 1.5.dp,
            color = if (notification.read) MaterialTheme.colorScheme.outlineVariant else AmberPrimary.copy(alpha = 0.5f)
        ),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .testTag("notification_card_${notification.id}")
    ) {
        Row(
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.Top
        ) {
            Surface(
                shape = CircleShape,
                color = if (notification.read) MaterialTheme.colorScheme.surfaceVariant else AmberContainer,
                modifier = Modifier.size(38.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = notification.title,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = notification.body,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    lineHeight = 16.sp
                )
            }
        }
    }
}
