package com.example.v5

import android.content.Context
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.example.model.ServiceRequest
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToLong

data class PdfQuoteTotals(
    val netEur: Double,
    val vatPercent: Int,
    val vatEur: Double,
    val totalEur: Double
)

/**
 * Generates real branded OfiYa PDF quotes/summaries using Android PdfDocument API.
 */
object OfiYaPdfGenerator {

    fun computeQuoteTotals(estimatedPrice: Double, vatPercent: Int = 21): PdfQuoteTotals {
        val safeNet = if (estimatedPrice.isFinite() && estimatedPrice >= 0.0) {
            (estimatedPrice * 100.0).roundToLong() / 100.0
        } else 0.0
        val safeVatPct = vatPercent.coerceIn(0, 100)
        val rawVat = safeNet * (safeVatPct / 100.0)
        val vatEur = (rawVat * 100.0).roundToLong() / 100.0
        val totalEur = ((safeNet + vatEur) * 100.0).roundToLong() / 100.0
        return PdfQuoteTotals(
            netEur = safeNet,
            vatPercent = safeVatPct,
            vatEur = vatEur,
            totalEur = totalEur
        )
    }

    fun generateInvoiceNumber(requestId: String, date: Date = Date()): String {
        val yyyyMm = SimpleDateFormat("yyyyMM", Locale.ROOT).format(date)
        val cleanId = requestId.filter { it.isLetterOrDigit() }.take(6).ifBlank { "000001" }.uppercase()
        return "Nº $yyyyMm-$cleanId"
    }

