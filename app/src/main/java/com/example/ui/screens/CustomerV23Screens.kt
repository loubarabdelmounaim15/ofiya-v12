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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.EventRepeat
import androidx.compose.material.icons.filled.PrivacyTip
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.data.OfflineCacheStore
import com.example.data.SupabaseV23Client
import com.example.data.V23Result
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.Craftsman
import com.example.model.MaintenanceReminder
import com.example.model.SavedSearch
import com.example.model.ServiceRequest
import com.example.model.SuccessStory
import com.example.model.UserAccount
import com.example.ui.components.OfiYaBrandLogo
import com.example.v5.OfiYaPrivacyExporter
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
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
fun CustomerV23HubScreen(
    currentUser: UserAccount?,
    v23Client: SupabaseV23Client,
    craftsmen: List<Craftsman> = emptyList(),
    userRequests: List<ServiceRequest> = emptyList(),
    favouriteIds: Set<String> = emptySet(),
    onRunSearch: (String) -> Unit = {},
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    BackHandler(onBack = onBackClick)
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val scope = rememberCoroutineScope()
    val cacheStore = remember(context) { OfflineCacheStore(context) }
    var selectedTab by remember { mutableStateOf("saved") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    var feedbackMsg by remember { mutableStateOf<String?>(null) }

    var savedSearches by remember { mutableStateOf<List<SavedSearch>>(emptyList()) }
    var reminders by remember { mutableStateOf<List<MaintenanceReminder>>(emptyList()) }
    var stories by remember { mutableStateOf<List<SuccessStory>>(emptyList()) }

    var newSearchQuery by remember { mutableStateOf("") }
    var newSearchCity by remember { mutableStateOf(currentUser?.city ?: "Madrid") }
    var newRemTitle by remember { mutableStateOf("") }
    var newRemDate by remember { mutableStateOf("") }
    var newRemNotes by remember { mutableStateOf("") }
    var privacyType by remember { mutableStateOf("export") }
    var privacyDetails by remember { mutableStateOf("") }

    var loadJob by remember { mutableStateOf<Job?>(null) }

    fun loadTab(tab: String) {
        loadJob?.cancel()
        if (tab == "privacy") {
            isLoading = false
            errorMsg = null
            return
        }
        loadJob = scope.launch {
            isLoading = true
            errorMsg = null
            when (tab) {
                "saved" -> when (val r = v23Client.fetchSavedSearches()) {
                    is V23Result.Ok -> savedSearches = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "reminders" -> when (val r = v23Client.fetchMaintenanceReminders()) {
                    is V23Result.Ok -> reminders = r.data
                    is V23Result.Err -> errorMsg = r.message
                }
                "stories" -> when (val r = v23Client.fetchSuccessStories()) {
                    is V23Result.Ok -> stories = r.data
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
                    Text(strings.customerToolsTitle, fontSize = 17.sp, fontWeight = FontWeight.Bold, color = Color.White)
                    Text(strings.customerToolsSubtitle, fontSize = 11.sp, color = Cream200)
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
                "saved" to strings.savedSearchesTab,
                "reminders" to strings.maintenanceTab,
                "stories" to strings.successStoriesTab,
                "privacy" to strings.privacyRequestsTab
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
            Text(
                text = msg,
                color = StatusSuccess,
                fontSize = 12.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp)
            )
        }
        errorMsg?.let { err ->
            Surface(
                color = StatusError.copy(alpha = 0.1f),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "${strings.errorGenericLoad}: $err",
                        color = StatusError,
                        fontSize = 12.sp,
                        modifier = Modifier.weight(1f)
                    )
                    if (selectedTab != "privacy") {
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
                modifier = Modifier.fillMaxSize().testTag("customer_v23_list"),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                when (selectedTab) {
                    "saved" -> {
                        if (currentUser != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(
                                            value = newSearchQuery,
                                            onValueChange = { newSearchQuery = it },
                                            label = { Text(strings.searchPlaceholder) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        OutlinedTextField(
                                            value = newSearchCity,
                                            onValueChange = { newSearchCity = it },
                                            label = { Text(strings.cityLabel) },
                                            singleLine = true,
                                            modifier = Modifier.fillMaxWidth()
                                        )
                                        Button(
                                            onClick = {
                                                if (newSearchQuery.isBlank()) return@Button
                                                scope.launch {
                                                    when (val r = v23Client.createSavedSearch(currentUser.id, newSearchQuery, "", newSearchCity)) {
                                                        is V23Result.Ok -> {
                                                            newSearchQuery = ""
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("saved")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Add, contentDescription = null)
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.save, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        if (savedSearches.isEmpty()) {
                            item { EmptyStateText(strings.emptySavedSearches) }
                        } else {
                            items(savedSearches, key = { it.id }) { s ->
                                val matchingCount = remember(s, craftsmen, currentLanguage.code) {
                                    OfflineCacheStore.countMatchingCraftsmen(s, craftsmen, currentLanguage.code)
                                }
                                var alertsEnabled by remember(s.id) {
                                    mutableStateOf(cacheStore.isSearchAlertEnabled(s.id))
                                }
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Search, contentDescription = null, tint = AmberPrimary)
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(s.query.ifBlank { s.trade }, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                                Text("${s.city} · $matchingCount ${strings.matchingProsSuffix}", fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                            IconButton(onClick = {
                                                scope.launch {
                                                    when (val r = v23Client.deleteSavedSearch(s.id)) {
                                                        is V23Result.Ok -> loadTab("saved")
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            }) {
                                                Icon(Icons.Default.Delete, contentDescription = strings.cancel, tint = StatusError)
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Text(strings.searchAlertsToggle, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Switch(
                                                    checked = alertsEnabled,
                                                    onCheckedChange = { enabled ->
                                                        alertsEnabled = enabled
                                                        cacheStore.setSearchAlertEnabled(s.id, enabled)
                                                    },
                                                    colors = SwitchDefaults.colors(checkedThumbColor = Color.White, checkedTrackColor = AmberPrimary)
                                                )
                                            }
                                            OutlinedButton(
                                                onClick = { onRunSearch(s.query.ifBlank { s.trade }) },
                                                modifier = Modifier.height(48.dp)
                                            ) {
                                                Text(strings.runSearchBtn, fontSize = 12.sp, color = AmberPrimary, fontWeight = FontWeight.Bold)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                    "reminders" -> {
                        if (currentUser != null) {
                            item {
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                    shape = RoundedCornerShape(14.dp)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedTextField(value = newRemTitle, onValueChange = { newRemTitle = it }, label = { Text(strings.subjectLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = newRemDate, onValueChange = { newRemDate = it }, label = { Text(strings.dueDateLabel) }, singleLine = true, modifier = Modifier.fillMaxWidth())
                                        OutlinedTextField(value = newRemNotes, onValueChange = { newRemNotes = it }, label = { Text(strings.messageLabel) }, modifier = Modifier.fillMaxWidth())
                                        Button(
                                            onClick = {
                                                if (newRemTitle.isBlank()) return@Button
                                                scope.launch {
                                                    when (val r = v23Client.createMaintenanceReminder(currentUser.id, newRemTitle, "", newRemDate, newRemNotes)) {
                                                        is V23Result.Ok -> {
                                                            newRemTitle = ""; newRemDate = ""; newRemNotes = ""
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("reminders")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text(strings.save, color = Color.White)
                                        }
                                    }
                                }
                            }
                        }
                        if (reminders.isEmpty()) {
                            item { EmptyStateText(strings.emptyReminders) }
                        } else {
                            items(reminders, key = { it.id }) { rem ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 10.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Checkbox(
                                            checked = rem.completed,
                                            onCheckedChange = { checked ->
                                                scope.launch {
                                                    when (val r = v23Client.toggleMaintenanceReminder(rem.id, checked)) {
                                                        is V23Result.Ok -> {
                                                            feedbackMsg = strings.savedSuccessLabel
                                                            loadTab("reminders")
                                                        }
                                                        is V23Result.Err -> errorMsg = r.message
                                                    }
                                                }
                                            },
                                            colors = CheckboxDefaults.colors(
                                                checkedColor = AmberPrimary,
                                                checkmarkColor = Color.White
                                            )
                                        )
                                        Icon(Icons.Default.EventRepeat, contentDescription = null, tint = AmberPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(rem.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                            Text(
                                                text = listOfNotNull(
                                                    rem.dueDate.takeIf { it.isNotBlank() },
                                                    rem.notes.takeIf { it.isNotBlank() },
                                                    if (rem.completed) strings.markCompletedLabel else null
                                                ).joinToString(" · "),
                                                fontSize = 12.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = {
                                            scope.launch {
                                                when (val r = v23Client.deleteMaintenanceReminder(rem.id)) {
                                                    is V23Result.Ok -> loadTab("reminders")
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
                    }
                    "stories" -> {
                        if (stories.isEmpty()) {
                            item { EmptyStateText(strings.emptySuccessStories) }
                        } else {
                            items(stories, key = { it.id }) { st ->
                                Card(
                                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                                ) {
                                    Column(modifier = Modifier.padding(14.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(Icons.Default.Star, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(st.title, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                        }
                                        Spacer(modifier = Modifier.height(4.dp))
                                        Text(st.summary, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurface)
                                        Text(st.city, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                    "privacy" -> {
                        item {
                            Card(
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                shape = RoundedCornerShape(14.dp)
                            ) {
                                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Default.PrivacyTip, contentDescription = null, tint = AmberPrimary)
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text(strings.privacyRequestsTab, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        listOf(
                                            "export" to strings.privacyTypeExport,
                                            "delete" to strings.privacyTypeDelete,
                                            "rectify" to strings.privacyTypeRectify
                                        ).forEach { (key, label) ->
                                            FilterChip(
                                                selected = privacyType == key,
                                                onClick = { privacyType = key },
                                                label = { Text(label, fontSize = 11.sp, maxLines = 1, softWrap = false) }
                                            )
                                        }
                                    }
                                    OutlinedTextField(value = privacyDetails, onValueChange = { privacyDetails = it }, label = { Text(strings.messageLabel) }, modifier = Modifier.fillMaxWidth())
                                    Button(
                                        enabled = currentUser != null,
                                        onClick = {
                                            val uid = currentUser?.id ?: return@Button
                                            scope.launch {
                                                when (val r = v23Client.submitPrivacyRequest(uid, privacyType, privacyDetails)) {
                                                    is V23Result.Ok -> {
                                                        privacyDetails = ""
                                                        feedbackMsg = strings.messageSent
                                                    }
                                                    is V23Result.Err -> errorMsg = r.message
                                                }
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Text(strings.sendMessage, color = Color.White)
                                    }

                                    HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                                    Text(
                                        text = strings.privacyExportTitle,
                                        fontSize = 13.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        OutlinedButton(
                                            enabled = currentUser != null,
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
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.exportDataJsonBtn, fontSize = 12.sp, maxLines = 1)
                                        }
                                        OutlinedButton(
                                            enabled = currentUser != null,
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
                                            modifier = Modifier.weight(1f).height(48.dp)
                                        ) {
                                            Icon(Icons.Default.Download, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(6.dp))
                                            Text(strings.exportDataCsvBtn, fontSize = 12.sp, maxLines = 1)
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
internal fun EmptyStateText(message: String) {
    Surface(
        color = AmberContainer.copy(alpha = 0.45f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Text(
            text = message,
            fontSize = 13.sp,
            color = AmberDark,
            modifier = Modifier.padding(20.dp)
        )
    }
}
