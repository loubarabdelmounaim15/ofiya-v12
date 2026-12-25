package com.example.model

import androidx.annotation.Keep

@Keep
data class UserAccount(
    val id: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "client", // Authoritative server-side value from Supabase profiles: "client", "craftsman", "admin"
    val photoUrl: String = "",
    val phoneNumber: String = "",
    val city: String = "Madrid",
    val postalCode: String = "28001",
    val fcmToken: String = "",
    val notificationsEnabled: Boolean = true,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class Craftsman(
    val id: String = "",
    val userId: String = "",
    val name: String = "",
    val craft: String = "plumber",
    val bio: String = "",
    val city: String = "Madrid",
    val province: String = "Madrid",
    val postalCode: String = "28001",
    val address: String = "",
    val latitude: Double = 40.4168,
    val longitude: Double = -3.7038,
    val rating: Double = 5.0,
    val reviewCount: Int = 0,
    val pricePerHour: Double = 35.0,
    val verified: Boolean = false,
    val availability: String = "available", // "available", "busy", "vacation"
    val yearsExperience: Int = 1,
    val phone: String = "",
    val portfolioImages: List<String> = emptyList(),
    val serviceRadiusKm: Double = 35.0,
    val hasActiveSubscription: Boolean = true,
    val subscriptionStatus: String = "trial", // "trial", "active", "cancelled", "expired"
    val trialStartedAtMillis: Long = 0L,
    val trialEndsAtMillis: Long = 0L,
    val trialUsed: Boolean = true,
    val trialDaysRemaining: Int = 14,
    val iban: String = "", // Intentionally empty by default (placeholder only)
    val weeklySchedule: String = "morning,afternoon",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    fun isProAccessAllowed(nowMillis: Long = System.currentTimeMillis()): Boolean {
        return when (subscriptionStatus) {
            "active", "paid" -> hasActiveSubscription
            "trial" -> {
                if (!hasActiveSubscription) return false
                if (trialEndsAtMillis > 0L) nowMillis <= trialEndsAtMillis else trialDaysRemaining > 0
            }
            else -> false // "cancelled" or "expired" blocks pro actions
        }
    }
}

@Keep
data class ServiceRequest(
    val id: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val clientPhone: String = "",
    val craftsmanId: String = "",
    val craftsmanName: String = "",
    val craft: String = "plumber",
    val title: String = "",
    val description: String = "",
    val photoUris: List<String> = emptyList(),
    val city: String = "Madrid",
    val postalCode: String = "28001",
    val address: String = "",
    val preferredDate: String = "",
    val preferredTime: String = "",
    val urgency: String = "normal", // "normal", "urgent", "emergency"
    val status: String = "pending", // "pending", "accepted", "in_progress", "completed", "cancelled"
    val completionCode: String = "", // 4-digit code given to client to confirm completion
    val estimatedPrice: Double = 70.0,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class Review(
    val id: String = "",
    val requestId: String = "",
    val craftsmanId: String = "",
    val clientId: String = "",
    val clientName: String = "",
    val rating: Int = 5,
    val comment: String = "",
    val craft: String = "",
    val photoUrl: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

enum class MessageSendStatus {
    SENT,
    SENDING,
    FAILED
}

@Keep
data class ChatMessage(
    val id: String = "",
    val requestId: String = "",
    val senderId: String = "",
    val receiverId: String = "",
    val senderName: String = "",
    val text: String = "",
    val timestampMillis: Long = System.currentTimeMillis(),
    val isRead: Boolean = false,
    val sendStatus: MessageSendStatus = MessageSendStatus.SENT,
    val attachmentUrl: String = "",
    val attachmentName: String = ""
)

@Keep
data class ChatConversation(
    val requestId: String,
    val peerId: String,
    val peerName: String,
    val peerPhone: String = "",
    val craft: String = "plumber",
    val lastMessage: String = "",
    val lastTimestampMillis: Long = 0L,
    val unreadCount: Int = 0,
    val requestTitle: String = "",
    val requestStatus: String = ""
)

@Keep
data class SupportTicketReply(
    val id: String = "",
    val authorName: String = "",
    val authorRole: String = "user", // "user" or "admin"
    val body: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class SupportTicket(
    val id: String = "",
    val userId: String = "",
    val userName: String = "",
    val userEmail: String = "",
    val subject: String = "",
    val category: String = "technical",
    val message: String = "",
    val status: String = "open", // "open", "in_review", "resolved"
    val photoUrl: String = "",
    val replies: List<SupportTicketReply> = emptyList(),
    val pendingSync: Boolean = false,
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class ModerationReport(
    val id: String = "",
    val reporterName: String = "",
    val targetName: String = "",
    val reason: String = "",
    val details: String = "",
    val status: String = "open", // "open", "resolved"
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
data class AppVersionInfo(
    val versionCode: Int,
    val versionName: String,
    val downloadUrl: String,
    val releaseNotesEs: String,
    val releaseNotesCa: String,
    val releaseNotesEn: String,
    val isMandatory: Boolean,
    val releaseNotesFr: String = "",
    val apkSha256: String = "",
    val apkSizeBytes: Long = 0L
)

@Keep
data class ErrorReportEntry(
    val id: String = "",
    val fingerprint: String = "",
    val kind: String = "",
    val errorCode: String = "",
    val exceptionType: String = "",
    val message: String = "",
    val screen: String = "",
    val device: String = "",
    val appVersion: String = "",
    val versionCode: Int = 0,
    val status: String = "new",
    val createdAt: String = ""
)

data class SpanishCityInfo(
    val name: String,
    val province: String,
    val postalCodePrefix: String,
    val latitude: Double,
    val longitude: Double
)