    fun generateRequestSummaryPdf(
        context: Context,
        request: ServiceRequest,
        vatPercent: Int = 21,
        languageCode: String = "es"
    ): File {
        val lang = languageCode.lowercase()
        val isEn = lang == "en"
        val isFr = lang == "fr"
        val isCa = lang == "ca"

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 72dpi
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#212123") }
        val accentPaint = Paint().apply { color = Color.parseColor("#EB9420") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#FDE68A")
            textSize = 11f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#191814")
            textSize = 14f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#33312E")
            textSize = 11.5f
            isAntiAlias = true
        }
        val linePaint = Paint().apply {
            color = Color.parseColor("#E5E0D8")
            strokeWidth = 1f
        }

        val subtitleText = when {
            isEn -> "Service Summary / Official Estimate"
            isFr -> "Résumé de service / Devis estimatif"
            isCa -> "Resum de servei / Pressupost"
            else -> "Resumen de servicio / Presupuesto Oficial"
        }
        val dateLabel = when {
            isEn -> "Date"
            isFr -> "Date"
            isCa -> "Data"
            else -> "Fecha"
        }

        // Branded dark charcoal header
        canvas.drawRect(0f, 0f, 595f, 110f, headerBg)
        canvas.drawRect(0f, 106f, 595f, 112f, accentPaint)
        canvas.drawText("OfiYa", 42f, 58f, titlePaint)
        canvas.drawText(subtitleText, 42f, 80f, subtitlePaint)

        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(Date())
        val invoiceNumber = generateInvoiceNumber(request.id)
        canvas.drawText("$dateLabel: $dateStr", 370f, 58f, subtitlePaint)
        canvas.drawText(invoiceNumber, 370f, 80f, subtitlePaint)

        var y = 152f
        val detailsHeading = when {
            isEn -> "Service details"
            isFr -> "Détails du service"
            isCa -> "Detalls del servei"
            else -> "Detalles del servicio"
        }
        canvas.drawText(detailsHeading, 42f, y, headingPaint)
        y += 12f
        canvas.drawLine(42f, y, 553f, y, linePaint)
        y += 24f

        val lines = when {
            isEn -> listOf(
                "Document: $invoiceNumber",
                "Title: ${request.title.ifBlank { "-" }}",
                "Professional: ${request.craftsmanName.ifBlank { "-" }}",
                "Client: ${request.clientName.ifBlank { "-" }}",
                "Trade: ${request.craft}",
                "City / ZIP: ${request.city} (${request.postalCode})",
                "Address: ${request.address.ifBlank { "-" }}",
                "Schedule: ${request.preferredDate} · ${request.preferredTime}",
                "Urgency: ${request.urgency}",
                "Status: ${request.status}"
            )
            isFr -> listOf(
                "Document : $invoiceNumber",
                "Titre : ${request.title.ifBlank { "-" }}",
                "Professionnel : ${request.craftsmanName.ifBlank { "-" }}",
                "Client : ${request.clientName.ifBlank { "-" }}",
                "Métier : ${request.craft}",
                "Ville / CP : ${request.city} (${request.postalCode})",
                "Adresse : ${request.address.ifBlank { "-" }}",
                "Créneau : ${request.preferredDate} · ${request.preferredTime}",
                "Urgence : ${request.urgency}",
                "Statut : ${request.status}"
            )
            isCa -> listOf(
                "Document: $invoiceNumber",
                "Títol: ${request.title.ifBlank { "-" }}",
                "Professional: ${request.craftsmanName.ifBlank { "-" }}",
                "Client: ${request.clientName.ifBlank { "-" }}",
                "Ofici: ${request.craft}",
                "Ciutat / CP: ${request.city} (${request.postalCode})",
                "Adreça: ${request.address.ifBlank { "-" }}",
                "Preferència: ${request.preferredDate} · ${request.preferredTime}",
                "Urgència: ${request.urgency}",
                "Estat: ${request.status}"
            )
            else -> listOf(
                "Documento: $invoiceNumber",
                "Título: ${request.title.ifBlank { "-" }}",
                "Profesional: ${request.craftsmanName.ifBlank { "-" }}",
                "Cliente: ${request.clientName.ifBlank { "-" }}",
                "Oficio: ${request.craft}",
                "Ciudad / CP: ${request.city} (${request.postalCode})",
                "Dirección: ${request.address.ifBlank { "-" }}",
                "Preferencia: ${request.preferredDate} · ${request.preferredTime}",
                "Urgencia: ${request.urgency}",
                "Estado: ${request.status}"
            )
        }
        lines.forEach { text ->
            canvas.drawText(text, 42f, y, bodyPaint)
            y += 21f
        }

        y += 16f
        val descHeading = when {
            isEn -> "Description"
            isFr -> "Description"
            isCa -> "Descripció"
            else -> "Descripción"
        }
        val emptyDesc = when {
            isEn -> "No additional description."
            isFr -> "Aucune description supplémentaire."
            isCa -> "Sense descripció addicional."
            else -> "Sin descripción adicional."
        }
        canvas.drawText(descHeading, 42f, y, headingPaint)
        y += 12f
        canvas.drawLine(42f, y, 553f, y, linePaint)
        y += 22f
        request.description.ifBlank { emptyDesc }
            .chunked(78)
            .take(8)
            .forEach { chunk ->
                canvas.drawText(chunk, 42f, y, bodyPaint)
                y += 18f
            }

        // Totals box with 21% IVA breakdown
        y += 28f
        val totals = computeQuoteTotals(request.estimatedPrice, vatPercent)
        val boxPaint = Paint().apply { color = Color.parseColor("#FAF6EE") }
        canvas.drawRect(42f, y, 553f, y + 92f, boxPaint)
        canvas.drawRect(42f, y, 48f, y + 92f, accentPaint)

        val baseLabel = when {
            isEn -> "Estimated subtotal (excl. VAT)"
            isFr -> "Sous-total HT estimé"
            isCa -> "Base imposable estimada"
            else -> "Base imponible estimada"
        }
        val vatLabel = when {
            isEn -> "VAT"
            isFr -> "TVA"
            else -> "IVA"
        }
        val totalLabel = when {
            isEn -> "ESTIMATED TOTAL (incl. VAT)"
            isFr -> "TOTAL TTC ESTIMÉ"
            isCa -> "TOTAL ESTIMAT (IVA inclòs)"
            else -> "TOTAL ESTIMADO (IVA incl.)"
        }
        canvas.drawText(String.format(Locale.ROOT, "$baseLabel: €%.2f", totals.netEur), 64f, y + 28f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$vatLabel (%d%%): €%.2f", totals.vatPercent, totals.vatEur), 64f, y + 50f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$totalLabel: €%.2f", totals.totalEur), 64f, y + 76f, headingPaint)

