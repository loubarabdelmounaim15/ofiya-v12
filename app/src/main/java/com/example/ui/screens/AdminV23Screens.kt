package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import kotlinx.coroutines.launch

@Composable
fun AdminV23QueuesScreen(
    v23Client: SupabaseV23Client,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember { mutableStateOf("verify_queue") }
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

    fun loadTab(tab: String) {
        scope.launch {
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

    Column(modifier = modifier.fillMaxSize().background(Cream50)) {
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
            modifier = Modifier.fillMaxWidth().background(Cream100).padding(horizontal = 12.dp, vertical = 8.dp),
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
                        onClick = { selectedTab = key; feedbackMsg = null },
                        label = { Text(label, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
        }

        if (feedbackMsg != null) {
            Text(feedbackMsg!!, color = StatusSuccess, fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp))
        }
        if (errorMsg != null) {
            Surface(color = StatusError.copy(alpha = 0.1f), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)) {
                Text("${strings.errorGenericLoad}: $errorMsg", color = StatusError, fontSize = 12.sp, modifier = Modifier.padding(10.dp))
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
                        if (verifications.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(verifications, key = { it.id }) { v ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${v.documentType}: ${v.documentNumber}", fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text("${v.status} · ${v.submittedAt}", fontSize = 11.sp, color = Charcoal600)
                                }
                            }
                        }
                    }
                    "disputes" -> {
                        if (disputes.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(disputes, key = { it.id }) { d ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(d.reason, fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text(d.details, fontSize = 12.sp, color = Charcoal800)
                                    Text("${d.status} · ${d.createdAt}", fontSize = 11.sp, color = Charcoal600)
                                }
                            }
                        }
                    }
                    "privacy" -> {
                        if (privacyReqs.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(privacyReqs, key = { it.id }) { p ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${p.requestType.uppercase()} · ${p.status}", fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text(p.details, fontSize = 12.sp, color = Charcoal800)
                                }
                            }
                        }
                    }
                    "push" -> {
                        item {
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    OutlinedTextField(value = pushTitle, onValueChange = { pushTitle = it }, label = { Text(strings.subjectLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                    OutlinedTextField(value = pushBody, onValueChange = { pushBody = it }, label = { Text(strings.messageLabel) }, modifier = Modifier.fillMaxWidth())
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        listOf("all", "clients", "craftsmen").forEach { aud ->
                                            FilterChip(selected = pushAudience == aud, onClick = { pushAudience = aud }, label = { Text(aud) })
                                        }
                                    }
                                    Button(
                                        onClick = {
                                            if (pushTitle.isBlank() || pushBody.isBlank()) return@Button
                                            scope.launch {
                                                when (val r = v23Client.createPushCampaign(pushTitle, pushBody, pushAudience)) {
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
                                        Text(strings.save, color = Color.White)
                                    }
                                }
                            }
                        }
                        if (pushCampaigns.isEmpty()) item { EmptyStateText(strings.emptyCampaigns) }
                        else items(pushCampaigns, key = { it.id }) { c ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(c.title, fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text(c.body, fontSize = 12.sp, color = Charcoal800)
                                    Text("${c.audience} · ${c.status}", fontSize = 11.sp, color = Charcoal600)
                                }
                            }
                        }
                    }
                    "partners" -> {
                        if (partners.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(partners, key = { it.id }) { pt ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text(pt.name, fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text("${pt.code} · ${pt.country}", fontSize = 12.sp, color = Charcoal600)
                                }
                            }
                        }
                    }
                    "audit" -> {
                        if (auditLogs.isEmpty()) item { EmptyStateText(strings.emptyQueueLabel) }
                        else items(auditLogs, key = { it.id }) { log ->
                            Card(colors = CardDefaults.cardColors(containerColor = Cream100), border = BorderStroke(1.dp, Cream300)) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${log.action} (${log.targetTable})", fontWeight = FontWeight.Bold, color = CharcoalText)
                                    Text(log.details, fontSize = 12.sp, color = Charcoal800)
                                    Text(log.createdAt, fontSize = 11.sp, color = Charcoal600)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
