package com.example.v5

import android.content.Context
import com.example.model.ServiceRequest
import com.example.model.UserAccount
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Pure-JVM RGPD personal data bundle generator (JSON & CSV) + FileProvider writer.
 */
object OfiYaPrivacyExporter {

    fun buildUserDataJson(
        user: UserAccount?,
        requests: List<ServiceRequest>,
        favouriteIds: Set<String>
    ): String {
        val root = JSONObject()
        root.put("export_schema", "ofiya_rgpd_v1")
        root.put("exported_at_epoch_ms", System.currentTimeMillis())

        val userObj = JSONObject().apply {
            put("id", user?.id.orEmpty())
            put("display_name", user?.displayName.orEmpty())
            put("email", user?.email.orEmpty())
            put("role", user?.role.orEmpty())
            put("phone_number", user?.phoneNumber.orEmpty())
            put("city", user?.city.orEmpty())
            put("postal_code", user?.postalCode.orEmpty())
            put("notifications_enabled", user?.notificationsEnabled ?: true)
        }
        root.put("profile", userObj)
        root.put("favourite_craftsman_ids", JSONArray(favouriteIds.toList().sorted()))

        val reqArr = JSONArray()
        requests.forEach { r ->
            reqArr.put(
                JSONObject().apply {
                    put("id", r.id)
                    put("title", r.title)
                    put("description", r.description)
                    put("craft", r.craft)
                    put("city", r.city)
                    put("postal_code", r.postalCode)
                    put("preferred_date", r.preferredDate)
                    put("preferred_time", r.preferredTime)
                    put("status", r.status)
                    put("estimated_price_eur", r.estimatedPrice)
                }
            )
        }
        root.put("service_requests", reqArr)
        return root.toString(2)
    }

    fun buildUserDataCsv(
        user: UserAccount?,
        requests: List<ServiceRequest>,
        favouriteIds: Set<String>
    ): String {
        val sb = StringBuilder()
        sb.appendLine("section,field_or_id,value_or_title,city,postal_code,status,amount_eur")
        sb.appendLine(
            listOf(
                "profile",
                csvCell(user?.id.orEmpty()),
                csvCell("${user?.displayName.orEmpty()} <${user?.email.orEmpty()}> (${user?.role.orEmpty()})"),
                csvCell(user?.city.orEmpty()),
                csvCell(user?.postalCode.orEmpty()),
                csvCell(if (user?.notificationsEnabled == true) "notifications_on" else "notifications_off"),
                "0.00"
            ).joinToString(",")
        )
        favouriteIds.sorted().forEach { favId ->
            sb.appendLine(
                listOf("favourite", csvCell(favId), csvCell("saved_pro"), "", "", "active", "0.00")
                    .joinToString(",")
            )
        }
        requests.forEach { r ->
            sb.appendLine(
                listOf(
                    "service_request",
                    csvCell(r.id),
                    csvCell(r.title),
                    csvCell(r.city),
                    csvCell(r.postalCode),
                    csvCell(r.status),
                    String.format(java.util.Locale.ROOT, "%.2f", r.estimatedPrice)
                ).joinToString(",")
            )
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val cleaned = raw.replace("\r", " ").replace("\n", " ")
        val neutralised = if (cleaned.isNotEmpty() && cleaned[0] in charArrayOf('=', '+', '-', '@')) {
            "'$cleaned"
        } else {
            cleaned
        }
        return "\"${neutralised.replace("\"", "\"\"")}\""
    }

    fun writePrivacyExportFile(context: Context, content: String, extension: String): File {
        val dir = File(context.cacheDir, "reports").apply { mkdirs() }
        val ext = if (extension.lowercase() == "csv") "csv" else "json"
        val file = File(dir, "ofiya_rgpd_export_${System.currentTimeMillis()}.$ext")
        file.writeText(content, Charsets.UTF_8)
        return file
    }
}
