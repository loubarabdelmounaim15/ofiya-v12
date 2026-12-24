package com.example.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CheckCircle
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.SpainData
import com.example.localization.LocalStrings
import com.example.model.CraftType
import com.example.model.Craftsman
import com.example.model.ServiceRequest
import com.example.ui.components.AnimatedCraftIcon
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberPrimary
import com.example.ui.theme.Charcoal800
import com.example.ui.theme.Charcoal900
import com.example.ui.theme.LocalReducedMotion
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NewBookingScreen(
    craftsman: Craftsman,
    clientId: String,
    clientName: String,
    clientPhone: String = "",
    onBackClick: () -> Unit,
    onSubmitSuccess: (ServiceRequest) -> Unit = {},
    onSubmitBooking: (suspend (ServiceRequest, List<String>) -> Result<String>)? = null,
    modifier: Modifier = Modifier
) {
    val strings = LocalStrings.current
    val scope = rememberCoroutineScope()

    var description by remember { mutableStateOf("") }
    var address by remember { mutableStateOf("") }
    var city by remember { mutableStateOf(craftsman.city) }
    var postalCode by remember { mutableStateOf(craftsman.postalCode) }
    var phoneInput by remember(clientPhone) { mutableStateOf(clientPhone.ifBlank { "+34 " }) }
    var proposedPriceInput by remember { mutableStateOf("") }
    var postalCodeError by remember { mutableStateOf<String?>(null) }
    var phoneError by remember { mutableStateOf<String?>(null) }
    var submitError by remember { mutableStateOf<String?>(null) }
    var isSubmitting by remember { mutableStateOf(false) }
    var selectedPhotos by remember { mutableStateOf<List<Uri>>(emptyList()) }

    val dateOptions = remember(strings) {
        listOf(
            strings.dateOptionToday,
            strings.dateOptionTomorrow,
            strings.dateOptionSoon,
            strings.dateOptionWeekend
        )
    }
    val timeOptions = listOf("09:00 - 12:00", "12:00 - 15:00", "15:00 - 18:00", "18:00 - 21:00")

    var preferredDateIndex by remember { mutableStateOf(1) }
    val preferredDate = dateOptions.getOrElse(preferredDateIndex) { dateOptions[0] }
    var preferredTime by remember { mutableStateOf(timeOptions[0]) }
    var urgency by remember { mutableStateOf("normal") }
    var isSubmitted by remember { mutableStateOf(false) }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 4)
    ) { uris ->
        if (uris.isNotEmpty()) {
            selectedPhotos = uris
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OfiYaBrandLogo(size = 30.dp, borderWidth = 1.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.newBookingTitle,
                            fontSize = 17.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = strings.back,
                            tint = Color.White
                        )
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Charcoal900)
            )
        }
    ) { innerPadding ->
        if (isSubmitted) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        val reducedMotion = LocalReducedMotion.current
                        val checkProgress by animateFloatAsState(
                            targetValue = if (isSubmitted) 1f else 0f,
                            animationSpec = tween(if (reducedMotion) 0 else 560, easing = FastOutSlowInEasing),
                            label = "booking_success_check"
                        )
                        Canvas(modifier = Modifier.size(68.dp)) {
                            val strokeW = 5.dp.toPx()
                            drawArc(
                                color = StatusSuccess,
                                startAngle = -90f,
                                sweepAngle = 360f * checkProgress,
                                useCenter = false,
                                style = Stroke(width = strokeW, cap = StrokeCap.Round)
                            )
                            if (checkProgress > 0.35f) {
                                val t = ((checkProgress - 0.35f) / 0.65f).coerceIn(0f, 1f)
                                val p1 = androidx.compose.ui.geometry.Offset(size.width * 0.28f, size.height * 0.52f)
                                val p2 = androidx.compose.ui.geometry.Offset(size.width * 0.44f, size.height * 0.67f)
                                val p3 = androidx.compose.ui.geometry.Offset(size.width * 0.74f, size.height * 0.35f)
                                val path = Path().apply {
                                    moveTo(p1.x, p1.y)
                                    val firstLeg = (t * 2f).coerceIn(0f, 1f)
                                    lineTo(
                                        p1.x + (p2.x - p1.x) * firstLeg,
                                        p1.y + (p2.y - p1.y) * firstLeg
                                    )
                                    if (t > 0.5f) {
                                        val secondLeg = ((t - 0.5f) * 2f).coerceIn(0f, 1f)
                                        lineTo(
                                            p2.x + (p3.x - p2.x) * secondLeg,
                                            p2.y + (p3.y - p2.y) * secondLeg
                                        )
                                    }
                                }
                                drawPath(
                                    path = path,
                                    color = StatusSuccess,
                                    style = Stroke(width = strokeW, cap = StrokeCap.Round, join = StrokeJoin.Round)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = strings.requestSentSuccess,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "${craftsman.name} (${craftsman.city}) ${strings.requestSentSubtitle}",
                            fontSize = 13.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 18.sp,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        Button(
                            onClick = onBackClick,
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Text(strings.understoodBtn, color = Color.White, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .padding(innerPadding),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Craftsman summary card
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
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
                                size = 48.dp,
                                isSelected = true
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column {
                                Text(
                                    text = craftsman.name,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${craftsman.city} (${craftsman.postalCode}) • ${craftsman.pricePerHour.toInt()} € ${strings.perHour}",
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                // Job Description + Zero-permission Android Photo Picker
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.jobDescription,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = description,
                                onValueChange = { description = it },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(110.dp)
                                    .testTag("booking_description_input"),
                                placeholder = {
                                    Text(
                                        text = strings.jobDescriptionPlaceholder,
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                shape = RoundedCornerShape(12.dp),
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                    focusedIndicatorColor = AmberPrimary
                                )
                            )

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = strings.attachPhotosLabel,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        photoPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                                    modifier = Modifier
                                        .height(48.dp)
                                        .testTag("booking_add_photos_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.AddPhotoAlternate,
                                        contentDescription = null,
                                        tint = AmberPrimary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = strings.addPhotosBtn,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                                if (selectedPhotos.isNotEmpty()) {
                                    Text(
                                        text = "${selectedPhotos.size} ${strings.photosAttachedCount}",
                                        fontSize = 12.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        color = StatusSuccess
                                    )
                                }
                            }

                            if (selectedPhotos.isNotEmpty()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    items(selectedPhotos) { uri ->
                                        AsyncImage(
                                            model = uri,
                                            contentDescription = strings.attachPhotosLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .size(64.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .border(1.dp, AmberPrimary, RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // Urgency level
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.urgencyLabel,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                FilterChip(
                                    selected = urgency == "normal",
                                    onClick = { urgency = "normal" },
                                    label = { Text(strings.urgencyNormal, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                                FilterChip(
                                    selected = urgency == "urgent",
                                    onClick = { urgency = "urgent" },
                                    label = { Text(strings.urgencyUrgent, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                                FilterChip(
                                    selected = urgency == "emergency",
                                    onClick = { urgency = "emergency" },
                                    label = { Text(strings.urgencyEmergency, fontSize = 12.sp, maxLines = 1, softWrap = false) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = AmberPrimary,
                                        selectedLabelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }

                // Date & Time
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.dateTimeSectionTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))

                            Text(text = strings.selectDate, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(dateOptions.size) { index ->
                                    val opt = dateOptions[index]
                                    FilterChip(
                                        selected = preferredDateIndex == index,
                                        onClick = { preferredDateIndex = index },
                                        label = { Text(opt, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = AmberPrimary,
                                            selectedLabelColor = Color.White
                                        )
                                    )
                                }
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Text(text = strings.selectTime, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            Spacer(modifier = Modifier.height(6.dp))
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                items(timeOptions) { opt ->
                                    FilterChip(
                                        selected = preferredTime == opt,
                                        onClick = { preferredTime = opt },
                                        label = { Text(opt, fontSize = 11.sp, maxLines = 1, softWrap = false) },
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

                // Location in Spain + 5-digit Postal Code validation
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                text = strings.locationSectionTitle,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            OutlinedTextField(
                                value = address,
                                onValueChange = { address = it },
                                label = { Text(strings.addressLabel, fontSize = 12.sp) },
                                placeholder = { Text(strings.addressPlaceholder, fontSize = 12.sp) },
                                modifier = Modifier.fillMaxWidth(),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedTextField(
                                    value = city,
                                    onValueChange = { city = it },
                                    label = { Text(strings.cityLabel, fontSize = 12.sp) },
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                                OutlinedTextField(
                                    value = postalCode,
                                    onValueChange = {
                                        if (it.length <= 5) {
                                            postalCode = it
                                            postalCodeError = null
                                        }
                                    },
                                    label = { Text(strings.postalCodeLabel, fontSize = 12.sp) },
                                    isError = postalCodeError != null,
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                    modifier = Modifier.weight(1f),
                                    shape = RoundedCornerShape(10.dp)
                                )
                            }
                            if (postalCodeError != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = postalCodeError ?: "",
                                    fontSize = 11.sp,
                                    color = StatusError
                                )
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = phoneInput,
                                onValueChange = {
                                    phoneInput = SpainData.normalizeSpanishPhoneInput(it)
                                    phoneError = null
                                },
                                label = { Text(strings.phoneLabel, fontSize = 12.sp) },
                                isError = phoneError != null,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("booking_phone_input"),
                                shape = RoundedCornerShape(10.dp)
                            )
                            if (phoneError != null) {
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(text = phoneError ?: "", fontSize = 11.sp, color = StatusError)
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedTextField(
                                value = proposedPriceInput,
                                onValueChange = { proposedPriceInput = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(8) },
                                label = { Text(strings.priceOfferOptionalLabel, fontSize = 12.sp) },
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("booking_price_offer_input"),
                                shape = RoundedCornerShape(10.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = strings.cancelRulesSummary,
                                fontSize = 11.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                lineHeight = 15.sp,
                                modifier = Modifier.testTag("booking_cancel_rules_text")
                            )
                        }
                    }
                }

                // Submit button
                item {
                    submitError?.let { err ->
                        Text(
                            text = err,
                            fontSize = 12.sp,
                            color = StatusError,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 8.dp)
                                .testTag("booking_submit_error")
                        )
                    }
                    Button(
                        enabled = !isSubmitting,
                        onClick = {
                            if (!SpainData.isValidSpanishPostalCode(postalCode)) {
                                postalCodeError = strings.invalidPostalCodeError
                                return@Button
                            }
                            val normPhone = SpainData.normalizeSpanishPhoneInput(phoneInput).trim()
                            if (normPhone == "+34" || !SpainData.isValidOptionalSpanishPhone(normPhone)) {
                                phoneError = strings.errorInvalidPhone
                                return@Button
                            }
                            submitError = null
                            val photoUriStrings = selectedPhotos.map { it.toString() }
                            val customOffer = proposedPriceInput.replace(',', '.').toDoubleOrNull()?.takeIf { it > 0.0 }
                            val req = ServiceRequest(
                                clientId = clientId,
                                clientName = clientName,
                                clientPhone = normPhone,
                                craftsmanId = craftsman.id,
                                craftsmanName = craftsman.name,
                                craft = craftsman.craft,
                                title = if (description.isNotBlank()) description.take(40) else strings.newBookingTitle,
                                description = if (description.isNotBlank()) description else "${craftsman.craft} • ${craftsman.city}",
                                photoUris = photoUriStrings,
                                city = city,
                                postalCode = postalCode,
                                address = address,
                                preferredDate = preferredDate,
                                preferredTime = preferredTime,
                                urgency = urgency,
                                status = "pending",
                                estimatedPrice = customOffer ?: (craftsman.pricePerHour * 2.0)
                            )
                            val submitFn = onSubmitBooking
                            if (submitFn != null) {
                                scope.launch {
                                    isSubmitting = true
                                    val result = submitFn(req, photoUriStrings)
                                    isSubmitting = false
                                    if (result.isSuccess) {
                                        isSubmitted = true
                                    } else {
                                        submitError = result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                                            ?: strings.bookingSubmitError
                                    }
                                }
                            } else {
                                isSubmitted = true
                                onSubmitSuccess(req)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("booking_submit_button"),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = AmberPrimary,
                            contentColor = Color.White
                        )
                    ) {
                        if (isSubmitting) {
                            CircularProgressIndicator(
                                color = Color.White,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                        }
                        Text(
                            text = if (isSubmitting) strings.bookingSubmittingLabel else strings.submitRequest,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
