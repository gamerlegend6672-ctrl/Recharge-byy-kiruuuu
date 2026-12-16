package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class ServiceType(val label: String, val shortLabel: String) {
    MOBILE_PREPAID("Mobile Prepaid", "Prepaid"),
    MOBILE_POSTPAID("Mobile Postpaid", "Postpaid"),
    DTH("DTH Recharge", "DTH"),
    DATA_CARD("Data Card", "Data Card"),
    ELECTRICITY("Electricity Bill", "Electricity"),
    GAS("Piped Gas Bill", "Gas"),
    BROADBAND("Broadband Bill", "Broadband"),
}

enum class PaymentMethod(val label: String) {
    WALLET("Recharge Hub Wallet"),
    RAZORPAY_UPI("Razorpay UPI"),
    RAZORPAY_CARD("Razorpay Card"),
    RAZORPAY_NETBANKING("Razorpay NetBanking"),
}

enum class TxStatus(val label: String) {
    INITIATED("Initiated"),
    PENDING("Pending"),
    SUCCESS("Success"),
    FAILED("Failed"),
    REVERSED("Reversed"),
}

enum class ExecutionMode(val label: String) {
    DEMO_SANDBOX("DEMO SANDBOX"),
    LIVE_VERIFIED("LIVE VERIFIED"),
}

enum class LedgerEntryType(val label: String) {
    CREDIT_ADD_MONEY("Wallet Top-Up"),
    DEBIT_RECHARGE("Recharge Debit"),
    CREDIT_REFUND("Refund Credit"),
    ADMIN_ADJUSTMENT("Admin Adjustment"),
}

enum class NotificationCategory {
    RECHARGE,
    WALLET,
    OFFER,
    SECURITY,
    SUPPORT,
}

enum class RefundStatus {
    REQUESTED,
    APPROVED,
    PROCESSED,
    REJECTED,
}

enum class TicketStatus {
    OPEN,
    IN_PROGRESS,
    RESOLVED,
    CLOSED,
}

