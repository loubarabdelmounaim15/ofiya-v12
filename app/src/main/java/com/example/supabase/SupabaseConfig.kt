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
 * - reports
 * - device_tokens
 * - saved_searches
 * - maintenance_reminders
 * - success_stories
 * - privacy_requests
 * - pro_job_diary
 * - pro_quote_templates
 * - referrals
 * - promo_codes
 * - seasonal_campaigns
 * - verification_submissions
 * - disputes
 * - push_campaigns
 * - partners
 * - professionals (writable extension table)
 * - job_requests (writable backing table for service_requests view)
 * - app_error_reports (anonymous + authenticated insert, admin read/update)
 *
 * IMPORTANT: Configure SUPABASE_ANON_KEY via .env or the AI Studio Secrets panel.
 * Do NOT commit or hardcode real production keys in source files.
 */
object SupabaseConfig {
    const val PROJECT_REF = "knmbcwufwrbholirzlxa"
    const val SUPABASE_URL = "https://knmbcwufwrbholirzlxa.supabase.co"
    const val ANON_KEY_PLACEHOLDER = "YOUR_SUPABASE_ANON_KEY"
    const val DEFAULT_PUBLISHABLE_KEY = "sb_publishable_sdDPzUr17IYQOle_soJJ6g_5Wg3W1xp"
    const val GOOGLE_WEB_CLIENT_ID_DEFAULT = "737874273671-vpdeg9b64js2hhnik56bb2qpb0d8ilnt.apps.googleusercontent.com"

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
        return GOOGLE_WEB_CLIENT_ID_DEFAULT
    }

    val isConfigured: Boolean
        get() = SUPABASE_ANON_KEY.isNotBlank()

    object Tables {
        const val PROFILES = "profiles"
        const val CRAFTSMEN = "craftsmen" // Read-only safe catalog view (professionals JOIN profiles)
        const val PROFESSIONALS = "professionals" // Writable extension table keyed by id
        const val SERVICE_REQUESTS = "service_requests" // security_invoker view over job_requests
        const val JOB_REQUESTS = "job_requests"
        const val MESSAGES = "messages"
        const val REVIEWS = "reviews"
        const val NOTIFICATIONS = "notifications"
        const val SUBSCRIPTIONS = "subscriptions"
        const val SUPPORT_TICKETS = "support_tickets"
        const val FAVOURITES = "favourites"
        const val APP_VERSIONS = "app_versions"
        const val APP_ERROR_REPORTS = "app_error_reports"
        const val REPORTS = "reports"
        const val DEVICE_TOKENS = "device_tokens"
        const val SAVED_SEARCHES = "saved_searches"
        const val MAINTENANCE_REMINDERS = "maintenance_reminders"
        const val SUCCESS_STORIES = "success_stories"
        const val PRIVACY_REQUESTS = "privacy_requests"
        const val PRO_JOB_DIARY = "pro_job_diary"
        const val PRO_QUOTE_TEMPLATES = "pro_quote_templates"
        const val REFERRALS = "referrals"
        const val PROMO_CODES = "promo_codes"
        const val SEASONAL_CAMPAIGNS = "seasonal_campaigns"
        const val VERIFICATION_SUBMISSIONS = "verification_submissions"
        const val DISPUTES = "disputes"
        const val PUSH_CAMPAIGNS = "push_campaigns"
        const val PARTNERS = "partners"
        const val ADMIN_AUDIT_LOGS = "admin_audit_logs"
        const val PUBLIC_CATALOG = "public_catalog" // Canonical anon-safe catalog view
        const val SUPPORT_TICKET_MESSAGES = "support_ticket_messages"
        const val SUPPORT_TICKET_ATTACHMENTS = "support_ticket_attachments"
        const val RATE_LIMIT_EVENTS = "rate_limit_events"
        const val ADMIN_DUPLICATE_ACCOUNTS = "admin_duplicate_accounts"
        const val PAYMENT_REQUESTS = "payment_requests"
        const val INVOICES = "invoices"
        const val BLOCKED_USERS = "blocked_users"
        const val USER_REPORTS = "user_reports"
        const val APP_CONFIG = "app_config"
        const val PUBLIC_APP_CONFIG = "public_app_config"
        const val APP_ADMIN_CONFIG = "app_admin_config"
    }

    object Buckets {
        const val PORTFOLIO = "portfolio" // public
        const val JOB_PHOTOS = "job-photos" // private
        const val CHAT_PHOTOS = "chat-photos" // private
        const val BOOKING_PHOTOS = "booking-photos" // private
        const val VERIFICATION_DOCS = "verification-docs" // private
        const val DIARY_PHOTOS = "diary-photos" // private
    }
}
