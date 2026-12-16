package com.example.data.provider

import com.example.data.ExecutionMode
import com.example.data.ServiceType
import com.example.data.TxStatus
import kotlinx.coroutines.delay
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap

data class ProviderExecutionRequest(
    val txId: String,
    val idempotencyKey: String,
    val serviceType: ServiceType,
    val operatorName: String,
    val circle: String?,
    val subscriberNumber: String,
    val amountPaise: Long,
)

data class ProviderExecutionResult(
    val status: TxStatus,
    val providerRef: String,
    val mode: ExecutionMode,
    val message: String,
)

interface RechargeProviderAdapter {
    val providerName: String
    val isSandbox: Boolean
    suspend fun submitRecharge(request: ProviderExecutionRequest): ProviderExecutionResult
    suspend fun reconcileStatus(txId: String, currentRef: String?): ProviderExecutionResult
}

/**
 * Prevents accidental duplicate submissions for the same subscriber + service + amount within a window.
 */
class DuplicateRequestGuard(private val windowMillis: Long = 45_000L) {
    private val recentFingerprints = ConcurrentHashMap<String, Long>()

    fun buildFingerprint(
        userId: String,
        serviceType: ServiceType,
        subscriberNumber: String,
        amountPaise: Long,
    ): String = "$userId|${serviceType.name}|${subscriberNumber.trim()}|$amountPaise"

    fun checkAndRegister(fingerprint: String, nowMillis: Long = System.currentTimeMillis()): Boolean {
        recentFingerprints.entries.removeIf { nowMillis - it.value > windowMillis }
        val previous = recentFingerprints.putIfAbsent(fingerprint, nowMillis)
        return if (previous == null || nowMillis - previous > windowMillis) {
            recentFingerprints[fingerprint] = nowMillis
            true
        } else {
            false
        }
    }

    fun release(fingerprint: String) {
        recentFingerprints.remove(fingerprint)
    }

    fun newIdempotencyKey(): String = "rch_${UUID.randomUUID().toString().replace("-", "").take(20)}"
}

/**
 * Clearly labelled Demo Sandbox Provider Adapter used when live MPay4U / Razorpay credentials
 * are not connected. Never claims real carrier recharge or real financial settlement.
 *
 * Deterministic test triggers:
 * - Subscriber ending with "000" -> simulates FAILED response
 * - Subscriber ending with "999" -> stays PENDING until status reconciliation
 * - All others -> settles to simulated SUCCESS
 */
class DemoSandboxProviderAdapter(
    override val providerName: String = "MPay4U (Demo Sandbox)",
) : RechargeProviderAdapter {
    override val isSandbox: Boolean = true

    override suspend fun submitRecharge(request: ProviderExecutionRequest): ProviderExecutionResult {
        delay(650)
        val subscriber = request.subscriberNumber.trim()
        val ref = "DEMO-${request.idempotencyKey.takeLast(8).uppercase()}"
        return when {
            subscriber.endsWith("000") -> ProviderExecutionResult(
                status = TxStatus.FAILED,
                providerRef = ref,
                mode = ExecutionMode.DEMO_SANDBOX,
                message = "DEMO MODE: Simulated operator rejection for test suffix 000.",
            )
            subscriber.endsWith("999") -> ProviderExecutionResult(
                status = TxStatus.PENDING,
                providerRef = ref,
                mode = ExecutionMode.DEMO_SANDBOX,
                message = "DEMO MODE: Simulated pending confirmation. Tap Check Status to reconcile.",
            )
            else -> ProviderExecutionResult(
                status = TxStatus.SUCCESS,
                providerRef = ref,
                mode = ExecutionMode.DEMO_SANDBOX,
                message = "DEMO MODE: Simulated ${request.operatorName} order completed (no real recharge).",
            )
        }
    }

    override suspend fun reconcileStatus(txId: String, currentRef: String?): ProviderExecutionResult {
        delay(450)
        val ref = currentRef?.takeIf { it.isNotBlank() } ?: "DEMO-${txId.takeLast(8).uppercase()}"
        return ProviderExecutionResult(
            status = TxStatus.SUCCESS,
            providerRef = ref,
            mode = ExecutionMode.DEMO_SANDBOX,
            message = "DEMO MODE: Simulated status check resolved to SUCCESS.",
        )
    }
}

// Retrofit contract matching /backend/src/server.ts for Live Backend integration
data class BackendRechargeRequestDto(
    val serviceType: String,
    val operatorCode: String,
    val circleCode: String?,
    val subscriberNumber: String,
    val planTitle: String?,
    val amountPaise: Long,
    val paymentMethod: String,
    val idempotencyKey: String,
)

data class BackendRechargeResponseDto(
    val transactionId: String,
    val status: String,
    val mode: String,
    val providerRef: String?,
    val message: String?,
)

interface RechargeBackendApi {
    @POST("api/v1/recharges")
    suspend fun executeRecharge(
        @Header("Authorization") bearerToken: String,
        @Body body: BackendRechargeRequestDto,
    ): BackendRechargeResponseDto
}
