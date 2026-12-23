package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Help
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import com.example.localization.AppLanguage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.UserAccount
import com.example.ui.components.OfiYaBrandLogo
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
import com.example.update.ManualUpdateCheckStatus
import com.example.v5.OfiYaPrivacyExporter
import com.example.v5.OfiYaV5Features
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SupportAndSettingsScreen(
    currentUser: UserAccount?,
    userRequests: List<ServiceRequest> = emptyList(),
    favouriteIds: Set<String> = emptySet(),
    manualUpdateStatus: ManualUpdateCheckStatus = ManualUpdateCheckStatus.IDLE,
    onCheckUpdates: () -> Unit = {},
    onLanguageChange: (AppLanguage) -> Unit,
    onUpdateUserProfile: (displayName: String, city: String, postalCode: String, phone: String) -> Unit = { _, _, _, _ -> },
    onToggleNotifications: (Boolean) -> Unit = {},
    onSubmitTicket: suspend (SupportTicket) -> Result<Unit>,
    onRequestAccountDeletion: suspend (String) -> Result<Unit> = { Result.success(Unit) },
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val scope = rememberCoroutineScope()

    var supportSubject by remember { mutableStateOf("") }
    var supportMessage by remember { mutableStateOf("") }
    var isSendingTicket by remember { mutableStateOf(false) }
    var ticketSentSuccess by remember { mutableStateOf(false) }
    var ticketErrorMsg by remember { mutableStateOf<String?>(null) }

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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentUser?.displayName ?: strings.appName,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            Text(
                                text = "${currentUser?.email ?: ""} • ${currentUser?.city ?: "Madrid"} (${currentUser?.postalCode ?: "28001"})",
                                fontSize = 12.sp,
                                color = Cream200
                            )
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
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    val roleBadgeText = when (currentUser?.role) {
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

        // Notifications & Privacy Settings
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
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
                            checked = currentUser?.notificationsEnabled ?: true,
                            onCheckedChange = onToggleNotifications,
                            colors = SwitchDefaults.colors(
                                checkedThumbColor = Color.White,
                                checkedTrackColor = AmberPrimary
                            )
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
                            enabled = currentUser != null,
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
                            enabled = currentUser != null,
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
                        enabled = currentUser != null,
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
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = strings.contactSupportTitle,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(10.dp))

                    OutlinedTextField(
                        value = supportSubject,
                        onValueChange = { supportSubject = it; ticketErrorMsg = null; ticketSentSuccess = false },
                        placeholder = { Text(strings.subjectLabel, fontSize = 12.sp) },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(8.dp))

                    OutlinedTextField(
                        value = supportMessage,
                        onValueChange = { supportMessage = it; ticketErrorMsg = null; ticketSentSuccess = false },
                        placeholder = { Text(strings.messageLabel, fontSize = 12.sp) },
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 85.dp)
                    )

                    Spacer(modifier = Modifier.height(10.dp))

                    Button(
                        onClick = {
                            val user = currentUser
                            if (user != null && supportSubject.isNotBlank() && supportMessage.isNotBlank()) {
                                scope.launch {
                                    isSendingTicket = true
                                    ticketErrorMsg = null
                                    ticketSentSuccess = false
                                    val res = onSubmitTicket(
                                        SupportTicket(
                                            userId = user.id,
                                            userName = user.displayName,
                                            userEmail = user.email,
                                            subject = supportSubject.trim(),
                                            message = supportMessage.trim()
                                        )
                                    )
                                    if (res.isSuccess) {
                                        ticketSentSuccess = true
                                        supportSubject = ""
                                        supportMessage = ""
                                    } else {
                                        ticketErrorMsg = strings.errorSaveFailed
                                    }
                                    isSendingTicket = false
                                }
                            }
                        },
                        enabled = !isSendingTicket && currentUser != null && supportSubject.isNotBlank() && supportMessage.isNotBlank(),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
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
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (ticketSentSuccess) {
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.messageSent,
                            fontSize = 11.sp,
                            color = StatusSuccess
                        )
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

        // Sign out
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                OutlinedButton(
                    onClick = onSignOut,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, StatusError),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("settings_signout_button")
                ) {
                    Text(text = strings.signOut, color = StatusError, fontWeight = FontWeight.Bold)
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
                        onValueChange = { phoneInput = it },
                        label = { Text(strings.phoneLabel, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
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
                        if (cpInput.isNotBlank() && !OfiYaV5Features.isValidSpanishPostalCode(cpInput)) {
                            cpErrorMsg = strings.errorInvalidPostalCode
                            return@Button
                        }
                        onUpdateUserProfile(nameInput.trim(), cityInput.trim(), cpInput.trim(), phoneInput.trim())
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
