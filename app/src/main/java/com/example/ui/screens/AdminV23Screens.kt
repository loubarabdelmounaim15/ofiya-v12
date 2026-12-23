package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.SupabaseV23Client
import com.example.data.V23Result
import com.example.localization.LocalStrings
import com.example.model.AdminAuditLog
import com.example.model.DisputeItem
import com.example.model.PartnerInfo
import com.example.model.PrivacyRequestItem
import com.example.model.PushCampaign
import com.example.model.VerificationSubmission
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.Cream50
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminV23QueuesScreen(
    v23Client: SupabaseV23Client,
    onBackClick: () -> Unit,
    currentUserId: String = "",
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("verify_queue") }
    var queueStatusFilter by remember { mutableStateOf("all") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    var verifications by remember { mutableStateOf<List<VerificationSubmission>>(emptyList()) }
    var disputes by remember { mutableStateOf<List<DisputeItem>>(emptyList()) }
    var privacyReqs by remember { mutableStateOf<List<PrivacyRequestItem>>(emptyList()) }
    var pushCampaigns by remember { mutableStateOf<List<PushCampaign>>(emptyList()) }
    var partners by remember { mutableStateOf<List<PartnerInfo>>(emptyList()) }
    var auditLogs by remember { mutableStateOf<List<AdminAuditLog>>(emptyList()) }

    var pushTitle by remember { mutableStateOf("") }
    var pushBody by remember { mutableStateOf("") }
    var pushAudience by remember { mutableStateOf("all") }
    var pushSchedule by remember { mutableStateOf("now") }

    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadTab(tab: String) {
        loadJob?.cancel()
        loadJob = scope.launch {
            isLoading = true
            errorMsg = null
            when (tab) {
                "verify_queue" -> when (val r = v23Client.fetchVerificationSubmissions()) {
                    is V23Result.Ok -> verifications = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "disputes" -> when (val r = v23Client.fetchDisputes()) {
                    is V23Result.Ok -> disputes = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "privacy" -> when (val r = v23Client.fetchPrivacyRequests()) {
                    is V23Result.Ok -> privacyReqs = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "push" -> when (val r = v23Client.fetchPushCampaigns()) {
                    is V23Result.Ok -> pushCampaigns = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "partners" -> when (val r = v23Client.fetchPartners()) {
                    is V23Result.Ok -> partners = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "audit" -> when (val r = v23Client.fetchAuditLogs()) {
                    is V23Result.Ok -> auditLogs = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
            }
            isLoading = false
        }
    }

    LaunchedEffect(selectedTab) { loadTab(selectedTab) }

    Column(modifier = modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        Surface(color = Charcoal900, modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBackClick) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = strings.back, tint = Color.White)
                }
                OfiYaBrandLogo(size = 36.dp, borderWidth = 1.5.dp)
                Spacer(modifier = Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(strings.adminQueuesTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(strings.adminQueuesSubtitle, fontSize = 11.sp, color = Cream200)
                }
                IconButton(onClick = { loadTab(selectedTab) }) {
                    Icon(Icons.Default.Refresh, contentDescription = strings.refreshLabel, tint = AmberPrimary)
                }
            }
        }

        LazyRow(
            modifier = Modifier.fillMaxWidth().background(MaterialTheme.colorScheme.surface).padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            listOf(
                "verify_queue" to strings.adminTabVerification,
                "disputes" to strings.disputesQueueTab,
                "privacy" to strings.privacyRequestsTab,
                "push" to strings.pushCampaignsTab,
                "partners" to strings.partnersTab,
                "audit" to strings.auditLogsTab
            ).forEach { (key, label) ->
                item {
                    FilterChip(
                        selected = selectedTab == key,
                        onClick = { selectedTab = key; feedbackMsg = null; errorMsg = null },
                        label = { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        feedbackMsg?.let { msg ->
            Text(msg, color = StatusSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        errorMsg?.let { err ->
            Surface(color = StatusError.copy(alpha = 0.1f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("${strings.errorGenericLoad}: $err", color = StatusError, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { loadTab(selectedTab) }) {
                        Text(strings.retryBtn, color = AmberPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = AmberPrimary)
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize().testTag("admin_v23_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                when (selectedTab) {
                    "verify_queue" -> {
                        item(key = "verify_status_filter") {
                            AdminStatusFilterRow(
                                selected = queueStatusFilter,
                                allLabel = strings.filterAllLabel,
                                pendingLabel = strings.filterPendingLabel,
                                resolvedLabel = strings.filterResolvedLabel,
                                onSelect = { queueStatusFilter = it }
                            )
                        }
                        val visibleVerifications = when (queueStatusFilter) {
                            "pending" -> verifications.filter { it.status.equals("pending", ignoreCase = true) }
                            "resolved" -> verifications.filter { !it.status.equals("pending", ignoreCase = true) }
                            else -> verifications
                        }
                        if (visibleVerifications.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(visibleVerifications, key = { it.id }) { v ->
                            val statusLabel = when (v.status.lowercase()) {
                                "approved" -> strings.statusApprovedLabel
                                "rejected" -> strings.statusRejectedLabel
                                else -> strings.statusPendingLabel
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text("${v.documentType}: ${v.documentNumber}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("$statusLabel · ${v.submittedAt}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (v.status.equals("pending", ignoreCase = true)) {
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        when (val r = v23Client.updateVerificationSubmissionStatus(v.id, "approved")) {
                                                            is V23Result.Ok -> {
                                                                v23Client.createAuditLog(
                                                                    currentUserId,
                                                                    "verification_approved",
                                                                    "verification_submissions",
                                                                    "Approved ${v.documentType} (${v.id})"
                                                                )
                                                                feedbackMsg = strings.savedSuccessLabel
                                                                loadTab("verify_queue")
                                                            }
                                                            is V23Result.Err -> errorMsg = r.message
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess),
                                                modifier = Modifier.height(48.dp)
                                            ) { Text(strings.adminApprove, color = Color.White, maxLines = 1, softWrap = false) }
                                            Button(
                                                onClick = {
                                                    scope.launch {
                                                        when (val r = v23Client.updateVerificationSubmissionStatus(v.id, "rejected")) {
                                                            is V23Result.Ok -> {
                                                                v23Client.createAuditLog(
                                                                    currentUserId,
                                                                    "verification_rejected",
                                                                    "verification_submissions",
                                                                    "Rejected ${v.documentType} (${v.id})"
                                                                )
                                                                feedbackMsg = strings.savedSuccessLabel
                                                                loadTab("verify_queue")
                                                            }
                                                            is V23Result.Err -> errorMsg = r.message
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = StatusError),
                                                modifier = Modifier.height(48.dp)
                                            ) { Text(strings.adminRevoke, color = Color.White, maxLines = 1, softWrap = false) }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "disputes" -> {
                        item(key = "disputes_status_filter") {
                            AdminStatusFilterRow(
                                selected = queueStatusFilter,
                                allLabel = strings.filterAllLabel,
                                pendingLabel = strings.filterPendingLabel,
                                resolvedLabel = strings.filterResolvedLabel,
                                onSelect = { queueStatusFilter = it }
                            )
                        }
                        val visibleDisputes = when (queueStatusFilter) {
                            "pending" -> disputes.filter { !it.status.equals("resolved", ignoreCase = true) }
                            "resolved" -> disputes.filter { it.status.equals("resolved", ignoreCase = true) }
                            else -> disputes
                        }
                        if (visibleDisputes.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(visibleDisputes, key = { it.id }) { d ->
                            val isResolved = d.status.equals("resolved", ignoreCase = true)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(d.reason, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(d.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${if (isResolved) strings.statusResolvedLabel else strings.statusPendingLabel} · ${d.createdAt}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (!isResolved) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    when (val r = v23Client.resolveDispute(d.id)) {
                                                        is V23Result.Ok -> {
                                                            v23Client.createAuditLog(
                                                                currentUserId,
                                                                "dispute_resolved",
                                                                "disputes",
                                                                "Resolved dispute ${d.id}"
                                                            )
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("disputes")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(strings.adminResolveBtn, color = Color.White, maxLines = 1, softWrap = false) }
                                    }
                                }
                            }
                        }
                    }
                    "privacy" -> {
                        item(key = "privacy_status_filter") {
                            AdminStatusFilterRow(
                                selected = queueStatusFilter,
                                allLabel = strings.filterAllLabel,
                                pendingLabel = strings.filterPendingLabel,
                                resolvedLabel = strings.filterResolvedLabel,
                                onSelect = { queueStatusFilter = it }
                            )
                        }
                        val visiblePrivacy = when (queueStatusFilter) {
                            "pending" -> privacyReqs.filter { !it.status.equals("resolved", ignoreCase = true) }
                            "resolved" -> privacyReqs.filter { it.status.equals("resolved", ignoreCase = true) }
                            else -> privacyReqs
                        }
                        if (visiblePrivacy.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(visiblePrivacy, key = { it.id }) { p ->
                            val isResolved = p.status.equals("resolved", ignoreCase = true)
                            val typeLabel = when (p.requestType.lowercase()) {
                                "export" -> strings.privacyTypeExport
                                "delete" -> strings.privacyTypeDelete
                                "rectify" -> strings.privacyTypeRectify
                                else -> p.requestType
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text("$typeLabel · ${if (isResolved) strings.statusResolvedLabel else strings.statusPendingLabel}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(p.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    if (!isResolved) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    when (val r = v23Client.resolvePrivacyRequest(p.id)) {
                                                        is V23Result.Ok -> {
                                                            v23Client.createAuditLog(
                                                                currentUserId,
                                                                "privacy_resolved",
                                                                "privacy_requests",
                                                                "Resolved ${p.requestType} (${p.id})"
                                                            )
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("privacy")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(strings.adminResolveBtn, color = Color.White, maxLines = 1, softWrap = false) }
                                    }
                                }
                            }
                        }
                    }
                    "push" -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = pushTitle, onValueChange = { pushTitle = it }, label = { Text(strings.subjectLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = pushBody, onValueChange = { pushBody = it }, label = { Text(strings.messageLabel) }, modifier = Modifier.fillMaxWidth())
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "all" to strings.audienceAllLabel,
                                            "clients" to strings.audienceClientsLabel,
                                            "craftsmen" to strings.audienceCraftsmenLabel
                                        ).forEach { (aud, label) ->
                                            FilterChip(
                                                selected = pushAudience == aud,
                                                onClick = { pushAudience = aud },
                                                label = { Text(label, maxLines = 1, softWrap = false) }
                                            )
                                        }
                                    }

                                    Text(
                                        text = strings.pushScheduleLabel,
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "now" to strings.pushScheduleNow,
                                            "1h" to strings.pushSchedule1h,
                                            "tomorrow" to strings.pushScheduleTomorrow
                                        ).forEach { (sched, label) ->
                                            FilterChip(
                                                selected = pushSchedule == sched,
                                                onClick = { pushSchedule = sched },
                                                label = { Text(label, maxLines = 1, softWrap = false) }
                                            )
                                        }
                                    }

                                    if (pushTitle.isNotBlank() || pushBody.isNotBlank()) {
                                        Surface(
                                            color = MaterialTheme.colorScheme.surfaceVariant,
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 4.dp)
                                                .testTag("push_campaign_preview_card")
                                        ) {
                                            Column(modifier = Modifier.padding(12.dp)) {
                                                Row(verticalAlignment = Alignment.CenterVertically) {
                                                    Icon(
                                                        imageVector = Icons.Default.Notifications,
                                                        contentDescription = null,
                                                        tint = AmberPrimary,
                                                        modifier = Modifier.size(16.dp)
                                                    )
                                                    Spacer(modifier = Modifier.width(6.dp))
                                                    Text(
                                                        text = "${strings.pushPreviewTitle} • OfiYa",
                                                        fontSize = 10.sp,
                                                        fontWeight = FontWeight.Bold,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Spacer(modifier = Modifier.height(4.dp))
                                                Text(
                                                    text = pushTitle.ifBlank { "..." },
                                                    fontSize = 13.sp,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = pushBody.ifBlank { "..." },
                                                    fontSize = 11.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }

                                    Button(
                                        onClick = {
                                            if (pushTitle.isBlank() || pushBody.isBlank()) return@Button
                                            scope.launch {
                                                val scheduledBody = if (pushSchedule != "now") "$pushBody [$pushSchedule]" else pushBody
                                                when (val r = v23Client.createPushCampaign(pushTitle, scheduledBody, pushAudience)) {
                                                    is V23Result.Ok -> { pushTitle = ""; pushBody = ""; feedbackMsg = strings.savedSuccessLabel; loadTab("push") }
                                                    is V23Result.Err -> errorMsg = r.message
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.save, color = Color.White, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                        if (pushCampaigns.isEmpty()) item { EmptyStateText(strings.emptyCampaigns) }
                        else items(pushCampaigns, key = { it.id }) { c ->
                            val audLabel = when (c.audience.lowercase()) {
                                "clients" -> strings.audienceClientsLabel
                                "craftsmen" -> strings.audienceCraftsmenLabel
                                else -> strings.audienceAllLabel
                            }
                            val isDraft = c.status.equals("draft", ignoreCase = true)
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(c.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(c.body, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text("$audLabel · ${if (isDraft) strings.statusDraftLabel else strings.statusSentLabel}", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    if (isDraft) {
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    when (val r = v23Client.updatePushCampaignStatus(c.id, "sent")) {
                                                        is V23Result.Ok -> {
                                                            v23Client.createAuditLog(
                                                                currentUserId,
                                                                "push_campaign_sent",
                                                                "push_campaigns",
                                                                "Marked sent: ${c.title} (${c.id})"
                                                            )
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("push")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(strings.markSentBtn, color = Color.White, maxLines = 1, softWrap = false) }
                                    }
                                }
                            }
                        }
                    }
                    "partners" -> {
                        if (partners.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(partners, key = { it.id }) { pt ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(pt.name, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(
                                            text = "${pt.code} · ${pt.country} · ${if (pt.active) strings.partnerActiveLabel else strings.partnerInactiveLabel}",
                                            fontSize = 12.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Switch(
                                        checked = pt.active,
                                        onCheckedChange = { checked ->
                                            scope.launch {
                                                when (val r = v23Client.togglePartnerActive(pt.id, checked)) {
                                                    is V23Result.Ok -> {
                                                        v23Client.createAuditLog(
                                                            currentUserId,
                                                            if (checked) "partner_activated" else "partner_deactivated",
                                                            "partners",
                                                            "${pt.name} (${pt.id})"
                                                        )
                                                        feedbackMsg = strings.savedSuccessLabel
                                                        loadTab("partners")
                                                    }
                                                    is V23Result.Err -> errorMsg = r.message
                                                }
                                            }
                                        },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = Color.White,
                                            checkedTrackColor = AmberPrimary
                                        )
                                    )
                                }
                            }
                        }
                    }
                    "audit" -> {
                        if (auditLogs.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(auditLogs, key = { it.id }) { log ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${log.action} (${log.targetTable})", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(log.details, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text(log.createdAt, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
