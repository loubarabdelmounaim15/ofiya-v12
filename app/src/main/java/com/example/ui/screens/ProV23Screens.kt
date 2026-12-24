package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.auth.AuthManager
import com.example.data.SupabaseV23Client
import com.example.data.V23Result
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.Craftsman
import com.example.model.ProJobDiaryEntry
import com.example.model.ProQuoteTemplate
import com.example.model.PromoCodeInfo
import com.example.model.ReferralInfo
import com.example.model.SeasonalCampaign
import com.example.model.ServiceRequest
import com.example.model.UserAccount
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
import com.example.v5.OfiYaPdfGenerator
import com.example.v5.OfiYaV5Features
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProV23HubScreen(
    currentUser: UserAccount?,
    craftsman: Craftsman?,
    requests: List<ServiceRequest>,
    v23Client: SupabaseV23Client,
    initialTab: String = "diary",
    onExploreCampaign: (String) -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedTab by remember(initialTab) { mutableStateOf(initialTab) }
    LaunchedEffect(initialTab) {
        selectedTab = initialTab
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    var diary by remember { mutableStateOf<List<ProJobDiaryEntry>>(emptyList()) }
    var templates by remember { mutableStateOf<List<ProQuoteTemplate>>(emptyList()) }
    var referrals by remember { mutableStateOf<List<ReferralInfo>>(emptyList()) }
    var promos by remember { mutableStateOf<List<PromoCodeInfo>>(emptyList()) }
    var campaigns by remember { mutableStateOf<List<SeasonalCampaign>>(emptyList()) }

    var diaryTitle by remember { mutableStateOf("") }
    var diaryNotes by remember { mutableStateOf("") }
    var diaryHours by remember { mutableStateOf("1.5") }
    var diaryMaterial by remember { mutableStateOf("0") }
    var tplTitle by remember { mutableStateOf("") }
    var tplDesc by remember { mutableStateOf("") }
    var tplPrice by remember { mutableStateOf("50") }
    var refInviteEmail by remember { mutableStateOf("") }
    var refInviteCode by remember {
        mutableStateOf(
            "OFIYA-" + (currentUser?.id?.take(4)?.uppercase()?.ifBlank { "PRO" } ?: "PRO")
        )
    }
    var verifyDocType by remember { mutableStateOf("DNI") }
    var verifyDocNumber by remember { mutableStateOf("") }

    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadTab(tab: String) {
        loadJob?.cancel()
        if (tab == "verify" || tab == "pdf") {
            isLoading = false
            errorMsg = null
            return
        }
        loadJob = scope.launch {
            isLoading = true
            errorMsg = null
            when (tab) {
                "diary" -> when (val r = v23Client.fetchJobDiary()) {
                    is V23Result.Ok -> diary = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "templates" -> when (val r = v23Client.fetchQuoteTemplates()) {
                    is V23Result.Ok -> templates = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "referrals" -> {
                    when (val r = v23Client.fetchReferrals()) {
                        is V23Result.Ok -> referrals = r.data
                        is V23Result.Err -> errorMsg = r.message
                    }
                    when (val p = v23Client.fetchPromoCodes()) {
                        is V23Result.Ok -> promos = p.data
                        is V23Result.Err -> if (errorMsg == null) errorMsg = p.message
                    }
                }
                "campaigns" -> when (val r = v23Client.fetchSeasonalCampaigns()) {
                    is V23Result.Ok -> campaigns = r.data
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
                    Text(strings.proToolsHubTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(strings.proToolsHubSubtitle, fontSize = 11.sp, color = Cream200)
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
                "diary" to strings.jobDiaryTab,
                "templates" to strings.quoteTemplatesTab,
                "referrals" to strings.referralsTab,
                "campaigns" to strings.seasonalCampaignsTab,
                "verify" to strings.verifyIdentityTab,
                "pdf" to strings.pdfExportTab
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
                    Text(strings.errorGenericLoad, color = StatusError, fontSize = 12.sp, modifier = Modifier.weight(1f))
                    if (selectedTab != "verify" && selectedTab != "pdf") {
                        TextButton(onClick = { loadTab(selectedTab) }) {
                            Text(strings.retryBtn, color = AmberPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                        }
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
                modifier = Modifier.fillMaxSize().testTag("pro_v23_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    "diary" -> {
                        if (craftsman != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = diaryTitle, onValueChange = { diaryTitle = it }, label = { Text(strings.subjectLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = diaryNotes, onValueChange = { diaryNotes = it }, label = { Text(strings.messageLabel) }, modifier = Modifier.fillMaxWidth())
                                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                            OutlinedTextField(
                                                value = diaryHours,
                                                onValueChange = { diaryHours = it },
                                                label = { Text(strings.hoursLabel) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                            OutlinedTextField(
                                                value = diaryMaterial,
                                                onValueChange = { diaryMaterial = it },
                                                label = { Text(strings.materialEurLabel) },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier.weight(1f)
                                            )
                                        }
                                        Button(
                                            onClick = {
                                                if (diaryTitle.isBlank()) return@Button
                                                val safeHours = (diaryHours.replace(',', '.').toDoubleOrNull() ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                                                val safeMat = (diaryMaterial.replace(',', '.').toDoubleOrNull() ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                                                scope.launch {
                                                    when (val r = v23Client.createJobDiaryEntry(craftsman.id, diaryTitle, diaryNotes, safeHours, safeMat)) {
                                                        is V23Result.Ok -> { diaryTitle = ""; diaryNotes = ""; feedbackMsg = strings.savedSuccessLabel; loadTab("diary") }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(strings.save, color = Color.White) }
                                    }
                                }
                            }
                        }
                        if (diary.isEmpty()) item { EmptyStateText(strings.emptyDiary) }
                        else items(diary, key = { it.id }) { e ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(e.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(e.notes, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${e.hoursLogged} h · ${e.materialCostEur} €", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            when (val r = v23Client.deleteJobDiaryEntry(e.id)) {
                                                is V23Result.Ok -> loadTab("diary")
                                                is V23Result.Err -> errorMsg = r.message
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.deleteActionLabel, tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                    "templates" -> {
                        if (craftsman != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = tplTitle, onValueChange = { tplTitle = it }, label = { Text(strings.subjectLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = tplDesc, onValueChange = { tplDesc = it }, label = { Text(strings.jobDescription) }, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(
                                            value = tplPrice,
                                            onValueChange = { tplPrice = it },
                                            label = { Text("€") },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                if (tplTitle.isBlank()) return@Button
                                                val safePrice = (tplPrice.replace(',', '.').toDoubleOrNull() ?: 0.0).takeIf { it.isFinite() }?.coerceAtLeast(0.0) ?: 0.0
                                                scope.launch {
                                                    when (val r = v23Client.createQuoteTemplate(craftsman.id, tplTitle, tplDesc, safePrice, 21)) {
                                                        is V23Result.Ok -> { tplTitle = ""; tplDesc = ""; feedbackMsg = strings.savedSuccessLabel; loadTab("templates") }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) { Text(strings.save, color = Color.White) }
                                    }
                                }
                            }
                        }
                        if (templates.isEmpty()) item { EmptyStateText(strings.emptyQuoteTemplates) }
                        else items(templates, key = { it.id }) { t ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(t.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text(t.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${t.basePriceEur} € (+${t.vatPercent}% ${strings.vatIncludedLabel})", fontSize = 11.sp, color = AmberPrimary, fontWeight = FontWeight.Bold)
                                    }
                                    IconButton(onClick = {
                                        scope.launch {
                                            when (val r = v23Client.deleteQuoteTemplate(t.id)) {
                                                is V23Result.Ok -> loadTab("templates")
                                                is V23Result.Err -> errorMsg = r.message
                                            }
                                        }
                                    }) {
                                        Icon(Icons.Default.Delete, contentDescription = strings.deleteActionLabel, tint = StatusError)
                                    }
                                }
                            }
                        }
                    }
                    "referrals" -> {
                        if (currentUser != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = refInviteCode,
                                            onValueChange = { refInviteCode = it.uppercase() },
                                            label = { Text(strings.referralCodeInputLabel) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = refInviteEmail,
                                            onValueChange = { refInviteEmail = it; errorMsg = null },
                                            label = { Text(strings.inviteEmailLabel) },
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Button(
                                                onClick = {
                                                    if (!AuthManager.isValidEmail(refInviteEmail)) {
                                                        errorMsg = strings.errorInvalidEmail
                                                        return@Button
                                                    }
                                                    if (refInviteCode.isBlank()) return@Button
                                                    scope.launch {
                                                        when (val r = v23Client.createReferral(currentUser.id, refInviteCode, refInviteEmail)) {
                                                            is V23Result.Ok -> {
                                                                refInviteEmail = ""
                                                                feedbackMsg = strings.savedSuccessLabel
                                                                loadTab("referrals")
                                                            }
                                                            is V23Result.Err -> errorMsg = r.message
                                                        }
                                                    }
                                                },
                                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text(strings.createReferralBtn, color = Color.White, maxLines = 1, softWrap = false)
                                            }
                                            OutlinedButton(
                                                onClick = {
                                                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                                                        type = "text/plain"
                                                        putExtra(
                                                            Intent.EXTRA_TEXT,
                                                            "${strings.shareReferralMessagePrefix} $refInviteCode"
                                                        )
                                                    }
                                                    context.startActivity(Intent.createChooser(shareIntent, strings.shareReferralBtn))
                                                },
                                                modifier = Modifier
                                                    .height(48.dp)
                                                    .testTag("share_referral_button")
                                            ) {
                                                Icon(Icons.Default.Share, contentDescription = null, tint = AmberPrimary)
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text(strings.shareReferralBtn, color = AmberPrimary, maxLines = 1, softWrap = false)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                        if (referrals.isEmpty() && promos.isEmpty()) item { EmptyStateText(strings.emptyReferrals) }
                        items(referrals, key = { "ref_${it.id}" }) { ref ->
                            val localizedStatus = when (ref.status.lowercase()) {
                                "approved", "completed" -> strings.statusApprovedLabel
                                "rejected" -> strings.statusRejectedLabel
                                "pending" -> strings.statusPendingLabel
                                else -> ref.status
                            }
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${strings.codePrefixLabel}: ${ref.code}", fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text("${ref.referredEmail} · $localizedStatus · ${ref.rewardEur} €", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                        items(promos, key = { "promo_${it.id}" }) { promo ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Text("${strings.promoPrefixLabel}: ${promo.code}", fontWeight = FontWeight.Bold, color = AmberPrimary)
                                    Text(promo.discountLabel, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                }
                            }
                        }
                    }
                    "campaigns" -> {
                        if (campaigns.isEmpty()) item { EmptyStateText(strings.emptyCampaigns) }
                        else items(campaigns, key = { it.id }) { c ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(c.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    Text(c.description, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                    Text(c.season, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    OutlinedButton(
                                        onClick = { onExploreCampaign(c.title) },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(strings.exploreCampaignBtn, fontSize = 12.sp, color = AmberPrimary, fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }
                    "verify" -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf("DNI", "NIE", "CIF").forEach { dt ->
                                            FilterChip(selected = verifyDocType == dt, onClick = { verifyDocType = dt }, label = { Text(dt, maxLines = 1, softWrap = false) })
                                        }
                                    }
                                    OutlinedTextField(
                                        value = verifyDocNumber,
                                        onValueChange = { input ->
                                            val upper = input.uppercase()
                                            verifyDocNumber = upper
                                            errorMsg = null
                                            val check = OfiYaV5Features.validateSpanishTaxId(upper)
                                            if (check.isValid && check.type in listOf(
                                                    OfiYaV5Features.TaxIdValidationType.DNI,
                                                    OfiYaV5Features.TaxIdValidationType.NIE,
                                                    OfiYaV5Features.TaxIdValidationType.CIF
                                                )
                                            ) {
                                                verifyDocType = check.type.name
                                            }
                                        },
                                        label = { Text("${strings.verifyIdentityTab} ($verifyDocType)") },
                                        singleLine = true,
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                    if (verifyDocNumber.isNotBlank()) {
                                        val liveCheck = OfiYaV5Features.validateSpanishTaxId(verifyDocNumber)
                                        val detectedLabel = if (liveCheck.isValid) {
                                            "${strings.autoDetectedDocLabel}: ${liveCheck.type.name} ✓"
                                        } else {
                                            "${strings.autoDetectedDocLabel}: ${strings.errorInvalidTaxId}"
                                        }
                                        Text(
                                            text = detectedLabel,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (liveCheck.isValid) StatusSuccess else StatusError
                                        )
                                    }
                                    Button(
                                        enabled = currentUser != null,
                                        onClick = {
                                            val uid = currentUser?.id ?: return@Button
                                            val check = OfiYaV5Features.validateSpanishTaxId(verifyDocNumber)
                                            if (!check.isValid) {
                                                errorMsg = strings.errorInvalidTaxId
                                                return@Button
                                            }
                                            if (check.type != OfiYaV5Features.TaxIdValidationType.EU_GENERIC &&
                                                !check.type.name.equals(verifyDocType, ignoreCase = true)
                                            ) {
                                                errorMsg = strings.errorInvalidDocTypeMismatch
                                                return@Button
                                            }
                                            scope.launch {
                                                when (val r = v23Client.submitVerification(uid, verifyDocType, verifyDocNumber)) {
                                                    is V23Result.Ok -> { verifyDocNumber = ""; errorMsg = null; feedbackMsg = strings.savedSuccessLabel }
                                                    is V23Result.Err -> errorMsg = r.message
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                        modifier = Modifier.height(48.dp)
                                    ) { Text(strings.submitVerificationBtn, color = Color.White) }
                                }
                            }
                        }
                    }
                    "pdf" -> {
                        if (requests.isEmpty()) item { EmptyStateText(strings.emptyRequests) }
                        else items(requests, key = { it.id }) { req ->
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                            ) {
                                Row(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(req.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        Text("${req.city} · ${req.estimatedPrice} €", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    Button(
                                        onClick = {
                                            try {
                                                val pdf = OfiYaPdfGenerator.generateRequestSummaryPdf(
                                                    context = context,
                                                    request = req,
                                                    languageCode = currentLanguage.code
                                                )
                                                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", pdf)
                                                val share = Intent(Intent.ACTION_SEND).apply {
                                                    type = "application/pdf"
                                                    putExtra(Intent.EXTRA_STREAM, uri)
                                                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                                }
                                                context.startActivity(Intent.createChooser(share, strings.pdfExportTab))
                                            } catch (e: Exception) {
                                                android.util.Log.w("ProV23Screens", "PDF export failed: ${e.message}")
                                                Toast.makeText(context, strings.errorGenericLoad, Toast.LENGTH_SHORT).show()
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(strings.exportPdfShortBtn, color = Color.White, maxLines = 1, softWrap = false)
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
