package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.EuCountries
import com.example.data.TradeCatalog
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import androidx.compose.runtime.LaunchedEffect
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.ErrorReportEntry
import com.example.model.ModerationReport
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.UserAccount
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.CsvExportActionCard
import com.example.ui.components.OfiYaBrandLogo
import com.example.v5.AdminAnalyticsAggregator
import com.example.v5.SupportTicketHelper
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.Cream50
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.ui.theme.StatusWarning
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminPanelScreen(
    craftsmen: List<Craftsman>,
    users: List<UserAccount> = emptyList(),
    supportTickets: List<SupportTicket>,
    moderationReports: List<ModerationReport> = emptyList(),
    allRequests: List<ServiceRequest> = emptyList(),
    openDisputesCount: Int = 0,
    onVerifyCraftsman: (craftsmanId: String, verified: Boolean) -> Unit,
    onResolveTicket: (ticketId: String) -> Unit = {},
    onReplyToTicket: suspend (ticketId: String, body: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onResolveReport: (reportId: String) -> Unit = {},
    onOpenAdminQueues: () -> Unit = {},
    onFetchErrorReports: (suspend () -> Result<List<ErrorReportEntry>>)? = null,
    onUpdateErrorStatus: (suspend (fingerprint: String, newStatus: String) -> Result<Unit>)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("verification") }
    var ticketStatusFilter by remember { mutableStateOf("all") }
    var reportStatusFilter by remember { mutableStateOf("all") }
    var errorReports by remember { mutableStateOf<List<ErrorReportEntry>>(emptyList()) }
    var errorReportsLoading by remember { mutableStateOf(false) }
    var errorReportsFailed by remember { mutableStateOf(false) }
    var errorStatusUpdatingFp by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(selectedTab, onFetchErrorReports) {
        if (selectedTab == "errors" && onFetchErrorReports != null) {
            errorReportsLoading = true
            errorReportsFailed = false
            val res = onFetchErrorReports()
            errorReportsLoading = false
            res.onSuccess { errorReports = it }
                .onFailure { errorReportsFailed = true }
        }
    }
    val analytics = remember(users, craftsmen, allRequests, supportTickets, moderationReports, openDisputesCount) {
        AdminAnalyticsAggregator.compute(
            users = users,
            craftsmen = craftsmen,
            requests = allRequests,
            tickets = supportTickets,
            reports = moderationReports,
            openDisputesCount = openDisputesCount
        )
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Admin Header
        Surface(
            color = Charcoal900,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OfiYaBrandLogo(size = 40.dp, borderWidth = 1.5.dp)
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Shield,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.adminTitle,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                    }
                    Text(
                        text = strings.adminSubtitle,
                        fontSize = 12.sp,
                        color = Cream200
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                OutlinedButton(
                    onClick = onOpenAdminQueues,
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Text(
                        text = strings.disputesQueueTab,
                        color = AmberPrimary,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Global KPI Cards
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = strings.adminUsersSpain,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "${users.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = strings.adminCraftsmenCount,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "${craftsmen.size}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AmberDark, maxLines = 1, softWrap = false)
                }
            }
            Card(
                modifier = Modifier.weight(1f),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(modifier = Modifier.padding(10.dp)) {
                    Text(
                        text = strings.adminActiveSubs,
                        fontSize = 10.sp,
                        lineHeight = 13.sp,
                        minLines = 2,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(text = "${craftsmen.count { it.isProAccessAllowed() }}", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = StatusSuccess, maxLines = 1, softWrap = false)
                }
            }
        }

        // Analytics KPI & Subscription Breakdown Card
        Card(
            shape = RoundedCornerShape(14.dp),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = strings.adminAnalyticsTitle,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${strings.adminVerifiedPctLabel}: ${analytics.verifiedPercent}%", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("${strings.adminPaidSubsLabel}: ${analytics.activePaidPros} · ${strings.adminTrialSubsLabel}: ${analytics.trialPros}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("${strings.adminCompletedJobsLabel}: ${analytics.completedRequests} (${analytics.completionRatePercent}%)", fontSize = 11.sp, color = StatusSuccess, fontWeight = FontWeight.SemiBold)
                    Text("${strings.adminEstGmvLabel}: ${analytics.estimatedCompletedRevenueEur.toInt()} €", fontSize = 11.sp, color = AmberDark, fontWeight = FontWeight.SemiBold)
                }
                Text(
                    text = "${strings.adminOpenDisputesLabel}: ${analytics.openDisputes}",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        // Section Tabs (Verification, Users, Subscriptions, Tickets, Reports, Categories)
        LazyRow(
            modifier = Modifier.fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedTab == "verification",
                    onClick = { selectedTab = "verification" },
                    label = { Text("${strings.adminTabVerification} (${craftsmen.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == "users",
                    onClick = { selectedTab = "users" },
                    label = { Text("${strings.adminTabUsers} (${users.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == "subscriptions",
                    onClick = { selectedTab = "subscriptions" },
                    label = { Text(strings.adminTabSubscriptions, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == "tickets",
                    onClick = { selectedTab = "tickets" },
                    label = { Text("${strings.adminTabTickets} (${supportTickets.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == "reports",
                    onClick = { selectedTab = "reports" },
                    label = { Text("${strings.adminTabReports} (${moderationReports.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedTab == "categories",
                    onClick = { selectedTab = "categories" },
                    label = { Text("${strings.adminTabCategories} (${CraftType.entries.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Color.White
                    )
                )
            }
            if (onFetchErrorReports != null) {
                item {
                    FilterChip(
                        selected = selectedTab == "errors",
                        onClick = { selectedTab = "errors" },
                        label = {
                            Text(
                                text = "${strings.adminTabErrors}${if (errorReports.isNotEmpty()) " (${errorReports.size})" else ""}",
                                fontSize = 12.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.testTag("admin_tab_errors")
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Tab Content
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            when (selectedTab) {
                "verification" -> {
                    if (craftsmen.isEmpty()) {
                        item { EmptyStateText(strings.emptyQueueLabel) }
                    } else {
                        items(craftsmen, key = { it.id }) { craftsman ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    AnimatedCraftIcon(
                                        craftType = CraftType.fromId(craftsman.craft),
                                        size = 44.dp,
                                        isSelected = craftsman.verified
                                    )
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = craftsman.name,
                                            fontSize = 14.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Text(
                                            text = "${getCraftLocalizedName(CraftType.fromId(craftsman.craft), strings)} • ${craftsman.city} (${craftsman.postalCode})",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = if (craftsman.verified) strings.verifiedBadge else strings.statusPending,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (craftsman.verified) StatusSuccess else AmberDark
                                        )
                                    }

                                    Spacer(modifier = Modifier.width(8.dp))

                                    if (!craftsman.verified) {
                                        Button(
                                            onClick = { onVerifyCraftsman(craftsman.id, true) },
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.adminApprove, fontSize = 11.sp, color = Color.White, maxLines = 1, softWrap = false)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = { onVerifyCraftsman(craftsman.id, false) },
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                            shape = RoundedCornerShape(8.dp),
                                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.adminRevoke, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface, maxLines = 1, softWrap = false)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "users" -> {
                    if (users.isEmpty()) {
                        item { EmptyStateText(strings.emptyUsersLabel) }
                    } else {
                        items(users, key = { it.id }) { user ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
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
                                            text = user.displayName,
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
                                            text = user.role.uppercase(),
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
                "subscriptions" -> {
                    if (craftsmen.isEmpty()) {
                        item { EmptyStateText(strings.emptyQueueLabel) }
                    } else {
                        items(craftsmen, key = { it.id }) { craftsman ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                        craftsman.subscriptionStatus == "active" && isProActive -> strings.paidPlanActiveStatus
                                        craftsman.subscriptionStatus == "trial" && isProActive ->
                                            "${strings.trialDaysLeftPrefix}${craftsman.trialDaysRemaining}${strings.trialDaysLeftSuffix}"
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
                                    Text(
                                        text = "${strings.ibanLabel}: ${if (craftsman.iban.isNotBlank()) craftsman.iban else strings.ibanPlaceholder}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                "tickets" -> {
                    item(key = "tickets_status_filter") {
                        AdminStatusFilterRow(
                            selected = ticketStatusFilter,
                            allLabel = strings.filterAllLabel,
                            pendingLabel = strings.filterPendingLabel,
                            resolvedLabel = strings.filterResolvedLabel,
                            onSelect = { ticketStatusFilter = it }
                        )
                    }
                    val visibleTickets = when (ticketStatusFilter) {
                        "pending" -> supportTickets.filter { it.status != "resolved" }
                        "resolved" -> supportTickets.filter { it.status == "resolved" }
                        else -> supportTickets
                    }
                    if (visibleTickets.isEmpty()) {
                        item { EmptyStateText(strings.emptyRequests) }
                    } else {
                        items(visibleTickets, key = { it.id }, contentType = { "ticket" }) { ticket ->
                            val isResolved = ticket.status == "resolved"
                            var adminReply by remember(ticket.id) { mutableStateOf("") }
                            var adminReplyError by remember(ticket.id) { mutableStateOf<String?>(null) }
                            var isSendingAdminReply by remember(ticket.id) { mutableStateOf(false) }
                            val catLabel = when (ticket.category.lowercase()) {
                                "booking" -> strings.supportCatBooking
                                "payments" -> strings.supportCatPayments
                                "account" -> strings.supportCatAccount
                                "abuse" -> strings.supportCatAbuse
                                "other" -> strings.supportCatOther
                                else -> strings.supportCatTechnical
                            }

                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_ticket_card_${ticket.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = ticket.subject,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isResolved) StatusSuccess.copy(alpha = 0.15f) else AmberContainer
                                        ) {
                                            Text(
                                                text = if (isResolved) strings.adminResolvedBadge else strings.statusPending,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isResolved) StatusSuccess else AmberDark,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant
                                        ) {
                                            Text(
                                                text = catLabel,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp)
                                            )
                                        }
                                        if (ticket.photoUrl.isNotBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(
                                                    imageVector = Icons.Default.Image,
                                                    contentDescription = null,
                                                    tint = AmberPrimary,
                                                    modifier = Modifier.size(14.dp)
                                                )
                                                Spacer(modifier = Modifier.width(3.dp))
                                                Text(
                                                    text = strings.supportPhotoAttachedBadge,
                                                    fontSize = 10.sp,
                                                    color = AmberDark,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }
                                    }
                                    Text(
                                        text = "${ticket.userName} (${ticket.userEmail})",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(text = ticket.message, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)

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
                                                color = if (isAdminReply) AmberContainer else MaterialTheme.colorScheme.surfaceVariant,
                                                modifier = Modifier.fillMaxWidth()
                                            ) {
                                                Column(modifier = Modifier.padding(8.dp)) {
                                                    Text(
                                                        text = if (isAdminReply) "${reply.authorName} · OfiYa" else reply.authorName,
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = if (isAdminReply) AmberDark else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                    Text(text = reply.body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                                }
                                            }
                                        }
                                    }

                                    if (!isResolved) {
                                        OutlinedTextField(
                                            value = adminReply,
                                            onValueChange = {
                                                adminReply = it.take(SupportTicketHelper.MAX_REPLY_LEN)
                                                adminReplyError = null
                                            },
                                            placeholder = { Text(strings.supportReplyPlaceholder, fontSize = 11.sp) },
                                            maxLines = 3,
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("admin_reply_input_${ticket.id}")
                                        )
                                        adminReplyError?.let { err ->
                                            Text(text = err, fontSize = 11.sp, color = StatusError)
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedButton(
                                                onClick = {
                                                    val v = SupportTicketHelper.validateReply(adminReply)
                                                    if (!v.isValid) {
                                                        adminReplyError = strings.supportValidationReplyEmpty
                                                        return@OutlinedButton
                                                    }
                                                    scope.launch {
                                                        isSendingAdminReply = true
                                                        val res = onReplyToTicket(ticket.id, adminReply.trim())
                                                        if (res.isSuccess) {
                                                            adminReply = ""
                                                            adminReplyError = null
                                                        } else {
                                                            adminReplyError = strings.errorSaveFailed
                                                        }
                                                        isSendingAdminReply = false
                                                    }
                                                },
                                                enabled = !isSendingAdminReply,
                                                shape = RoundedCornerShape(8.dp),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("admin_reply_btn_${ticket.id}")
                                            ) {
                                                if (isSendingAdminReply) {
                                                    CircularProgressIndicator(
                                                        color = AmberPrimary,
                                                        strokeWidth = 2.dp,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                } else {
                                                    Text(
                                                        text = strings.supportReplyBtn,
                                                        fontSize = 12.sp,
                                                        color = AmberPrimary,
                                                        fontWeight = FontWeight.Bold,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                }
                                            }
                                            Button(
                                                onClick = { onResolveTicket(ticket.id) },
                                                shape = RoundedCornerShape(8.dp),
                                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .height(48.dp)
                                                    .testTag("admin_resolve_btn_${ticket.id}")
                                            ) {
                                                Text(
                                                    text = strings.adminResolveBtn,
                                                    fontSize = 12.sp,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    softWrap = false
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "reports" -> {
                    item(key = "reports_status_filter") {
                        AdminStatusFilterRow(
                            selected = reportStatusFilter,
                            allLabel = strings.filterAllLabel,
                            pendingLabel = strings.filterPendingLabel,
                            resolvedLabel = strings.filterResolvedLabel,
                            onSelect = { reportStatusFilter = it }
                        )
                    }
                    val visibleReports = when (reportStatusFilter) {
                        "pending" -> moderationReports.filter { it.status != "resolved" }
                        "resolved" -> moderationReports.filter { it.status == "resolved" }
                        else -> moderationReports
                    }
                    if (visibleReports.isEmpty()) {
                        item { EmptyStateText(strings.emptyReportsLabel) }
                    } else {
                        items(visibleReports, key = { it.id }, contentType = { "report" }) { report ->
                            val isResolved = report.status == "resolved"
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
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
                                                imageVector = Icons.Default.Flag,
                                                contentDescription = null,
                                                tint = StatusWarning,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(
                                                text = report.reason,
                                                fontWeight = FontWeight.Bold,
                                                fontSize = 13.sp,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Surface(
                                            shape = RoundedCornerShape(6.dp),
                                            color = if (isResolved) StatusSuccess.copy(alpha = 0.15f) else AmberContainer
                                        ) {
                                            Text(
                                                text = if (isResolved) strings.adminResolvedBadge else strings.statusPending,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isResolved) StatusSuccess else AmberDark,
                                                maxLines = 1,
                                                softWrap = false,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(text = "${report.reporterName} → ${report.targetName}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text(text = report.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    if (!isResolved) {
                                        Spacer(modifier = Modifier.height(8.dp))
                                        Button(
                                            onClick = { onResolveReport(report.id) },
                                            shape = RoundedCornerShape(8.dp),
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.adminResolveBtn, fontSize = 12.sp, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                "categories" -> {
                    item {
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = AmberContainer),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "${EuCountries.ALL.size} ${strings.euCountriesLabel} · ${TradeCatalog.ENTRIES.size} ${strings.catalogTradesLabel} · ${CraftType.entries.size} ${strings.coreCategoriesLabel}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberDark,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    item {
                        CsvExportActionCard(
                            requests = allRequests,
                            language = currentLanguage,
                            filePrefix = "ofiya_admin_requests"
                        )
                    }
                    items(CraftType.entries.toTypedArray()) { craft ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                AnimatedCraftIcon(craftType = craft, size = 40.dp, isSelected = true)
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = getCraftLocalizedName(craft, strings),
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 14.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "${strings.standardRateLabel}: ${craft.defaultPricePerHour.toInt()} € ${strings.perHour}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                "errors" -> {
                    item {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.adminErrorsTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            OutlinedButton(
                                onClick = {
                                    val fetcher = onFetchErrorReports ?: return@OutlinedButton
                                    scope.launch {
                                        errorReportsLoading = true
                                        errorReportsFailed = false
                                        val res = fetcher()
                                        errorReportsLoading = false
                                        res.onSuccess { errorReports = it }
                                            .onFailure { errorReportsFailed = true }
                                    }
                                },
                                enabled = !errorReportsLoading,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text(strings.retryBtn, fontSize = 11.sp, color = AmberPrimary)
                            }
                        }
                    }

                    if (errorReportsLoading) {
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(24.dp),
                                horizontalArrangement = Arrangement.Center
                            ) {
                                CircularProgressIndicator(color = AmberPrimary, modifier = Modifier.size(28.dp))
                            }
                        }
                    } else if (errorReportsFailed) {
                        item {
                            Text(
                                text = strings.adminErrorsLoadFailed,
                                fontSize = 12.sp,
                                color = StatusError,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else if (errorReports.isEmpty()) {
                        item { EmptyStateText(strings.adminErrorsEmpty) }
                    } else {
                        val grouped = errorReports
                            .groupBy { it.fingerprint.ifBlank { it.id } }
                            .entries
                            .sortedByDescending { it.value.size }
                        items(grouped, key = { it.key }) { (fp, entries) ->
                            val latest = entries.first()
                            val isUpdating = errorStatusUpdatingFp == fp
                            val statusColor = when (latest.status) {
                                "resolved" -> StatusSuccess
                                "investigating" -> StatusWarning
                                "ignored" -> MaterialTheme.colorScheme.onSurfaceVariant
                                else -> StatusError
                            }
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("admin_error_group_$fp")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${latest.errorCode.ifBlank { latest.kind }} · x${entries.size}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.weight(1f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(8.dp),
                                            color = statusColor.copy(alpha = 0.16f)
                                        ) {
                                            Text(
                                                text = latest.status,
                                                fontSize = 10.sp,
                                                fontWeight = FontWeight.Bold,
                                                color = statusColor,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                    Text(
                                        text = "${latest.exceptionType} • ${latest.appVersion} (${latest.versionCode}) • ${latest.device}",
                                        fontSize = 11.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (latest.message.isNotBlank()) {
                                        Text(
                                            text = latest.message,
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 3,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (onUpdateErrorStatus != null) {
                                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            items(
                                                listOf(
                                                    "investigating" to strings.adminErrorStatusInvestigating,
                                                    "resolved" to strings.adminErrorStatusResolved,
                                                    "ignored" to strings.adminErrorStatusIgnored
                                                )
                                            ) { (targetStatus, label) ->
                                                FilterChip(
                                                    selected = latest.status == targetStatus,
                                                    enabled = !isUpdating,
                                                    onClick = {
                                                        scope.launch {
                                                            errorStatusUpdatingFp = fp
                                                            val res = onUpdateErrorStatus(fp, targetStatus)
                                                            errorStatusUpdatingFp = null
                                                            if (res.isSuccess) {
                                                                errorReports = errorReports.map { entry ->
                                                                    if (entry.fingerprint.ifBlank { entry.id } == fp) {
                                                                        entry.copy(status = targetStatus)
                                                                    } else entry
                                                                }
                                                            }
                                                        }
                                                    },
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
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun AdminStatusFilterRow(
    selected: String,
    allLabel: String,
    pendingLabel: String,
    resolvedLabel: String,
    onSelect: (String) -> Unit
) {
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        items(listOf("all" to allLabel, "pending" to pendingLabel, "resolved" to resolvedLabel)) { (key, label) ->
            FilterChip(
                selected = selected == key,
                onClick = { onSelect(key) },
                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                colors = FilterChipDefaults.filterChipColors(
                    selectedContainerColor = AmberPrimary,
                    selectedLabelColor = Color.White
                )
            )
        }
    }
}
