package com.example.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AdminConfig
import com.example.data.AppNotification
import com.example.data.AuditLog
import com.example.data.CouponOffer
import com.example.data.PaymentMethod
import com.example.data.RechargeOrder
import com.example.data.RechargeRepository
import com.example.data.RefundRequest
import com.example.data.ServiceType
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.TxStatus
import com.example.data.UserProfile
import com.example.data.WalletLedgerEntry
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class ActionFeedback(
    val message: String,
    val isError: Boolean = false,
)

class RechargeViewModel(
    private val repository: RechargeRepository,
    val currentUserId: String,
    val userEmail: String,
    val userDisplayName: String,
) : ViewModel() {

    private val _isAdmin = MutableStateFlow(repository.isCurrentUserBootstrapAdmin())
    val isAdmin: StateFlow<Boolean> = _isAdmin.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _feedback = MutableStateFlow<ActionFeedback?>(null)
    val feedback: StateFlow<ActionFeedback?> = _feedback.asStateFlow()

    private val _lastCompletedOrder = MutableStateFlow<RechargeOrder?>(null)
    val lastCompletedOrder: StateFlow<RechargeOrder?> = _lastCompletedOrder.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(currentUserId, userDisplayName, userEmail)
            val adminVerified = repository.checkIsAdmin()
            _isAdmin.value = adminVerified
            if (adminVerified) {
                repository.adminSeedDefaultsIfNeeded(currentUserId, userEmail)
            }
        }
    }

    val userProfileState: StateFlow<UiState<UserProfile?>> =
        repository.observeUserProfile(currentUserId).toUiState("Failed to load profile")

    val rechargesState: StateFlow<UiState<List<RechargeOrder>>> =
        repository.observeUserRecharges(currentUserId).toUiState("Failed to load transactions")

    val walletLedgerState: StateFlow<UiState<List<WalletLedgerEntry>>> =
        repository.observeWalletLedger(currentUserId).toUiState("Failed to load wallet ledger")

    val couponsState: StateFlow<UiState<List<CouponOffer>>> =
        repository.observeCoupons().toUiState("Failed to load offers")

    val notificationsState: StateFlow<UiState<List<AppNotification>>> =
        repository.observeNotifications(currentUserId).toUiState("Failed to load notifications")

    val refundsState: StateFlow<UiState<List<RefundRequest>>> =
        repository.observeUserRefunds(currentUserId).toUiState("Failed to load refunds")

    val ticketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeUserTickets(currentUserId).toUiState("Failed to load support tickets")

    // Admin streams (active only when collected in Admin screen)
    val adminUsersState: StateFlow<UiState<List<UserProfile>>> =
        repository.observeAllUsersAdmin().toUiState("Admin access required to view customers")

    val adminRechargesState: StateFlow<UiState<List<RechargeOrder>>> =
        repository.observeAllRechargesAdmin().toUiState("Admin access required to view all transactions")

    val adminRefundsState: StateFlow<UiState<List<RefundRequest>>> =
        repository.observeAllRefundsAdmin().toUiState("Admin access required to view refunds")

    val adminTicketsState: StateFlow<UiState<List<SupportTicket>>> =
        repository.observeAllTicketsAdmin().toUiState("Admin access required to view tickets")

    val adminConfigState: StateFlow<UiState<AdminConfig?>> =
        repository.observeAdminConfig().toUiState("Admin access required to view provider config")

    val adminAuditLogsState: StateFlow<UiState<List<AuditLog>>> =
        repository.observeAuditLogs().toUiState("Admin access required to view audit logs")

    fun clearFeedback() {
        _feedback.value = null
    }

    fun clearLastOrder() {
        _lastCompletedOrder.value = null
    }

    fun addMoney(amountPaise: Long, paymentMethod: PaymentMethod) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.addMoneyDemo(currentUserId, amountPaise, paymentMethod)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Demo Wallet credited via ${paymentMethod.label}.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Failed to add demo money.", isError = true)
            }
        }
    }

    fun submitRecharge(
        serviceType: ServiceType,
        operatorName: String,
        circle: String?,
        subscriberNumber: String,
        planTitle: String?,
        amountPaise: Long,
        discountPaise: Long,
        couponCode: String?,
        paymentMethod: PaymentMethod,
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.executeRecharge(
                userId = currentUserId,
                serviceType = serviceType,
                operatorName = operatorName,
                circle = circle,
                subscriberNumber = subscriberNumber,
                planTitle = planTitle,
                amountPaise = amountPaise,
                discountPaise = discountPaise,
                couponCode = couponCode,
                paymentMethod = paymentMethod,
            )
            _isBusy.value = false
            res.onSuccess { order ->
                _lastCompletedOrder.value = order
                _feedback.value = ActionFeedback(
                    message = order.statusMessage ?: "Order ${order.statusEnum.label}",
                    isError = order.statusEnum == TxStatus.FAILED,
                )
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Recharge failed.", isError = true)
            }
        }
    }

    fun reconcileOrder(order: RechargeOrder) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.reconcilePendingRecharge(order)
            _isBusy.value = false
            res.onSuccess { newStatus ->
                _feedback.value = ActionFeedback("Reconciled status: ${newStatus.label}")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Status check failed.", isError = true)
            }
        }
    }

    fun requestRefund(order: RechargeOrder, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.requestRefund(currentUserId, order, reason)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Refund request submitted for admin review.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Failed to submit refund request.", isError = true)
            }
        }
    }

    fun submitSupportTicket(subject: String, message: String, relatedTxId: String?) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.createSupportTicket(currentUserId, subject, message, relatedTxId)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Support ticket created.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Failed to create ticket.", isError = true)
            }
        }
    }

    fun markNotificationRead(notifId: String) {
        viewModelScope.launch {
            repository.markNotificationRead(currentUserId, notifId)
        }
    }

    fun updateProfile(displayName: String, phoneNumber: String, circle: String, markVerified: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.updateProfilePhoneAndCircle(
                currentUserId,
                displayName,
                phoneNumber,
                circle,
                markVerified,
            )
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Profile updated.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Failed to update profile.", isError = true)
            }
        }
    }

    // --- ADMIN ACTIONS ---
    fun adminReconcile(order: RechargeOrder, newStatus: TxStatus, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminReconcileTransaction(currentUserId, userEmail, order, newStatus, note)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Order ${order.id.take(8)} reconciled to ${newStatus.label}.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Reconciliation denied.", isError = true)
            }
        }
    }

    fun adminProcessRefund(refund: RefundRequest, approve: Boolean, note: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminProcessRefund(currentUserId, userEmail, refund, approve, note)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback(if (approve) "Refund approved & wallet credited." else "Refund rejected.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Refund action denied.", isError = true)
            }
        }
    }

    fun adminAdjustWallet(targetUser: UserProfile, deltaPaise: Long, reason: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminAdjustWallet(currentUserId, userEmail, targetUser, deltaPaise, reason)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Wallet adjusted for ${targetUser.displayName}.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Adjustment failed.", isError = true)
            }
        }
    }

    fun adminSaveCoupon(coupon: CouponOffer) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSaveCoupon(currentUserId, userEmail, coupon)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Coupon ${coupon.code.uppercase()} saved.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Coupon save failed.", isError = true)
            }
        }
    }

    fun adminSaveConfig(config: AdminConfig) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminSaveConfig(currentUserId, userEmail, config)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Provider & commission settings saved.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Config save failed.", isError = true)
            }
        }
    }

    fun adminReplyTicket(ticket: SupportTicket, status: TicketStatus, reply: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminReplyTicket(currentUserId, userEmail, ticket, status, reply)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Ticket updated.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Ticket update failed.", isError = true)
            }
        }
    }

    fun adminSendNotification(targetUserId: String, title: String, body: String) {
        viewModelScope.launch {
            _isBusy.value = true
            val res = repository.adminBroadcastNotification(currentUserId, userEmail, targetUserId, title, body)
            _isBusy.value = false
            res.onSuccess {
                _feedback.value = ActionFeedback("Notification sent.")
            }.onFailure { err ->
                _feedback.value = ActionFeedback(err.message ?: "Notification failed.", isError = true)
            }
        }
    }

    private fun <T> Flow<T>.toUiState(fallbackError: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(UiState.Error(rootError.message ?: fallbackError))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = UiState.Loading,
            )
}
