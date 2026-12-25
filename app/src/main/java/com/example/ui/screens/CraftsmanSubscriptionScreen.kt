package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Info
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
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.localization.LocalLanguage
import com.example.localization.LocalStrings
import com.example.model.Craftsman
import com.example.model.PaymentDetails
import com.example.ui.components.OfiYaBrandLogo
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberDark
import com.example.ui.theme.AmberLight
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
import com.example.ui.theme.StatusWarning
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import com.example.v5.OfiYaPdfGenerator
import com.example.v5.OfiYaV115Features
import com.example.v5.OfiYaV5Features
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun CraftsmanSubscriptionScreen(
    craftsman: Craftsman,
    canViewPaymentDetails: Boolean = false,
    paymentReference: String = "",
    onFetchPaymentDetails: (suspend () -> Result<PaymentDetails>)? = null,
    onBackClick: () -> Unit,
    onSaveIban: suspend (String) -> Result<Unit>,
    onCancelSubscription: () -> Unit,
    onActivatePaidPlan: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val strings = LocalStrings.current
    val currentLang = LocalLanguage.current
    val scope = rememberCoroutineScope()

    var serverPaymentDetails by remember { mutableStateOf<PaymentDetails?>(null) }
    var paymentDetailsLoading by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(canViewPaymentDetails, onFetchPaymentDetails) {
        if (canViewPaymentDetails && onFetchPaymentDetails != null) {
            paymentDetailsLoading = true
            val res = onFetchPaymentDetails()
            paymentDetailsLoading = false
            res.onSuccess { serverPaymentDetails = it }
        } else {
            serverPaymentDetails = null
        }
    }

    // IBAN field intentionally starts empty unless user explicitly saves draft
    var ibanInput by remember(craftsman.iban) { mutableStateOf(craftsman.iban) }
    var first100Code by remember { mutableStateOf("") }
    var isSavingIban by remember { mutableStateOf(false) }
    var isIbanSavedNotice by remember { mutableStateOf(false) }
    var ibanErrorMsg by remember { mutableStateOf<String?>(null) }

    val isProActive = craftsman.isProAccessAllowed()
    val isPendingApproval = craftsman.subscriptionStatus.equals("pending", ignoreCase = true)
    val statusText = when {
        (craftsman.subscriptionStatus == "active" || craftsman.subscriptionStatus == "paid") && isProActive -> strings.paidPlanActiveStatus
        craftsman.subscriptionStatus == "trial" && isProActive ->
            "${strings.trialDaysLeftPrefix}${craftsman.trialDaysRemaining}${strings.trialDaysLeftSuffix}"
        isPendingApproval -> strings.subscriptionPendingApprovalStatus
        craftsman.subscriptionStatus == "expired" -> strings.trialExpiredStatus
        else -> strings.subscriptionPausedStatus
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        OfiYaBrandLogo(size = 30.dp, borderWidth = 1.dp)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = strings.subscriptionTitle,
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
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Plan Banner Card (Harfi Charcoal & Amber)
            item {
                Card(
                    shape = RoundedCornerShape(20.dp),
                    colors = CardDefaults.cardColors(containerColor = Charcoal900),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        FlowRow(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = AmberPrimary
                            ) {
                                Text(
                                    text = strings.subscriptionPlan.uppercase(),
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                            Text(
                                text = strings.subscriptionPrice,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                color = AmberLight,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = strings.trialFreeHeadline,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White
                        )
                        Text(
                            text = strings.trialFreeSubheadline,
                            fontSize = 13.sp,
                            color = Cream200,
                            lineHeight = 18.sp
                        )

                        Spacer(modifier = Modifier.height(16.dp))

                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = when {
                                isProActive -> AmberContainer
                                isPendingApproval -> StatusWarning.copy(alpha = 0.2f)
                                else -> Charcoal800
                            },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (isProActive) Icons.Default.CheckCircle else Icons.Default.Info,
                                    contentDescription = null,
                                    tint = when {
                                        isProActive -> AmberDark
                                        isPendingApproval -> StatusWarning
                                        else -> Cream200
                                    },
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = statusText,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isProActive) AmberDark else Color.White,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            // Benefits Checklist
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.benefitsTitle,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        val benefits = listOf(
                            strings.benefit1,
                            strings.benefit2,
                            strings.benefit3,
                            strings.benefit4,
                            strings.benefit5
                        )

                        benefits.forEach { b ->
                            Row(
                                modifier = Modifier.padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Default.CheckCircle,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = b,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            // Official transfer payment details — ONLY shown to authenticated craftsman/admin via get_payment_details() RPC
            if (canViewPaymentDetails) {
                item(key = "rpc_payment_details_card") {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary.copy(alpha = 0.4f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subscription_rpc_payment_details_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AccountBalance,
                                    contentDescription = null,
                                    tint = AmberPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.paymentDetailsTransferTitle,
                                    fontSize = 15.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            if (paymentDetailsLoading) {
                                CircularProgressIndicator(
                                    color = AmberPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(20.dp)
                                )
                            } else {
                                val details = serverPaymentDetails
                                if (details == null || !details.isConfigured()) {
                                    Text(
                                        text = strings.paymentDetailsNotConfiguredMsg,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                } else {
                                    if (details.beneficiary.isNotBlank()) {
                                        Text(
                                            text = "${strings.paymentBeneficiaryLabel}: ${details.beneficiary}",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (details.iban.isNotBlank()) {
                                        Text(
                                            text = "${strings.ibanLabel}: ${details.iban}",
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (details.bic.isNotBlank()) {
                                        Text(
                                            text = "${strings.paymentBicLabel}: ${details.bic}",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                    if (details.bank.isNotBlank()) {
                                        Text(
                                            text = "${strings.paymentBankLabel}: ${details.bank}",
                                            fontSize = 13.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }
                                if (paymentReference.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = AmberContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "${strings.paymentReferenceLabel}: $paymentReference",
                                            fontSize = 12.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = AmberDark,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Payment & Payouts IBAN Section (Left EMPTY placeholder only)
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
                                imageVector = Icons.Default.AccountBalance,
                                contentDescription = null,
                                tint = AmberPrimary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = strings.paymentDetails,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = StatusWarning.copy(alpha = 0.14f),
                            border = androidx.compose.foundation.BorderStroke(1.dp, StatusWarning.copy(alpha = 0.35f)),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Info,
                                    contentDescription = null,
                                    tint = StatusWarning,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = strings.ibanNote,
                                    fontSize = 12.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    lineHeight = 16.sp
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        Text(
                            text = strings.ibanLabel,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))

                        OutlinedTextField(
                            value = ibanInput,
                            onValueChange = {
                                ibanInput = it.uppercase()
                                ibanErrorMsg = null
                                isIbanSavedNotice = false
                            },
                            isError = ibanErrorMsg != null,
                            placeholder = {
                                Text(
                                    text = strings.ibanPlaceholder,
                                    fontSize = 13.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subscription_iban_input"),
                            shape = RoundedCornerShape(10.dp),
                            colors = TextFieldDefaults.colors(
                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant,
                                focusedIndicatorColor = AmberPrimary
                            )
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            Button(
                                enabled = !isSavingIban,
                                onClick = {
                                    val check = OfiYaV5Features.validateIban(ibanInput)
                                    if (!check.isValid) {
                                        ibanErrorMsg = strings.errorInvalidIban
                                        isIbanSavedNotice = false
                                        return@Button
                                    }
                                    scope.launch {
                                        isSavingIban = true
                                        ibanErrorMsg = null
                                        isIbanSavedNotice = false
                                        val res = onSaveIban(check.normalized)
                                        if (res.isSuccess) {
                                            ibanInput = check.normalized
                                            isIbanSavedNotice = true
                                        } else {
                                            ibanErrorMsg = strings.errorSaveFailed
                                        }
                                        isSavingIban = false
                                    }
                                },
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("subscription_save_iban_button")
                            ) {
                                Text(
                                    text = strings.saveIban,
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White
                                )
                            }
                        }

                        ibanErrorMsg?.let { err ->
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = err,
                                fontSize = 11.sp,
                                color = StatusError,
                                fontWeight = FontWeight.Medium
                            )
                        }

                        if (isIbanSavedNotice) {
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = strings.ibanSavedNotice,
                                fontSize = 11.sp,
                                color = StatusSuccess
                            )
                        }
                    }
                }
            }

            // Subscription Cancellation or Renewal Action
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        Text(
                            text = strings.subscriptionManageTitle,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = strings.subscriptionManageDesc,
                            fontSize = 12.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(12.dp))

                        if (isProActive) {
                            OutlinedButton(
                                onClick = onCancelSubscription,
                                shape = RoundedCornerShape(10.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, StatusError),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("subscription_cancel_button")
                            ) {
                                Text(
                                    text = strings.cancelSubscription,
                                    color = StatusError,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 13.sp
                                )
                            }
                        } else if (isPendingApproval) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = StatusWarning.copy(alpha = 0.14f),
                                border = androidx.compose.foundation.BorderStroke(1.dp, StatusWarning.copy(alpha = 0.4f)),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("subscription_pending_banner")
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Info,
                                        contentDescription = null,
                                        tint = StatusWarning,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = strings.subscriptionPendingApprovalNote,
                                        fontSize = 12.sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        lineHeight = 16.sp
                                    )
                                }
                            }
                        } else {
                            if (craftsman.trialUsed) {
                                Text(
                                    text = strings.trialAlreadyUsedNote,
                                    fontSize = 11.sp,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                            }
                            Button(
                                onClick = onActivatePaidPlan,
                                shape = RoundedCornerShape(10.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("subscription_activate_paid_button")
                            ) {
                                Text(
                                    text = strings.activatePaidPlanBtn,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            // First-100 Promo Code + WhatsApp + Monthly PDF Invoice
            item {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = androidx.compose.foundation.BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedTextField(
                            value = first100Code,
                            onValueChange = { first100Code = it.uppercase().take(24) },
                            label = { Text(strings.first100CodeLabel, fontSize = 12.sp) },
                            singleLine = true,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("subscription_first100_input")
                        )
                        Text(
                            text = strings.first100CodeHint,
                            fontSize = 11.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            lineHeight = 15.sp
                        )
                        OutlinedButton(
                            onClick = {
                                val msg = if (first100Code.isNotBlank()) {
                                    "Hola, quiero activar el código primeros 100 de OfiYa: $first100Code"
                                } else {
                                    "Hola, quiero activar el código primeros 100 de OfiYa"
                                }
                                val url = OfiYaV115Features.buildWhatsAppUrl(msg)
                                runCatching {
                                    context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF16A34A)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("subscription_whatsapp_first100_btn")
                        ) {
                            Text(
                                text = strings.whatsappFirst100Btn,
                                color = Color(0xFF16A34A),
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    val periodLocalized = when (currentLang.code) {
                                        "ca" -> "Mensual"
                                        "en" -> "Monthly"
                                        "fr" -> "Mensuel"
                                        else -> "Mensual"
                                    }
                                    val pdfFile = OfiYaPdfGenerator.generateSubscriptionInvoicePdf(
                                        context = context,
                                        sequenceNumber = 1,
                                        subscriberName = craftsman.name,
                                        periodLabel = periodLocalized,
                                        paymentReference = first100Code.ifBlank { craftsman.subscriptionStatus },
                                        languageCode = currentLang.code
                                    )
                                    val uri = FileProvider.getUriForFile(
                                        context,
                                        "${context.packageName}.fileprovider",
                                        pdfFile
                                    )
                                    val share = Intent(Intent.ACTION_SEND).apply {
                                        type = "application/pdf"
                                        putExtra(Intent.EXTRA_STREAM, uri)
                                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                    }
                                    context.startActivity(Intent.createChooser(share, strings.downloadInvoicePdfBtn))
                                }.onFailure {
                                    Toast.makeText(context, strings.errorSaveFailed, Toast.LENGTH_SHORT).show()
                                }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AmberPrimary),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("subscription_download_invoice_pdf_btn")
                        ) {
                            Text(
                                text = strings.downloadInvoicePdfBtn,
                                color = AmberPrimary,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }
        }
    }
}
