package com.example.supabase

import com.example.BuildConfig

/**
 * Supabase Backend Configuration for OfiYa Spain
 *
 * Project Ref: knmbcwufwrbholirzlxa
 * Supabase URL: https://knmbcwufwrbholirzlxa.supabase.co
 *
 * PostgreSQL + RLS tables:
 * - profiles
 * - craftsmen
 * - service_requests
 * - messages
 * - reviews
 * - notifications
 * - subscriptions
 * - support_tickets
 * - favourites
 * - app_versions
 *
 * IMPORTANT: Configure SUPABASE_ANON_KEY via .env or the AI Studio Secrets panel.
 * Do NOT commit or hardcode real production keys in source files.
 */
object SupabaseConfig {
    const val PROJECT_REF = "knmbcwufwrbholirzlxa"
    const val SUPABASE_URL = "https://knmbcwufwrbholirzlxa.supabase.co"
    const val ANON_KEY_PLACEHOLDER = "YOUR_SUPABASE_ANON_KEY"
    const val DEFAULT_PUBLISHABLE_KEY = "sb_publishable_sdDPzUr17IYQOle_soJJ6g_5Wg3W1xp"

    val SUPABASE_ANON_KEY: String
        get() = resolveAnonKey(BuildConfig.SUPABASE_ANON_KEY)

    fun resolveAnonKey(injectedValue: String?): String {
        val injected = injectedValue?.trim().orEmpty()
        return if (
            injected.isBlank() ||
            injected.equals(ANON_KEY_PLACEHOLDER, ignoreCase = true) ||
            injected.startsWith("your_", ignoreCase = true)
        ) {
            DEFAULT_PUBLISHABLE_KEY
        } else {
            injected
        }
    }

    fun resolveGoogleWebClientId(context: android.content.Context): String {
        val fromSecret = runCatching { BuildConfig.GOOGLE_WEB_CLIENT_ID.trim() }.getOrDefault("")
        if (fromSecret.isNotBlank() && !fromSecret.startsWith("YOUR_", ignoreCase = true)) {
            return fromSecret
        }
        return try {
            val resId = context.resources.getIdentifier(
                "default_web_client_id",
                "string",
                context.packageName
            )
            if (resId != 0) context.getString(resId).trim() else ""
        } catch (_: Exception) {
            ""
        }
    }

    val isConfigured: Boolean
        get() = SUPABASE_ANON_KEY.isNotBlank()

    object Tables {
        // Active live tables currently queried against project knmbcwufwrbholirzlxa
        const val PROFILES = "profiles"
        const val CRAFTSMEN = "craftsmen"
        const val SERVICE_REQUESTS = "service_requests"
        const val MESSAGES = "messages"
        const val REVIEWS = "reviews"
        const val NOTIFICATIONS = "notifications"
        const val SUBSCRIPTIONS = "subscriptions"
        const val SUPPORT_TICKETS = "support_tickets"
        const val FAVOURITES = "favourites"
        const val APP_VERSIONS = "app_versions"

        // Reference V5.1.0 schema constants (for migration alignment)
        const val ADMIN_AUDIT_LOGS = "admin_audit_logs"
        const val APP_UPDATES = "app_updates"
        const val BLOCKED_USERS = "blocked_users"
        const val DEVICE_TOKENS = "device_tokens"
        const val DISPUTES = "disputes"
        const val JOB_REQUESTS = "job_requests"
        const val MAINTENANCE_REMINDERS = "maintenance_reminders"
        const val PARTNER_ATTRIBUTIONS = "partner_attributions"
        const val PARTNERS = "partners"
        const val PAYMENT_SETTINGS = "payment_settings"
        const val PRIVACY_REQUESTS = "privacy_requests"
        const val PRO_JOB_DIARY = "pro_job_diary"
        const val PRO_QUOTE_TEMPLATES = "pro_quote_templates"
        const val PROFESSIONAL_PORTFOLIO = "professional_portfolio"
        const val PROFESSIONAL_TRADES = "professional_trades"
        const val PROFESSIONALS = "professionals"
        const val PROMO_CODES = "promo_codes"
        const val PROMO_REDEMPTIONS = "promo_redemptions"
        const val PUSH_CAMPAIGNS = "push_campaigns"
        const val QUOTES = "quotes"
        const val REFERRALS = "referrals"
        const val REPORTS = "reports"
        const val SAVED_SEARCHES = "saved_searches"
        const val SEASONAL_CAMPAIGNS = "seasonal_campaigns"
        const val SUCCESS_STORIES = "success_stories"
        const val TRADES = "trades"
        const val VERIFICATION_SUBMISSIONS = "verification_submissions"
    }
}
