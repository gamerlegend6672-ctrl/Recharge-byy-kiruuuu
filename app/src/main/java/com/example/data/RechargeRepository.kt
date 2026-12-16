package com.example.data

import android.content.Context
import com.example.R
import com.example.data.provider.DemoSandboxProviderAdapter
import com.example.data.provider.DuplicateRequestGuard
import com.example.data.provider.ProviderExecutionRequest
import com.example.data.provider.RechargeProviderAdapter
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class RechargeRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
    private val providerAdapter: RechargeProviderAdapter = DemoSandboxProviderAdapter(),
    val duplicateGuard: DuplicateRequestGuard = DuplicateRequestGuard(),
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    companion object {
        const val BOOTSTRAP_ADMIN_EMAIL = "chakub93@gmail.com"
    }

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Recharge Hub.")
    }

    fun isCurrentUserBootstrapAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.isEmailVerified && user.email.equals(BOOTSTRAP_ADMIN_EMAIL, ignoreCase = true)
    }

    suspend fun checkIsAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        if (isCurrentUserBootstrapAdmin()) return true
        return try {
            val snap = db.collection("admins").document(user.uid).get().await()
            snap.exists()
        } catch (_: Exception) {
            false
        }
    }

    suspend fun ensureUserProfile(userId: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Session user mismatch" }
            val docRef = db.collection("users").document(userId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeName = displayName.trim().ifBlank { "Recharge Hub User" }.take(80)
                val safeEmail = email.trim().ifBlank { "user@rechargehub.app" }.take(160)
                val profile = UserProfile(
                    userId = userId,
                    displayName = safeName,
                    email = safeEmail,
                    walletBalancePaise = 0L,
                    phoneVerified = false,
                    kycVerified = false,
                    preferredCircle = "Delhi NCR",
                )
                docRef.set(profile.toCreateMap()).await()
                addNotificationInternal(
                    userId = userId,
                    title = "Welcome to Recharge Hub",
                    body = "Your account is active in Demo Sandbox Mode. Add demo wallet funds to test recharges.",
                    category = NotificationCategory.SECURITY,
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user profile read blocked" }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { it.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, userId)
                    throw error
                }
        )
    }

    fun observeUserRecharges(userId: String): Flow<List<RechargeOrder>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user query blocked" }
        val path = "recharges"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RechargeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeWalletLedger(userId: String): Flow<List<WalletLedgerEntry>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user ledger query blocked" }
        val path = "wallet_ledger"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(WalletLedgerEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeCoupons(): Flow<List<CouponOffer>> = flow {
        val uid = requireUserId()
        val path = "coupons"
        emitAll(
            db.collection(path)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CouponOffer::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeNotifications(userId: String): Flow<List<AppNotification>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user notifications query blocked" }
        val path = "users/$userId/notifications"
        emitAll(
            db.collection("users").document(userId).collection("notifications")
                .snapshots()
                .map { snap ->
                    snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserRefunds(userId: String): Flow<List<RefundRequest>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user refund query blocked" }
        val path = "refund_requests"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(RefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    fun observeUserTickets(userId: String): Flow<List<SupportTicket>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Cross-user support ticket query blocked" }
        val path = "support_tickets"
        emitAll(
            db.collection(path)
                .whereEqualTo("userId", userId)
                .snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, userId)
                    throw error
                }
        )
    }

    // --- ADMIN OBSERVERS (Rules enforce isAdmin() on server) ---
    fun observeAllUsersAdmin(): Flow<List<UserProfile>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("users").snapshots()
                .map { it.toObjects(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "users", uid)
                    throw error
                }
        )
    }

    fun observeAllRechargesAdmin(): Flow<List<RechargeOrder>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("recharges").snapshots()
                .map { snap ->
                    snap.toObjects(RechargeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "recharges", uid)
                    throw error
                }
        )
    }

    fun observeAllRefundsAdmin(): Flow<List<RefundRequest>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("refund_requests").snapshots()
                .map { snap ->
                    snap.toObjects(RefundRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "refund_requests", uid)
                    throw error
                }
        )
    }

    fun observeAllTicketsAdmin(): Flow<List<SupportTicket>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("support_tickets").snapshots()
                .map { snap ->
                    snap.toObjects(SupportTicket::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "support_tickets", uid)
                    throw error
                }
        )
    }

    fun observeAdminConfig(): Flow<AdminConfig?> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("admin_config").document("provider_settings").snapshots()
                .map { it.toObject(AdminConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, "admin_config/provider_settings", uid)
                    throw error
                }
        )
    }

    fun observeAuditLogs(): Flow<List<AuditLog>> = flow {
        val uid = requireUserId()
        emitAll(
            db.collection("audit_logs").snapshots()
                .map { snap ->
                    snap.toObjects(AuditLog::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, "audit_logs", uid)
                    throw error
                }
        )
    }

    // --- CUSTOMER MUTATIONS ---
    suspend fun updateProfilePhoneAndCircle(
        userId: String,
        displayName: String,
        phoneNumber: String,
        preferredCircle: String,
        markPhoneVerified: Boolean,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty()) { "Display name cannot be empty." }
            val updates = buildMap<String, Any> {
                put("displayName", cleanName)
                if (phoneNumber.isNotBlank()) put("phoneNumber", phoneNumber.trim().take(20))
                if (preferredCircle.isNotBlank()) put("preferredCircle", preferredCircle.trim().take(60))
                if (markPhoneVerified) put("phoneVerified", true)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.document(path).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun addMoneyDemo(
        userId: String,
        amountPaise: Long,
        paymentMethod: PaymentMethod,
    ): Result<Long> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            require(amountPaise in 100L..5000000L) { "Top-up must be between ₹1 and ₹50,000." }

            val userRef = db.collection("users").document(userId)
            val ledgerRef = db.collection("wallet_ledger").document("led_${UUID.randomUUID().toString().replace("-", "").take(16)}")
            val demoPayRef = "DEMO-RZP-${UUID.randomUUID().toString().take(8).uppercase()}"

            val newBalance = db.runTransaction { tx ->
                val snapshot = tx.get(userRef)
                val currentBal = snapshot.getLong("walletBalancePaise") ?: 0L
                val updatedBal = currentBal + amountPaise
                require(updatedBal <= 10_000_000L) { "Demo wallet cap is ₹1,00,000." }

                tx.update(
                    userRef,
                    mapOf(
                        "walletBalancePaise" to updatedBal,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val entry = WalletLedgerEntry(
                    userId = userId,
                    entryType = LedgerEntryType.CREDIT_ADD_MONEY.name,
                    amountPaise = amountPaise,
                    balanceAfterPaise = updatedBal,
                    paymentMethod = paymentMethod.name,
                    referenceId = demoPayRef,
                    description = "Demo Top-up via ${paymentMethod.label}",
                    mode = ExecutionMode.DEMO_SANDBOX.name,
                )
                tx.set(ledgerRef, entry.toCreateMap())
                updatedBal
            }.await()

            addNotificationInternal(
                userId = userId,
                title = "Wallet Credited (Demo)",
                body = "${PlansCatalog.formatPaise(amountPaise)} added via ${paymentMethod.label}. Ref: $demoPayRef",
                category = NotificationCategory.WALLET,
            )
            Result.success(newBalance)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun executeRecharge(
        userId: String,
        serviceType: ServiceType,
        operatorName: String,
        circle: String?,
        subscriberNumber: String,
        planTitle: String?,
        amountPaise: Long,
        discountPaise: Long,
        couponCode: String?,
        paymentMethod: PaymentMethod,
    ): Result<RechargeOrder> {
        val txId = "tx_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        val path = "recharges/$txId"
        val fingerprint = duplicateGuard.buildFingerprint(userId, serviceType, subscriberNumber, amountPaise)
        if (!duplicateGuard.checkAndRegister(fingerprint)) {
            return Result.failure(IllegalStateException("Duplicate transaction blocked. Please wait 45 seconds before retrying the exact same order."))
        }

        return try {
            val uid = requireUserId()
            check(uid == userId)
            val payablePaise = (amountPaise - discountPaise).coerceAtLeast(0L)
            require(amountPaise in 100L..10_000_000L) { "Invalid order amount." }

            val idempotencyKey = duplicateGuard.newIdempotencyKey()
            val txRef = db.collection("recharges").document(txId)
            val userRef = db.collection("users").document(userId)

            val initialOrder = RechargeOrder(
                id = txId,
                userId = userId,
                serviceType = serviceType.name,
                operatorName = operatorName.trim().take(60),
                circle = circle?.trim()?.take(60),
                subscriberNumber = subscriberNumber.trim().take(30),
                planTitle = planTitle?.trim()?.take(120),
                amountPaise = amountPaise,
                discountPaise = discountPaise,
                payablePaise = payablePaise,
                couponCode = couponCode?.trim()?.uppercase()?.take(24),
                paymentMethod = paymentMethod.name,
                paymentRef = if (paymentMethod == PaymentMethod.WALLET) "WALLET-$txId" else "DEMO-RZP-${idempotencyKey.takeLast(8).uppercase()}",
                idempotencyKey = idempotencyKey,
                status = TxStatus.INITIATED.name,
                mode = ExecutionMode.DEMO_SANDBOX.name,
                statusMessage = "Demo transaction initiated. Submitting to provider adapter...",
            )

            if (paymentMethod == PaymentMethod.WALLET && payablePaise > 0L) {
                val ledgerRef = db.collection("wallet_ledger").document("led_${UUID.randomUUID().toString().replace("-", "").take(16)}")
                db.runTransaction { tx ->
                    val userSnap = tx.get(userRef)
                    val bal = userSnap.getLong("walletBalancePaise") ?: 0L
                    if (bal < payablePaise) {
                        throw IllegalStateException("Insufficient wallet balance. Available: ${PlansCatalog.formatPaise(bal)}")
                    }
                    val newBal = bal - payablePaise
                    tx.update(
                        userRef,
                        mapOf(
                            "walletBalancePaise" to newBal,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                    val debitEntry = WalletLedgerEntry(
                        userId = userId,
                        entryType = LedgerEntryType.DEBIT_RECHARGE.name,
                        amountPaise = payablePaise,
                        balanceAfterPaise = newBal,
                        paymentMethod = paymentMethod.name,
                        referenceId = txId,
                        description = "$operatorName ${serviceType.shortLabel} ($subscriberNumber)",
                        mode = ExecutionMode.DEMO_SANDBOX.name,
                    )
                    tx.set(ledgerRef, debitEntry.toCreateMap())
                    tx.set(txRef, initialOrder.toCreateMap())
                }.await()
            } else {
                txRef.set(initialOrder.toCreateMap()).await()
            }

            // Execute via Provider Adapter
            val providerResult = providerAdapter.submitRecharge(
                ProviderExecutionRequest(
                    txId = txId,
                    idempotencyKey = idempotencyKey,
                    serviceType = serviceType,
                    operatorName = operatorName,
                    circle = circle,
                    subscriberNumber = subscriberNumber,
                    amountPaise = amountPaise,
                )
            )

            txRef.update(
                mapOf(
                    "status" to providerResult.status.name,
                    "providerRef" to providerResult.providerRef,
                    "statusMessage" to providerResult.message,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()

            // If failed and paid via wallet, automatically credit demo refund back
            if (providerResult.status == TxStatus.FAILED && paymentMethod == PaymentMethod.WALLET && payablePaise > 0L) {
                refundWalletForFailedTx(userId, txId, payablePaise, operatorName)
            }

            addNotificationInternal(
                userId = userId,
                title = "${serviceType.shortLabel} ${providerResult.status.label}",
                body = "$operatorName (${PlansCatalog.formatPaise(payablePaise)}) for $subscriberNumber — ${providerResult.message}",
                category = NotificationCategory.RECHARGE,
            )

            val updatedSnap = txRef.get().await()
            val finalOrder = updatedSnap.toObject(RechargeOrder::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: initialOrder.copy(
                    status = providerResult.status.name,
                    providerRef = providerResult.providerRef,
                    statusMessage = providerResult.message,
                )
            Result.success(finalOrder)
        } catch (e: CancellationException) {
            duplicateGuard.release(fingerprint)
            throw e
        } catch (e: Exception) {
            duplicateGuard.release(fingerprint)
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    private suspend fun refundWalletForFailedTx(
        userId: String,
        txId: String,
        amountPaise: Long,
        operatorName: String,
    ) {
        val userRef = db.collection("users").document(userId)
        val ledgerRef = db.collection("wallet_ledger").document("led_${UUID.randomUUID().toString().replace("-", "").take(16)}")
        db.runTransaction { tx ->
            val snap = tx.get(userRef)
            val current = snap.getLong("walletBalancePaise") ?: 0L
            val next = current + amountPaise
            tx.update(userRef, mapOf("walletBalancePaise" to next, "updatedAt" to FieldValue.serverTimestamp()))
            val creditEntry = WalletLedgerEntry(
                userId = userId,
                entryType = LedgerEntryType.CREDIT_REFUND.name,
                amountPaise = amountPaise,
                balanceAfterPaise = next,
                paymentMethod = PaymentMethod.WALLET.name,
                referenceId = txId,
                description = "Auto-reversal for failed $operatorName order",
                mode = ExecutionMode.DEMO_SANDBOX.name,
            )
            tx.set(ledgerRef, creditEntry.toCreateMap())
        }.await()
    }

    suspend fun reconcilePendingRecharge(order: RechargeOrder): Result<TxStatus> {
        val path = "recharges/${order.id}"
        return try {
            requireUserId()
            require(order.id.isNotBlank())
            val res = providerAdapter.reconcileStatus(order.id, order.providerRef)
            db.document(path).update(
                mapOf(
                    "status" to res.status.name,
                    "providerRef" to res.providerRef,
                    "statusMessage" to res.message,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(res.status)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun requestRefund(userId: String, rechargeOrder: RechargeOrder, reason: String): Result<Unit> {
        val refundId = "ref_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "refund_requests/$refundId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val cleanReason = reason.trim().take(300)
            require(cleanReason.length >= 3) { "Please describe your refund reason (min 3 characters)." }
            val req = RefundRequest(
                userId = userId,
                rechargeId = rechargeOrder.id,
                amountPaise = rechargeOrder.payablePaise.coerceAtLeast(100L),
                reason = cleanReason,
                status = RefundStatus.REQUESTED.name,
            )
            db.document(path).set(req.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createSupportTicket(
        userId: String,
        subject: String,
        message: String,
        relatedTxId: String?,
    ): Result<Unit> {
        val ticketId = "tkt_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val path = "support_tickets/$ticketId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            val s = subject.trim().take(120)
            val m = message.trim().take(1000)
            require(s.length >= 3 && m.length >= 5) { "Subject (min 3 chars) and message (min 5 chars) are required." }
            val ticket = SupportTicket(
                userId = userId,
                subject = s,
                message = m,
                relatedTxId = relatedTxId?.trim()?.takeIf { it.isNotBlank() },
                status = TicketStatus.OPEN.name,
            )
            db.document(path).set(ticket.toCreateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(userId: String, notifId: String): Result<Unit> {
        val path = "users/$userId/notifications/$notifId"
        return try {
            val uid = requireUserId()
            check(uid == userId)
            db.document(path).update(
                mapOf("read" to true, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun addNotificationInternal(
        userId: String,
        title: String,
        body: String,
        category: NotificationCategory,
    ) {
        val notifId = "ntf_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val notif = AppNotification(
            userId = userId,
            title = title,
            body = body,
            category = category.name,
            read = false,
        )
        db.collection("users").document(userId).collection("notifications").document(notifId)
            .set(notif.toCreateMap())
            .await()
    }

    // --- ADMIN MUTATIONS ---
    suspend fun adminSeedDefaultsIfNeeded(adminUid: String, adminEmail: String): Result<Unit> {
        return try {
            requireUserId()
            for (coupon in PlansCatalog.defaultCoupons) {
                val doc = db.collection("coupons").document(coupon.id).get().await()
                if (!doc.exists()) {
                    db.collection("coupons").document(coupon.id).set(coupon.toCreateMap()).await()
                }
            }
            val configRef = db.collection("admin_config").document("provider_settings")
            if (!configRef.get().await().exists()) {
                val cfg = AdminConfig(updatedBy = adminUid)
                configRef.set(cfg.toSaveMap()).await()
                logAuditInternal(adminUid, adminEmail, "INIT_CONFIG", "admin_config", "provider_settings", "Initialized default provider & commission rules")
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "admin_config")
            Result.failure(e)
        }
    }

    suspend fun adminReconcileTransaction(
        adminUid: String,
        adminEmail: String,
        order: RechargeOrder,
        newStatus: TxStatus,
        note: String,
    ): Result<Unit> {
        val path = "recharges/${order.id}"
        return try {
            requireUserId()
            val cleanNote = note.trim().ifBlank { "Manual admin reconciliation to ${newStatus.name}" }.take(240)
            db.document(path).update(
                mapOf(
                    "status" to newStatus.name,
                    "statusMessage" to cleanNote,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAuditInternal(
                actorUid = adminUid,
                actorEmail = adminEmail,
                action = "MANUAL_RECONCILE_${newStatus.name}",
                targetCollection = "recharges",
                targetId = order.id,
                details = "Order ${order.id} set to ${newStatus.name}: $cleanNote",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminProcessRefund(
        adminUid: String,
        adminEmail: String,
        refund: RefundRequest,
        approve: Boolean,
        note: String,
    ): Result<Unit> {
        val path = "refund_requests/${refund.id}"
        return try {
            requireUserId()
            val nextStatus = if (approve) RefundStatus.PROCESSED else RefundStatus.REJECTED
            val cleanNote = note.trim().ifBlank { if (approve) "Approved & wallet credited" else "Rejected by admin" }.take(300)

            if (approve) {
                val userRef = db.collection("users").document(refund.userId)
                val ledgerRef = db.collection("wallet_ledger").document("led_${UUID.randomUUID().toString().replace("-", "").take(16)}")
                db.runTransaction { tx ->
                    val userSnap = tx.get(userRef)
                    val curBal = userSnap.getLong("walletBalancePaise") ?: 0L
                    val newBal = curBal + refund.amountPaise
                    tx.update(userRef, mapOf("walletBalancePaise" to newBal, "updatedAt" to FieldValue.serverTimestamp()))
                    val ledger = WalletLedgerEntry(
                        userId = refund.userId,
                        entryType = LedgerEntryType.CREDIT_REFUND.name,
                        amountPaise = refund.amountPaise,
                        balanceAfterPaise = newBal,
                        referenceId = refund.rechargeId,
                        description = "Admin Approved Refund: $cleanNote",
                        mode = ExecutionMode.DEMO_SANDBOX.name,
                    )
                    tx.set(ledgerRef, ledger.toCreateMap())
                    tx.update(
                        db.document(path),
                        mapOf(
                            "status" to nextStatus.name,
                            "adminNote" to cleanNote,
                            "updatedAt" to FieldValue.serverTimestamp(),
                        ),
                    )
                }.await()
            } else {
                db.document(path).update(
                    mapOf(
                        "status" to nextStatus.name,
                        "adminNote" to cleanNote,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }

            logAuditInternal(
                actorUid = adminUid,
                actorEmail = adminEmail,
                action = "REFUND_${nextStatus.name}",
                targetCollection = "refund_requests",
                targetId = refund.id,
                details = "Refund ${refund.id} for ${PlansCatalog.formatPaise(refund.amountPaise)}: $cleanNote",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAdjustWallet(
        adminUid: String,
        adminEmail: String,
        targetUser: UserProfile,
        deltaPaise: Long,
        reason: String,
    ): Result<Unit> {
        val path = "users/${targetUser.userId}"
        return try {
            requireUserId()
            require(deltaPaise != 0L) { "Adjustment amount must be non-zero." }
            val cleanReason = reason.trim().ifBlank { "Admin wallet adjustment" }.take(200)
            val userRef = db.document(path)
            val ledgerRef = db.collection("wallet_ledger").document("led_${UUID.randomUUID().toString().replace("-", "").take(16)}")

            db.runTransaction { tx ->
                val snap = tx.get(userRef)
                val cur = snap.getLong("walletBalancePaise") ?: 0L
                val next = (cur + deltaPaise).coerceAtLeast(0L)
                tx.update(userRef, mapOf("walletBalancePaise" to next, "updatedAt" to FieldValue.serverTimestamp()))
                val ledger = WalletLedgerEntry(
                    userId = targetUser.userId,
                    entryType = LedgerEntryType.ADMIN_ADJUSTMENT.name,
                    amountPaise = kotlin.math.abs(deltaPaise),
                    balanceAfterPaise = next,
                    referenceId = "ADJ-${adminUid.take(6)}",
                    description = cleanReason,
                    mode = ExecutionMode.DEMO_SANDBOX.name,
                )
                tx.set(ledgerRef, ledger.toCreateMap())
            }.await()

            logAuditInternal(
                actorUid = adminUid,
                actorEmail = adminEmail,
                action = "ADMIN_WALLET_ADJUST",
                targetCollection = "users",
                targetId = targetUser.userId,
                details = "Adjusted ${targetUser.email} by $deltaPaise paise: $cleanReason",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveCoupon(
        adminUid: String,
        adminEmail: String,
        coupon: CouponOffer,
    ): Result<Unit> {
        val codeId = coupon.code.trim().uppercase().replace(Regex("[^A-Z0-9_-]"), "")
        val path = "coupons/$codeId"
        return try {
            requireUserId()
            require(codeId.length in 3..24) { "Coupon code must be 3-24 alphanumeric characters." }
            db.document(path).set(coupon.copy(code = codeId).toCreateMap()).await()
            logAuditInternal(adminUid, adminEmail, "SAVE_COUPON", "coupons", codeId, "Saved coupon $codeId (${coupon.discountPaise} paise)")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminSaveConfig(
        adminUid: String,
        adminEmail: String,
        config: AdminConfig,
    ): Result<Unit> {
        val path = "admin_config/provider_settings"
        return try {
            requireUserId()
            db.document(path).set(config.copy(updatedBy = adminUid).toSaveMap()).await()
            logAuditInternal(
                adminUid,
                adminEmail,
                "UPDATE_PROVIDER_CONFIG",
                "admin_config",
                "provider_settings",
                "Provider=${config.providerName}, sandbox=${config.sandboxMode}, Jio=${config.jioCommissionBps}bps",
            )
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun adminReplyTicket(
        adminUid: String,
        adminEmail: String,
        ticket: SupportTicket,
        status: TicketStatus,
        reply: String,
    ): Result<Unit> {
        val path = "support_tickets/${ticket.id}"
        return try {
            requireUserId()
            val cleanReply = reply.trim().take(1000)
            db.document(path).update(
                mapOf(
                    "status" to status.name,
                    "adminReply" to cleanReply,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            logAuditInternal(adminUid, adminEmail, "REPLY_TICKET", "support_tickets", ticket.id, "Status=${status.name}")
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminBroadcastNotification(
        adminUid: String,
        adminEmail: String,
        targetUserId: String,
        title: String,
        body: String,
    ): Result<Unit> {
        return try {
            requireUserId()
            addNotificationInternal(targetUserId, title, body, NotificationCategory.OFFER)
            logAuditInternal(adminUid, adminEmail, "SEND_NOTIFICATION", "users/$targetUserId/notifications", targetUserId, title)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "users/$targetUserId/notifications")
            Result.failure(e)
        }
    }

    private suspend fun logAuditInternal(
        actorUid: String,
        actorEmail: String,
        action: String,
        targetCollection: String,
        targetId: String,
        details: String,
    ) {
        val logId = "aud_${UUID.randomUUID().toString().replace("-", "").take(16)}"
        val log = AuditLog(
            actorUid = actorUid,
            actorEmail = actorEmail.ifBlank { BOOTSTRAP_ADMIN_EMAIL },
            action = action,
            targetCollection = targetCollection,
            targetId = targetId,
            details = details,
        )
        db.collection("audit_logs").document(logId).set(log.toCreateMap()).await()
    }

    private fun handleFlowError(error: Throwable, op: OperationType, path: String, expectedUid: String) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val ex = firestoreError ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
