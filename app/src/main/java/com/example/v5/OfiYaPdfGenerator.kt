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
            else -> "Resumen de servicio / Presupuesto"
        }
        val dateLabel = when {
            isEn -> "Date"
            isFr -> "Date"
            isCa -> "Data"
            else -> "Fecha"
        }
        val draftWord = when {
            isEn -> "DRAFT"
            isFr -> "BROUILLON"
            isCa -> "ESBORRANY"
            else -> "BORRADOR"
        }

        // Branded dark charcoal header
        canvas.drawRect(0f, 0f, 595f, 110f, headerBg)
        canvas.drawRect(0f, 106f, 595f, 112f, accentPaint)
        canvas.drawText("OfiYa", 42f, 58f, titlePaint)
        canvas.drawText(subtitleText, 42f, 80f, subtitlePaint)

        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(Date())
        canvas.drawText("$dateLabel: $dateStr", 400f, 58f, subtitlePaint)
        canvas.drawText("Ref: ${request.id.take(12).ifBlank { draftWord }}", 400f, 80f, subtitlePaint)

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
                "Title: ${request.title.ifBlank { "-" }}",
                "Professional: ${request.craftsmanName.ifBlank { "-" }}",
                "Client: ${request.clientName.ifBlank { "-" }}",
                "Trade: ${request.craft}",
                "City / ZIP: ${request.city} (${request.postalCode})",
                "Address: ${request.address.ifBlank { "-" }}",
                "Schedule: ${request.preferredDate} · ${request.preferredTime}",
                "Urgency: ${request.urgency}",
                "Status: ${request.status}",
                "Completion code: ${request.completionCode.ifBlank { "Pending" }}"
            )
            isFr -> listOf(
                "Titre : ${request.title.ifBlank { "-" }}",
                "Professionnel : ${request.craftsmanName.ifBlank { "-" }}",
                "Client : ${request.clientName.ifBlank { "-" }}",
                "Métier : ${request.craft}",
                "Ville / CP : ${request.city} (${request.postalCode})",
                "Adresse : ${request.address.ifBlank { "-" }}",
                "Créneau : ${request.preferredDate} · ${request.preferredTime}",
                "Urgence : ${request.urgency}",
                "Statut : ${request.status}",
                "Code de validation : ${request.completionCode.ifBlank { "En attente" }}"
            )
            isCa -> listOf(
                "Títol: ${request.title.ifBlank { "-" }}",
                "Professional: ${request.craftsmanName.ifBlank { "-" }}",
                "Client: ${request.clientName.ifBlank { "-" }}",
                "Ofici: ${request.craft}",
                "Ciutat / CP: ${request.city} (${request.postalCode})",
                "Adreça: ${request.address.ifBlank { "-" }}",
                "Preferència: ${request.preferredDate} · ${request.preferredTime}",
                "Urgència: ${request.urgency}",
                "Estat: ${request.status}",
                "Codi confirmació: ${request.completionCode.ifBlank { "Pendent" }}"
            )
            else -> listOf(
                "Título: ${request.title.ifBlank { "-" }}",
                "Profesional: ${request.craftsmanName.ifBlank { "-" }}",
                "Cliente: ${request.clientName.ifBlank { "-" }}",
                "Oficio: ${request.craft}",
                "Ciudad / CP: ${request.city} (${request.postalCode})",
                "Dirección: ${request.address.ifBlank { "-" }}",
                "Preferencia: ${request.preferredDate} · ${request.preferredTime}",
                "Urgencia: ${request.urgency}",
                "Estado: ${request.status}",
                "Código confirmación (efectivo/cierre): ${request.completionCode.ifBlank { "Pendiente" }}"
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

        // Totals box
        y += 28f
        val totals = computeQuoteTotals(request.estimatedPrice, vatPercent)
        val boxPaint = Paint().apply { color = Color.parseColor("#FAF6EE") }
        canvas.drawRect(42f, y, 553f, y + 92f, boxPaint)
        canvas.drawRect(42f, y, 48f, y + 92f, accentPaint)

        val baseLabel = when {
            isEn -> "Estimated subtotal"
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
            isEn -> "ESTIMATED TOTAL"
            isFr -> "TOTAL TTC ESTIMÉ"
            isCa -> "TOTAL ESTIMAT"
            else -> "TOTAL ESTIMADO"
        }
        canvas.drawText(String.format(Locale.ROOT, "$baseLabel: €%.2f", totals.netEur), 64f, y + 28f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$vatLabel (%d%%): €%.2f", totals.vatPercent, totals.vatEur), 64f, y + 50f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "$totalLabel: €%.2f", totals.totalEur), 64f, y + 76f, headingPaint)

        val footerNote = when {
            isEn -> "Informative document generated by OfiYa · Verify final amounts with the professional."
            isFr -> "Document informatif généré par OfiYa · Vérifiez les montants finaux avec le professionnel."
            isCa -> "Document informatiu generat per OfiYa · Verifiqueu els imports finals amb el professional."
            else -> "Documento informativo generado por OfiYa · Verifique importes finales con el profesional."
        }
        canvas.drawText(
            footerNote,
            42f,
            804f,
            Paint().apply { color = Color.GRAY; textSize = 9.5f; isAntiAlias = true }
        )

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
}
