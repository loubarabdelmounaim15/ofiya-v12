package com.example.v5

import androidx.annotation.Keep
import com.example.model.Craftsman
import com.example.model.ModerationReport
import com.example.model.ServiceRequest
import com.example.model.SupportTicket
import com.example.model.UserAccount
import kotlin.math.roundToInt

@Keep
data class AdminAnalyticsSummary(
    val totalUsers: Int,
    val totalPros: Int,
    val verifiedPros: Int,
    val verifiedPercent: Int,
    val activePaidPros: Int,
    val trialPros: Int,
    val inactivePros: Int,
    val totalRequests: Int,
    val pendingRequests: Int,
    val activeRequests: Int,
    val completedRequests: Int,
    val completionRatePercent: Int,
    val estimatedCompletedRevenueEur: Double,
    val openTickets: Int,
    val openReports: Int,
    val openDisputes: Int
)

/**
 * Pure-JVM analytics summary builder for the Admin Panel.
 * Computes factual counts and estimated completed-job totals (no real payment processing).
 */
object AdminAnalyticsAggregator {

    fun compute(
        users: List<UserAccount>,
        craftsmen: List<Craftsman>,
        requests: List<ServiceRequest>,
        tickets: List<SupportTicket>,
        reports: List<ModerationReport>,
        openDisputesCount: Int = 0
    ): AdminAnalyticsSummary {
        val totalPros = craftsmen.size
        val verifiedPros = craftsmen.count { it.verified }
        val verifiedPct = if (totalPros > 0) ((verifiedPros * 100.0) / totalPros).roundToInt() else 0

        val activePaidPros = craftsmen.count {
            it.subscriptionStatus.equals("active", ignoreCase = true) && it.hasActiveSubscription
        }
        val trialPros = craftsmen.count {
            it.subscriptionStatus.equals("trial", ignoreCase = true) && it.isProAccessAllowed()
        }
        val inactivePros = (totalPros - activePaidPros - trialPros).coerceAtLeast(0)

        val totalRequests = requests.size
        val pendingRequests = requests.count { it.status == "pending" }
        val activeRequests = requests.count { it.status == "accepted" || it.status == "in_progress" }
        val completedRequests = requests.count { it.status == "completed" }
        val completionPct = if (totalRequests > 0) ((completedRequests * 100.0) / totalRequests).roundToInt() else 0

        val completedGmv = requests
            .filter { it.status == "completed" }
            .sumOf { r -> r.estimatedPrice.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0 }

        val openTickets = tickets.count { !it.status.equals("resolved", ignoreCase = true) }
        val openReports = reports.count { !it.status.equals("resolved", ignoreCase = true) }

        return AdminAnalyticsSummary(
            totalUsers = users.size,
            totalPros = totalPros,
            verifiedPros = verifiedPros,
            verifiedPercent = verifiedPct,
            activePaidPros = activePaidPros,
            trialPros = trialPros,
            inactivePros = inactivePros,
            totalRequests = totalRequests,
            pendingRequests = pendingRequests,
            activeRequests = activeRequests,
            completedRequests = completedRequests,
            completionRatePercent = completionPct,
            estimatedCompletedRevenueEur = (completedGmv * 100.0).roundToInt() / 100.0,
            openTickets = openTickets,
            openReports = openReports,
            openDisputes = openDisputesCount.coerceAtLeast(0)
        )
    }
}
