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

/**
 * Generates real branded OfiYa PDF quotes/summaries using Android PdfDocument API.
 */
object OfiYaPdfGenerator {

    fun generateRequestSummaryPdf(
        context: Context,
        request: ServiceRequest,
        vatPercent: Int = 21
    ): File {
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

        // Branded dark charcoal header
        canvas.drawRect(0f, 0f, 595f, 110f, headerBg)
        canvas.drawRect(0f, 106f, 595f, 112f, accentPaint)
        canvas.drawText("OfiYa", 42f, 58f, titlePaint)
        canvas.drawText("Resumen de servicio / Presupuesto", 42f, 80f, subtitlePaint)

        val dateStr = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.ROOT).format(Date())
        canvas.drawText("Fecha: $dateStr", 400f, 58f, subtitlePaint)
        canvas.drawText("Ref: ${request.id.take(12).ifBlank { "BORRADOR" }}", 400f, 80f, subtitlePaint)

        var y = 152f
        canvas.drawText("Detalles del servicio", 42f, y, headingPaint)
        y += 12f
        canvas.drawLine(42f, y, 553f, y, linePaint)
        y += 24f

        val lines = listOf(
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
        lines.forEach { text ->
            canvas.drawText(text, 42f, y, bodyPaint)
            y += 21f
        }

        y += 16f
        canvas.drawText("Descripción", 42f, y, headingPaint)
        y += 12f
        canvas.drawLine(42f, y, 553f, y, linePaint)
        y += 22f
        request.description.ifBlank { "Sin descripción adicional." }
            .chunked(78)
            .take(8)
            .forEach { chunk ->
                canvas.drawText(chunk, 42f, y, bodyPaint)
                y += 18f
            }

        // Totals box
        y += 28f
        val net = request.estimatedPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val vatAmount = net * (vatPercent.coerceIn(0, 100) / 100.0)
        val total = net + vatAmount
        val boxPaint = Paint().apply { color = Color.parseColor("#FAF6EE") }
        canvas.drawRect(42f, y, 553f, y + 92f, boxPaint)
        canvas.drawRect(42f, y, 48f, y + 92f, accentPaint)

        canvas.drawText(String.format(Locale.ROOT, "Base imponible estimada: €%.2f", net), 64f, y + 28f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "IVA (%d%%): €%.2f", vatPercent, vatAmount), 64f, y + 50f, bodyPaint)
        canvas.drawText(String.format(Locale.ROOT, "TOTAL ESTIMADO: €%.2f", total), 64f, y + 76f, headingPaint)

        canvas.drawText(
            "Documento informativo generado por OfiYa · Verifique importes finales con el profesional.",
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
