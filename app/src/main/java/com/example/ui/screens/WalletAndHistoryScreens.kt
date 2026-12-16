package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.LedgerEntryType
import com.example.data.PaymentMethod
import com.example.data.PlansCatalog
import com.example.data.RechargeOrder
import com.example.data.TxStatus
import com.example.data.UserProfile
import com.example.data.WalletLedgerEntry
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.ModePill
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalRechargeColors
import com.example.viewmodel.UiState

@Composable
fun WalletScreen(
    profileState: UiState<UserProfile?>,
    ledgerState: UiState<List<WalletLedgerEntry>>,
    onOpenAddMoney: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    val balancePaise = (profileState as? UiState.Success)?.data?.walletBalancePaise ?: 0L

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Wallet & Ledger", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }
        item { DemoModeBanner(sandboxMode = true) }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column {
                        Text("Available Demo Balance", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = PlansCatalog.formatPaise(balancePaise),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("wallet_balance_text"),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.AccountBalanceWallet,
                        contentDescription = null,
                        tint = ext.cyanAccent,
                        modifier = Modifier.size(40.dp),
                    )
                }
                Spacer(Modifier.height(14.dp))
                Button(
                    onClick = onOpenAddMoney,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("wallet_add_money_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Add Demo Money", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text("Ledger History", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        when (ledgerState) {
            is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(ledgerState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (ledgerState.data.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No wallet ledger entries yet. Add demo funds above to get started.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(ledgerState.data, key = { it.id }) { entry ->
                        val isCredit = entry.entryTypeEnum != LedgerEntryType.DEBIT_RECHARGE
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = if (isCredit) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                                        contentDescription = null,
                                        tint = if (isCredit) ext.success else ext.errorAccent,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(entry.entryTypeEnum.label, fontWeight = FontWeight.SemiBold)
                                        Text(entry.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                        Text("Ref: ${entry.referenceId}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${if (isCredit) "+" else "-"}${PlansCatalog.formatPaise(entry.amountPaise)}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isCredit) ext.success else ext.errorAccent,
                                    )
                                    Text(
                                        text = "Bal: ${PlansCatalog.formatPaise(entry.balanceAfterPaise)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AddMoneyScreen(
    isBusy: Boolean,
    onAddMoney: (Long, PaymentMethod) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = LocalRechargeColors.current
    var rupeesInput by remember { mutableStateOf("500") }
    var selectedMethod by remember { mutableStateOf(PaymentMethod.RAZORPAY_UPI) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val presets = listOf(100, 500, 1000, 2000)
    val gatewayMethods = listOf(PaymentMethod.RAZORPAY_UPI, PaymentMethod.RAZORPAY_CARD, PaymentMethod.RAZORPAY_NETBANKING)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 640.dp)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Text("Add Money to Wallet", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        DemoModeBanner(sandboxMode = true)

        GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
            Text("Enter Top-up Amount", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            OutlinedTextField(
                value = rupeesInput,
                onValueChange = {
                    if (it.all(Char::isDigit) && it.length <= 5) {
                        rupeesInput = it
                        errorMsg = null
                    }
                },
                label = { Text("Amount (₹)") },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("add_money_amount_input"),
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                presets.forEach { preset ->
                    FilterChip(
                        selected = rupeesInput == preset.toString(),
                        onClick = { rupeesInput = preset.toString(); errorMsg = null },
                        label = { Text("₹$preset") },
                    )
                }
            }
        }

        GlassCard(modifier = Modifier.fillMaxWidth()) {
            Text("Select Gateway Method (Demo)", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(10.dp))
            gatewayMethods.forEach { method ->
                val picked = selectedMethod == method
                Surface(
                    onClick = { selectedMethod = method },
                    shape = RoundedCornerShape(12.dp),
                    color = if (picked) ext.cyanAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    border = BorderStroke(1.dp, if (picked) ext.cyanAccent else ext.glassBorder),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                ) {
                    Text(
                        text = method.label,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(14.dp),
                    )
                }
            }
        }

        if (errorMsg != null) {
            Text(errorMsg!!, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                val amountPaise = (rupeesInput.toLongOrNull() ?: 0L) * 100L
                val err = PlansCatalog.validateAmountPaise(amountPaise, minPaise = 1000L, maxPaise = 5000000L)
                if (err != null) {
                    errorMsg = err
                } else {
                    onAddMoney(amountPaise, selectedMethod)
                    onBack()
                }
            },
            enabled = !isBusy,
            modifier = Modifier
                .fillMaxWidth()
                .height(54.dp)
                .testTag("confirm_add_money_button"),
            colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
        ) {
            if (isBusy) CircularProgressIndicator(modifier = Modifier.size(22.dp))
            else Text("Credit Demo Wallet", fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun TransactionsHistoryScreen(
    rechargesState: UiState<List<RechargeOrder>>,
    onReconcileOrder: (RechargeOrder) -> Unit,
    onRequestRefund: (RechargeOrder, String) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    var filterStatus by remember { mutableStateOf<TxStatus?>(null) }
    var searchQuery by remember { mutableStateOf("") }
    var selectedOrder by remember { mutableStateOf<RechargeOrder?>(null) }
    var refundTarget by remember { mutableStateOf<RechargeOrder?>(null) }
    var refundReason by remember { mutableStateOf("") }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Text("Transaction History & Tracking", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                label = { Text("Search TX ID, number, or operator") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("tx_search_input"),
            )
            Spacer(Modifier.height(8.dp))
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    FilterChip(
                        selected = filterStatus == null,
                        onClick = { filterStatus = null },
                        label = { Text("All") },
                    )
                }
                items(TxStatus.entries) { st ->
                    FilterChip(
                        selected = filterStatus == st,
                        onClick = { filterStatus = if (filterStatus == st) null else st },
                        label = { Text(st.label) },
                    )
                }
            }
        }

        when (rechargesState) {
            is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(rechargesState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                val filtered = rechargesState.data.filter { order ->
                    (filterStatus == null || order.statusEnum == filterStatus) &&
                        (searchQuery.isBlank() ||
                            order.id.contains(searchQuery, ignoreCase = true) ||
                            order.operatorName.contains(searchQuery, ignoreCase = true) ||
                            order.subscriberNumber.contains(searchQuery, ignoreCase = true))
                }
                if (filtered.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No matching transactions found.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(filtered, key = { it.id }) { order ->
                        GlassCard(
                            onClick = { selectedOrder = order },
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${order.operatorName} • ${order.serviceTypeEnum.shortLabel}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    Text("Subscriber: ${order.subscriberNumber}", style = MaterialTheme.typography.bodySmall)
                                    Text("TX: ${order.id}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = PlansCatalog.formatPaise(order.payablePaise),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = ext.cyanAccent,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    StatusBadge(order.statusEnum)
                                }
                            }
                            if (order.statusEnum == TxStatus.PENDING || order.statusEnum == TxStatus.FAILED) {
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (order.statusEnum == TxStatus.PENDING) {
                                        OutlinedButton(
                                            onClick = { onReconcileOrder(order) },
                                            modifier = Modifier.height(38.dp),
                                            contentPadding = PaddingValues(horizontal = 12.dp),
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Reconcile Status", style = MaterialTheme.typography.labelMedium)
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            refundTarget = order
                                            refundReason = ""
                                        },
                                        modifier = Modifier.height(38.dp),
                                        contentPadding = PaddingValues(horizontal = 12.dp),
                                    ) {
                                        Icon(Icons.Rounded.Replay, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Request Refund", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (selectedOrder != null) {
        val o = selectedOrder!!
        AlertDialog(
            onDismissRequest = { selectedOrder = null },
            title = { Text("Status Tracking • ${o.operatorName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StatusBadge(o.statusEnum)
                        ModePill(o.modeEnum)
                    }
                    Text("TX ID: ${o.id}", style = MaterialTheme.typography.labelSmall)
                    Text("Idempotency Key: ${o.idempotencyKey}", style = MaterialTheme.typography.labelSmall)
                    Text("Subscriber: ${o.subscriberNumber}")
                    Text("Amount: ${PlansCatalog.formatPaise(o.amountPaise)} (Paid: ${PlansCatalog.formatPaise(o.payablePaise)})")
                    Text("Payment Method: ${o.paymentMethodEnum.label}")
                    if (!o.providerRef.isNullOrBlank()) Text("Provider Ref: ${o.providerRef}", style = MaterialTheme.typography.labelSmall)
                    Text("Timeline:", fontWeight = FontWeight.Bold)
                    Text("1. Initiated & Idempotency Locked", style = MaterialTheme.typography.bodySmall)
                    Text("2. Submitted to Provider Adapter (${o.modeEnum.label})", style = MaterialTheme.typography.bodySmall)
                    Text("3. Current State: ${o.statusEnum.label} — ${o.statusMessage ?: ""}", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedOrder = null }) { Text("Close") }
            },
        )
    }

    if (refundTarget != null) {
        val target = refundTarget!!
        AlertDialog(
            onDismissRequest = { refundTarget = null },
            title = { Text("Request Refund") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Order: ${target.operatorName} (${PlansCatalog.formatPaise(target.payablePaise)})")
                    OutlinedTextField(
                        value = refundReason,
                        onValueChange = { refundReason = it },
                        label = { Text("Reason for refund") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (refundReason.trim().length >= 3) {
                        onRequestRefund(target, refundReason)
                        refundTarget = null
                    }
                }) { Text("Submit Request") }
            },
            dismissButton = {
                TextButton(onClick = { refundTarget = null }) { Text("Cancel") }
            },
        )
    }
}
