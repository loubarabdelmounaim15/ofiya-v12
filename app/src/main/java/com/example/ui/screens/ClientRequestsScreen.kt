package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.result.PickVisualMediaRequest
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Review
import com.example.model.ServiceRequest
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.EmptyIllustrationKind
import com.example.ui.components.OfferExpiryBadge
import com.example.ui.components.OfiYaEmptyStateCard
import com.example.v5.OfiYaPdfGenerator
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal850
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Charcoal950
import com.example.ui.theme.CharcoalText
import com.example.ui.theme.Cream100
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.Cream50
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ClientRequestsScreen(
    requests: List<ServiceRequest>,
    reviewedRequestIds: Set<String> = emptySet(),
    unreadMessageCount: Int = 0,
    isShowingCachedData: Boolean = false,
    onRefresh: () -> Unit = {},
    onOpenMessages: () -> Unit = {},
    onOpenChat: (ServiceRequest) -> Unit,
    onSubmitReview: (Review) -> Unit,
    onSubmitDispute: suspend (requestId: String, reason: String, details: String) -> Result<Unit> = { _, _, _ -> Result.success(Unit) },
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val scope = rememberCoroutineScope()
    var selectedStatusFilter by remember { mutableStateOf("all") }
    var reviewDialogRequest by remember { mutableStateOf<ServiceRequest?>(null) }
    var disputeDialogRequest by remember { mutableStateOf<ServiceRequest?>(null) }
    var locallyReviewedIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var isPullRefreshing by remember { mutableStateOf(false) }
    val reducedMotion = LocalReducedMotion.current

    val filteredRequests = when (selectedStatusFilter) {
        "pending" -> requests.filter { it.status == "pending" }
        "active" -> requests.filter { it.status == "accepted" || it.status == "in_progress" }
        "completed" -> requests.filter { it.status == "completed" }
        else -> requests
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Header
        Surface(
            color = Charcoal900,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.navRequests,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = strings.requestsSubtitle,
                        fontSize = 12.sp,
                        color = Cream200
                    )
                }
                IconButton(
                    onClick = onOpenMessages,
                    modifier = Modifier.testTag("requests_messages_button")
                ) {
                    Box {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Chat,
                            contentDescription = strings.conversationsTitle,
                            tint = AmberLight
                        )
                        if (unreadMessageCount > 0) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .background(Color(0xFFEF4444), CircleShape)
                                    .align(Alignment.TopEnd)
                            )
                        }
                    }
                }
            }
        }

        // Filter chips
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp),
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item {
                FilterChip(
                    selected = selectedStatusFilter == "all",
                    onClick = { selectedStatusFilter = "all" },
                    label = { Text("${strings.filterAll} (${requests.size})", fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Charcoal950
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedStatusFilter == "pending",
                    onClick = { selectedStatusFilter = "pending" },
                    label = { Text(strings.filterPending, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Charcoal950
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedStatusFilter == "active",
                    onClick = { selectedStatusFilter = "active" },
                    label = { Text(strings.filterActive, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Charcoal950
                    )
                )
            }
            item {
                FilterChip(
                    selected = selectedStatusFilter == "completed",
                    onClick = { selectedStatusFilter = "completed" },
                    label = { Text(strings.filterCompleted, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = AmberPrimary,
                        selectedLabelColor = Charcoal950
                    )
                )
            }
        }

        if (isShowingCachedData) {
            Surface(
                color = AmberContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.offlineCachedBanner,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberDark,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(onClick = onRefresh) {
                        Text(strings.retryBtn, color = AmberPrimary, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Requests List with Pull-to-Refresh
        PullToRefreshBox(
            isRefreshing = isPullRefreshing,
            onRefresh = {
                scope.launch {
                    isPullRefreshing = true
                    onRefresh()
                    delay(450L)
                    isPullRefreshing = false
                }
            },
            modifier = Modifier.fillMaxSize()
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (filteredRequests.isEmpty()) {
                    item {
                        OfiYaEmptyStateCard(
                            kind = EmptyIllustrationKind.BOOKINGS,
                            message = strings.emptyRequests,
                            modifier = Modifier.padding(top = 12.dp)
                        )
                    }
                } else {
                    items(filteredRequests, key = { it.id }, contentType = { "service_request" }) { req ->
                        val alreadyReviewed = reviewedRequestIds.contains(req.id) || locallyReviewedIds.contains(req.id)
                        ClientRequestCard(
                            request = req,
                            hasReviewed = alreadyReviewed,
                            onOpenChat = { onOpenChat(req) },
                            onSharePdf = {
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
                                    context.startActivity(Intent.createChooser(share, strings.shareQuotePdfBtn))
                                } catch (e: Exception) {
                                    android.util.Log.w("ClientRequestsScreen", "PDF share failed: ${e.message}")
                                    Toast.makeText(context, strings.errorGenericLoad, Toast.LENGTH_SHORT).show()
                                }
                            },
                            onLeaveReview = { reviewDialogRequest = req },
                            onFileDispute = { disputeDialogRequest = req },
                            onSendReminder = {
                                Toast.makeText(context, strings.reminderSentMsg, Toast.LENGTH_SHORT).show()
                            }
                        )
                    }
                }
            }
        }
    }

    disputeDialogRequest?.let { req ->
        ReportDisputeDialog(
            request = req,
            onDismiss = { disputeDialogRequest = null },
            onSubmit = { reason, details ->
                scope.launch {
                    val res = onSubmitDispute(req.id, reason, details)
                    if (res.isSuccess) {
                        disputeDialogRequest = null
                        Toast.makeText(context, strings.disputeSubmittedMsg, Toast.LENGTH_LONG).show()
                    } else {
                        Toast.makeText(context, strings.errorSaveFailed, Toast.LENGTH_SHORT).show()
                    }
                }
            }
        )
    }

    // Leave review dialog
    val targetReq = reviewDialogRequest
    if (targetReq != null) {
        LeaveReviewDialog(
            request = targetReq,
            onDismiss = { reviewDialogRequest = null },
            onSubmit = { rating, comment, photoUrl ->
                locallyReviewedIds = locallyReviewedIds + targetReq.id
                onSubmitReview(
                    Review(
                        requestId = targetReq.id,
                        craftsmanId = targetReq.craftsmanId,
                        clientId = targetReq.clientId,
                        clientName = targetReq.clientName,
                        rating = rating,
                        comment = comment,
                        craft = targetReq.craft,
                        photoUrl = photoUrl
                    )
                )
                reviewDialogRequest = null
            }
        )
    }
}

@Composable
fun ClientRequestCard(
    request: ServiceRequest,
    hasReviewed: Boolean = false,
    onOpenChat: () -> Unit,
    onSharePdf: () -> Unit = {},
    onLeaveReview: () -> Unit,
    onFileDispute: () -> Unit = {},
    onSendReminder: () -> Unit = {}
) {
    val strings = LocalStrings.current

    val (statusLabel, statusColor, statusBg) = when (request.status) {
        "pending" -> Triple(strings.statusPending, AmberDark, AmberContainer)
        "accepted" -> Triple(strings.statusAccepted, StatusSuccess, StatusSuccess.copy(alpha = 0.15f))
        "in_progress" -> Triple(strings.statusInProgress, Color(0xFF0284C7), Color(0xFFE0F2FE))
        "completed" -> Triple(strings.statusCompleted, StatusSuccess, StatusSuccess.copy(alpha = 0.15f))
        else -> Triple(strings.statusCancelled, StatusError, Color(0xFFFEE2E2))
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AnimatedCraftIcon(
                    craftType = CraftType.fromId(request.craft),
                    size = 46.dp,
                    isSelected = true
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.craftsmanName,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "${request.city} (${request.postalCode})",
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = statusBg
                ) {
                    Text(
                        text = statusLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = request.title,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = request.description,
                fontSize = 12.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                lineHeight = 16.sp
            )

            Spacer(modifier = Modifier.height(8.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.LocationOn,
                    contentDescription = null,
                    tint = AmberPrimary,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    text = "${request.address} • ${strings.preferenceLabel}: ${request.preferredDate} (${request.preferredTime})",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (request.status != "cancelled") {
                Spacer(modifier = Modifier.height(10.dp))
                BookingProgressStepper(status = request.status)
            }

            if (request.status == "pending") {
                Spacer(modifier = Modifier.height(8.dp))
                OfferExpiryBadge(
                    createdAtMillis = request.createdAtMillis,
                    language = LocalLanguage.current
                )
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = onSendReminder,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("request_send_reminder_${request.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary)
                ) {
                    Icon(
                        imageVector = Icons.Default.NotificationsActive,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = strings.sendReminderBtn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = AmberDark,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if ((request.status == "accepted" || request.status == "in_progress") && request.completionCode.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = AmberContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = strings.clientConfirmationCodeLabel,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberDark,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = request.completionCode,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.ExtraBold,
                                color = CharcoalText,
                                letterSpacing = 2.sp,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = strings.shareCodeHint,
                            fontSize = 10.sp,
                            color = Charcoal800,
                            lineHeight = 14.sp
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onOpenChat,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.navChat,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = onSharePdf,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("request_share_pdf_${request.id}"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.65f))
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = strings.shareQuotePdfBtn,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (request.status == "completed") {
                Spacer(modifier = Modifier.height(8.dp))
                if (hasReviewed) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = StatusSuccess.copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("request_reviewed_badge_${request.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = StatusSuccess,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.reviewSubmittedBadge,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = StatusSuccess,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Button(
                        onClick = onLeaveReview,
                        contentPadding = PaddingValues(horizontal = 12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("request_leave_review_${request.id}"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = Charcoal950
                        )
                    ) {
                        Icon(
                            imageVector = Icons.Default.Star,
                            contentDescription = null,
                            tint = Charcoal950,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = strings.leaveReviewBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Charcoal950,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = onFileDispute,
                contentPadding = PaddingValues(horizontal = 10.dp),
                shape = RoundedCornerShape(10.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, StatusError.copy(alpha = 0.55f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("request_dispute_${request.id}")
            ) {
                Icon(
                    imageVector = Icons.Default.Flag,
                    contentDescription = null,
                    tint = StatusError,
                    modifier = Modifier.size(15.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = strings.fileDisputeBtn,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = StatusError,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun ReportDisputeDialog(
    request: ServiceRequest,
    onDismiss: () -> Unit,
    onSubmit: (reason: String, details: String) -> Unit
) {
    val strings = LocalStrings.current
    var reason by remember { mutableStateOf("") }
    var details by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.fileDisputeBtn, fontWeight = FontWeight.Bold, fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "${request.craftsmanName} · ${request.title}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = reason,
                    onValueChange = { reason = it },
                    label = { Text(strings.disputeReasonLabel, fontSize = 12.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = details,
                    onValueChange = { details = it },
                    label = { Text(strings.messageLabel, fontSize = 12.sp) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 84.dp)
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { if (reason.isNotBlank()) onSubmit(reason.trim(), details.trim()) },
                enabled = reason.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = StatusError)
            ) {
                Text(strings.sendMessage, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
fun LeaveReviewDialog(
    request: ServiceRequest,
    onDismiss: () -> Unit,
    onSubmit: (rating: Int, comment: String, photoUrl: String) -> Unit
) {
    val strings = LocalStrings.current
    var rating by remember { mutableStateOf(5) }
    var comment by remember { mutableStateOf("") }
    var selectedPhotoUri by remember { mutableStateOf<String?>(null) }
    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            selectedPhotoUri = uri.toString()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = strings.ratingTitle,
                fontWeight = FontWeight.Bold,
                fontSize = 16.sp
            )
        },
        text = {
            Column {
                Text(
                    text = strings.ratingPrompt,
                    fontSize = 13.sp,
                    color = androidx.compose.material3.MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(12.dp))

                // 5 Stars
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center
                ) {
                    for (i in 1..5) {
                        val starWord = if (i == 1) strings.ratingStarSingular else strings.ratingStarPlural
                        IconButton(onClick = { rating = i }) {
                            Icon(
                                imageVector = Icons.Default.Star,
                                contentDescription = "$i $starWord",
                                tint = if (i <= rating) AmberPrimary else Cream300,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = comment,
                    onValueChange = { comment = it },
                    placeholder = {
                        Text(
                            text = strings.commentPlaceholder,
                            fontSize = 12.sp,
                            color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 80.dp),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                OutlinedButton(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("attach_review_photo_btn"),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.7f))
                ) {
                    Icon(
                        imageVector = Icons.Default.AddPhotoAlternate,
                        contentDescription = null,
                        tint = AmberDark,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedPhotoUri != null) strings.reviewPhotoAttachedLabel else strings.attachReviewPhotoBtn,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onSubmit(rating, comment, selectedPhotoUri.orEmpty()) },
                colors = ButtonDefaults.buttonColors(
                    containerColor = AmberPrimary,
                    contentColor = Charcoal950
                )
            ) {
                Text(text = strings.submitReviewBtn, color = Charcoal950, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = strings.cancel, color = androidx.compose.material3.MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    )
}

@Composable
fun BookingProgressStepper(
    status: String,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val reducedMotion = LocalReducedMotion.current
    val normalized = status.lowercase().trim()
    if (normalized == "cancelled") return

    val stepIndex = when (normalized) {
        "completed" -> 3
        "in_progress" -> 2
        "accepted" -> 1
        else -> 0
    }
    val targetProgress = when (stepIndex) {
        3 -> 1.0f
        2 -> 0.78f
        1 -> 0.50f
        else -> 0.22f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = targetProgress,
        animationSpec = tween(durationMillis = if (reducedMotion) 0 else 420),
        label = "booking_step_progress"
    )
    val labels = listOf(
        strings.stepPendingLabel,
        strings.stepAcceptedLabel,
        strings.stepInProgressLabel,
        strings.stepCompletedLabel
    )
    val activeColor = if (stepIndex == 3) StatusSuccess else AmberPrimary

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("booking_progress_stepper")
    ) {
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            LinearProgressIndicator(
                progress = { animatedProgress },
                color = activeColor,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 6.dp)
                    .height(4.dp)
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(labels.size) { idx ->
                    val reached = idx <= stepIndex
                    val isCurrent = idx == stepIndex
                    Box(
                        modifier = Modifier
                            .size(if (isCurrent) 14.dp else 10.dp)
                            .background(
                                color = if (reached) activeColor else MaterialTheme.colorScheme.surfaceVariant,
                                shape = CircleShape
                            )
                            .border(
                                width = if (isCurrent) 2.dp else 1.dp,
                                color = if (reached) MaterialTheme.colorScheme.surface else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            labels.forEachIndexed { idx, label ->
                val isReached = idx <= stepIndex
                Text(
                    text = label,
                    fontSize = 10.sp,
                    fontWeight = if (idx == stepIndex) FontWeight.Bold else FontWeight.Medium,
                    color = if (isReached) activeColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

