package com.example.ui.screens

import android.content.Intent
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Verified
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.SubcomposeAsyncImage
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.ServiceRequest
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.CsvExportActionCard
import com.example.ui.components.InteractiveWorkTimerCard
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.components.TaxIdVerificationAndEuGuidanceCard
import com.example.v5.ChatAttachmentHelper
import com.example.v5.OfiYaPdfGenerator
import com.example.v5.PreparedPhotoAttachment
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberLight
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal600
import com.example.ui.theme.Charcoal700
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.Cream200
import com.example.ui.theme.Cream300
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CraftsmanDashboardScreen(
    craftsman: Craftsman,
    requests: List<ServiceRequest>,
    unreadMessageCount: Int = 0,
    onOpenMessages: () -> Unit = {},
    onRequestStatusChange: (requestId: String, newStatus: String) -> Unit,
    onCompleteWithCode: suspend (requestId: String, enteredCode: String) -> Result<Unit> = { _, _ -> Result.success(Unit) },
    onOpenSubscriptionClick: () -> Unit,
    onOpenChatClick: (ServiceRequest) -> Unit,
    onOpenServiceAreaMap: () -> Unit = {},
    onOpenProHub: () -> Unit = {},
    onOpenVerifyIdentity: () -> Unit = {},
    onUpdateProfile: (
        bio: String,
        pricePerHour: Double,
        city: String,
        postalCode: String,
        serviceRadiusKm: Double,
        availability: String,
        newPortfolioUrl: String?
    ) -> Unit = { _, _, _, _, _, _, _ -> },
    onUploadPortfolioPhoto: (suspend (PreparedPhotoAttachment) -> Result<Unit>)? = null,
    onRemovePortfolioImage: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLanguage = LocalLanguage.current
    val coroutineScope = rememberCoroutineScope()

    val shareRequestPdf: (ServiceRequest) -> Unit = { req ->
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
            Toast.makeText(context, e.localizedMessage ?: strings.errorGenericLoad, Toast.LENGTH_SHORT).show()
        }
    }
    var availability by remember(craftsman.availability) { mutableStateOf(craftsman.availability) }
    var activeScheduleSlots by remember(craftsman.weeklySchedule) {
        mutableStateOf(
            craftsman.weeklySchedule.split(",").map { it.trim().lowercase() }.filter { it.isNotEmpty() }.toSet().ifEmpty {
                setOf("morning", "afternoon")
            }
        )
    }
    var showEditDialog by remember { mutableStateOf(false) }
    var completionTargetRequest by remember { mutableStateOf<ServiceRequest?>(null) }
    var enteredCode by remember { mutableStateOf("") }
    var completionError by remember { mutableStateOf<String?>(null) }
    var isCompleting by remember { mutableStateOf(false) }

    val hasProAccess = craftsman.isProAccessAllowed()
    val pendingRequests = requests.filter { it.status == "pending" }
    val activeJobs = requests.filter { it.status == "accepted" || it.status == "in_progress" }
    val agendaJobs = requests.filter { it.status == "accepted" || it.status == "in_progress" }
    val completedEarnings = requests.filter { it.status == "completed" }.sumOf { it.estimatedPrice }.toInt()

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Craftsman Profile Summary Header
        item {
            Card(
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = Charcoal900),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OfiYaBrandLogo(size = 28.dp, borderWidth = 1.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "${strings.appName} • ${strings.navProPanel}",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = AmberLight,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        AnimatedCraftIcon(
                            craftType = CraftType.fromId(craftsman.craft),
                            size = 60.dp,
                            isSelected = true,
                            useDarkContainer = true
                        )
                        Spacer(modifier = Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = craftsman.name,
                                    fontSize = 17.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                if (craftsman.verified) {
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Icon(
                                        imageVector = Icons.Default.Verified,
                                        contentDescription = strings.verifiedBadge,
                                        tint = AmberPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                            Text(
                                text = "${craftsman.city} (${craftsman.postalCode}) • ${craftsman.pricePerHour.toInt()} €/h",
                                fontSize = 12.sp,
                                color = Cream200
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.Star,
                                    contentDescription = null,
                                    tint = AmberLight,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Text(
                                    text = "${craftsman.rating} (${craftsman.reviewCount} ${strings.ratingReviews})",
                                    fontSize = 12.sp,
                                    color = AmberLight
                                )
                            }
                        }

                        IconButton(
                            onClick = onOpenMessages,
                            modifier = Modifier.testTag("dashboard_messages_button")
                        ) {
                            Box {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Chat,
                                    contentDescription = strings.conversationsTitle,
                                    tint = Cream200
                                )
                                if (unreadMessageCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .background(AmberPrimary, CircleShape)
                                            .align(Alignment.TopEnd)
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.testTag("dashboard_edit_profile_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = strings.editProfileBtn,
                                tint = AmberLight
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    // Availability Chips
                    Text(
                        text = strings.statusLabel,
                        fontSize = 12.sp,
                        color = Cream300
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilterChip(
                            selected = availability == "available",
                            onClick = {
                                availability = "available"
                                onUpdateProfile(
                                    craftsman.bio,
                                    craftsman.pricePerHour,
                                    craftsman.city,
                                    craftsman.postalCode,
                                    craftsman.serviceRadiusKm,
                                    "available",
                                    null
                                )
                            },
                            label = { Text(strings.statusAvailable, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                        FilterChip(
                            selected = availability == "busy",
                            onClick = {
                                availability = "busy"
                                onUpdateProfile(
                                    craftsman.bio,
                                    craftsman.pricePerHour,
                                    craftsman.city,
                                    craftsman.postalCode,
                                    craftsman.serviceRadiusKm,
                                    "busy",
                                    null
                                )
                            },
                            label = { Text(strings.statusBusy, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                        FilterChip(
                            selected = availability == "vacation",
                            onClick = {
                                availability = "vacation"
                                onUpdateProfile(
                                    craftsman.bio,
                                    craftsman.pricePerHour,
                                    craftsman.city,
                                    craftsman.postalCode,
                                    craftsman.serviceRadiusKm,
                                    "vacation",
                                    null
                                )
                            },
                            label = { Text(strings.statusVacation, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = strings.proScheduleTitle,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = Cream200
                    )
                    Text(
                        text = strings.proScheduleSubtitle,
                        fontSize = 10.sp,
                        color = Charcoal600
                    )

                    Spacer(modifier = Modifier.height(4.dp))

                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        val isMorning = activeScheduleSlots.contains("morning")
                        FilterChip(
                            selected = isMorning,
                            onClick = {
                                activeScheduleSlots = if (isMorning) activeScheduleSlots - "morning" else activeScheduleSlots + "morning"
                            },
                            label = { Text(strings.slotMorningLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                        val isAfternoon = activeScheduleSlots.contains("afternoon")
                        FilterChip(
                            selected = isAfternoon,
                            onClick = {
                                activeScheduleSlots = if (isAfternoon) activeScheduleSlots - "afternoon" else activeScheduleSlots + "afternoon"
                            },
                            label = { Text(strings.slotAfternoonLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                        val isEmergency = activeScheduleSlots.contains("emergency")
                        FilterChip(
                            selected = isEmergency,
                            onClick = {
                                activeScheduleSlots = if (isEmergency) activeScheduleSlots - "emergency" else activeScheduleSlots + "emergency"
                            },
                            label = { Text(strings.slotEmergencyLabel, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = AmberPrimary,
                                selectedLabelColor = Color.White,
                                labelColor = Cream200
                            )
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    // Edit Profile & Service Area on Spain Map Actions
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = null,
                                tint = AmberLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = strings.editProfileBtn,
                                fontSize = 11.sp,
                                color = Color.White,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = onOpenServiceAreaMap,
                            contentPadding = PaddingValues(horizontal = 8.dp),
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp),
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Charcoal700)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Map,
                                contentDescription = null,
                                tint = AmberLight,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "${craftsman.serviceRadiusKm.toInt()} ${strings.kmAway} • ${strings.navMap}",
                                fontSize = 11.sp,
                                color = Cream200,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Button(
                        onClick = onOpenProHub,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("dashboard_open_pro_hub_button")
                    ) {
                        Text(
                            text = strings.proToolsHubTitle,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Metrics Grid (Monthly Earnings & Jobs)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.monthlyEarnings,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "$completedEarnings €",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = AmberDark,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = strings.earningsDelta,
                            fontSize = 10.sp,
                            color = StatusSuccess,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.newRequestsMetric,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${pendingRequests.size}",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = strings.pendingResponseLabel,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Card(
                    modifier = Modifier.weight(1f),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            text = strings.activeJobs,
                            fontSize = 11.sp,
                            lineHeight = 14.sp,
                            minLines = 2,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "${activeJobs.size}",
                            fontSize = 19.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            softWrap = false
                        )
                        Text(
                            text = strings.inCalendarLabel,
                            fontSize = 10.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Subscription Enforcement / Status Banner Link (14 days free once, then €3/mo)
        item {
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = if (hasProAccess) AmberContainer else Color(0xFFFEE2E2)
                ),
                border = androidx.compose.foundation.BorderStroke(
                    1.dp,
                    if (hasProAccess) AmberPrimary.copy(alpha = 0.5f) else StatusError.copy(alpha = 0.6f)
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenSubscriptionClick() }
                    .testTag("dashboard_subscription_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = if (hasProAccess) strings.subscriptionBannerTitle else strings.subscriptionPlan,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = if (hasProAccess) AmberDark else StatusError
                        )
                        Text(
                            text = if (hasProAccess) strings.subscriptionBannerDesc else strings.subscriptionRequiredBanner,
                            fontSize = 12.sp,
                            lineHeight = 16.sp,
                            color = Charcoal800
                        )
                    }
                    Button(
                        onClick = onOpenSubscriptionClick,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (hasProAccess) AmberPrimary else StatusError
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                    ) {
                        Text(
                            text = if (hasProAccess) strings.manageBtn else strings.activatePaidPlanBtn,
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // Verification Onboarding Banner when not yet verified
        if (!craftsman.verified) {
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.5.dp, AmberPrimary),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Default.Verified,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.verifyIdentityBannerTitle,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = strings.verifyIdentityBannerDesc,
                            fontSize = 12.sp,
                            lineHeight = 17.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = onOpenVerifyIdentity,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("dashboard_verify_identity_button")
                        ) {
                            Text(
                                text = strings.verifyNowBtn,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Agenda Section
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
                            imageVector = Icons.Default.DateRange,
                            contentDescription = null,
                            tint = AmberPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.agendaTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (agendaJobs.isEmpty()) {
                        Text(
                            text = strings.noActiveJobs,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        agendaJobs.forEach { job ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${job.preferredDate} • ${job.preferredTime}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = AmberDark
                                    )
                                    Text(
                                        text = "${job.clientName} — ${job.title}",
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                Text(
                                    text = job.city,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Section: Incoming Customer Requests
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.incomingRequests,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${pendingRequests.size} ${strings.pendingResponseLabel}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (pendingRequests.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.noPendingRequests,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(pendingRequests, key = { it.id }) { req ->
                CraftsmanRequestItemCard(
                    request = req,
                    canExecuteProActions = hasProAccess,
                    onAccept = { onRequestStatusChange(req.id, "accepted") },
                    onDecline = { onRequestStatusChange(req.id, "cancelled") },
                    onChat = { onOpenChatClick(req) },
                    onSharePdf = { shareRequestPdf(req) }
                )
            }
        }

        // Section: Active & Confirmed Jobs
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.activeJobs,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${activeJobs.size} ${strings.statusInProgress}",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (activeJobs.isEmpty()) {
            item {
                Card(
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(20.dp), contentAlignment = Alignment.Center) {
                        Text(
                            text = strings.noActiveJobs,
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(activeJobs, key = { it.id }) { req ->
                ActiveJobItemCard(
                    request = req,
                    canExecuteProActions = hasProAccess,
                    onMarkCompleted = {
                        enteredCode = ""
                        completionError = null
                        completionTargetRequest = req
                    },
                    onChat = { onOpenChatClick(req) },
                    onSharePdf = { shareRequestPdf(req) }
                )
            }
        }

        item {
            InteractiveWorkTimerCard(
                hourlyRate = craftsman.pricePerHour,
                language = currentLanguage
            )
        }

        item {
            TaxIdVerificationAndEuGuidanceCard(
                language = currentLanguage
            )
        }

        item {
            CsvExportActionCard(
                requests = requests,
                language = currentLanguage,
                filePrefix = "ofiya_pro_${craftsman.id.ifBlank { "report" }}"
            )
        }
    }

    if (showEditDialog) {
        EditCraftsmanProfileDialog(
            craftsman = craftsman,
            onDismiss = { showEditDialog = false },
            onUploadPortfolioPhoto = onUploadPortfolioPhoto,
            onRemovePortfolioImage = onRemovePortfolioImage,
            onSave = { bio, rate, city, cp, radius, portfolioUrl ->
                onUpdateProfile(bio, rate, city, cp, radius, availability, portfolioUrl)
                showEditDialog = false
            }
        )
    }

    completionTargetRequest?.let { req ->
        AlertDialog(
            onDismissRequest = {
                if (!isCompleting) completionTargetRequest = null
            },
            title = {
                Text(
                    text = strings.enterConfirmationCodeTitle,
                    fontWeight = FontWeight.Bold,
                    fontSize = 16.sp
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = strings.enterConfirmationCodePrompt,
                        fontSize = 13.sp,
                        color = Charcoal600
                    )
                    OutlinedTextField(
                        value = enteredCode,
                        onValueChange = { input ->
                            enteredCode = input.filter { it.isDigit() }.take(4)
                            completionError = null
                        },
                        label = { Text(strings.confirmationCodeLabel, fontSize = 12.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        isError = completionError != null,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("dashboard_completion_code_input")
                    )
                    if (completionError != null) {
                        Text(
                            text = completionError!!,
                            fontSize = 12.sp,
                            color = StatusError
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (enteredCode.length != 4) {
                            completionError = strings.invalidConfirmationCodeError
                            return@Button
                        }
                        coroutineScope.launch {
                            isCompleting = true
                            val res = onCompleteWithCode(req.id, enteredCode)
                            isCompleting = false
                            if (res.isSuccess) {
                                completionTargetRequest = null
                            } else {
                                completionError = when (res.exceptionOrNull()?.message) {
                                    "subscription_required" -> strings.subscriptionBlockedAcceptError
                                    "completion_code_expired" -> strings.completionCodeExpiredError
                                    "completion_code_locked" -> strings.completionCodeLockedError
                                    "invalid_completion_code", "code_mismatch" -> strings.invalidConfirmationCodeError
                                    else -> strings.errorNetwork
                                }
                            }
                        }
                    },
                    enabled = !isCompleting,
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                ) {
                    if (isCompleting) {
                        CircularProgressIndicator(
                            color = Color.White,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(16.dp)
                        )
                    } else {
                        Text(
                            text = strings.confirmCompleteBtn,
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { if (!isCompleting) completionTargetRequest = null },
                    enabled = !isCompleting
                ) {
                    Text(strings.cancel, color = Charcoal600)
                }
            }
        )
    }
}

@Composable
fun EditCraftsmanProfileDialog(
    craftsman: Craftsman,
    onDismiss: () -> Unit,
    onUploadPortfolioPhoto: (suspend (PreparedPhotoAttachment) -> Result<Unit>)? = null,
    onRemovePortfolioImage: (String) -> Unit = {},
    onSave: (
        bio: String,
        pricePerHour: Double,
        city: String,
        postalCode: String,
        serviceRadiusKm: Double,
        newPortfolioUrl: String?
    ) -> Unit
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()
    var bio by remember { mutableStateOf(craftsman.bio) }
    var rateText by remember { mutableStateOf(craftsman.pricePerHour.toInt().toString()) }
    var city by remember { mutableStateOf(craftsman.city) }
    var postalCode by remember { mutableStateOf(craftsman.postalCode) }
    var radiusText by remember { mutableStateOf(craftsman.serviceRadiusKm.toInt().toString()) }
    var portfolioUrl by remember { mutableStateOf("") }
    var isUploadingPhoto by remember { mutableStateOf(false) }
    var photoErrorMsg by remember { mutableStateOf<String?>(null) }

    val portfolioPickerLauncher = rememberLauncherForActivityResult(
        contract = PickVisualMedia()
    ) { uri ->
        if (uri != null && onUploadPortfolioPhoto != null) {
            scope.launch {
                isUploadingPhoto = true
                photoErrorMsg = null
                val prepared = withContext(Dispatchers.IO) {
                    ChatAttachmentHelper.preparePickedPhoto(context, uri)
                }
                if (prepared.isSuccess) {
                    val photo = prepared.getOrThrow()
                    val res = onUploadPortfolioPhoto(photo)
                    if (res.isFailure) {
                        photoErrorMsg = strings.photoUploadError
                    }
                } else {
                    val reason = prepared.exceptionOrNull()?.message
                    photoErrorMsg = when (reason) {
                        "too_large" -> strings.photoTooLargeError
                        "unsupported_mime" -> strings.photoUnsupportedFormatError
                        else -> strings.photoUploadError
                    }
                }
                isUploadingPhoto = false
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(text = strings.editProfileDialogTitle, fontWeight = FontWeight.Bold, fontSize = 16.sp)
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = bio,
                    onValueChange = { bio = it },
                    label = { Text(strings.bioLabel, fontSize = 12.sp) },
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = rateText,
                        onValueChange = { rateText = it },
                        label = { Text(strings.hourlyRateLabel, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = radiusText,
                        onValueChange = { radiusText = it },
                        label = { Text(strings.serviceRadiusLabel, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = city,
                        onValueChange = { city = it },
                        label = { Text(strings.cityLabel, fontSize = 11.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = postalCode,
                        onValueChange = { if (it.length <= 5) postalCode = it },
                        label = { Text(strings.postalCodeLabel, fontSize = 11.sp) },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = portfolioUrl,
                    onValueChange = { portfolioUrl = it },
                    label = { Text(strings.addPortfolioUrlLabel, fontSize = 11.sp) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (onUploadPortfolioPhoto != null) {
                    OutlinedButton(
                        onClick = {
                            portfolioPickerLauncher.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                        },
                        enabled = !isUploadingPhoto,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("pro_upload_portfolio_photo_button")
                    ) {
                        if (isUploadingPhoto) {
                            CircularProgressIndicator(
                                color = AmberPrimary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        } else {
                            Icon(Icons.Default.AddAPhoto, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(strings.uploadPortfolioPhotoBtn, fontSize = 12.sp, color = AmberPrimary, fontWeight = FontWeight.SemiBold)
                    }
                    photoErrorMsg?.let { err ->
                        Text(text = err, fontSize = 11.sp, color = StatusError)
                    }
                }
                if (craftsman.portfolioImages.isNotEmpty()) {
                    Text(
                        text = strings.portfolioPhotosLabel,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(craftsman.portfolioImages, key = { it }) { imgUrl ->
                            Box(modifier = Modifier.size(72.dp)) {
                                SubcomposeAsyncImage(
                                    model = ChatAttachmentHelper.cachedImageRequest(context, imgUrl),
                                    contentDescription = strings.portfolio,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(10.dp))
                                        .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(10.dp))
                                )
                                IconButton(
                                    onClick = { onRemovePortfolioImage(imgUrl) },
                                    modifier = Modifier.align(Alignment.TopEnd)
                                ) {
                                    Surface(
                                        shape = CircleShape,
                                        color = Color.Black.copy(alpha = 0.65f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = strings.removePortfolioPhotoDesc,
                                            tint = Color.White,
                                            modifier = Modifier.padding(2.dp).size(14.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val rate = rateText.toDoubleOrNull() ?: craftsman.pricePerHour
                    val radius = radiusText.toDoubleOrNull() ?: craftsman.serviceRadiusKm
                    onSave(
                        bio,
                        rate,
                        city,
                        postalCode,
                        radius,
                        portfolioUrl.trim().takeIf { it.isNotEmpty() }
                    )
                },
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
            ) {
                Text(strings.save, color = Color.White, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancel, color = Charcoal600)
            }
        }
    )
}

@Composable
fun CraftsmanRequestItemCard(
    request: ServiceRequest,
    canExecuteProActions: Boolean = true,
    onAccept: () -> Unit,
    onDecline: () -> Unit,
    onChat: () -> Unit,
    onSharePdf: () -> Unit = {}
) {
    val strings = LocalStrings.current

    Card(
        shape = RoundedCornerShape(16.dp),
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
                Text(
                    text = request.clientName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = AmberContainer
                ) {
                    Text(
                        text = "${strings.approxEstimatePrefix} ${request.estimatedPrice.toInt()} €",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = AmberDark,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = request.title,
                fontSize = 13.sp,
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
                    text = "${request.address}, ${request.city} (${request.postalCode})",
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Text(
                        text = strings.declineRequest,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Button(
                    onClick = onAccept,
                    enabled = canExecuteProActions,
                    contentPadding = PaddingValues(horizontal = 8.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary)
                ) {
                    Text(
                        text = strings.acceptRequest,
                        fontSize = 12.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onSharePdf,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = strings.shareQuotePdfBtn,
                        tint = AmberDark,
                        modifier = Modifier.size(20.dp)
                    )
                }

                IconButton(
                    onClick = onChat,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.Chat,
                        contentDescription = strings.chatShort,
                        tint = AmberDark,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ActiveJobItemCard(
    request: ServiceRequest,
    canExecuteProActions: Boolean = true,
    onMarkCompleted: () -> Unit,
    onChat: () -> Unit,
    onSharePdf: () -> Unit = {}
) {
    val strings = LocalStrings.current

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.5f)),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = request.clientName,
                    fontSize = 15.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = StatusSuccess.copy(alpha = 0.15f)
                ) {
                    Text(
                        text = strings.statusInProgress,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = StatusSuccess,
                        maxLines = 1,
                        softWrap = false,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            Text(
                text = request.title,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = "${request.address}, ${request.city}",
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onMarkCompleted,
                    enabled = canExecuteProActions,
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp),
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = StatusSuccess)
                ) {
                    Text(
                        text = strings.markCompleted,
                        fontSize = 12.sp,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onSharePdf,
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(10.dp))
                ) {
                    Icon(
                        imageVector = Icons.Default.PictureAsPdf,
                        contentDescription = strings.shareQuotePdfBtn,
                        tint = AmberDark,
                        modifier = Modifier.size(20.dp)
                    )
                }

                OutlinedButton(
                    onClick = onChat,
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(48.dp),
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
                        text = strings.chatShort,
                        fontSize = 12.sp,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
