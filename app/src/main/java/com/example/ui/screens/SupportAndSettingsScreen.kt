package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SupportAgent
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.data.SpainData
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.UserAccount
import com.example.notifications.NotificationPreferences
import com.example.ui.components.NotificationPreferencesCard
import com.example.ui.components.NotificationTestActionCard
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.Cream50
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import com.example.update.ManualUpdateCheckStatus
import com.example.v5.ChatAttachmentHelper
import com.example.v5.OfiYaPrivacyExporter
import com.example.v5.OfiYaV115Features
import com.example.v5.OfiYaV5Features
import com.example.v5.PreparedPhotoAttachment
import com.example.v5.SupportTicketHelper
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupportAndSettingsScreen(
    currentUser: UserAccount?,
    userRequests: List<ServiceRequest> = emptyList(),
    favouriteIds: Set<String> = emptySet(),
    supportTickets: List<SupportTicket> = emptyList(),
    isSupportLoading: Boolean = false,
    hasSupportLoadError: Boolean = false,
    manualUpdateStatus: ManualUpdateCheckStatus = ManualUpdateCheckStatus.IDLE,
    onCheckUpdates: () -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateUserProfile: (displayName: String, city: String, postalCode: String, phone: String) -> Unit = { _, _, _, _ -> },
    onUpdateUserRole: (String) -> Unit = {},
    onToggleNotifications: (Boolean) -> Unit = {},
    notificationPrefs: NotificationPreferences = NotificationPreferences(),
    onUpdateNotificationPrefs: (NotificationPreferences) -> Unit = {},
    testPushFeedback: String? = null,
    onSendTestNotification: () -> Unit = {},
    onSubmitTicket: suspend (SupportTicket) -> Result<Unit>,
    onRefreshSupportTickets: () -> Unit = {},
    onRetryPendingTickets: () -> Unit = {},
    onUploadSupportPhoto: suspend (PreparedPhotoAttachment) -> Result<String> = {
        Result.failure(IllegalStateException("unsupported"))
    },
    onReplyToTicket: suspend (ticketId: String, body: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onRequestAccountDeletion: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onSignOut: () -> Unit,
    onSignOutAllSessions: () -> Unit = {},
    reducedMotionEnabled: Boolean = false,
    onToggleReducedMotion: (Boolean) -> Unit = {},
    onSignInClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val scope = rememberCoroutineScope()

    var supportCategory by remember { mutableStateOf("technical") }
    var supportSubject by remember { mutableStateOf("") }
    var supportMessage by remember { mutableStateOf("") }
    var pickedSupportPhoto by remember { mutableStateOf<PreparedPhotoAttachment?>(null) }
    var isPreparingSupportPhoto by remember { mutableStateOf(false) }
    var isSendingTicket by remember { mutableStateOf(false) }
    var ticketSentSuccess by remember { mutableStateOf(false) }
    var ticketQueuedOffline by remember { mutableStateOf(false) }
    var ticketErrorMsg by remember { mutableStateOf<String?>(null) }

    var ticketFilter by remember { mutableStateOf("all") }
    var expandedTicketId by remember { mutableStateOf<String?>(null) }

    val supportPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                isPreparingSupportPhoto = true
                val prepared = withContext(Dispatchers.IO) {
                    ChatAttachmentHelper.preparePickedPhoto(context, uri)
                }
                isPreparingSupportPhoto = false
                if (prepared.isSuccess) {
                    pickedSupportPhoto = prepared.getOrNull()
                    ticketErrorMsg = null
                } else {
                    val reason = prepared.exceptionOrNull()?.message.orEmpty()
                    ticketErrorMsg = when (reason) {
                        "too_large" -> strings.photoTooLargeError
                        "unsupported_mime" -> strings.photoUnsupportedFormatError
                        else -> strings.photoUploadError
                    }
                }
            }
        }
    }

    val categoryLabel: (String) -> String = { cat ->
        when (cat.lowercase()) {
            "booking" -> strings.supportCatBooking
            "payments" -> strings.supportCatPayments
            "account" -> strings.supportCatAccount
            "abuse" -> strings.supportCatAbuse
            "other" -> strings.supportCatOther
            else -> strings.supportCatTechnical
        }
    }

    var expandedFaqIndex by remember { mutableStateOf<Int?>(null) }
    var showEditProfileDialog by remember { mutableStateOf(false) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showGdprDeleteDialog by remember { mutableStateOf(false) }
    var gdprDeleteReason by remember { mutableStateOf("") }
    var isSubmittingGdprDelete by remember { mutableStateOf(false) }
    var gdprDeleteSubmitted by remember { mutableStateOf(false) }
    var gdprDeleteError by remember { mutableStateOf<String?>(null) }

    val faqs = listOf(
        strings.faqQ1 to strings.faqA1,
        strings.faqQ2 to strings.faqA2,
        strings.faqQ3 to strings.faqA3,
        strings.faqQ4 to strings.faqA4
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("settings_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // User Profile Summary
        item {
            Card(
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = Charcoal900),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OfiYaBrandLogo(
                            size = 50.dp,
                            borderWidth = 1.5.dp
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        if (currentUser != null) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = currentUser.displayName.ifBlank { strings.appName },
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                val cityPart = listOfNotNull(
                                    currentUser.city.takeIf { it.isNotBlank() },
                                    currentUser.postalCode.takeIf { it.isNotBlank() }?.let { "($it)" }
                                ).joinToString(" ")
                                val subtitle = listOfNotNull(
                                    currentUser.email.takeIf { it.isNotBlank() },
                                    cityPart.takeIf { it.isNotBlank() }
                                ).joinToString(" • ")
                                if (subtitle.isNotBlank()) {
                                    Text(
                                        text = subtitle,
                                        fontSize = 12.sp,
                                        color = Cream200
                                    )
                                }
                            }
                            IconButton(
                                onClick = { showEditProfileDialog = true },
                                modifier = Modifier.testTag("settings_edit_profile_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Edit,
                                    contentDescription = strings.editMyProfileBtn,
                                    tint = AmberLight
                                )
                            }
                        } else {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.guestModeBadge,
                                    fontSize = 16.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                                Text(
                                    text = strings.guestLoginRequiredMsg,
                                    fontSize = 12.sp,
                                    color = Cream200,
                                    lineHeight = 16.sp
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    if (currentUser != null) {
                        val roleBadgeText = when (currentUser.role) {
                            "craftsman" -> strings.navProPanel
                            "admin" -> strings.navAdmin
                            else -> strings.roleClientTitle
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = AmberPrimary.copy(alpha = 0.2f)
                        ) {
                            Text(
                                text = "${strings.signedInAs}: $roleBadgeText",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberLight,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedButton(
                            onClick = {
                                val newRole = if (currentUser.role == "craftsman") "client" else "craftsman"
                                onUpdateUserRole(newRole)
                            },
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = AmberLight),
                            border = BorderStroke(1.dp, AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .testTag("switch_profile_type_button")
                        ) {
                            Icon(imageVector = Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = if (currentUser.role == "craftsman") "Cambiar a modo Cliente" else strings.switchProfileTypeBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_guest_signin_button")
                        ) {
                            Text(
                                text = strings.guestSignInCta,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Language Selector (Spanish Default + Catalan + English)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Language,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.languageSetting,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        AppLanguage.entries.forEach { lang ->
                            val isSelected = currentLang == lang
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = if (isSelected) AmberPrimary else MaterialTheme.colorScheme.surfaceVariant,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .clickable { onLanguageChange(lang) }
                                    .testTag("settings_lang_${lang.code}")
                            ) {
                                Row(
                                    modifier = Modifier.padding(vertical = 12.dp, horizontal = 12.dp),
                                    horizontalArrangement = Arrangement.Center,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = lang.flag, fontSize = 15.sp, maxLines = 1, softWrap = false)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = lang.displayName,
                                        fontSize = 12.sp,
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (isSelected) Color.White else MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Notifications, Reduced Motion & Privacy Settings
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    if (currentUser != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Notifications,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.notificationsToggle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Switch(
                                checked = currentUser.notificationsEnabled && notificationPrefs.globalEnabled,
                                onCheckedChange = { enabled ->
                                    onToggleNotifications(enabled)
                                    onUpdateNotificationPrefs(notificationPrefs.copy(globalEnabled = enabled))
                                },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = Color.White,
                                    checkedTrackColor = AmberPrimary
                                ),
                                modifier = Modifier.testTag("settings_notifications_master_switch")
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Tune,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = strings.reducedMotionTitle,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = strings.reducedMotionDesc,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 15.sp
                                )
                            }
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = reducedMotionEnabled,
                            onCheckedChange = onToggleReducedMotion,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AmberPrimary
                            ),
                            modifier = Modifier.testTag("settings_reduced_motion_switch")
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .clickable { showPrivacyDialog = true }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Security,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.privacyPolicy} • ${strings.termsOfService}",
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (currentUser != null) {
                        Spacer(modifier = Modifier.height(6.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    try {
                                        val json = OfiYaPrivacyExporter.buildUserDataJson(currentUser, userRequests, favouriteIds)
                                        val file = OfiYaPrivacyExporter.writePrivacyExportFile(context, json, "json")
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, strings.exportDataJsonBtn))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, strings.privacyExportError, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_export_json_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportDataJsonBtn, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            OutlinedButton(
                                onClick = {
                                    try {
                                        val csv = OfiYaPrivacyExporter.buildUserDataCsv(currentUser, userRequests, favouriteIds)
                                        val file = OfiYaPrivacyExporter.writePrivacyExportFile(context, csv, "csv")
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "text/csv"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, strings.exportDataCsvBtn))
                                    } catch (_: Exception) {
                                        Toast.makeText(context, strings.privacyExportError, Toast.LENGTH_SHORT).show()
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("settings_export_csv_button")
                            ) {
                                Icon(Icons.Default.Download, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(strings.exportDataCsvBtn, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedButton(
                            onClick = {
                                gdprDeleteError = null
                                showGdprDeleteDialog = true
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StatusError.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("settings_gdpr_delete_button")
                        ) {
                            Text(
                                text = strings.gdprDeleteAccountBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = StatusError,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        if (gdprDeleteSubmitted) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.gdprDeleteSubmittedMsg,
                                fontSize = 11.sp,
                                color = StatusSuccess,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        if (currentUser != null) {
            item {
                NotificationPreferencesCard(
                    preferences = notificationPrefs,
                    onPreferencesChange = onUpdateNotificationPrefs
                )
            }
            item {
                NotificationTestActionCard(
                    testFeedback = testPushFeedback,
                    onSendTestPush = onSendTestNotification
                )
            }
        }

        // FAQs Section
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Help,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.faqTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    faqs.forEachIndexed { index, (q, a) ->
                        val isExpanded = expandedFaqIndex == index
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { expandedFaqIndex = if (isExpanded) null else index }
                                .padding(vertical = 8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = q,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                Icon(
                                    imageVector = if (isExpanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            AnimatedVisibility(visible = isExpanded) {
                                Text(
                                    text = a,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    lineHeight = 17.sp,
                                    modifier = Modifier.padding(top = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Contact Support Form
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_form_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SupportAgent,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.contactSupportTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = {
                            val url = OfiYaV115Features.buildWhatsAppUrl("Hola equipo OfiYa, necesito soporte")
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF16A34A)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("support_whatsapp_button")
                    ) {
                        Text(
                            text = strings.whatsappSupportBtn,
                            color = Color(0xFF16A34A),
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    if (currentUser == null) {
                        Text(
                            text = strings.guestLoginRequiredMsg,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 16.sp
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Button(
                            onClick = onSignInClick,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                        ) {
                            Text(
                                text = strings.guestSignInCta,
                                color = Color.White,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    } else {
                        Text(
                            text = strings.supportCategoryLabel,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(SupportTicketHelper.CATEGORIES, key = { it }) { cat ->
                            val selected = supportCategory == cat
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    supportCategory = cat
                                    ticketErrorMsg = null
                                },
                                label = {
                                    Text(
                                        text = categoryLabel(cat),
                                        fontSize = 11.sp,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("support_cat_$cat")
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = supportSubject,
                        onValueChange = {
                            supportSubject = it.take(SupportTicketHelper.MAX_SUBJECT_LEN)
                            ticketErrorMsg = null
                            ticketSentSuccess = false
                            ticketQueuedOffline = false
                        },
                        placeholder = { Text(strings.subjectLabel, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("support_subject_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = supportMessage,
                        onValueChange = {
                            supportMessage = it.take(SupportTicketHelper.MAX_MESSAGE_LEN)
                            ticketErrorMsg = null
                            ticketSentSuccess = false
                            ticketQueuedOffline = false
                        },
                        placeholder = { Text(strings.messageLabel, fontSize = 12.sp) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 90.dp)
                            .testTag("support_message_input")
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    val photo = pickedSupportPhoto
                    if (photo != null) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = AmberContainer,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Image,
                                    contentDescription = null,
                                    tint = AmberDark,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "${strings.supportPhotoAttachedBadge} (${ChatAttachmentHelper.formatFileSizeLabel(photo.sizeBytes)})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Medium,
                                    color = AmberDark,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                IconButton(
                                    onClick = { pickedSupportPhoto = null },
                                    modifier = Modifier.testTag("support_remove_photo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = strings.supportRemovePhotoBtn,
                                        tint = AmberDark,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                supportPhotoLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isSendingTicket && !isPreparingSupportPhoto && currentUser != null,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("support_attach_photo_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AttachFile,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.attachPhotoBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val user = currentUser ?: return@Button
                            val validation = SupportTicketHelper.validateTicket(
                                category = supportCategory,
                                subject = supportSubject,
                                message = supportMessage
                            )
                            if (!validation.isValid) {
                                ticketErrorMsg = when (validation.errorKey) {
                                    "empty_subject", "subject_too_short", "subject_too_long" ->
                                        strings.supportValidationSubjectShort
                                    else -> strings.supportValidationMessageShort
                                }
                                return@Button
                            }
                            scope.launch {
                                isSendingTicket = true
                                ticketErrorMsg = null
                                ticketSentSuccess = false
                                ticketQueuedOffline = false
                                var uploadedPhotoUrl = ""
                                val localPhoto = pickedSupportPhoto
                                if (localPhoto != null) {
                                    val uploadRes = onUploadSupportPhoto(localPhoto)
                                    if (uploadRes.isSuccess) {
                                        uploadedPhotoUrl = uploadRes.getOrDefault("")
                                    } else {
                                        ticketErrorMsg = strings.photoUploadError
                                        isSendingTicket = false
                                        return@launch
                                    }
                                }
                                val res = onSubmitTicket(
                                    SupportTicket(
                                        userId = user.id,
                                        userName = user.displayName,
                                        userEmail = user.email,
                                        category = supportCategory,
                                        subject = supportSubject.trim(),
                                        message = supportMessage.trim(),
                                        photoUrl = uploadedPhotoUrl
                                    )
                                )
                                when {
                                    res.isSuccess -> {
                                        ticketSentSuccess = true
                                        supportSubject = ""
                                        supportMessage = ""
                                        pickedSupportPhoto = null
                                    }
                                    res.exceptionOrNull()?.message == "queued_offline" -> {
                                        ticketQueuedOffline = true
                                        supportSubject = ""
                                        supportMessage = ""
                                        pickedSupportPhoto = null
                                    }
                                    else -> {
                                        ticketErrorMsg = strings.errorSaveFailed
                                    }
                                }
                                isSendingTicket = false
                            }
                        },
                        enabled = !isSendingTicket && currentUser != null,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("support_submit_button")
                    ) {
                        if (isSendingTicket) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Send,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = strings.sendMessage,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }

                    ticketErrorMsg?.let { err ->
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = err,
                            fontSize = 11.sp,
                            color = StatusError,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.testTag("support_error_text")
                        )
                    }

                    if (ticketQueuedOffline) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = StatusWarning.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CloudOff,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.supportOfflineQueuedMsg,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }

                        if (ticketSentSuccess) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.messageSent,
                                fontSize = 11.sp,
                                color = StatusSuccess,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.testTag("support_sent_success_text")
                            )
                        }
                    }
                }
            }
        }

        // My Support Tickets List & Thread Replies (only for signed-in users)
        if (currentUser != null) {
            item {
                val myTickets = remember(supportTickets, currentUser.id, currentUser.role) {
                    val uid = currentUser.id
                    if (currentUser.role == "admin") supportTickets
                    else supportTickets.filter { it.userId == uid || it.userId.isBlank() }
                }
            val pendingSyncCount = remember(myTickets) { myTickets.count { it.pendingSync } }
            val filteredTickets = remember(myTickets, ticketFilter) {
                SupportTicketHelper.filterTickets(myTickets, ticketFilter)
            }
            val dateFmt = remember { SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()) }

            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("support_my_tickets_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.supportMyTicketsTitle} (${myTickets.size})",
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        IconButton(
                            onClick = onRefreshSupportTickets,
                            modifier = Modifier.testTag("support_refresh_tickets_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = strings.retryBtn,
                                tint = AmberPrimary
                            )
                        }
                    }

                    if (pendingSyncCount > 0) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusWarning.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${strings.supportPendingBadge}: $pendingSyncCount",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onRetryPendingTickets,
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("support_retry_pending_btn")
                                ) {
                                    Text(
                                        text = strings.supportRetryPendingBtn,
                                        color = AmberPrimary,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 11.sp
                                    )
                                }
                            }
                        }
                    }

                    if (hasSupportLoadError) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusError.copy(alpha = 0.1f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = strings.errorNetwork,
                                    fontSize = 12.sp,
                                    color = StatusError,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = onRefreshSupportTickets,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(strings.retryBtn, color = AmberPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }
                            }
                        }
                    }

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(
                            listOf(
                                "all" to strings.filterAllLabel,
                                "open" to strings.filterPendingLabel,
                                "resolved" to strings.filterResolvedLabel
                            )
                        ) { (key, label) ->
                            FilterChip(
                                selected = ticketFilter == key,
                                onClick = { ticketFilter = key },
                                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = AmberPrimary,
                                    selectedLabelColor = Color.White
                                ),
                                modifier = Modifier.testTag("support_filter_$key")
                            )
                        }
                    }

                    if (isSupportLoading && myTickets.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 18.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            CircularProgressIndicator(color = AmberPrimary, modifier = Modifier.size(28.dp))
                        }
                    } else if (filteredTickets.isEmpty()) {
                        Text(
                            text = strings.supportEmptyTickets,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(vertical = 10.dp)
                        )
                    } else {
                        filteredTickets.forEach { ticket ->
                            val isExpanded = expandedTicketId == ticket.id
                            val isResolved = ticket.status == "resolved"
                            var replyText by remember(ticket.id) { mutableStateOf("") }
                            var replyError by remember(ticket.id) { mutableStateOf<String?>(null) }
                            var isSendingReply by remember(ticket.id) { mutableStateOf(false) }

                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("support_ticket_item_${ticket.id}")
                            ) {
                                Column(modifier = Modifier.padding(12.dp)) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .minimumInteractiveComponentSize()
                                            .clickable {
                                                expandedTicketId = if (isExpanded) null else ticket.id
                                            },
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = ticket.subject,
                                                fontSize = 13.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            val ts = if (ticket.createdAtMillis > 0L) {
                                                " · ${dateFmt.format(Date(ticket.createdAtMillis))}"
                                            } else ""
                                            Text(
                                                text = "${categoryLabel(ticket.category)}$ts",
                                                fontSize = 11.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        val badgeBg = when {
                                            ticket.pendingSync -> StatusWarning.copy(alpha = 0.18f)
                                            isResolved -> StatusSuccess.copy(alpha = 0.15f)
                                            ticket.replies.isNotEmpty() -> AmberContainer
                                            else -> AmberContainer
                                        }
                                        val badgeFg = when {
                                            ticket.pendingSync -> StatusWarning
                                            isResolved -> StatusSuccess
                                            else -> AmberDark
                                        }
                                        val badgeText = when {
                                            ticket.pendingSync -> strings.supportPendingBadge
                                            isResolved -> strings.adminResolvedBadge
                                            ticket.replies.isNotEmpty() -> strings.supportInReviewBadge
                                            else -> strings.statusPending
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = badgeBg
                                        ) {
                                            Text(
                                                text = badgeText,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = badgeFg,
                                                maxLines = 1,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }

                                    if (ticket.photoUrl.isNotBlank()) {
                                        Spacer(modifier = Modifier.height(6.dp))
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                imageVector = Icons.Default.Image,
                                                contentDescription = null,
                                                tint = AmberPrimary,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                text = strings.supportPhotoAttachedBadge,
                                                fontSize = 11.sp,
                                                color = AmberDark,
                                                fontWeight = FontWeight.Medium
                                            )
                                        }
                                    }

                                    AnimatedVisibility(visible = isExpanded) {
                                        Column(
                                            modifier = Modifier.padding(top = 8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = ticket.message,
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                lineHeight = 17.sp
                                            )

                                            if (ticket.replies.isNotEmpty()) {
                                                Text(
                                                    text = "${strings.supportRepliesLabel} (${ticket.replies.size})",
                                                    fontSize = 11.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                ticket.replies.forEach { reply ->
                                                    val isAdminReply = reply.authorRole == "admin"
                                                    Surface(
                                                        shape = RoundedCornerShape(8.dp),
                                                        color = if (isAdminReply) AmberContainer else MaterialTheme.colorScheme.surface,
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Column(modifier = Modifier.padding(8.dp)) {
                                                            Text(
                                                                text = if (isAdminReply) "${reply.authorName} · OfiYa" else reply.authorName,
                                                                fontSize = 10.sp,
                                                                fontWeight = FontWeight.Bold,
                                                                color = if (isAdminReply) AmberDark else MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                            Text(
                                                                text = reply.body,
                                                                fontSize = 12.sp,
                                                                color = MaterialTheme.colorScheme.onSurface
                                                            )
                                                        }
                                                    }
                                                }
                                            }

                                            if (!ticket.pendingSync) {
                                                OutlinedTextField(
                                                    value = replyText,
                                                    onValueChange = {
                                                        replyText = it.take(SupportTicketHelper.MAX_REPLY_LEN)
                                                        replyError = null
                                                    },
                                                    placeholder = { Text(strings.supportReplyPlaceholder, fontSize = 11.sp) },
                                                    singleLine = false,
                                                    maxLines = 3,
                                                    shape = RoundedCornerShape(8.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("support_reply_input_${ticket.id}")
                                                )
                                                replyError?.let { err ->
                                                    Text(text = err, fontSize = 11.sp, color = StatusError)
                                                }
                                                Button(
                                                    onClick = {
                                                        val v = SupportTicketHelper.validateReply(replyText)
                                                        if (!v.isValid) {
                                                            replyError = strings.supportValidationReplyEmpty
                                                            return@Button
                                                        }
                                                        scope.launch {
                                                            isSendingReply = true
                                                            val res = onReplyToTicket(ticket.id, replyText.trim())
                                                            if (res.isSuccess) {
                                                                replyText = ""
                                                                replyError = null
                                                            } else {
                                                                replyError = strings.errorSaveFailed
                                                            }
                                                            isSendingReply = false
                                                        }
                                                    },
                                                    enabled = !isSendingReply,
                                                    shape = RoundedCornerShape(8.dp),
                                                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                                    modifier = Modifier
                                                        .height(48.dp)
                                                        .testTag("support_reply_btn_${ticket.id}")
                                                ) {
                                                    if (isSendingReply) {
                                                        CircularProgressIndicator(
                                                            color = Color.White,
                                                            strokeWidth = 2.dp,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    } else {
                                                        Text(
                                                            text = strings.supportReplyBtn,
                                                            color = Color.White,
                                                            fontSize = 12.sp,
                                                            fontWeight = FontWeight.Bold
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
        }

        // App Updates & Version + Sign out
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.SystemUpdate,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = strings.checkUpdatesTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${strings.appVersion} v${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedButton(
                        onClick = onCheckUpdates,
                        enabled = manualUpdateStatus != ManualUpdateCheckStatus.CHECKING,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_check_updates_button")
                    ) {
                        if (manualUpdateStatus == ManualUpdateCheckStatus.CHECKING) {
                            CircularProgressIndicator(
                                color = AmberPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.checkingUpdatesLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = AmberPrimary
                            )
                        } else {
                            Text(
                                text = strings.checkUpdatesTitle,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberPrimary
                            )
                        }
                    }

                    when (manualUpdateStatus) {
                        ManualUpdateCheckStatus.UP_TO_DATE -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.appUpToDateMsg,
                                fontSize = 12.sp,
                                color = StatusSuccess,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        ManualUpdateCheckStatus.OFFLINE -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.updateCheckOfflineMsg,
                                fontSize = 12.sp,
                                color = StatusWarning,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.testTag("settings_update_offline_text")
                            )
                        }
                        ManualUpdateCheckStatus.ERROR -> {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.updateCheckErrorMsg,
                                fontSize = 12.sp,
                                color = StatusError,
                                fontWeight = FontWeight.Medium
                            )
                        }
                        else -> Unit
                    }
                }
            }
        }

        // Legal / GDPR Owner Info + Admin MFA reminder
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("settings_legal_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = strings.legalOwnerTitle,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = strings.legalContactLabel,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        lineHeight = 17.sp
                    )
                    if (currentUser?.role == "admin") {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusWarning.copy(alpha = 0.14f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("settings_admin_mfa_notice")
                        ) {
                            Text(
                                text = strings.adminMfaReminder,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(10.dp)
                            )
                        }
                    }
                }
            }
        }

        // Sign out & Global session revocation (or Sign-in CTA in Guest mode)
        if (currentUser != null) {
            item {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = onSignOut,
                        shape = RoundedCornerShape(10.dp),
                        border = androidx.compose.foundation.BorderStroke(1.dp, StatusError),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_signout_button")
                    ) {
                        Text(text = strings.signOut, color = StatusError, fontWeight = FontWeight.Bold)
                    }
                    TextButton(
                        onClick = {
                            onSignOutAllSessions()
                            Toast.makeText(context, strings.allSessionsRevokedMsg, Toast.LENGTH_SHORT).show()
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("settings_signout_all_button")
                    ) {
                        Text(
                            text = strings.revokeAllSessionsBtn,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            }
        }
    }

    if (showEditProfileDialog && currentUser != null) {
        var nameInput by remember(currentUser) { mutableStateOf(currentUser.displayName) }
        var cityInput by remember(currentUser) { mutableStateOf(currentUser.city) }
        var cpInput by remember(currentUser) { mutableStateOf(currentUser.postalCode) }
        var phoneInput by remember(currentUser) { mutableStateOf(currentUser.phoneNumber) }
        var cpErrorMsg by remember(currentUser) { mutableStateOf<String?>(null) }
        var phoneErrorMsg by remember(currentUser) { mutableStateOf<String?>(null) }

        AlertDialog(
            onDismissRequest = { showEditProfileDialog = false },
            title = { Text(strings.editMyProfileBtn, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(strings.fullNameLabel, fontSize = 12.sp) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = phoneInput,
                        onValueChange = {
                            phoneInput = SpainData.normalizeSpanishPhoneInput(it)
                            phoneErrorMsg = null
                        },
                        isError = phoneErrorMsg != null,
                        label = { Text(strings.phoneLabel, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    phoneErrorMsg?.let { err ->
                        Text(text = err, fontSize = 11.sp, color = StatusError)
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = cityInput,
                            onValueChange = { cityInput = it },
                            label = { Text(strings.cityLabel, fontSize = 12.sp) },
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = cpInput,
                            onValueChange = {
                                if (it.length <= 5) {
                                    cpInput = it.filter { ch -> ch.isDigit() }
                                    cpErrorMsg = null
                                }
                            },
                            isError = cpErrorMsg != null,
                            label = { Text(strings.postalCodeLabel, fontSize = 12.sp) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    cpErrorMsg?.let { err ->
                        Text(text = err, fontSize = 11.sp, color = StatusError)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val normalizedRaw = if (phoneInput.isBlank()) "" else SpainData.normalizeSpanishPhoneInput(phoneInput).trim()
                        if (!SpainData.isValidOptionalSpanishPhone(normalizedRaw)) {
                            phoneErrorMsg = strings.errorInvalidPhone
                            return@Button
                        }
                        val normalizedPhone = if (normalizedRaw == "+34") "" else normalizedRaw
                        if (cpInput.isNotBlank() && !OfiYaV5Features.isValidSpanishPostalCode(cpInput)) {
                            cpErrorMsg = strings.errorInvalidPostalCode
                            return@Button
                        }
                        onUpdateUserProfile(nameInput.trim(), cityInput.trim(), cpInput.trim(), normalizedPhone)
                        showEditProfileDialog = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                ) {
                    Text(strings.save, color = Color.White, fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditProfileDialog = false }) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }

    if (showPrivacyDialog) {
        AlertDialog(
            onDismissRequest = { showPrivacyDialog = false },
            title = { Text(strings.privacyPolicy, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.privacyContent,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 19.sp
                    )
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(strings.privacyUrl)))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${strings.openPrivacyOnline} →",
                            color = AmberPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                    TextButton(
                        onClick = {
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(strings.termsUrl)))
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "${strings.openTermsOnline} →",
                            color = AmberPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = { showPrivacyDialog = false },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                ) {
                    Text(strings.close, color = Color.White)
                }
            }
        )
    }

    if (showGdprDeleteDialog) {
        AlertDialog(
            onDismissRequest = { if (!isSubmittingGdprDelete) showGdprDeleteDialog = false },
            title = {
                Text(
                    text = strings.gdprDeleteConfirmTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.gdprDeleteConfirmDesc,
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        lineHeight = 18.sp
                    )
                    OutlinedTextField(
                        value = gdprDeleteReason,
                        onValueChange = { gdprDeleteReason = it; gdprDeleteError = null },
                        placeholder = { Text(strings.messageLabel, fontSize = 12.sp) },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    )
                    gdprDeleteError?.let { err ->
                        Text(text = err, fontSize = 12.sp, color = StatusError)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        scope.launch {
                            isSubmittingGdprDelete = true
                            gdprDeleteError = null
                            val res = onRequestAccountDeletion(gdprDeleteReason)
                            isSubmittingGdprDelete = false
                            if (res.isSuccess) {
                                gdprDeleteSubmitted = true
                                gdprDeleteReason = ""
                                showGdprDeleteDialog = false
                            } else {
                                gdprDeleteError = strings.errorSaveFailed
                            }
                        }
                    },
                    enabled = !isSubmittingGdprDelete,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusError)
                ) {
                    if (isSubmittingGdprDelete) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(strings.privacyTypeDelete, color = Color.White, fontWeight = FontWeight.Bold)
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!isSubmittingGdprDelete) showGdprDeleteDialog = false },
                    enabled = !isSubmittingGdprDelete
                ) {
                    Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        )
    }
}