inline fun <reified T : Enum<T>> safeEnum(raw: String?, default: T): T {
    if (raw.isNullOrBlank()) return default
    return enumValues<T>().firstOrNull { it.name.equals(raw, ignoreCase = true) } ?: default
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phoneNumber: String? = null,
    val walletBalancePaise: Long = 0L,
    val phoneVerified: Boolean = false,
    val kycVerified: Boolean = false,
    val preferredCircle: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("userId", userId)
        put("displayName", displayName)
        put("email", email)
        put("phoneNumber", phoneNumber?.takeIf { it.isNotBlank() })
        put("walletBalancePaise", walletBalancePaise)
        put("phoneVerified", phoneVerified)
        put("kycVerified", kycVerified)
        put("preferredCircle", preferredCircle?.takeIf { it.isNotBlank() })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class RechargeOrder(
    @DocumentId val id: String = "",
    val userId: String = "",
    val serviceType: String = ServiceType.MOBILE_PREPAID.name,
    val operatorName: String = "",
    val circle: String? = null,
    val subscriberNumber: String = "",
    val planTitle: String? = null,
    val amountPaise: Long = 0L,
    val discountPaise: Long = 0L,
    val payablePaise: Long = 0L,
    val couponCode: String? = null,
    val paymentMethod: String = PaymentMethod.WALLET.name,
    val paymentRef: String? = null,
    val providerRef: String? = null,
    val idempotencyKey: String = "",
    val status: String = TxStatus.INITIATED.name,
    val mode: String = ExecutionMode.DEMO_SANDBOX.name,
    val statusMessage: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val serviceTypeEnum: ServiceType get() = safeEnum(serviceType, ServiceType.MOBILE_PREPAID)
    val paymentMethodEnum: PaymentMethod get() = safeEnum(paymentMethod, PaymentMethod.WALLET)
    val statusEnum: TxStatus get() = safeEnum(status, TxStatus.INITIATED)
    val modeEnum: ExecutionMode get() = safeEnum(mode, ExecutionMode.DEMO_SANDBOX)

    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("userId", userId)
        put("serviceType", serviceType)
        put("operatorName", operatorName)
        put("circle", circle?.takeIf { it.isNotBlank() })
        put("subscriberNumber", subscriberNumber)
        put("planTitle", planTitle?.takeIf { it.isNotBlank() })
        put("amountPaise", amountPaise)
        put("discountPaise", discountPaise)
        put("payablePaise", payablePaise)
        put("couponCode", couponCode?.takeIf { it.isNotBlank() })
        put("paymentMethod", paymentMethod)
        put("paymentRef", paymentRef?.takeIf { it.isNotBlank() })
        put("providerRef", providerRef?.takeIf { it.isNotBlank() })
        put("idempotencyKey", idempotencyKey)
        put("status", status)
        put("mode", mode)
        put("statusMessage", statusMessage?.takeIf { it.isNotBlank() })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class WalletLedgerEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val entryType: String = LedgerEntryType.CREDIT_ADD_MONEY.name,
    val amountPaise: Long = 0L,
    val balanceAfterPaise: Long = 0L,
    val paymentMethod: String? = null,
    val referenceId: String = "",
    val description: String = "",
    val mode: String = ExecutionMode.DEMO_SANDBOX.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    val entryTypeEnum: LedgerEntryType get() = safeEnum(entryType, LedgerEntryType.CREDIT_ADD_MONEY)

    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("userId", userId)
        put("entryType", entryType)
        put("amountPaise", amountPaise)
        put("balanceAfterPaise", balanceAfterPaise)
        put("paymentMethod", paymentMethod?.takeIf { it.isNotBlank() })
        put("referenceId", referenceId)
        put("description", description)
        put("mode", mode)
        put("createdAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class CouponOffer(
    @DocumentId val id: String = "",
    val code: String = "",
    val title: String = "",
    val description: String = "",
    val discountPaise: Long = 0L,
    val minOrderPaise: Long = 0L,
    val serviceScope: String = "ALL",
    val active: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "code" to code.uppercase().trim(),
        "title" to title.trim(),
        "description" to description.trim(),
        "discountPaise" to discountPaise,
        "minOrderPaise" to minOrderPaise,
        "serviceScope" to serviceScope,
        "active" to active,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class AppNotification(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val body: String = "",
    val category: String = NotificationCategory.RECHARGE.name,
    val read: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val categoryEnum: NotificationCategory get() = safeEnum(category, NotificationCategory.RECHARGE)

    fun toCreateMap(): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title.take(100),
        "body" to body.take(300),
        "category" to category,
        "read" to read,
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp(),
    )
}

@Keep
@IgnoreExtraProperties
data class RefundRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val rechargeId: String = "",
    val amountPaise: Long = 0L,
    val reason: String = "",
    val status: String = RefundStatus.REQUESTED.name,
    val adminNote: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: RefundStatus get() = safeEnum(status, RefundStatus.REQUESTED)

    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("userId", userId)
        put("rechargeId", rechargeId)
        put("amountPaise", amountPaise)
        put("reason", reason.take(300))
        put("status", status)
        put("adminNote", adminNote?.takeIf { it.isNotBlank() })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class SupportTicket(
    @DocumentId val id: String = "",
    val userId: String = "",
    val subject: String = "",
    val message: String = "",
    val relatedTxId: String? = null,
    val status: String = TicketStatus.OPEN.name,
    val adminReply: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    val statusEnum: TicketStatus get() = safeEnum(status, TicketStatus.OPEN)

    fun toCreateMap(): Map<String, Any> = buildMap<String, Any?> {
        put("userId", userId)
        put("subject", subject.take(120))
        put("message", message.take(1000))
        put("relatedTxId", relatedTxId?.takeIf { it.isNotBlank() })
        put("status", status)
        put("adminReply", adminReply?.takeIf { it.isNotBlank() })
        put("createdAt", FieldValue.serverTimestamp())
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AdminConfig(
    @DocumentId val id: String = "",
    val providerName: String = "MPay4U Adapter",
    val sandboxMode: Boolean = true,
    val backendBaseUrl: String? = null,
    val jioCommissionBps: Long = 250L,
    val airtelCommissionBps: Long = 220L,
    val viCommissionBps: Long = 280L,
    val bsnlCommissionBps: Long = 350L,
    val utilityFeePaise: Long = 0L,
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toSaveMap(): Map<String, Any> = buildMap<String, Any?> {
        put("providerName", providerName.take(60))
        put("sandboxMode", sandboxMode)
        put("backendBaseUrl", backendBaseUrl?.takeIf { it.isNotBlank() })
        put("jioCommissionBps", jioCommissionBps)
        put("airtelCommissionBps", airtelCommissionBps)
        put("viCommissionBps", viCommissionBps)
        put("bsnlCommissionBps", bsnlCommissionBps)
        put("utilityFeePaise", utilityFeePaise)
        put("updatedBy", updatedBy)
        put("updatedAt", FieldValue.serverTimestamp())
    }.filterValues { it != null }.mapValues { it.value!! }
}

@Keep
@IgnoreExtraProperties
data class AuditLog(
    @DocumentId val id: String = "",
    val actorUid: String = "",
    val actorEmail: String = "",
    val action: String = "",
    val targetCollection: String = "",
    val targetId: String = "",
    val details: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
) {
    fun toCreateMap(): Map<String, Any> = mapOf(
        "actorUid" to actorUid,
        "actorEmail" to actorEmail,
        "action" to action.take(80),
        "targetCollection" to targetCollection.take(80),
        "targetId" to targetId.take(128),
        "details" to details.take(500),
        "createdAt" to FieldValue.serverTimestamp(),
    )
}