        val footerNote1 = when {
            isEn -> "Informative document & estimate generated by OfiYa according to Spanish Consumer Protection regulations (RDL 1/2007)."
            isFr -> "Document informatif et devis généré par OfiYa selon la réglementation espagnole de protection des consommateurs (RDL 1/2007)."
            isCa -> "Document informatiu i pressupost estimatiu generat per OfiYa d'acord amb la normativa de consum (RDL 1/2007)."
            else -> "Documento informativo y presupuesto estimativo según Ley General de Defensa de los Consumidores y Usuarios (RDL 1/2007)."
        }
        val footerNote2 = when {
            isEn -> "Standard 21% VAT itemized. Final amount may vary based on materials or additional hours agreed with the professional."
            isFr -> "TVA standard de 21% détaillée. Le montant final peut varier selon les matériaux ou heures supplémentaires convenus."
            isCa -> "IVA general del 21% desglossat. L'import final pot variar segons materials o hores addicionals acordades amb el professional."
            else -> "IVA general del 21% desglosado. El importe final puede variar según materiales u horas adicionales acordadas con el profesional."
        }
        val footerPaint = Paint().apply { color = Color.GRAY; textSize = 8.5f; isAntiAlias = true }
        canvas.drawText(footerNote1, 42f, 794f, footerPaint)
        canvas.drawText(footerNote2, 42f, 808f, footerPaint)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "ofiya_resumen_${System.currentTimeMillis()}.pdf")
        try {
            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }

    /**
     * Generates a legal Spanish subscription invoice PDF (3,00 EUR IVA 21% included:
     * 2,48 EUR base + 0,52 EUR IVA), sequential number, owner 'OfiYa', contact hola@ofiya.es.
     * Never includes completion codes or invented personal addresses.
     */
    fun generateSubscriptionInvoicePdf(
        context: Context,
        sequenceNumber: Int,
        subscriberName: String,
        periodLabel: String,
        paymentReference: String,
        grossEur: Double = OfiYaV115Features.SUBSCRIPTION_GROSS_EUR,
        languageCode: String = "es"
    ): File {
        val lang = languageCode.trim().lowercase(Locale.ROOT)
        val year = SimpleDateFormat("yyyy", Locale.ROOT).format(Date()).toIntOrNull() ?: 2026
        val invoiceNo = OfiYaV115Features.formatSequentialInvoiceNumber(sequenceNumber, year)
        val totals = OfiYaV115Features.computeSubscriptionInvoiceTotals(grossEur, 21)

        val subtitleText = when (lang) {
            "ca" -> "Factura simplificada de subscripció"
            "en" -> "Simplified subscription invoice"
            "fr" -> "Facture d'abonnement simplifiée"
            else -> "Factura simplificada de suscripción"
        }
        val datePrefix = when (lang) {
            "ca" -> "Data"
            "en" -> "Date"
            "fr" -> "Date"
            else -> "Fecha"
        }
        val issuerPrefix = when (lang) {
            "ca" -> "Emissor"
            "en" -> "Issuer"
            "fr" -> "Émetteur"
            else -> "Emisor"
        }
        val contactPrefix = when (lang) {
            "ca" -> "Contacte"
            "en" -> "Contact"
            "fr" -> "Contact"
            else -> "Contacto"
        }
        val proPrefix = when (lang) {
            "ca" -> "Professional"
            "en" -> "Professional"
            "fr" -> "Professionnel"
            else -> "Profesional"
        }
        val conceptPrefix = when (lang) {
            "ca" -> "Concepte: Pla Professional OfiYa"
            "en" -> "Concept: OfiYa Professional Plan"
            "fr" -> "Objet : Offre Professionnelle OfiYa"
            else -> "Concepto: Plan Profesional OfiYa"
        }
        val refPrefix = when (lang) {
            "ca" -> "Referència de pagament"
            "en" -> "Payment reference"
            "fr" -> "Référence de paiement"
            else -> "Referencia de pago"
        }
        val pendingText = when (lang) {
            "ca" -> "Pendent de validació"
            "en" -> "Pending validation"
            "fr" -> "En attente de validation"
            else -> "Pendiente de validación"
        }
        val baseLabel = when (lang) {
            "ca" -> "Base imposable"
            "en" -> "Taxable base"
            "fr" -> "Base HT"
            else -> "Base imponible"
        }
        val vatLabel = when (lang) {
            "fr" -> "TVA"
            "en" -> "VAT"
            else -> "IVA"
        }
        val totalLabel = when (lang) {
            "ca" -> "TOTAL (IVA inclòs)"
            "en" -> "TOTAL (VAT incl.)"
            "fr" -> "TOTAL (TTC)"
            else -> "TOTAL (IVA incluido)"
        }
        val footerText = when (lang) {
            "ca" -> "Document generat sense càrrec automàtic ni dades bancàries completes (IBAN no mostrat)."
            "en" -> "Document generated with no automatic charge and no complete bank details (IBAN omitted)."
            "fr" -> "Document généré sans prélèvement automatique ni coordonnées bancaires complètes (IBAN omis)."
            else -> "Documento generado sin cobro automático ni datos bancarios completos (IBAN no mostrado)."
        }

        val doc = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = doc.startPage(pageInfo)
        val canvas = page.canvas

        val headerBg = Paint().apply { color = Color.parseColor("#212123") }
        val accentPaint = Paint().apply { color = Color.parseColor("#EB9420") }
        val titlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 24f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.parseColor("#FDE68A")
            textSize = 11f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = Color.parseColor("#191814")
            textSize = 14f
            isFakeBoldText = true
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.parseColor("#33312E")
            textSize = 12f
            isAntiAlias = true
        }
        canvas.drawRect(0f, 0f, 595f, 110f, headerBg)
        canvas.drawRect(0f, 106f, 595f, 112f, accentPaint)
        canvas.drawText(OfiYaV115Features.LEGAL_OWNER_NAME, 42f, 58f, titlePaint)
        canvas.drawText(subtitleText, 42f, 80f, subtitlePaint)
        canvas.drawText(invoiceNo, 380f, 58f, subtitlePaint)
        canvas.drawText("$datePrefix: ${SimpleDateFormat("dd/MM/yyyy", Locale.ROOT).format(Date())}", 380f, 80f, subtitlePaint)

        var y = 160f
        canvas.drawText("$issuerPrefix: ${OfiYaV115Features.LEGAL_OWNER_NAME}", 42f, y, headingPaint); y += 22f
        canvas.drawText("$contactPrefix: ${OfiYaV115Features.SUPPORT_EMAIL} · WhatsApp ${OfiYaV115Features.SUPPORT_WHATSAPP_DISPLAY}", 42f, y, bodyPaint); y += 28f
        canvas.drawText("$proPrefix: ${subscriberName.ifBlank { "-" }}", 42f, y, bodyPaint); y += 22f
        canvas.drawText("$conceptPrefix ($periodLabel)", 42f, y, bodyPaint); y += 22f
        canvas.drawText("$refPrefix: ${paymentReference.ifBlank { pendingText }}", 42f, y, bodyPaint); y += 36f

        val boxPaint = Paint().apply { color = Color.parseColor("#FAF6EE") }
        canvas.drawRect(42f, y, 553f, y + 96f, boxPaint)
        canvas.drawRect(42f, y, 48f, y + 96f, accentPaint)
        canvas.drawText(String.format(Locale.ROOT, "$baseLabel: %.2f EUR", totals.netEur), 64f, y + 28f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$vatLabel (%d%%): %.2f EUR", totals.vatPercent, totals.vatEur), 64f, y + 52f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$totalLabel: %.2f EUR", totals.grossEur), 64f, y + 78f, headingPaint)

        val footerPaint = Paint().apply { color = Color.GRAY; textSize = 9f; isAntiAlias = true }
        canvas.drawText(footerText, 42f, 796f, footerPaint)

        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val file = File(dir, "ofiya_factura_${invoiceNo}.pdf")
        try {
            doc.finishPage(page)
            FileOutputStream(file).use { doc.writeTo(it) }
        } finally {
            doc.close()
        }
        return file
    }
}
