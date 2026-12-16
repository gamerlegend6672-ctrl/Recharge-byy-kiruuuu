package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.AdminConfig
import com.example.data.AuditLog
import com.example.data.CouponOffer
import com.example.data.PlansCatalog
import com.example.data.RechargeOrder
import com.example.data.RefundRequest
import com.example.data.RefundStatus
import com.example.data.SupportTicket
import com.example.data.TicketStatus
import com.example.data.TxStatus
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalRechargeColors
import com.example.viewmodel.UiState

@Composable
fun AdminConsoleScreen(
    isAdmin: Boolean,
    usersState: UiState<List<UserProfile>>,
    rechargesState: UiState<List<RechargeOrder>>,
    refundsState: UiState<List<RefundRequest>>,
    ticketsState: UiState<List<SupportTicket>>,
    couponsState: UiState<List<CouponOffer>>,
    configState: UiState<AdminConfig?>,
    auditLogsState: UiState<List<AuditLog>>,
    onReconcile: (RechargeOrder, TxStatus, String) -> Unit,
    onProcessRefund: (RefundRequest, Boolean, String) -> Unit,
    onAdjustWallet: (UserProfile, Long, String) -> Unit,
    onSaveCoupon: (CouponOffer) -> Unit,
    onSaveConfig: (AdminConfig) -> Unit,
    onReplyTicket: (SupportTicket, TicketStatus, String) -> Unit,
    onSendNotification: (targetUserId: String, title: String, body: String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = LocalRechargeColors.current

    if (!isAdmin) {
        Column(
            modifier = Modifier.fillMaxSize().padding(24.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(Icons.Rounded.Shield, contentDescription = null, tint = ext.errorAccent)
            Spacer(Modifier.height(10.dp))
            Text("Admin Access Denied", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            Text("Server rules enforce admin privileges via verified admin credentials.")
            Spacer(Modifier.height(16.dp))
            Button(onClick = onBack) { Text("Return") }
        }
        return
    }

    val tabs = listOf("Analytics", "Transactions", "Customers", "Refunds & Support", "Providers & Audit")
    var selectedTab by remember { mutableIntStateOf(0) }

    var reconcileTarget by remember { mutableStateOf<RechargeOrder?>(null) }
    var reconcileNote by remember { mutableStateOf("") }
    var walletAdjustTarget by remember { mutableStateOf<UserProfile?>(null) }
    var walletDeltaRupees by remember { mutableStateOf("") }
    var walletReason by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 900.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("admin_back_button")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ext.cyanAccent)
            Spacer(Modifier.width(8.dp))
            Column {
                Text("Admin Control Console", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                Text("Server-verified RBAC • Audit logging active", style = MaterialTheme.typography.bodySmall, color = ext.cyanAccent)
            }
        }

        ScrollableTabRow(
            selectedTabIndex = selectedTab,
            containerColor = Color.Transparent,
            edgePadding = 12.dp,
        ) {
            tabs.forEachIndexed { idx, title ->
                Tab(
                    selected = selectedTab == idx,
                    onClick = { selectedTab = idx },
                    text = { Text(title) },
                    modifier = Modifier.testTag("admin_tab_$idx"),
                )
            }
        }

        when (selectedTab) {
            // 0: ANALYTICS & REVENUE
            0 -> {
                val users = (usersState as? UiState.Success)?.data.orEmpty()
                val orders = (rechargesState as? UiState.Success)?.data.orEmpty()
                val config = (configState as? UiState.Success)?.data ?: AdminConfig()
                val successOrders = orders.filter { it.statusEnum == TxStatus.SUCCESS }
                val pendingOrders = orders.filter { it.statusEnum == TxStatus.PENDING || it.statusEnum == TxStatus.INITIATED }
                val failedOrders = orders.filter { it.statusEnum == TxStatus.FAILED }
                val totalVolumePaise = successOrders.sumOf { it.payablePaise }
                val avgCommissionBps = (config.jioCommissionBps + config.airtelCommissionBps + config.viCommissionBps + config.bsnlCommissionBps) / 4.0
                val estCommissionPaise = (totalVolumePaise * (avgCommissionBps / 10_000.0)).toLong()

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlassCard(modifier = Modifier.weight(1f), accentBorder = true) {
                                Text("Gross Volume", style = MaterialTheme.typography.bodySmall)
                                Text(PlansCatalog.formatPaise(totalVolumePaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ext.cyanAccent)
                            }
                            GlassCard(modifier = Modifier.weight(1f), accentBorder = true) {
                                Text("Est. Commission", style = MaterialTheme.typography.bodySmall)
                                Text(PlansCatalog.formatPaise(estCommissionPaise), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ext.success)
                            }
                        }
                    }
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            GlassCard(modifier = Modifier.weight(1f)) {
                                Text("Customers", style = MaterialTheme.typography.bodySmall)
                                Text(users.size.toString(), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                            }
                            GlassCard(modifier = Modifier.weight(1f)) {
                                Text("Pending / Failed", style = MaterialTheme.typography.bodySmall)
                                Text("${pendingOrders.size} / ${failedOrders.size}", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, color = ext.warning)
                            }
                        }
                    }
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Platform Summary", fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(6.dp))
                            Text("Total Orders: ${orders.size}")
                            Text("Successful: ${successOrders.size} | Reversed: ${orders.count { it.statusEnum == TxStatus.REVERSED }}")
                            Text("Active Provider Adapter: ${config.providerName} (${if (config.sandboxMode) "Sandbox" else "Live"})")
                        }
                    }
                }
            }

            // 1: TRANSACTIONS & RECONCILIATION
            1 -> {
                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (rechargesState) {
                        is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
                        is UiState.Error -> item { Text(rechargesState.message, color = MaterialTheme.colorScheme.error) }
                        is UiState.Success -> {
                            items(rechargesState.data, key = { it.id }) { order ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${order.operatorName} • ${PlansCatalog.formatPaise(order.payablePaise)}", fontWeight = FontWeight.Bold)
                                            Text("Subscriber: ${order.subscriberNumber}", style = MaterialTheme.typography.bodySmall)
                                            Text("TX: ${order.id} | UID: ${order.userId.take(8)}", style = MaterialTheme.typography.labelSmall)
                                        }
                                        StatusBadge(order.statusEnum)
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    OutlinedButton(
                                        onClick = {
                                            reconcileTarget = order
                                            reconcileNote = ""
                                        },
                                        modifier = Modifier.height(38.dp),
                                    ) {
                                        Text("Manual Reconcile")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // 2: CUSTOMERS & WALLETS
            2 -> {
                var notifUserTarget by remember { mutableStateOf<UserProfile?>(null) }
                var notifTitle by remember { mutableStateOf("") }
                var notifBody by remember { mutableStateOf("") }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    when (usersState) {
                        is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
                        is UiState.Error -> item { Text(usersState.message, color = MaterialTheme.colorScheme.error) }
                        is UiState.Success -> {
                            items(usersState.data, key = { it.userId }) { u ->
                                GlassCard(modifier = Modifier.fillMaxWidth()) {
                                    Text(u.displayName, fontWeight = FontWeight.Bold)
                                    Text(u.email, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    Text("Wallet: ${PlansCatalog.formatPaise(u.walletBalancePaise)} | Phone Verified: ${u.phoneVerified}", style = MaterialTheme.typography.bodySmall)
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        OutlinedButton(onClick = {
                                            walletAdjustTarget = u
                                            walletDeltaRupees = ""
                                            walletReason = ""
                                        }) { Text("Adjust Wallet") }
                                        OutlinedButton(onClick = {
                                            notifUserTarget = u
                                            notifTitle = ""
                                            notifBody = ""
                                        }) { Text("Notify") }
                                    }
                                }
                            }
                        }
                    }
                }

                if (notifUserTarget != null) {
                    val target = notifUserTarget!!
                    AlertDialog(
                        onDismissRequest = { notifUserTarget = null },
                        title = { Text("Send Notification to ${target.displayName}") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = notifTitle, onValueChange = { notifTitle = it }, label = { Text("Title") })
                                OutlinedTextField(value = notifBody, onValueChange = { notifBody = it }, label = { Text("Message") })
                            }
                        },
                        confirmButton = {
                            Button(onClick = {
                                if (notifTitle.isNotBlank() && notifBody.isNotBlank()) {
                                    onSendNotification(target.userId, notifTitle, notifBody)
                                    notifUserTarget = null
                                }
                            }) { Text("Send") }
                        },
                        dismissButton = { TextButton(onClick = { notifUserTarget = null }) { Text("Cancel") } },
                    )
                }
            }

            // 3: REFUNDS & SUPPORT
            3 -> {
                val refunds = (refundsState as? UiState.Success)?.data.orEmpty()
                val tickets = (ticketsState as? UiState.Success)?.data.orEmpty()
                var replyTicket by remember { mutableStateOf<SupportTicket?>(null) }
                var replyText by remember { mutableStateOf("") }

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item { Text("Refund Requests", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    if (refunds.isEmpty()) {
                        item { GlassCard(modifier = Modifier.fillMaxWidth()) { Text("No refund requests.") } }
                    } else {
                        items(refunds, key = { it.id }) { r ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text("TX: ${r.rechargeId} • ${PlansCatalog.formatPaise(r.amountPaise)}", fontWeight = FontWeight.Bold)
                                Text("Reason: ${r.reason}", style = MaterialTheme.typography.bodySmall)
                                Text("Status: ${r.statusEnum.name}", color = ext.cyanAccent, style = MaterialTheme.typography.labelSmall)
                                if (r.statusEnum == RefundStatus.REQUESTED) {
                                    Spacer(Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(onClick = { onProcessRefund(r, true, "Approved by admin") }) { Text("Approve & Credit") }
                                        OutlinedButton(onClick = { onProcessRefund(r, false, "Rejected after review") }) { Text("Reject") }
                                    }
                                }
                            }
                        }
                    }

                    item { Text("Support Tickets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    if (tickets.isEmpty()) {
                        item { GlassCard(modifier = Modifier.fillMaxWidth()) { Text("No support tickets.") } }
                    } else {
                        items(tickets, key = { it.id }) { t ->
                            GlassCard(modifier = Modifier.fillMaxWidth()) {
                                Text(t.subject, fontWeight = FontWeight.Bold)
                                Text(t.message, style = MaterialTheme.typography.bodySmall)
                                Text("Status: ${t.statusEnum.name}", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                                Spacer(Modifier.height(6.dp))
                                OutlinedButton(onClick = {
                                    replyTicket = t
                                    replyText = t.adminReply ?: ""
                                }) { Text("Reply / Resolve") }
                            }
                        }
                    }
                }

                if (replyTicket != null) {
                    val t = replyTicket!!
                    AlertDialog(
                        onDismissRequest = { replyTicket = null },
                        title = { Text("Reply to Ticket") },
                        text = {
                            OutlinedTextField(value = replyText, onValueChange = { replyText = it }, label = { Text("Admin Reply") }, minLines = 2)
                        },
                        confirmButton = {
                            Button(onClick = {
                                onReplyTicket(t, TicketStatus.RESOLVED, replyText)
                                replyTicket = null
                            }) { Text("Mark Resolved") }
                        },
                        dismissButton = { TextButton(onClick = { replyTicket = null }) { Text("Cancel") } },
                    )
                }
            }

            // 4: PROVIDERS, COMMISSIONS, COUPONS & AUDIT LOGS
            4 -> {
                val config = (configState as? UiState.Success)?.data ?: AdminConfig()
                var providerName by remember(config.providerName) { mutableStateOf(config.providerName) }
                var sandboxMode by remember(config.sandboxMode) { mutableStateOf(config.sandboxMode) }
                var jioBps by remember(config.jioCommissionBps) { mutableStateOf(config.jioCommissionBps.toString()) }
                var airtelBps by remember(config.airtelCommissionBps) { mutableStateOf(config.airtelCommissionBps.toString()) }
                var viBps by remember(config.viCommissionBps) { mutableStateOf(config.viCommissionBps.toString()) }
                var bsnlBps by remember(config.bsnlCommissionBps) { mutableStateOf(config.bsnlCommissionBps.toString()) }

                var newCouponCode by remember { mutableStateOf("") }
                var newCouponDiscount by remember { mutableStateOf("25") }

                val logs = (auditLogsState as? UiState.Success)?.data.orEmpty()

                LazyColumn(
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
                            Text("Provider & Commission Config", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            OutlinedTextField(value = providerName, onValueChange = { providerName = it }, label = { Text("Provider Adapter Name") }, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.height(8.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Sandbox Mode (Safe Simulation)")
                                Switch(checked = sandboxMode, onCheckedChange = { sandboxMode = it })
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = jioBps, onValueChange = { jioBps = it.filter(Char::isDigit) }, label = { Text("Jio bps") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = airtelBps, onValueChange = { airtelBps = it.filter(Char::isDigit) }, label = { Text("Airtel bps") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(6.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = viBps, onValueChange = { viBps = it.filter(Char::isDigit) }, label = { Text("Vi bps") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = bsnlBps, onValueChange = { bsnlBps = it.filter(Char::isDigit) }, label = { Text("BSNL bps") }, modifier = Modifier.weight(1f))
                            }
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    onSaveConfig(
                                        config.copy(
                                            providerName = providerName,
                                            sandboxMode = sandboxMode,
                                            jioCommissionBps = (jioBps.toLongOrNull() ?: 250L).coerceIn(0L, 1500L),
                                            airtelCommissionBps = (airtelBps.toLongOrNull() ?: 220L).coerceIn(0L, 1500L),
                                            viCommissionBps = (viBps.toLongOrNull() ?: 280L).coerceIn(0L, 1500L),
                                            bsnlCommissionBps = (bsnlBps.toLongOrNull() ?: 350L).coerceIn(0L, 1500L),
                                        )
                                    )
                                },
                                modifier = Modifier.fillMaxWidth(),
                                colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                            ) { Text("Save Provider Settings", fontWeight = FontWeight.Bold) }
                        }
                    }

                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("Create / Update Coupon", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(value = newCouponCode, onValueChange = { newCouponCode = it.uppercase() }, label = { Text("Code (e.g. HUB40)") }, modifier = Modifier.weight(1f))
                                OutlinedTextField(value = newCouponDiscount, onValueChange = { newCouponDiscount = it.filter(Char::isDigit) }, label = { Text("Off (₹)") }, modifier = Modifier.weight(0.7f))
                            }
                            Spacer(Modifier.height(8.dp))
                            Button(onClick = {
                                val offPaise = (newCouponDiscount.toLongOrNull() ?: 0L) * 100L
                                if (newCouponCode.trim().length >= 3 && offPaise > 0) {
                                    onSaveCoupon(
                                        CouponOffer(
                                            code = newCouponCode.trim(),
                                            title = "Flat ₹${offPaise / 100} Off",
                                            description = "Admin created offer valid on all services.",
                                            discountPaise = offPaise,
                                            minOrderPaise = 10000L,
                                            serviceScope = "ALL",
                                            active = true,
                                        )
                                    )
                                    newCouponCode = ""
                                }
                            }) { Text("Save Coupon") }
                        }
                    }

                    item { Text("Immutable Audit Logs", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold) }
                    items(logs, key = { it.id }) { log ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("${log.action} • ${log.targetCollection}/${log.targetId}", fontWeight = FontWeight.Bold)
                            Text(log.details, style = MaterialTheme.typography.bodySmall)
                            Text("Actor: ${log.actorEmail}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }

    if (reconcileTarget != null) {
        val target = reconcileTarget!!
        AlertDialog(
            onDismissRequest = { reconcileTarget = null },
            title = { Text("Manual Reconciliation") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("TX: ${target.id} (${PlansCatalog.formatPaise(target.payablePaise)})")
                    OutlinedTextField(
                        value = reconcileNote,
                        onValueChange = { reconcileNote = it },
                        label = { Text("Audit Reason / Note") },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Button(onClick = {
                        onReconcile(target, TxStatus.SUCCESS, reconcileNote)
                        reconcileTarget = null
                    }) { Text("Success") }
                    OutlinedButton(onClick = {
                        onReconcile(target, TxStatus.REVERSED, reconcileNote)
                        reconcileTarget = null
                    }) { Text("Reverse") }
                }
            },
            dismissButton = { TextButton(onClick = { reconcileTarget = null }) { Text("Cancel") } },
        )
    }

    if (walletAdjustTarget != null) {
        val u = walletAdjustTarget!!
        AlertDialog(
            onDismissRequest = { walletAdjustTarget = null },
            title = { Text("Adjust Wallet • ${u.displayName}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Current: ${PlansCatalog.formatPaise(u.walletBalancePaise)}")
                    OutlinedTextField(
                        value = walletDeltaRupees,
                        onValueChange = { walletDeltaRupees = it },
                        label = { Text("Delta in ₹ (e.g. 100 or -50)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    )
                    OutlinedTextField(
                        value = walletReason,
                        onValueChange = { walletReason = it },
                        label = { Text("Audit Reason") },
                    )
                }
            },
            confirmButton = {
                Button(onClick = {
                    val deltaPaise = (walletDeltaRupees.toLongOrNull() ?: 0L) * 100L
                    if (deltaPaise != 0L) {
                        onAdjustWallet(u, deltaPaise, walletReason)
                        walletAdjustTarget = null
                    }
                }) { Text("Apply") }
            },
            dismissButton = { TextButton(onClick = { walletAdjustTarget = null }) { Text("Cancel") } },
        )
    }
}
