package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AdminPanelSettings
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.ElectricBolt
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.LocalOffer
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Router
import androidx.compose.material.icons.rounded.SimCard
import androidx.compose.material.icons.rounded.SupportAgent
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.AppNotification
import com.example.data.PlansCatalog
import com.example.data.RechargeOrder
import com.example.data.ServiceType
import com.example.data.TxStatus
import com.example.data.UserProfile
import com.example.ui.components.AnimatedLightningLogo
import com.example.ui.components.DemoModeBanner
import com.example.ui.components.GlassCard
import com.example.ui.components.ShimmerSkeletonCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.LocalRechargeColors
import com.example.viewmodel.UiState

private data class ServiceTile(
    val type: ServiceType,
    val title: String,
    val icon: ImageVector,
    val testTag: String,
)

@Composable
fun HomeDashboardScreen(
    userProfileState: UiState<UserProfile?>,
    rechargesState: UiState<List<RechargeOrder>>,
    notificationsState: UiState<List<AppNotification>>,
    isAdmin: Boolean,
    onOpenService: (ServiceType) -> Unit,
    onOpenAddMoney: () -> Unit,
    onOpenWallet: () -> Unit,
    onOpenOffers: () -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenSupport: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenAdmin: () -> Unit,
    onReconcileOrder: (RechargeOrder) -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    val unreadCount = (notificationsState as? UiState.Success)?.data?.count { !it.read } ?: 0

    val services = listOf(
        ServiceTile(ServiceType.MOBILE_PREPAID, "Prepaid", Icons.Rounded.PhoneAndroid, "service_prepaid"),
        ServiceTile(ServiceType.MOBILE_POSTPAID, "Postpaid", Icons.AutoMirrored.Rounded.ReceiptLong, "service_postpaid"),
        ServiceTile(ServiceType.DTH, "DTH", Icons.Rounded.Tv, "service_dth"),
        ServiceTile(ServiceType.DATA_CARD, "Data Card", Icons.Rounded.SimCard, "service_datacard"),
        ServiceTile(ServiceType.ELECTRICITY, "Electricity", Icons.Rounded.ElectricBolt, "service_electricity"),
        ServiceTile(ServiceType.GAS, "Gas Bill", Icons.Rounded.LocalFireDepartment, "service_gas"),
        ServiceTile(ServiceType.BROADBAND, "Broadband", Icons.Rounded.Router, "service_broadband"),
    )

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .widthIn(max = 720.dp)
            .testTag("home_lazy_list"),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        // Header Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AnimatedLightningLogo(size = 42.dp)
                    Spacer(Modifier.width(10.dp))
                    Column {
                        Text(
                            text = "RECHARGE HUB",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        val name = (userProfileState as? UiState.Success)?.data?.displayName ?: "Welcome"
                        Text(
                            text = "Hello, $name",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isAdmin) {
                        IconButton(
                            onClick = onOpenAdmin,
                            modifier = Modifier.testTag("home_admin_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AdminPanelSettings,
                                contentDescription = "Admin Console",
                                tint = ext.cyanAccent,
                            )
                        }
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier.testTag("home_notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (unreadCount > 0) {
                                    Badge { Text(unreadCount.toString()) }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Notifications,
                                contentDescription = "Notifications",
                            )
                        }
                    }
                }
            }
        }

        // Demo Sandbox Indicator
        item {
            DemoModeBanner(sandboxMode = true)
        }

        // Hero Wallet Balance Card
        item {
            val balancePaise = (userProfileState as? UiState.Success)?.data?.walletBalancePaise ?: 0L
            GlassCard(
                modifier = Modifier.fillMaxWidth(),
                accentBorder = true,
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_fintech_1797398752796),
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .matchParentSize()
                            .clip(RoundedCornerShape(16.dp))
                            .alpha(if (ext.isDark) 0.28f else 0.14f),
                    )
                    Column(modifier = Modifier.padding(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Rounded.AccountBalanceWallet,
                                    contentDescription = null,
                                    tint = ext.cyanAccent,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = "Demo Wallet Balance",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.SemiBold,
                                )
                            }
                            TextButton(onClick = onOpenWallet) {
                                Text("Ledger", color = ext.cyanAccent)
                            }
                        }

                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = PlansCatalog.formatPaise(balancePaise),
                            style = MaterialTheme.typography.displayMedium,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag("home_wallet_balance"),
                        )
                        Spacer(Modifier.height(14.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = onOpenAddMoney,
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_add_money_button"),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = ext.cyanAccent,
                                    contentColor = MaterialTheme.colorScheme.onPrimary,
                                ),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Add Money", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { onOpenService(ServiceType.MOBILE_PREPAID) },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("home_quick_recharge_button"),
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Quick Recharge")
                            }
                        }
                    }
                }
            }
        }

        // All Recharge & Utility Services Grid (4 columns x 2 rows)
        item {
            Text(
                text = "Recharges & Utility Bills",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(10.dp))
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                val rows = (services + null).chunked(4)
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    rows.forEach { rowItems ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            rowItems.forEach { tile ->
                                if (tile != null) {
                                    ServiceGridItem(
                                        title = tile.title,
                                        icon = tile.icon,
                                        testTag = tile.testTag,
                                        onClick = { onOpenService(tile.type) },
                                        modifier = Modifier.weight(1f),
                                    )
                                } else {
                                    ServiceGridItem(
                                        title = "Offers",
                                        icon = Icons.Rounded.LocalOffer,
                                        testTag = "service_offers",
                                        onClick = onOpenOffers,
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Tools Row (Support & Offers)
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                GlassCard(
                    onClick = onOpenOffers,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_offers_card"),
                ) {
                    Icon(Icons.Rounded.LocalOffer, contentDescription = null, tint = ext.cyanAccent)
                    Spacer(Modifier.height(6.dp))
                    Text("Offers & Coupons", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Save on recharges", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                GlassCard(
                    onClick = onOpenSupport,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_support_card"),
                ) {
                    Icon(Icons.Rounded.SupportAgent, contentDescription = null, tint = ext.blueAccent)
                    Spacer(Modifier.height(6.dp))
                    Text("24x7 Support", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                    Text("Tickets & Help", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }

        // Recent Activity & Live Tracking
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "Recent Recharges & Bills",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                TextButton(onClick = onOpenHistory) {
                    Text("View All", color = ext.cyanAccent)
                }
            }
        }

        when (rechargesState) {
            is UiState.Loading -> {
                items(2) { ShimmerSkeletonCard() }
            }
            is UiState.Error -> {
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Text(rechargesState.message, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
            is UiState.Success -> {
                val recent = rechargesState.data.take(4)
                if (recent.isEmpty()) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                            ) {
                                Icon(
                                    Icons.Rounded.Bolt,
                                    contentDescription = null,
                                    tint = ext.cyanAccent,
                                    modifier = Modifier.size(32.dp),
                                )
                                Spacer(Modifier.height(8.dp))
                                Text("No recharges yet", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                                Text(
                                    "Add demo money to your wallet or tap any service above to try a simulated recharge.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center,
                                )
                            }
                        }
                    }
                } else {
                    items(recent, key = { it.id }) { order ->
                        GlassCard(
                            onClick = onOpenHistory,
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
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = "${order.subscriberNumber} • ${PlansCatalog.formatPaise(order.payablePaise)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    StatusBadge(order.statusEnum)
                                    if (order.statusEnum == TxStatus.PENDING) {
                                        TextButton(
                                            onClick = { onReconcileOrder(order) },
                                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                        ) {
                                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(14.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Check Status", style = MaterialTheme.typography.labelSmall)
                                        }
                                    }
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
private fun ServiceGridItem(
    title: String,
    icon: ImageVector,
    testTag: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val ext = LocalRechargeColors.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp, horizontal = 4.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(CircleShape)
                .background(
                    Brush.linearGradient(
                        listOf(ext.cyanAccent.copy(alpha = 0.22f), ext.blueAccent.copy(alpha = 0.22f))
                    )
                ),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = ext.cyanAccent,
                modifier = Modifier.size(24.dp),
            )
        }
        Spacer(Modifier.height(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            textAlign = TextAlign.Center,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}
