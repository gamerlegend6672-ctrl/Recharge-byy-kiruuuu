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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.MarkEmailRead
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Verified
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AppNotification
import com.example.data.CouponOffer
import com.example.data.PlansCatalog
import com.example.data.SupportTicket
import com.example.data.ThemePreference
import com.example.data.UserProfile
import com.example.ui.components.GlassCard
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.theme.LocalRechargeColors
import com.example.viewmodel.UiState

@Composable
fun OffersCouponsScreen(
    couponsState: UiState<List<CouponOffer>>,
    onApplyCoupon: (CouponOffer) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = LocalRechargeColors.current
    val coupons = when (couponsState) {
        is UiState.Success -> couponsState.data.ifEmpty { PlansCatalog.defaultCoupons }
        else -> PlansCatalog.defaultCoupons
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Offers & Promo Coupons", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }
        items(coupons.filter { it.active }, key = { it.code }) { coupon ->
            GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(coupon.code, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = ext.cyanAccent)
                        }
                        Spacer(Modifier.height(4.dp))
                        Text(coupon.title, fontWeight = FontWeight.SemiBold)
                        Text(coupon.description, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(
                            text = "Min order: ${PlansCatalog.formatPaise(coupon.minOrderPaise)} • Scope: ${coupon.serviceScope}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Button(
                        onClick = { onApplyCoupon(coupon) },
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) {
                        Text("Use", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun NotificationsScreen(
    notificationsState: UiState<List<AppNotification>>,
    onMarkRead: (String) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = LocalRechargeColors.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Notifications", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        when (notificationsState) {
            is UiState.Loading -> items(3) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(notificationsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (notificationsState.data.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("You're all caught up! No notifications yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(notificationsState.data, key = { it.id }) { notif ->
                        GlassCard(
                            onClick = { if (!notif.read) onMarkRead(notif.id) },
                            accentBorder = !notif.read,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    Icon(
                                        imageVector = if (notif.read) Icons.Rounded.MarkEmailRead else Icons.Rounded.NotificationsActive,
                                        contentDescription = null,
                                        tint = if (notif.read) MaterialTheme.colorScheme.onSurfaceVariant else ext.cyanAccent,
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(notif.title, fontWeight = FontWeight.Bold)
                                        Text(notif.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                                if (!notif.read) {
                                    Text("NEW", style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent, fontWeight = FontWeight.Bold)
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
fun CustomerSupportScreen(
    ticketsState: UiState<List<SupportTicket>>,
    isBusy: Boolean,
    onSubmitTicket: (subject: String, message: String, relatedTxId: String?) -> Unit,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)
    val ext = LocalRechargeColors.current
    var subject by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var relatedTx by remember { mutableStateOf("") }
    var errMsg by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                }
                Text("Customer Support", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            }
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = ext.cyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Raise a Support Ticket", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                OutlinedTextField(
                    value = subject,
                    onValueChange = { subject = it; errMsg = null },
                    label = { Text("Subject") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("support_subject_input"),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = relatedTx,
                    onValueChange = { relatedTx = it },
                    label = { Text("Transaction ID (optional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = message,
                    onValueChange = { message = it; errMsg = null },
                    label = { Text("Describe your issue") },
                    minLines = 3,
                    modifier = Modifier.fillMaxWidth().testTag("support_message_input"),
                )
                if (errMsg != null) {
                    Spacer(Modifier.height(6.dp))
                    Text(errMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(Modifier.height(12.dp))
                Button(
                    onClick = {
                        if (subject.trim().length < 3 || message.trim().length < 5) {
                            errMsg = "Enter a subject (min 3 chars) and message (min 5 chars)."
                        } else {
                            onSubmitTicket(subject, message, relatedTx.ifBlank { null })
                            subject = ""
                            message = ""
                            relatedTx = ""
                        }
                    },
                    enabled = !isBusy,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("support_submit_button"),
                    colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                ) {
                    Text("Submit Ticket", fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            Text("Your Tickets", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }

        when (ticketsState) {
            is UiState.Loading -> items(2) { ShimmerSkeletonCard() }
            is UiState.Error -> item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(ticketsState.message, color = MaterialTheme.colorScheme.error)
                }
            }
            is UiState.Success -> {
                if (ticketsState.data.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Text("No support tickets yet.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                } else {
                    items(ticketsState.data, key = { it.id }) { ticket ->
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Text(ticket.subject, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                Text(ticket.statusEnum.name, style = MaterialTheme.typography.labelSmall, color = ext.cyanAccent)
                            }
                            Spacer(Modifier.height(4.dp))
                            Text(ticket.message, style = MaterialTheme.typography.bodySmall)
                            if (!ticket.adminReply.isNullOrBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text("Admin Reply: ${ticket.adminReply}", style = MaterialTheme.typography.bodySmall, color = ext.success)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProfileSettingsScreen(
    profileState: UiState<UserProfile?>,
    userEmail: String,
    isAdmin: Boolean,
    themePreference: ThemePreference,
    onChangeTheme: (ThemePreference) -> Unit,
    onUpdateProfile: (displayName: String, phone: String, circle: String, markVerified: Boolean) -> Unit,
    onOpenAdminConsole: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    val profile = (profileState as? UiState.Success)?.data
    var nameInput by remember(profile?.displayName) { mutableStateOf(profile?.displayName ?: "") }
    var phoneInput by remember(profile?.phoneNumber) { mutableStateOf(profile?.phoneNumber ?: "") }
    var circleInput by remember(profile?.preferredCircle) { mutableStateOf(profile?.preferredCircle ?: "Delhi NCR") }
    var showOtpDialog by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Text("Profile & Settings", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        }

        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), accentBorder = true) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Person, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(36.dp))
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(profile?.displayName ?: "Recharge Hub User", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        Text(userEmail, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    if (profile?.phoneVerified == true) {
                        Icon(Icons.Rounded.Verified, contentDescription = "Phone Verified", tint = ext.success)
                    }
                }

                Spacer(Modifier.height(14.dp))
                OutlinedTextField(
                    value = nameInput,
                    onValueChange = { nameInput = it },
                    label = { Text("Display Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(8.dp))
                OutlinedTextField(
                    value = phoneInput,
                    onValueChange = { if (it.length <= 10 && it.all(Char::isDigit)) phoneInput = it },
                    label = { Text("Linked Mobile Number") },
                    leadingIcon = { Icon(Icons.Rounded.PhoneAndroid, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedButton(
                        onClick = { showOtpDialog = true },
                        modifier = Modifier.weight(1f).height(48.dp).testTag("verify_phone_otp_button"),
                    ) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(if (profile?.phoneVerified == true) "Re-verify OTP" else "Verify OTP")
                    }
                    Button(
                        onClick = {
                            onUpdateProfile(nameInput, phoneInput, circleInput, profile?.phoneVerified == true)
                        },
                        modifier = Modifier.weight(1f).height(48.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = ext.cyanAccent, contentColor = MaterialTheme.colorScheme.onPrimary),
                    ) {
                        Text("Save Profile", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Theme Preference
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.DarkMode, contentDescription = null, tint = ext.cyanAccent)
                    Spacer(Modifier.width(8.dp))
                    Text("Appearance Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                }
                Spacer(Modifier.height(10.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    ThemePreference.entries.forEach { pref ->
                        FilterChip(
                            selected = themePreference == pref,
                            onClick = { onChangeTheme(pref) },
                            label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                            modifier = Modifier.testTag("theme_chip_${pref.name.lowercase()}"),
                        )
                    }
                }
            }
        }

        // Admin Console Entry (Only surfaced when verified admin)
        if (isAdmin) {
            item {
                GlassCard(
                    onClick = onOpenAdminConsole,
                    accentBorder = true,
                    modifier = Modifier.fillMaxWidth().testTag("profile_admin_console_card"),
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Rounded.AdminPanelSettings, contentDescription = null, tint = ext.cyanAccent, modifier = Modifier.size(28.dp))
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Admin Control Panel", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(
                                "Manage customers, wallets, transactions, refunds, provider API & audit logs.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }
        }

        // App Info & Sign Out
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Text("RECHARGE HUB • v${BuildConfig.VERSION_NAME}", fontWeight = FontWeight.Bold)
                Text("Package: ${BuildConfig.APPLICATION_ID}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("MADE BY KIRUU • Recharge. Pay. Enjoy.", style = MaterialTheme.typography.bodySmall, color = ext.cyanAccent)
                Spacer(Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(48.dp).testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text("Sign Out")
                }
            }
        }
    }

    if (showOtpDialog) {
        OtpVerificationDialog(
            initialPhone = phoneInput,
            onDismiss = { showOtpDialog = false },
            onVerified = { verifiedPhone ->
                phoneInput = verifiedPhone
                showOtpDialog = false
                onUpdateProfile(nameInput.ifBlank { "Recharge Hub User" }, verifiedPhone, circleInput, true)
            },
        )
    }
}
