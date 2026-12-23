package com.example.ui.components

import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.example.data.EuCountries
import com.example.localization.AppLanguage
import com.example.model.ServiceRequest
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
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusSuccess
import com.example.v5.OfiYaCsvExporter
import com.example.v5.OfiYaV5Features
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun OfferExpiryBadge(
    createdAtMillis: Long,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    if (createdAtMillis <= 0L) return
    val expiry = remember(createdAtMillis) {
        OfiYaV5Features.computeOfferExpiry(createdAtMillis, System.currentTimeMillis())
    }
    val label = when {
        expiry.isExpired && language == AppLanguage.FR -> "Offre expirée"
        expiry.isExpired && language == AppLanguage.EN -> "Offer expired"
        expiry.isExpired && language == AppLanguage.CA -> "Oferta caducada"
        expiry.isExpired -> "Oferta caducada"
        language == AppLanguage.FR -> "Expire dans ${expiry.formatted}"
        language == AppLanguage.EN -> "Expires in ${expiry.formatted}"
        language == AppLanguage.CA -> "Caduca en ${expiry.formatted}"
        else -> "Caduca en ${expiry.formatted}"
    }
    val bgColor = if (expiry.isExpired) StatusError.copy(alpha = 0.14f) else AmberContainer
    val fgColor = if (expiry.isExpired) StatusError else AmberDark

    Surface(
        shape = RoundedCornerShape(8.dp),
        color = bgColor,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Schedule,
                contentDescription = null,
                tint = fgColor,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                fontSize = 11.sp,
                fontWeight = FontWeight.Bold,
                color = fgColor,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun InteractiveWorkTimerCard(
    hourlyRate: Double,
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    var timerState by remember { mutableStateOf(OfiYaV5Features.WorkTimerState()) }
    var nowMillis by remember { mutableLongStateOf(System.currentTimeMillis()) }

    LaunchedEffect(timerState.isRunning) {
        while (timerState.isRunning) {
            nowMillis = System.currentTimeMillis()
            delay(1000L)
        }
    }

    val elapsed = timerState.elapsedMillis(nowMillis)
    val estimate = timerState.billableEstimateEur(hourlyRate, nowMillis)
    val title = when (language) {
        AppLanguage.FR -> "Minuteur d'intervention"
        AppLanguage.EN -> "Interactive work timer"
        AppLanguage.CA -> "Cronòmetre de treball"
        else -> "Cronómetro de trabajo"
    }
    val estimateLabel = when (language) {
        AppLanguage.FR -> "Estimation en cours"
        AppLanguage.EN -> "Live estimate"
        AppLanguage.CA -> "Estimació en curs"
        else -> "Estimación en curso"
    }
    val startLabel = when (language) {
        AppLanguage.FR -> "Démarrer"
        AppLanguage.EN -> "Start"
        AppLanguage.CA -> "Iniciar"
        else -> "Iniciar"
    }
    val pauseLabel = when (language) {
        AppLanguage.FR -> "Pause"
        AppLanguage.EN -> "Pause"
        AppLanguage.CA -> "Pausar"
        else -> "Pausar"
    }
    val resetLabel = when (language) {
        AppLanguage.FR -> "Réinitialiser"
        AppLanguage.EN -> "Reset"
        AppLanguage.CA -> "Reiniciar"
        else -> "Reiniciar"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Charcoal900),
        modifier = modifier.fillMaxWidth().testTag("v5_work_timer_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Timer, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = Color.White)
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = OfiYaV5Features.formatDurationHms(elapsed),
                    fontSize = 28.sp,
                    fontWeight = FontWeight.ExtraBold,
                    color = AmberPrimary
                )
                Column(horizontalAlignment = Alignment.End) {
                    Text(estimateLabel, fontSize = 11.sp, color = Cream200)
                    Text(
                        text = String.format(Locale.ROOT, "€%.2f", estimate),
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                Button(
                    onClick = {
                        val now = System.currentTimeMillis()
                        nowMillis = now
                        timerState = if (timerState.isRunning) timerState.pause(now) else timerState.start(now)
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = Color.White),
                    modifier = Modifier.weight(1f).height(48.dp).testTag("v5_work_timer_toggle")
                ) {
                    Icon(
                        imageVector = if (timerState.isRunning) Icons.Default.Pause else Icons.Default.PlayArrow,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (timerState.isRunning) pauseLabel else startLabel,
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Bold
                    )
                }
                OutlinedButton(
                    onClick = {
                        timerState = timerState.reset()
                        nowMillis = System.currentTimeMillis()
                    },
                    shape = RoundedCornerShape(10.dp),
                    border = BorderStroke(1.dp, Cream300),
                    modifier = Modifier.height(48.dp).testTag("v5_work_timer_reset")
                ) {
                    Icon(Icons.Default.Refresh, contentDescription = resetLabel, tint = Cream200, modifier = Modifier.size(18.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun TaxIdVerificationAndEuGuidanceCard(
    language: AppLanguage,
    modifier: Modifier = Modifier
) {
    var selectedCountryCode by remember { mutableStateOf("ES") }
    var taxIdInput by remember { mutableStateOf("") }
    val selectedCountry = remember(selectedCountryCode) { EuCountries.byCode(selectedCountryCode) }
    val validation = remember(taxIdInput, selectedCountryCode) {
        if (taxIdInput.isBlank()) null else OfiYaV5Features.validateEuTaxId(taxIdInput, selectedCountryCode)
    }

    val title = when (language) {
        AppLanguage.FR -> "Vérification fiscale & guide UE"
        AppLanguage.EN -> "Tax ID check & EU guidance"
        AppLanguage.CA -> "Verificació DNI/CIF i guia UE"
        else -> "Verificación DNI/CIF y guía UE"
    }
    val validText = when (language) {
        AppLanguage.FR -> "Format valide"
        AppLanguage.EN -> "Valid format"
        AppLanguage.CA -> "Format vàlid"
        else -> "Formato válido"
    }
    val invalidText = when (language) {
        AppLanguage.FR -> "Identifiant invalide"
        AppLanguage.EN -> "Invalid tax ID"
        AppLanguage.CA -> "Identificador invàlid"
        else -> "Identificador inválido"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cream100),
        border = BorderStroke(1.dp, Cream300),
        modifier = modifier.fillMaxWidth().testTag("v5_tax_eu_card")
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.Badge, contentDescription = null, tint = AmberPrimary, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CharcoalText)
            }
            Spacer(modifier = Modifier.height(10.dp))
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                EuCountries.ALL.forEach { country ->
                    FilterChip(
                        selected = country.code == selectedCountryCode,
                        onClick = { selectedCountryCode = country.code },
                        label = { Text(country.code, fontSize = 11.sp, maxLines = 1, softWrap = false) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = AmberPrimary,
                            selectedLabelColor = Color.White
                        )
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            OutlinedTextField(
                value = taxIdInput,
                onValueChange = { taxIdInput = it.uppercase(Locale.ROOT) },
                label = { Text("${selectedCountry.localizedName(language.code)} · ${selectedCountry.taxIdLabel}") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("v5_tax_id_input")
            )
            if (validation != null) {
                Spacer(modifier = Modifier.height(6.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = if (validation.isValid) Icons.Default.CheckCircle else Icons.Default.ErrorOutline,
                        contentDescription = null,
                        tint = if (validation.isValid) StatusSuccess else StatusError,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (validation.isValid) "$validText (${validation.type.name})" else invalidText,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = if (validation.isValid) StatusSuccess else StatusError
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(AmberContainer.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
                    .padding(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(Icons.Default.Public, contentDescription = null, tint = AmberDark, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "${selectedCountry.localizedName(language.code)} (${selectedCountry.defaultVatRatePercent}% IVA): ${selectedCountry.localizedGuidance(language.code)}",
                    fontSize = 11.sp,
                    color = Charcoal800,
                    lineHeight = 15.sp
                )
            }
        }
    }
}

@Composable
fun CsvExportActionCard(
    requests: List<ServiceRequest>,
    language: AppLanguage,
    filePrefix: String = "ofiya_report",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val title = when (language) {
        AppLanguage.FR -> "Exporter le rapport CSV"
        AppLanguage.EN -> "Export CSV report"
        AppLanguage.CA -> "Exportar informe CSV"
        else -> "Exportar informe CSV"
    }
    val subtitle = when (language) {
        AppLanguage.FR -> "${requests.size} demandes prêtes au format CSV (RFC-4180)"
        AppLanguage.EN -> "${requests.size} requests ready in CSV format (RFC-4180)"
        AppLanguage.CA -> "${requests.size} sol·licituds llestes en format CSV (RFC-4180)"
        else -> "${requests.size} solicitudes listas en formato CSV (RFC-4180)"
    }
    val buttonLabel = when (language) {
        AppLanguage.FR -> "Partager CSV"
        AppLanguage.EN -> "Share CSV"
        AppLanguage.CA -> "Compartir CSV"
        else -> "Compartir CSV"
    }
    val emptyToast = when (language) {
        AppLanguage.FR -> "Aucune donnée à exporter"
        AppLanguage.EN -> "No requests to export"
        AppLanguage.CA -> "No hi ha dades per exportar"
        else -> "No hay datos para exportar"
    }

    Card(
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Cream100),
        border = BorderStroke(1.dp, Cream300),
        modifier = modifier.fillMaxWidth().testTag("v5_csv_export_card")
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(title, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = CharcoalText)
                Spacer(modifier = Modifier.height(2.dp))
                Text(subtitle, fontSize = 11.sp, color = Charcoal600)
            }
            Spacer(modifier = Modifier.width(10.dp))
            Button(
                onClick = {
                    if (requests.isEmpty()) {
                        Toast.makeText(context, emptyToast, Toast.LENGTH_SHORT).show()
                        return@Button
                    }
                    try {
                        val csv = OfiYaCsvExporter.exportRequestsToCsv(requests)
                        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
                        val outFile = File(dir, "${filePrefix}_${System.currentTimeMillis()}.csv")
                        outFile.writeText(csv, Charsets.UTF_8)
                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/csv"
                            putExtra(Intent.EXTRA_STREAM, uri)
                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                        }
                        context.startActivity(Intent.createChooser(shareIntent, title))
                    } catch (e: Exception) {
                        Toast.makeText(context, e.localizedMessage ?: emptyToast, Toast.LENGTH_SHORT).show()
                    }
                },
                shape = RoundedCornerShape(10.dp),
                colors = ButtonDefaults.buttonColors(containerColor = AmberPrimary, contentColor = Color.White),
                modifier = Modifier.height(48.dp).testTag("v5_csv_export_button")
            ) {
                Icon(Icons.Default.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(buttonLabel, fontSize = 12.sp, maxLines = 1, softWrap = false)
            }
        }
    }
}
