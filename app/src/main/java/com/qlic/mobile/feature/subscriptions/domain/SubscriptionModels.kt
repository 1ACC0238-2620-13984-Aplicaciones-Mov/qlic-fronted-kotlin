package com.qlic.mobile.feature.subscriptions.domain

import java.math.BigDecimal
import java.time.LocalDateTime

enum class Plan {
    Trial,
    HomeBasic,
    HomePro,
    PymeBusiness,
    PymeEnterprise,
    Unknown,
    ;

    companion object {
        val purchasable: List<Plan> = listOf(HomeBasic, HomePro, PymeBusiness, PymeEnterprise)
    }
}

data class PlanOption(
    val plan: Plan,
    val monthlyPrice: BigDecimal,
    val currency: String,
    val billingPeriodDays: Long,
    val maxWaterPoints: Int,
    val maxAuthorizedUsers: Int,
    val technicalVisitsIncluded: Boolean,
    val purchasable: Boolean,
)

enum class SubscriptionStatus {
    TrialActive,
    TrialExpired,
    Active,
    CancelledPendingExpiration,
    PaymentRejected,
    Unknown,
}

enum class PaymentStatus { Confirmed, Rejected, Unknown }

data class Subscription(
    val id: String,
    val accountId: String,
    val currentPlan: Plan,
    val nextBillingPlan: Plan?,
    val status: SubscriptionStatus,
    val trialUsed: Boolean,
    val paidFeaturesEnabled: Boolean,
    val maxWaterPointsAllowed: Int,
    val startedAt: LocalDateTime?,
    val currentPeriodEndsAt: LocalDateTime?,
    val autoRenew: Boolean,
)

data class PaymentRecord(
    val id: String,
    val subscriptionId: String?,
    val planAssociated: Plan,
    val amountSoles: BigDecimal,
    val status: PaymentStatus,
    val paymentMethod: String,
    val rejectionReason: String?,
    val paidAt: LocalDateTime?,
)

data class PurchaseResult(
    val message: String,
    val subscription: Subscription?,
    val payment: PaymentRecord,
)
