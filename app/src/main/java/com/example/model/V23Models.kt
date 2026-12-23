package com.example.model

import androidx.annotation.Keep

@Keep
data class SavedSearch(
    val id: String = "",
    val userId: String = "",
    val query: String = "",
    val trade: String = "",
    val city: String = "",
    val maxPrice: Double = 0.0,
    val createdAt: String = ""
)

@Keep
data class MaintenanceReminder(
    val id: String = "",
    val userId: String = "",
    val title: String = "",
    val trade: String = "",
    val dueDate: String = "",
    val notes: String = "",
    val completed: Boolean = false
)

@Keep
data class ProJobDiaryEntry(
    val id: String = "",
    val proId: String = "",
    val requestId: String = "",
    val title: String = "",
    val notes: String = "",
    val hoursLogged: Double = 0.0,
    val materialCostEur: Double = 0.0,
    val createdAt: String = ""
)

@Keep
data class ProQuoteTemplate(
    val id: String = "",
    val proId: String = "",
    val title: String = "",
    val description: String = "",
    val basePriceEur: Double = 0.0,
    val vatPercent: Int = 21
)

@Keep
data class ReferralInfo(
    val id: String = "",
    val referrerId: String = "",
    val code: String = "",
    val referredEmail: String = "",
    val status: String = "pending",
    val rewardEur: Double = 3.0
)

@Keep
data class PromoCodeInfo(
    val id: String = "",
    val code: String = "",
    val discountLabel: String = "",
    val active: Boolean = true
)

@Keep
data class SeasonalCampaign(
    val id: String = "",
    val title: String = "",
    val description: String = "",
    val season: String = "",
    val active: Boolean = true
)

@Keep
data class SuccessStory(
    val id: String = "",
    val title: String = "",
    val city: String = "",
    val summary: String = "",
    val rating: Double = 5.0
)

@Keep
data class DisputeItem(
    val id: String = "",
    val requestId: String = "",
    val reason: String = "",
    val status: String = "open",
    val details: String = "",
    val createdAt: String = ""
)

@Keep
data class PrivacyRequestItem(
    val id: String = "",
    val userId: String = "",
    val requestType: String = "export",
    val details: String = "",
    val status: String = "pending",
    val createdAt: String = ""
)

@Keep
data class VerificationSubmission(
    val id: String = "",
    val userId: String = "",
    val documentType: String = "DNI",
    val documentNumber: String = "",
    val status: String = "pending",
    val submittedAt: String = ""
)

@Keep
data class PushCampaign(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val audience: String = "all",
    val status: String = "draft",
    val createdAt: String = ""
)

@Keep
data class PartnerInfo(
    val id: String = "",
    val name: String = "",
    val code: String = "",
    val country: String = "ES",
    val active: Boolean = true
)

@Keep
data class AdminAuditLog(
    val id: String = "",
    val actorId: String = "",
    val action: String = "",
    val targetTable: String = "",
    val details: String = "",
    val createdAt: String = ""
)
