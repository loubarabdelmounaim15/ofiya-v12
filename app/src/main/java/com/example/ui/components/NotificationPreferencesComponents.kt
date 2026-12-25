package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.LocalStrings
import com.example.notifications.NotificationPreferences
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning

@Composable
fun NotificationTestActionCard(
    testFeedback: String?,
    onSendTestPush: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.NotificationsActive,
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.testPushCardTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Button(
                onClick = onSendTestPush,
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = Charcoal950
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("notifications_send_test_button")
            ) {
                Text(
                    text = strings.testPushBtn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold,
                    color = Charcoal950
                )
            }
            if (!testFeedback.isNullOrBlank()) {
                val (msg, isErr) = when {
                    testFeedback == "sending" -> strings.testPushTriggeredLocal to false
                    testFeedback == "local_only" -> strings.testPushTriggeredLocal to false
                    testFeedback.startsWith("edge_ok|") -> {
                        val detail = testFeedback.removePrefix("edge_ok|")
                        "${strings.testPushTriggeredLocal}\n${strings.testPushEdgeResultPrefix}: $detail" to false
                    }
                    testFeedback.startsWith("edge_err|") -> {
                        val detail = testFeedback.removePrefix("edge_err|")
                        "${strings.testPushTriggeredLocal}\n${strings.testPushEdgeResultPrefix}: $detail" to true
                    }
                    else -> testFeedback to false
                }
                Text(
                    text = msg,
                    fontSize = 11.sp,
                    color = if (isErr) StatusWarning else StatusSuccess,
                    fontWeight = FontWeight.Medium,
                    lineHeight = 15.sp,
                    modifier = Modifier.testTag("notifications_test_feedback")
                )
            }
        }
    }
}

@Composable
fun NotificationPreferencesCard(
    preferences: NotificationPreferences,
    onPreferencesChange: (NotificationPreferences) -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = modifier
            .fillMaxWidth()
            .testTag("notification_preferences_card")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Tune,
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = strings.notifPrefsTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            PrefSwitchRow(
                label = strings.notifCatMessages,
                checked = preferences.messagesEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_messages",
                onCheckedChange = { onPreferencesChange(preferences.copy(messagesEnabled = it)) }
            )
            PrefSwitchRow(
                label = strings.notifCatBookings,
                checked = preferences.bookingsEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_bookings",
                onCheckedChange = { onPreferencesChange(preferences.copy(bookingsEnabled = it)) }
            )
            PrefSwitchRow(
                label = strings.notifCatSubscriptions,
                checked = preferences.subscriptionsEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_subscriptions",
                onCheckedChange = { onPreferencesChange(preferences.copy(subscriptionsEnabled = it)) }
            )
            PrefSwitchRow(
                label = strings.notifCatSupport,
                checked = preferences.supportEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_support",
                onCheckedChange = { onPreferencesChange(preferences.copy(supportEnabled = it)) }
            )
            PrefSwitchRow(
                label = strings.notifCatAlerts,
                checked = preferences.alertsEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_alerts",
                onCheckedChange = { onPreferencesChange(preferences.copy(alertsEnabled = it)) }
            )
            PrefSwitchRow(
                label = strings.notifCatMarketing,
                checked = preferences.marketingEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_marketing",
                onCheckedChange = { onPreferencesChange(preferences.copy(marketingEnabled = it)) }
            )
            Text(
                text = strings.notifMarketingCapNote,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 14.sp
            )

            PrefSwitchRow(
                label = strings.notifQuietHoursTitle,
                checked = preferences.quietHoursEnabled,
                enabled = preferences.globalEnabled,
                testTag = "notif_pref_quiet_hours",
                onCheckedChange = { onPreferencesChange(preferences.copy(quietHoursEnabled = it)) }
            )
            Text(
                text = strings.notifQuietHoursDesc,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                lineHeight = 14.sp
            )
        }
    }
}

@Composable
private fun PrefSwitchRow(
    label: String,
    checked: Boolean,
    enabled: Boolean,
    testTag: String,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            fontSize = 12.sp,
            color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier
                .weight(1f)
                .padding(end = 8.dp)
        )
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = Charcoal950,
                checkedTrackColor = AmberPrimary
            ),
            modifier = Modifier.testTag(testTag)
        )
    }
}
