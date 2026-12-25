package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Assignment
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseV23Client
import com.example.data.V23Result
import com.example.localization.TranslationStrings
import com.example.v5.OfiYaV115Features
import com.example.model.AdminAppVersionEntry
import com.example.model.AdminSubscriptionEntry
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.PaymentDetails
import com.example.model.PushCampaign
import com.example.model.ServiceRequest
import com.example.model.UserAccount
import com.example.ui.components.NotificationTestActionCard
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlinx.coroutines.launch

fun LazyListScope.adminUsersTabContent(
    users: List<UserAccount>,
    searchQuery: String,
    roleFilter: String,
    strings: TranslationStrings,
    onSearchChange: (String) -> Unit,
    onRoleFilterChange: (String) -> Unit,
    onUserClick: (UserAccount) -> Unit
) {
    item(key = "admin_users_controls") {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = AmberPrimary) },
                placeholder = { Text(strings.adminSearchHint, fontSize = 12.sp) },
                singleLine = true,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_users_search_input")
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(
                    listOf(
                        "all" to strings.adminFilterAllRoles,
                        "client" to strings.adminFilterClients,
                        "craftsman" to strings.adminFilterCraftsmen,
                        "admin" to strings.adminFilterAdmins
                    )
                ) { (roleKey, label) ->
                    FilterChip(
                        selected = roleFilter == roleKey,
                        onClick = { onRoleFilterChange(roleKey) },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }
    }

    val cleanQuery = searchQuery.trim().lowercase(Locale.ROOT)
    val filteredUsers = users.filter { u ->
        val matchesRole = roleFilter == "all" || u.role.equals(roleFilter, ignoreCase = true)
        val matchesText = cleanQuery.isBlank() ||
            u.displayName.lowercase(Locale.ROOT).contains(cleanQuery) ||
            u.email.lowercase(Locale.ROOT).contains(cleanQuery) ||
            u.city.lowercase(Locale.ROOT).contains(cleanQuery)
        matchesRole && matchesText
    }

    if (filteredUsers.isEmpty()) {
        item(key = "admin_users_empty") { EmptyStateText(strings.emptyUsersLabel) }
    } else {
        items(filteredUsers, key = { it.id }) { user ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onUserClick(user) }
                    .testTag("admin_user_card_${user.id}")
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Default.Person,
                        contentDescription = null,
                        tint = AmberPrimary,
                        modifier = Modifier.size(28.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName.ifBlank { strings.genericUserFallback },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "${user.email} • ${user.city} (${user.postalCode})",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Surface(
                        shape = RoundedCornerShape(6.dp),
                        color = AmberContainer
                    ) {
                        Text(
                            text = user.role.uppercase(Locale.ROOT),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberDark,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }
    }
}

fun LazyListScope.adminBookingsTabContent(
    requests: List<ServiceRequest>,
    statusFilter: String,
    strings: TranslationStrings,
    onStatusFilterChange: (String) -> Unit,
    onBookingClick: (ServiceRequest) -> Unit
) {
    item(key = "admin_bookings_filters") {
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(
                listOf(
                    "all" to strings.filterAllLabel,
                    "pending" to strings.statusPending,
                    "accepted" to strings.statusAccepted,
                    "in_progress" to strings.statusInProgress,
                    "completed" to strings.statusCompleted,
                    "cancelled" to strings.statusCancelled
                )
            ) { (statusKey, label) ->
                FilterChip(
                    selected = statusFilter == statusKey,
                    onClick = { onStatusFilterChange(statusKey) },
                    label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
        }
    }

    val filtered = if (statusFilter == "all") requests else requests.filter { it.status.equals(statusFilter, ignoreCase = true) }
    if (filtered.isEmpty()) {
        item(key = "admin_bookings_empty") { EmptyStateText(strings.adminBookingsEmpty) }
    } else {
        items(filtered, key = { it.id }) { req ->
            val statusColor = when (req.status.lowercase(Locale.ROOT)) {
                "completed" -> StatusSuccess
                "cancelled" -> StatusError
                "accepted", "in_progress" -> AmberDark
                else -> StatusWarning
            }
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onBookingClick(req) }
                    .testTag("admin_booking_card_${req.id}")
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                            Icon(Icons.AutoMirrored.Filled.Assignment, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = req.title.ifBlank { getCraftLocalizedName(CraftType.fromId(req.craft), strings) },
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(shape = RoundedCornerShape(6.dp), color = statusColor.copy(alpha = 0.14f)) {
                            Text(
                                text = req.status.uppercase(Locale.ROOT),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = statusColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "${req.clientName} → ${req.craftsmanName} • ${req.city}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${req.estimatedPrice.toInt()} € · ${req.urgency}",
                        fontSize = 11.sp,
                        color = AmberDark,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

fun LazyListScope.adminSubscriptionsTabContent(
    craftsmen: List<Craftsman>,
    queueEntries: List<AdminSubscriptionEntry>,
    isLoading: Boolean,
    errorMessage: String?,
    updatingId: String?,
    strings: TranslationStrings,
    onRetry: () -> Unit,
    onApprove: (AdminSubscriptionEntry) -> Unit,
    onReject: (AdminSubscriptionEntry) -> Unit
) {
    item(key = "admin_sub_queue_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.adminSubQueueTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(
                onClick = onRetry,
                enabled = !isLoading,
                modifier = Modifier.height(48.dp)
            ) {
                Icon(Icons.Default.Refresh, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(strings.retryBtn, fontSize = 11.sp, color = AmberPrimary)
            }
        }
    }

    if (isLoading) {
        item(key = "admin_sub_loading") {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = AmberPrimary, modifier = Modifier.size(26.dp))
            }
        }
    } else if (!errorMessage.isNullOrBlank()) {
        val isRlsBlocked = errorMessage.contains("401") || errorMessage.contains("403")
        item(key = "admin_sub_rls_notice") {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = StatusWarning.copy(alpha = 0.14f),
                border = BorderStroke(1.dp, StatusWarning),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = if (isRlsBlocked) strings.adminSubRlsReadOnlyNote else errorMessage,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(12.dp)
                )
            }
        }
    }

    if (queueEntries.isNotEmpty()) {
        items(queueEntries, key = { "sub_${it.sourceTable}_${it.id}" }) { entry ->
            val isPending = entry.status.equals("pending", ignoreCase = true) || entry.status.equals("pending_verification", ignoreCase = true)
            val isBusy = updatingId == entry.id
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(
                            text = entry.craftsmanName.ifBlank { entry.craftsmanId },
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = if (entry.status.equals("active", ignoreCase = true)) StatusSuccess.copy(alpha = 0.15f) else AmberContainer
                        ) {
                            Text(
                                text = entry.status.uppercase(Locale.ROOT),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = if (entry.status.equals("active", ignoreCase = true)) StatusSuccess else AmberDark,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                    Text(
                        text = "${entry.planPriceEur.toInt()} €/mes • ${entry.paymentReference.ifBlank { entry.sourceTable }}",
                        fontSize = 11.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    if (isPending || entry.status.equals("trial", ignoreCase = true)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = { onApprove(entry) },
                                enabled = !isBusy,
                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(strings.adminSubApproveBtn, fontSize = 12.sp, color = Color.White, maxLines = 1, softWrap = false)
                            }
                            OutlinedButton(
                                onClick = { onReject(entry) },
                                enabled = !isBusy,
                                shape = RoundedCornerShape(8.dp),
                                border = BorderStroke(1.dp, StatusError),
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Text(strings.adminSubRejectBtn, fontSize = 12.sp, color = StatusError, maxLines = 1, softWrap = false)
                            }
                        }
                    }
                }
            }
        }
    }

    if (craftsmen.isEmpty() && queueEntries.isEmpty()) {
        item(key = "admin_sub_empty") { EmptyStateText(strings.emptyQueueLabel) }
    } else {
        items(craftsmen, key = { "pro_sub_${it.id}" }) { craftsman ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = craftsman.name,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    val isProActive = craftsman.isProAccessAllowed()
                    val subBadgeText = when {
                        (craftsman.subscriptionStatus == "active" || craftsman.subscriptionStatus == "paid") && isProActive -> strings.paidPlanActiveStatus
                        craftsman.subscriptionStatus == "trial" && isProActive ->
                            "${strings.trialDaysLeftPrefix}${craftsman.trialDaysRemaining}${strings.trialDaysLeftSuffix}"
                        craftsman.subscriptionStatus == "pending" -> strings.subscriptionPendingApprovalStatus
                        craftsman.subscriptionStatus == "expired" -> strings.trialExpiredStatus
                        else -> strings.subscriptionPausedStatus
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = if (isProActive) AmberContainer else MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Text(
                            text = subBadgeText,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (isProActive) AmberDark else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    var revealCraftsmanIban by remember(craftsman.id) { mutableStateOf(false) }
                    val displayIban = when {
                        craftsman.iban.isBlank() -> strings.ibanPlaceholder
                        revealCraftsmanIban -> craftsman.iban
                        else -> OfiYaV115Features.maskIban(craftsman.iban)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "${strings.ibanLabel}: $displayIban",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f)
                        )
                        if (craftsman.iban.isNotBlank()) {
                            TextButton(
                                onClick = { revealCraftsmanIban = !revealCraftsmanIban },
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("admin_craftsman_iban_toggle_${craftsman.id}")
                            ) {
                                Text(
                                    text = if (revealCraftsmanIban) strings.adminIbanHideBtn else strings.adminIbanRevealBtn,
                                    fontSize = 11.sp,
                                    color = AmberPrimary,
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminMarketingComposerCard(
    v23Client: SupabaseV23Client,
    actorId: String,
    strings: TranslationStrings,
    onCampaignCreated: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var langTab by remember { mutableStateOf("es") }
    var titleEs by remember { mutableStateOf("") }
    var titleCa by remember { mutableStateOf("") }
    var titleEn by remember { mutableStateOf("") }
    var titleFr by remember { mutableStateOf("") }
    var bodyEs by remember { mutableStateOf("") }
    var bodyCa by remember { mutableStateOf("") }
    var bodyEn by remember { mutableStateOf("") }
    var bodyFr by remember { mutableStateOf("") }

    var audience by remember { mutableStateOf("all") }
    var cityFilter by remember { mutableStateOf("") }
    var tradeFilter by remember { mutableStateOf("") }
    var scheduleOption by remember { mutableStateOf("now") }
    var deepLink by remember { mutableStateOf("ofiya://search") }
    var isSending by remember { mutableStateOf(false) }
    var feedback by remember { mutableStateOf<String?>(null) }
    var isError by remember { mutableStateOf(false) }

    val activeTitle = when (langTab) {
        "ca" -> titleCa
        "en" -> titleEn
        "fr" -> titleFr
        else -> titleEs
    }
    val activeBody = when (langTab) {
        "ca" -> bodyCa
        "en" -> bodyEn
        "fr" -> bodyFr
        else -> bodyEs
    }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = strings.adminComposerTitle,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = AmberContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.adminComposerPreparedNotice,
                    fontSize = 11.sp,
                    color = AmberDark,
                    modifier = Modifier.padding(10.dp)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf("es", "ca", "en", "fr").forEach { code ->
                    FilterChip(
                        selected = langTab == code,
                        onClick = { langTab = code },
                        label = { Text(code.uppercase(Locale.ROOT), fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            OutlinedTextField(
                value = activeTitle,
                onValueChange = { v ->
                    when (langTab) {
                        "ca" -> titleCa = v
                        "en" -> titleEn = v
                        "fr" -> titleFr = v
                        else -> titleEs = v
                    }
                    feedback = null
                },
                label = { Text("${strings.subjectLabel} (${langTab.uppercase(Locale.ROOT)})", fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_composer_title_input")
            )
            OutlinedTextField(
                value = activeBody,
                onValueChange = { v ->
                    when (langTab) {
                        "ca" -> bodyCa = v
                        "en" -> bodyEn = v
                        "fr" -> bodyFr = v
                        else -> bodyEs = v
                    }
                    feedback = null
                },
                label = { Text("${strings.messageLabel} (${langTab.uppercase(Locale.ROOT)})", fontSize = 12.sp) },
                maxLines = 3,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_composer_body_input")
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "all" to strings.audienceAllLabel,
                    "clients" to strings.audienceClientsLabel,
                    "craftsmen" to strings.audienceCraftsmenLabel
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = audience == key,
                        onClick = { audience = key },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = cityFilter,
                    onValueChange = { cityFilter = it },
                    label = { Text(strings.landingCityFilterLabel, fontSize = 11.sp) },
                    placeholder = { Text(strings.adminComposerCityPlaceholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = tradeFilter,
                    onValueChange = { tradeFilter = it },
                    label = { Text(strings.landingTradeFilterLabel, fontSize = 11.sp) },
                    placeholder = { Text(strings.adminComposerTradePlaceholder, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf(
                    "now" to strings.pushScheduleNow,
                    "1h" to strings.pushSchedule1h,
                    "tomorrow" to strings.pushScheduleTomorrow
                ).forEach { (k, label) ->
                    FilterChip(
                        selected = scheduleOption == k,
                        onClick = { scheduleOption = k },
                        label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                    )
                }
            }

            OutlinedTextField(
                value = deepLink,
                onValueChange = { deepLink = it },
                label = { Text(strings.adminComposerDeepLinkLabel, fontSize = 11.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                items(
                    listOf(
                        "ofiya://search",
                        "ofiya://offers",
                        "ofiya://requests",
                        "ofiya://subscription",
                        "ofiya://notifications"
                    )
                ) { preset ->
                    FilterChip(
                        selected = deepLink == preset,
                        onClick = { deepLink = preset },
                        label = { Text(preset, fontSize = 10.sp, maxLines = 1, softWrap = false) }
                    )
                }
            }

            val previewTitle = activeTitle.ifBlank { titleEs }
            val previewBody = activeBody.ifBlank { bodyEs }
            if (previewTitle.isNotBlank() || previewBody.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("admin_composer_preview_card")
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Notifications, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${strings.pushPreviewTitle} (${langTab.uppercase(Locale.ROOT)}) • OfiYa",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(previewTitle.ifBlank { "..." }, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                        Text(previewBody.ifBlank { "..." }, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }

            if (!feedback.isNullOrBlank()) {
                Text(
                    text = feedback.orEmpty(),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (isError) StatusError else StatusSuccess
                )
            }

            val baseTitle = titleEs.trim().ifBlank { previewTitle.trim() }
            val baseBody = bodyEs.trim().ifBlank { previewBody.trim() }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Button(
                    onClick = {
                        if (baseTitle.isBlank() || baseBody.isBlank()) return@Button
                        scope.launch {
                            isSending = true
                            val res = v23Client.createPushCampaign(
                                title = baseTitle,
                                body = baseBody,
                                audience = audience,
                                titleEs = titleEs.ifBlank { baseTitle },
                                titleCa = titleCa,
                                titleEn = titleEn,
                                titleFr = titleFr,
                                bodyEs = bodyEs.ifBlank { baseBody },
                                bodyCa = bodyCa,
                                bodyEn = bodyEn,
                                bodyFr = bodyFr,
                                targetCity = cityFilter,
                                targetTrade = tradeFilter,
                                scheduledAt = "",
                                deepLink = deepLink,
                                notificationType = "marketing",
                                sendNow = true,
                                actorId = actorId
                            )
                            isSending = false
                            when (res) {
                                is V23Result.Ok -> {
                                    isError = false
                                    feedback = if (res.data.startsWith("sent:")) {
                                        "${strings.testPushEdgeResultPrefix}: ${res.data}"
                                    } else {
                                        strings.adminComposerQueuedMsg
                                    }
                                    onCampaignCreated()
                                }
                                is V23Result.Err -> {
                                    isError = true
                                    feedback = res.message
                                }
                            }
                        }
                    },
                    enabled = !isSending && baseTitle.isNotBlank() && baseBody.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_composer_send_btn")
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, tint = Color.White, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(strings.adminComposerSendNowBtn, fontSize = 11.sp, color = Color.White, maxLines = 1, softWrap = false)
                }

                OutlinedButton(
                    onClick = {
                        if (baseTitle.isBlank() || baseBody.isBlank()) return@OutlinedButton
                        scope.launch {
                            isSending = true
                            val offsetMs = when (scheduleOption) {
                                "1h" -> 60L * 60L * 1000L
                                "tomorrow" -> 24L * 60L * 60L * 1000L
                                else -> 5L * 60L * 1000L
                            }
                            val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
                                timeZone = TimeZone.getTimeZone("UTC")
                            }.format(Date(System.currentTimeMillis() + offsetMs))
                            val res = v23Client.createPushCampaign(
                                title = baseTitle,
                                body = baseBody,
                                audience = audience,
                                titleEs = titleEs.ifBlank { baseTitle },
                                titleCa = titleCa,
                                titleEn = titleEn,
                                titleFr = titleFr,
                                bodyEs = bodyEs.ifBlank { baseBody },
                                bodyCa = bodyCa,
                                bodyEn = bodyEn,
                                bodyFr = bodyFr,
                                targetCity = cityFilter,
                                targetTrade = tradeFilter,
                                scheduledAt = iso,
                                deepLink = deepLink,
                                notificationType = "marketing",
                                sendNow = false,
                                actorId = actorId
                            )
                            isSending = false
                            when (res) {
                                is V23Result.Ok -> {
                                    isError = false
                                    feedback = strings.adminComposerScheduledMsg
                                    onCampaignCreated()
                                }
                                is V23Result.Err -> {
                                    isError = true
                                    feedback = res.message
                                }
                            }
                        }
                    },
                    enabled = !isSending && baseTitle.isNotBlank() && baseBody.isNotBlank(),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_composer_schedule_btn")
                ) {
                    Text(strings.adminComposerScheduleBtn, fontSize = 11.sp, color = AmberPrimary, maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

fun LazyListScope.adminConfigTabContent(
    versions: List<AdminAppVersionEntry>,
    isLoading: Boolean,
    errorMessage: String?,
    testPushFeedback: String?,
    adminPaymentDetails: PaymentDetails = PaymentDetails(),
    adminIbanSaving: Boolean = false,
    adminIbanFeedback: String? = null,
    adminIbanFeedbackIsError: Boolean = false,
    onSaveAdminPaymentDetails: (PaymentDetails) -> Unit = {},
    strings: TranslationStrings,
    onRefreshVersions: () -> Unit,
    onSendTestPush: () -> Unit,
    onOpenAdminQueues: () -> Unit
) {
    item(key = "admin_config_test_push") {
        NotificationTestActionCard(
            testFeedback = testPushFeedback,
            onSendTestPush = onSendTestPush
        )
    }

    item(key = "admin_config_private_iban") {
        AdminIbanConfigCard(
            savedDetails = adminPaymentDetails,
            isSaving = adminIbanSaving,
            feedback = adminIbanFeedback,
            feedbackIsError = adminIbanFeedbackIsError,
            strings = strings,
            onSave = onSaveAdminPaymentDetails
        )
    }

    item(key = "admin_config_queues_shortcut") {
        OutlinedButton(
            onClick = onOpenAdminQueues,
            shape = RoundedCornerShape(10.dp),
            border = BorderStroke(1.dp, AmberPrimary),
            modifier = Modifier.fillMaxWidth().height(48.dp)
        ) {
            Text(strings.adminQueuesTitle, color = AmberPrimary, fontWeight = FontWeight.Bold, fontSize = 12.sp)
        }
    }

    item(key = "admin_config_versions_header") {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = strings.adminAppVersionsTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            OutlinedButton(onClick = onRefreshVersions, enabled = !isLoading, modifier = Modifier.height(48.dp)) {
                Text(strings.retryBtn, fontSize = 11.sp, color = AmberPrimary)
            }
        }
    }

    if (isLoading) {
        item(key = "admin_config_loading") {
            Row(modifier = Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.Center) {
                CircularProgressIndicator(color = AmberPrimary, modifier = Modifier.size(26.dp))
            }
        }
    } else if (!errorMessage.isNullOrBlank()) {
        item(key = "admin_config_error") {
            Text(errorMessage, fontSize = 12.sp, color = StatusError)
        }
    } else if (versions.isEmpty()) {
        item(key = "admin_config_empty") {
            EmptyStateText(strings.adminAppVersionsEmpty)
        }
    } else {
        items(versions, key = { "ver_${it.versionCode}_${it.versionName}" }) { ver ->
            Card(
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "v${ver.versionName} (code ${ver.versionCode})${if (ver.forceUpdate) strings.adminMandatoryBadge else ""}",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (ver.apkSha256.isNotBlank()) {
                        Text(
                            text = "SHA-256: ${ver.apkSha256.take(18)}…",
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (ver.releaseNotesEs.isNotBlank()) {
                        Text(
                            text = ver.releaseNotesEs,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun AdminUserDetailDialog(
    user: UserAccount,
    linkedCraftsman: Craftsman?,
    strings: TranslationStrings,
    onVerifyCraftsman: (String, Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = strings.adminDetailTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(text = user.displayName.ifBlank { strings.genericUserFallback }, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text(text = "${strings.emailLabel}: ${user.email}", fontSize = 12.sp)
                if (user.phoneNumber.isNotBlank()) {
                    Text(text = "${strings.phoneLabel}: ${user.phoneNumber}", fontSize = 12.sp)
                }
                val roleDisplay = when (user.role.lowercase(Locale.ROOT)) {
                    "craftsman" -> strings.navProPanel
                    "admin" -> strings.navAdmin
                    else -> strings.roleClientTitle
                }
                Text(text = "${strings.signedInAs}: $roleDisplay", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AmberDark)
                Surface(shape = RoundedCornerShape(8.dp), color = AmberContainer) {
                    Text(
                        text = strings.adminRoleReadOnlyNote,
                        fontSize = 11.sp,
                        color = AmberDark,
                        modifier = Modifier.padding(8.dp)
                    )
                }
                if (linkedCraftsman != null) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${getCraftLocalizedName(CraftType.fromId(linkedCraftsman.craft), strings)} • ${linkedCraftsman.subscriptionStatus}",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = { onVerifyCraftsman(linkedCraftsman.id, !linkedCraftsman.verified) },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text(
                            text = if (linkedCraftsman.verified) strings.adminRevoke else strings.adminApprove,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
fun AdminBookingDetailDialog(
    request: ServiceRequest,
    strings: TranslationStrings,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = strings.adminDetailTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = request.title.ifBlank { getCraftLocalizedName(CraftType.fromId(request.craft), strings) },
                    fontWeight = FontWeight.Bold,
                    fontSize = 15.sp
                )
                if (request.description.isNotBlank()) {
                    Text(text = request.description, fontSize = 12.sp)
                }
                Text(text = "${request.clientName} → ${request.craftsmanName}", fontSize = 12.sp)
                Text(text = "${request.city} (${request.postalCode}) · ${request.address}", fontSize = 12.sp)
                Text(text = "${request.estimatedPrice.toInt()} € · ${request.status.uppercase(Locale.ROOT)} · ${request.urgency}", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AmberDark)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.close) }
        }
    )
}

@Composable
private fun AdminIbanConfigCard(
    savedDetails: PaymentDetails,
    isSaving: Boolean,
    feedback: String?,
    feedbackIsError: Boolean,
    strings: TranslationStrings,
    onSave: (PaymentDetails) -> Unit
) {
    var beneficiaryDraft by remember(savedDetails) { mutableStateOf(savedDetails.beneficiary) }
    var ibanDraft by remember(savedDetails) { mutableStateOf(savedDetails.iban) }
    var bicDraft by remember(savedDetails) { mutableStateOf(savedDetails.bic) }
    var bankDraft by remember(savedDetails) { mutableStateOf(savedDetails.bank) }
    var reveal by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(14.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_iban_config_card")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = strings.adminIbanSectionTitle,
                fontSize = 14.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = strings.adminIbanMaskedHint,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (savedDetails.iban.isNotBlank() && !reveal) {
                Text(
                    text = "${strings.ibanLabel}: ${OfiYaV115Features.maskIban(savedDetails.iban)}",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = AmberDark
                )
            }
            OutlinedTextField(
                value = beneficiaryDraft,
                onValueChange = { beneficiaryDraft = it },
                label = { Text(strings.paymentBeneficiaryLabel, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_payment_beneficiary_input")
            )
            OutlinedTextField(
                value = ibanDraft,
                onValueChange = { ibanDraft = it },
                label = { Text(strings.ibanLabel, fontSize = 12.sp) },
                placeholder = { Text(strings.ibanPlaceholder, fontSize = 12.sp) },
                singleLine = true,
                visualTransformation = if (reveal) VisualTransformation.None else PasswordVisualTransformation(),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_iban_input")
            )
            OutlinedTextField(
                value = bicDraft,
                onValueChange = { bicDraft = it },
                label = { Text(strings.paymentBicLabel, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_payment_bic_input")
            )
            OutlinedTextField(
                value = bankDraft,
                onValueChange = { bankDraft = it },
                label = { Text(strings.paymentBankLabel, fontSize = 12.sp) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("admin_payment_bank_input")
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = { reveal = !reveal },
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("admin_iban_reveal_toggle")
                ) {
                    Text(
                        text = if (reveal) strings.adminIbanHideBtn else strings.adminIbanRevealBtn,
                        fontSize = 12.sp,
                        color = AmberPrimary
                    )
                }
                Button(
                    onClick = {
                        onSave(
                            PaymentDetails(
                                beneficiary = beneficiaryDraft,
                                iban = ibanDraft,
                                bic = bicDraft,
                                bank = bankDraft
                            )
                        )
                    },
                    enabled = !isSaving,
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("admin_iban_save_btn")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            color = Charcoal950,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(18.dp)
                        )
                    } else {
                        Text(
                            text = strings.save,
                            color = Charcoal950,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
            if (!feedback.isNullOrBlank()) {
                Text(
                    text = feedback,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = if (feedbackIsError) StatusError else StatusSuccess
                )
            }
        }
    }
}


