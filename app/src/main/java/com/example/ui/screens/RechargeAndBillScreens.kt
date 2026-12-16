package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.example.data.CouponOffer
import com.example.data.PaymentMethod
import com.example.data.PlanCategory
import com.example.data.PlansCatalog
import com.example.data.RechargeOrder
import com.example.data.RechargePlan
import com.example.data.ServiceType
import com.example.data.TxStatus
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.ModePill
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalRechargeColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RechargeServiceScreen(
    serviceType: ServiceType,
    walletBalancePaise: Long,
    coupons: List<CouponOffer>,
    initialSubscriberNumber: String,
    initialCircle: String,
    preAppliedCoupon: CouponOffer?,
    isBusy: Boolean,
    lastCompletedOrder: RechargeOrder?,
    onClearLastOrder: () -> Unit,
    onSubmitRecharge: (
        serviceType: ServiceType,
        operatorName: String,
        circle: String?,
        subscriberNumber: String,
        planTitle: String?,
        amountPaise: Long,
        discountPaise: Long,
        couponCode: String?,
        paymentMethod: PaymentMethod,
    ) -> Unit,
    onReconcileOrder: (RechargeOrder) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = {
        onClearLastOrder()
        onBack()
    })

    val ext = LocalRechargeColors.current
    val operators = PlansCatalog.serviceOperators[serviceType] ?: listOf("Jio", "Airtel", "Vi", "BSNL")

    var selectedOperator by remember(serviceType) { mutableStateOf(operators.first()) }
    var selectedCircle by remember(initialCircle) {
        mutableStateOf(initialCircle.ifBlank { PlansCatalog.telecomCircles.first() })
    }
    var circleMenuExpanded by remember { mutableStateOf(false) }

    var subscriberNumber by remember(serviceType) {
        mutableStateOf(
            if (serviceType == ServiceType.MOBILE_PREPAID || serviceType == ServiceType.MOBILE_POSTPAID) {
                initialSubscriberNumber
            } else {
                ""
            }
        )
    }
    var selectedCategory by remember { mutableStateOf(PlanCategory.UNLIMITED) }
    var selectedPlan by remember(serviceType) { mutableStateOf<RechargePlan?>(null) }
    var customAmountRupees by remember(serviceType) { mutableStateOf("") }
    var detailPlan by remember { mutableStateOf<RechargePlan?>(null) }
    var selectedCoupon by remember(preAppliedCoupon) { mutableStateOf(preAppliedCoupon) }
    var selectedPayment by remember { mutableStateOf(PaymentMethod.WALLET) }
    var showConfirmDialog by remember { mutableStateOf(false) }
    var validationError by remember { mutableStateOf<String?>(null) }

    val availablePlans = remember(serviceType, selectedOperator, selectedCategory) {
        when (serviceType) {
            ServiceType.MOBILE_PREPAID -> PlansCatalog.mobilePlans.filter {
                it.operator.equals(selectedOperator, ignoreCase = true) && it.category == selectedCategory
            }
            ServiceType.DTH -> PlansCatalog.quickDthPlans
            else -> emptyList()
        }
    }

    val amountPaise: Long = remember(selectedPlan, customAmountRupees) {
        selectedPlan?.amountPaise ?: ((customAmountRupees.toDoubleOrNull() ?: 0.0) * 100).toLong()
    }

    val discountPaise: Long = remember(selectedCoupon, amountPaise, serviceType) {
        val c = selectedCoupon
        if (c != null && c.active && amountPaise >= c.minOrderPaise &&
            (c.serviceScope == "ALL" || c.serviceScope == serviceType.name)
        ) {
            c.discountPaise.coerceAtMost(amountPaise)
        } else {
            0L
        }
    }
    val payablePaise = (amountPaise - discountPaise).coerceAtLeast(0L)

    if (lastCompletedOrder != null) {
        RechargeReceiptView(
            order = lastCompletedOrder,
            onReconcile = { onReconcileOrder(lastCompletedOrder) },
            onNewOrder = { onClearLastOrder() },
            onDone = {
                onClearLastOrder()
                onBack()
            },
        )
        return
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(
                onClick = onBack,
                modifier = Modifier.testTag("recharge_back_button"),
            ) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
            }
            Spacer(Modifier.width(4.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = serviceType.label,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = "Wallet: ${PlansCatalog.formatPaise(walletBalancePaise)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = ext.cyanAccent,
                )
            }
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .testTag("recharge_lazy_list"),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item { DemoModeBanner(sandboxMode = true) }

            // Operator Selection
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Select Operator / Provider",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(operators) { op ->
                            val selected = op == selectedOperator
                            FilterChip(
                                selected = selected,
                                onClick = {
                                    selectedOperator = op
                                    selectedPlan = null
                                },
                                label = { Text(op, fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium) },
                                modifier = Modifier.testTag("operator_chip_${op.lowercase().replace(" ", "_")}"),
                            )
                        }
                    }

                    if (serviceType == ServiceType.MOBILE_PREPAID || serviceType == ServiceType.MOBILE_POSTPAID) {
                        Spacer(Modifier.height(12.dp))
                        ExposedDropdownMenuBox(
                            expanded = circleMenuExpanded,
                            onExpandedChange = { circleMenuExpanded = !circleMenuExpanded },
                        ) {
                            OutlinedTextField(
                                value = selectedCircle,
                                onValueChange = {},
                                readOnly = true,
                                label = { Text("Telecom Circle") },
                                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = circleMenuExpanded) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .menuAnchor(MenuAnchorType.PrimaryNotEditable),
                            )
                            ExposedDropdownMenu(
                                expanded = circleMenuExpanded,
                                onDismissRequest = { circleMenuExpanded = false },
                            ) {
                                PlansCatalog.telecomCircles.forEach { circle ->
                                    DropdownMenuItem(
                                        text = { Text(circle) },
                                        onClick = {
                                            selectedCircle = circle
                                            circleMenuExpanded = false
                                        },
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))
                    val fieldLabel = when (serviceType) {
                        ServiceType.MOBILE_PREPAID, ServiceType.MOBILE_POSTPAID -> "10-digit Mobile Number"
                        ServiceType.DTH -> "DTH Subscriber / VC Number"
                        ServiceType.DATA_CARD -> "Data Card Number"
                        ServiceType.ELECTRICITY -> "Consumer Number / CA ID"
                        ServiceType.GAS -> "BP / Customer Number"
                        ServiceType.BROADBAND -> "Account / Landline ID"
                    }
                    OutlinedTextField(
                        value = subscriberNumber,
                        onValueChange = {
                            val maxLen = if (serviceType == ServiceType.MOBILE_PREPAID || serviceType == ServiceType.MOBILE_POSTPAID) 10 else 20
                            if (it.length <= maxLen) {
                                subscriberNumber = it
                                validationError = null
                            }
                        },
                        label = { Text(fieldLabel) },
                        supportingText = {
                            if (serviceType == ServiceType.MOBILE_PREPAID) {
                                Text("Demo tip: suffix 999 simulates Pending; 000 simulates Failed.")
                            }
                        },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = if (serviceType == ServiceType.MOBILE_PREPAID || serviceType == ServiceType.MOBILE_POSTPAID || serviceType == ServiceType.DTH) {
                                KeyboardType.Number
                            } else {
                                KeyboardType.Text
                            }
                        ),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("subscriber_number_input"),
                    )
                }
            }

            // Plan Browser or Custom Bill Amount
            if (availablePlans.isNotEmpty()) {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(
                            text = if (serviceType == ServiceType.MOBILE_PREPAID) "Browse $selectedOperator Plans" else "Popular DTH Packs",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (serviceType == ServiceType.MOBILE_PREPAID) {
                            Spacer(Modifier.height(8.dp))
                            val categories = PlanCategory.entries
                            TabRow(
                                selectedTabIndex = categories.indexOf(selectedCategory),
                                containerColor = Color.Transparent,
                            ) {
                                categories.forEach { cat ->
                                    Tab(
                                        selected = selectedCategory == cat,
                                        onClick = { selectedCategory = cat },
                                        text = { Text(cat.label) },
                                        modifier = Modifier.testTag("plan_cat_${cat.name.lowercase()}"),
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            availablePlans.forEach { plan ->
                                val isPicked = selectedPlan?.id == plan.id
                                Surface(
                                    onClick = {
                                        selectedPlan = plan
                                        customAmountRupees = (plan.amountPaise / 100).toString()
                                        validationError = null
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isPicked) ext.cyanAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = BorderStroke(
                                        1.dp,
                                        if (isPicked) ext.cyanAccent else ext.glassBorder,
                                    ),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("plan_card_${plan.id}"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "${PlansCatalog.formatPaise(plan.amountPaise)} • ${plan.title}",
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                color = if (isPicked) ext.cyanAccent else MaterialTheme.colorScheme.onSurface,
                                            )
                                            Text(
                                                text = "Validity: ${plan.validity} | Data: ${plan.dataBenefit}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = plan.highlights,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        IconButton(onClick = { detailPlan = plan }) {
                                            Icon(Icons.Rounded.Info, contentDescription = "Plan Details", tint = ext.cyanAccent)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Custom Amount & Coupon
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = if (availablePlans.isEmpty()) "Bill / Recharge Amount" else "Or Enter Custom Amount",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = customAmountRupees,
                        onValueChange = { input ->
                            if (input.all { it.isDigit() } && input.length <= 5) {
                                customAmountRupees = input
                                selectedPlan = null
                                validationError = null
                            }
                        },
                        label = { Text("Amount (₹)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("recharge_amount_input"),
                    )

                    val eligibleCoupons = coupons.ifEmpty { PlansCatalog.defaultCoupons }.filter { it.active }
                    if (eligibleCoupons.isNotEmpty()) {
                        Spacer(Modifier.height(12.dp))
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Apply Promo Coupon", style = MaterialTheme.typography.labelLarge)
                        }
                        Spacer(Modifier.height(6.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(eligibleCoupons) { coupon ->
                                val applied = selectedCoupon?.code == coupon.code
                                FilterChip(
                                    selected = applied,
                                    onClick = {
                                        selectedCoupon = if (applied) null else coupon
                                    },
                                    label = {
                                        Text("${coupon.code} (-${PlansCatalog.formatPaise(coupon.discountPaise)})")
                                    },
                                )
                            }
                        }
                    }
                }
            }

            // Payment Method Selection (Zero PCI storage — delegates to gateway or Demo Wallet)
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = "Payment Method",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                    Spacer(Modifier.height(10.dp))
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        PaymentMethod.entries.forEach { method ->
                            val picked = selectedPayment == method
                            val icon = when (method) {
                                PaymentMethod.WALLET -> Icons.Rounded.AccountBalanceWallet
                                PaymentMethod.RAZORPAY_UPI -> Icons.Rounded.QrCode2
                                PaymentMethod.RAZORPAY_CARD -> Icons.Rounded.CreditCard
                                PaymentMethod.RAZORPAY_NETBANKING -> Icons.Rounded.AccountBalance
                            }
                            Surface(
                                onClick = { selectedPayment = method },
                                shape = RoundedCornerShape(14.dp),
                                color = if (picked) ext.cyanAccent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                border = BorderStroke(1.dp, if (picked) ext.cyanAccent else ext.glassBorder),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("payment_method_${method.name.lowercase()}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(icon, contentDescription = null, tint = if (picked) ext.cyanAccent else MaterialTheme.colorScheme.onSurfaceVariant)
                                        Spacer(Modifier.width(10.dp))
                                        Column {
                                            Text(method.label, fontWeight = FontWeight.SemiBold)
                                            Text(
                                                text = if (method == PaymentMethod.WALLET) {
                                                    "Available: ${PlansCatalog.formatPaise(walletBalancePaise)}"
                                                } else {
                                                    "Razorpay Checkout (Demo Sandbox unless live key configured)"
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                    if (picked) {
                                        Icon(Icons.Rounded.CheckCircle, contentDescription = "Selected", tint = ext.cyanAccent)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Bottom Checkout Bar
        Surface(
            tonalElevation = 8.dp,
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, ext.glassBorder),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                if (validationError != null) {
                    Text(
                        text = validationError!!,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .padding(bottom = 8.dp)
                            .testTag("recharge_validation_error"),
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                Column {
                    Text(
                        text = if (discountPaise > 0) "Payable (Saved ${PlansCatalog.formatPaise(discountPaise)})" else "Total Payable",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = PlansCatalog.formatPaise(payablePaise),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = ext.cyanAccent,
                    )
                }
                Button(
                    onClick = {
                        val subErr = PlansCatalog.validateSubscriberId(serviceType, subscriberNumber)
                        val amtErr = PlansCatalog.validateAmountPaise(amountPaise)
                        when {
                            subErr != null -> validationError = subErr
                            amtErr != null -> validationError = amtErr
                            selectedPayment == PaymentMethod.WALLET && walletBalancePaise < payablePaise ->
                                validationError = "Insufficient demo wallet balance. Add money or switch payment method."
                            else -> {
                                validationError = null
                                showConfirmDialog = true
                            }
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("proceed_pay_button"),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = ext.cyanAccent,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                    ),
                ) {
                    if (isBusy) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Proceed to Pay", fontWeight = FontWeight.Bold)
                    }
                }
            }
            }
        }
    }

    if (detailPlan != null) {
        val p = detailPlan!!
        AlertDialog(
            onDismissRequest = { detailPlan = null },
            title = { Text("${p.operator} • ${PlansCatalog.formatPaise(p.amountPaise)}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Plan: ${p.title}", fontWeight = FontWeight.SemiBold)
                    Text("Validity: ${p.validity}")
                    Text("Benefit: ${p.dataBenefit}")
                    Text("Details: ${p.highlights}")
                }
            },
            confirmButton = {
                Button(onClick = {
                    selectedPlan = p
                    customAmountRupees = (p.amountPaise / 100).toString()
                    detailPlan = null
                }) { Text("Select Plan") }
            },
            dismissButton = {
                TextButton(onClick = { detailPlan = null }) { Text("Close") }
            },
        )
    }

    if (showConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showConfirmDialog = false },
            title = { Text("Confirm ${serviceType.shortLabel} Order", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Operator: $selectedOperator")
                    Text("Subscriber: $subscriberNumber")
                    if (selectedPlan != null) Text("Plan: ${selectedPlan!!.title}")
                    Text("Amount: ${PlansCatalog.formatPaise(amountPaise)}")
                    if (discountPaise > 0) Text("Coupon (${selectedCoupon?.code}): -${PlansCatalog.formatPaise(discountPaise)}", color = ext.success)
                    Text("Payable: ${PlansCatalog.formatPaise(payablePaise)}", fontWeight = FontWeight.Bold)
                    Text("Payment: ${selectedPayment.label}")
                    Spacer(Modifier.height(4.dp))
                    Text(
                        "DEMO SANDBOX MODE: This simulates a provider request with idempotency protection. No real money or telecom recharge will be executed.",
                        style = MaterialTheme.typography.bodySmall,
                        color = ext.warning,
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showConfirmDialog = false
                        onSubmitRecharge(
                            serviceType,
                            selectedOperator,
                            if (serviceType == ServiceType.MOBILE_PREPAID || serviceType == ServiceType.MOBILE_POSTPAID) selectedCircle else null,
                            subscriberNumber.trim(),
                            selectedPlan?.title,
                            amountPaise,
                            discountPaise,
                            if (discountPaise > 0) selectedCoupon?.code else null,
                            selectedPayment,
                        )
                    },
                    modifier = Modifier.testTag("confirm_recharge_button"),
                ) {
                    Text("Confirm Demo Pay")
                }
            },
            dismissButton = {
                TextButton(onClick = { showConfirmDialog = false }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun RechargeReceiptView(
    order: RechargeOrder,
    onReconcile: () -> Unit,
    onNewOrder: () -> Unit,
    onDone: () -> Unit,
) {
    val ext = LocalRechargeColors.current
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
        contentAlignment = Alignment.Center,
    ) {
        GlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 520.dp),
            accentBorder = true,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                StatusBadge(order.statusEnum)
                ModePill(order.modeEnum)
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = PlansCatalog.formatPaise(order.payablePaise),
                style = MaterialTheme.typography.displayMedium,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = "${order.operatorName} • ${order.serviceTypeEnum.label}",
                style = MaterialTheme.typography.titleMedium,
                color = ext.cyanAccent,
            )
            Spacer(Modifier.height(12.dp))
            Text("Transaction ID: ${order.id}", style = MaterialTheme.typography.labelSmall)
            Text("Subscriber: ${order.subscriberNumber}", style = MaterialTheme.typography.bodyMedium)
            Text("Idempotency Key: ${order.idempotencyKey}", style = MaterialTheme.typography.labelSmall)
            if (!order.providerRef.isNullOrBlank()) {
                Text("Provider Ref: ${order.providerRef}", style = MaterialTheme.typography.labelSmall)
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = order.statusMessage ?: "Processed in Demo Sandbox Mode.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(18.dp))
            if (order.statusEnum == TxStatus.PENDING) {
                OutlinedButton(
                    onClick = onReconcile,
                    modifier = Modifier.fillMaxWidth().height(48.dp),
                ) {
                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Check Status / Reconcile")
                }
                Spacer(Modifier.height(8.dp))
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onNewOrder,
                    modifier = Modifier.weight(1f).height(48.dp),
                ) { Text("New Order") }
                Button(
                    onClick = onDone,
                    modifier = Modifier.weight(1f).height(48.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) { Text("Done", fontWeight = FontWeight.Bold) }
            }
        }
    }
}
