package com.example.v5

import com.example.model.ServiceRequest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Generates RFC-4180 compliant CSV reports for craftsmen earnings and admin exports.
 */
object OfiYaCsvExporter {
    fun escapeCsvField(value: String): String {
        val needsQuoting = value.contains(',') || value.contains('"') || value.contains('\n') || value.contains('\r')
        return if (needsQuoting) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    fun exportRequestsToCsv(requests: List<ServiceRequest>): String {
        val dateFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.ROOT)
        val sb = StringBuilder()
        sb.appendLine("id,created_at,status,craft,city,postal_code,client_name,craftsman_name,urgency,estimated_eur,completion_code")
        requests.forEach { req ->
            val created = if (req.createdAtMillis > 0L) dateFmt.format(Date(req.createdAtMillis)) else ""
            val row = listOf(
                req.id,
                created,
                req.status,
                req.craft,
                req.city,
                req.postalCode,
                req.clientName,
                req.craftsmanName,
                req.urgency,
                String.format(Locale.ROOT, "%.2f", req.estimatedPrice),
                req.completionCode
            ).joinToString(",") { escapeCsvField(it) }
            sb.appendLine(row)
        }
        return sb.toString()
    }
}
