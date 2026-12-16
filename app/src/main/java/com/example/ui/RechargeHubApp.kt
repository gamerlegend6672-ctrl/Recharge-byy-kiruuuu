package com.example.ui

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.WifiOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.R
import com.example.data.CouponOffer
import com.example.data.RechargeRepository
import com.example.data.ServiceType
import com.example.data.ThemePreference
import com.example.data.UserAppPreferences
import com.example.data.UserPreferencesRepository
import com.example.data.authStateFlow
import com.example.data.safeEnum
import com.example.data.signOutUser
import com.example.ui.components.FintechBackdrop
import com.example.ui.screens.AddMoneyScreen
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerSupportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NotificationsScreen
import com.example.ui.screens.OffersCouponsScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RechargeServiceScreen
import com.example.ui.screens.SplashScreen
import com.example.ui.screens.TransactionsHistoryScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.LocalRechargeColors
import com.example.ui.theme.RechargeHubTheme
import com.example.viewmodel.RechargeViewModel
import com.example.viewmodel.UiState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

object Routes {
    const val HOME = "home"
    const val HISTORY = "history"
    const val WALLET = "wallet"
    const val PROFILE = "profile"
    const val RECHARGE = "recharge/{serviceType}"
    const val ADD_MONEY = "add_money"
    const val OFFERS = "offers"
    const val NOTIFICATIONS = "notifications"
    const val SUPPORT = "support"
    const val ADMIN = "admin"

    fun rechargeRoute(serviceType: ServiceType) = "recharge/${serviceType.name}"
}

private data class BottomNavTab(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

@Composable
fun RechargeHubRoot(auth: FirebaseAuth = Firebase.auth) {
    val context = LocalContext.current
    val prefsRepo = remember(context) { UserPreferencesRepository(context.applicationContext) }
    val appPrefs by prefsRepo.preferencesFlow.collectAsStateWithLifecycle(initialValue = UserAppPreferences())
    val scope = rememberCoroutineScope()

    val darkTheme = when (appPrefs.themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
    }

    var showSplash by remember { mutableStateOf(true) }
    var sessionOnboardingDone by remember { mutableStateOf(false) }

    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)

    RechargeHubTheme(darkTheme = darkTheme) {
        when {
            showSplash -> {
                SplashScreen(onFinished = { showSplash = false })
            }
            !appPrefs.onboardingCompleted && !sessionOnboardingDone -> {
                OnboardingScreen(
                    onComplete = {
                        sessionOnboardingDone = true
                        scope.launch { prefsRepo.setOnboardingCompleted(true) }
                    }
                )
            }
            currentUser == null -> {
                AuthScreen(onAuthSuccess = {})
            }
            else -> {
                val user = currentUser!!
                key(user.uid) {
                    AuthenticatedRechargeShell(
                        currentUserId = user.uid,
                        userEmail = user.email.orEmpty(),
                        userDisplayName = user.displayName.orEmpty(),
                        themePreference = appPrefs.themePreference,
                        onChangeTheme = { pref ->
                            scope.launch { prefsRepo.setThemePreference(pref) }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun rememberIsOnline(): Boolean {
    val context = LocalContext.current
    var isOnline by remember { mutableStateOf(true) }

    DisposableEffect(context) {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            onDispose {}
        } else {
            val activeCap = cm.getNetworkCapabilities(cm.activeNetwork)
            isOnline = activeCap?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true

            val callback = object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    isOnline = true
                }

                override fun onLost(network: Network) {
                    isOnline = false
                }
            }
            val request = NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            try {
                cm.registerNetworkCallback(request, callback)
            } catch (_: Exception) {
                // Keep default true if permission/service unavailable in unit tests
            }
            onDispose {
                try {
                    cm.unregisterNetworkCallback(callback)
                } catch (_: Exception) {
                }
            }
        }
    }
    return isOnline
}

@Composable
private fun AuthenticatedRechargeShell(
    currentUserId: String,
    userEmail: String,
    userDisplayName: String,
    themePreference: ThemePreference,
    onChangeTheme: (ThemePreference) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: RechargeViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                RechargeViewModel(
                    repository = RechargeRepository(db = db),
                    currentUserId = currentUserId,
                    userEmail = userEmail,
                    userDisplayName = userDisplayName,
                )
            }
        },
    )

    val profileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val rechargesState by viewModel.rechargesState.collectAsStateWithLifecycle()
    val ledgerState by viewModel.walletLedgerState.collectAsStateWithLifecycle()
    val couponsState by viewModel.couponsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val refundsState by viewModel.refundsState.collectAsStateWithLifecycle()
    val ticketsState by viewModel.ticketsState.collectAsStateWithLifecycle()
    val isAdmin by viewModel.isAdmin.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()
    val feedback by viewModel.feedback.collectAsStateWithLifecycle()
    val lastCompletedOrder by viewModel.lastCompletedOrder.collectAsStateWithLifecycle()

    val isOnline = rememberIsOnline()
    val snackbarHostState = remember { SnackbarHostState() }
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    var preAppliedCoupon by remember { mutableStateOf<CouponOffer?>(null) }

    LaunchedEffect(feedback) {
        feedback?.let {
            snackbarHostState.showSnackbar(it.message)
            viewModel.clearFeedback()
        }
    }

    val tabs = remember {
        listOf(
            BottomNavTab(Routes.HOME, "Home", Icons.Rounded.Home, Icons.Outlined.Home, "nav_home"),
            BottomNavTab(Routes.HISTORY, "History", Icons.Rounded.History, Icons.Outlined.History, "nav_history"),
            BottomNavTab(Routes.WALLET, "Wallet", Icons.Rounded.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_wallet"),
            BottomNavTab(Routes.PROFILE, "Profile", Icons.Rounded.Person, Icons.Outlined.Person, "nav_profile"),
        )
    }
    val showTopLevelNav = currentRoute in tabs.map { it.route }

    FintechBackdrop {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                containerColor = MaterialTheme.colorScheme.background.copy(alpha = 0f),
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                bottomBar = {
                    if (showTopLevelNav && !useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (showTopLevelNav && useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                            modifier = Modifier.fillMaxHeight(),
                        ) {
                            tabs.forEach { tab ->
                                val selected = currentRoute == tab.route
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.findStartDestination().id) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
                                    },
                                    label = { Text(tab.label) },
                                    modifier = Modifier.testTag(tab.testTag),
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f).fillMaxHeight(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        if (!isOnline) {
                            val ext = LocalRechargeColors.current
                            Surface(
                                color = ext.errorBg,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Icon(Icons.Rounded.WifiOff, contentDescription = null, tint = ext.errorAccent)
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = "Offline mode: Waiting for internet connection to sync Firestore transactions.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ext.errorAccent,
                                        fontWeight = FontWeight.SemiBold,
                                    )
                                }
                            }
                        }

                        NavHost(
                            navController = navController,
                            startDestination = Routes.HOME,
                            modifier = Modifier.weight(1f),
                        ) {
                            composable(Routes.HOME) {
                                HomeDashboardScreen(
                                    userProfileState = profileState,
                                    rechargesState = rechargesState,
                                    notificationsState = notificationsState,
                                    isAdmin = isAdmin,
                                    onOpenService = { st -> navController.navigate(Routes.rechargeRoute(st)) },
                                    onOpenAddMoney = { navController.navigate(Routes.ADD_MONEY) },
                                    onOpenWallet = { navController.navigate(Routes.WALLET) },
                                    onOpenOffers = { navController.navigate(Routes.OFFERS) },
                                    onOpenNotifications = { navController.navigate(Routes.NOTIFICATIONS) },
                                    onOpenSupport = { navController.navigate(Routes.SUPPORT) },
                                    onOpenHistory = { navController.navigate(Routes.HISTORY) },
                                    onOpenAdmin = { navController.navigate(Routes.ADMIN) },
                                    onReconcileOrder = { viewModel.reconcileOrder(it) },
                                )
                            }

                            composable(Routes.HISTORY) {
                                TransactionsHistoryScreen(
                                    rechargesState = rechargesState,
                                    onReconcileOrder = { viewModel.reconcileOrder(it) },
                                    onRequestRefund = { order, reason -> viewModel.requestRefund(order, reason) },
                                )
                            }

                            composable(Routes.WALLET) {
                                WalletScreen(
                                    profileState = profileState,
                                    ledgerState = ledgerState,
                                    onOpenAddMoney = { navController.navigate(Routes.ADD_MONEY) },
                                )
                            }

                            composable(Routes.PROFILE) {
                                ProfileSettingsScreen(
                                    profileState = profileState,
                                    userEmail = userEmail,
                                    isAdmin = isAdmin,
                                    themePreference = themePreference,
                                    onChangeTheme = onChangeTheme,
                                    onUpdateProfile = { name, phone, circle, verified ->
                                        viewModel.updateProfile(name, phone, circle, verified)
                                    },
                                    onOpenAdminConsole = { navController.navigate(Routes.ADMIN) },
                                    onSignOut = { signOutUser(credentialManager, scope) },
                                )
                            }

                            composable(
                                route = Routes.RECHARGE,
                                arguments = listOf(navArgument("serviceType") { type = NavType.StringType }),
                            ) { backStack ->
                                val stArg = backStack.arguments?.getString("serviceType")
                                val serviceType = safeEnum(stArg, ServiceType.MOBILE_PREPAID)
                                val profile = (profileState as? UiState.Success)?.data
                                RechargeServiceScreen(
                                    serviceType = serviceType,
                                    walletBalancePaise = profile?.walletBalancePaise ?: 0L,
                                    coupons = (couponsState as? UiState.Success)?.data.orEmpty(),
                                    initialSubscriberNumber = profile?.phoneNumber.orEmpty(),
                                    initialCircle = profile?.preferredCircle.orEmpty(),
                                    preAppliedCoupon = preAppliedCoupon,
                                    isBusy = isBusy,
                                    lastCompletedOrder = lastCompletedOrder,
                                    onClearLastOrder = { viewModel.clearLastOrder() },
                                    onSubmitRecharge = { st, op, circle, sub, planTitle, amt, disc, code, payMethod ->
                                        preAppliedCoupon = null
                                        viewModel.submitRecharge(st, op, circle, sub, planTitle, amt, disc, code, payMethod)
                                    },
                                    onReconcileOrder = { viewModel.reconcileOrder(it) },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.ADD_MONEY) {
                                AddMoneyScreen(
                                    isBusy = isBusy,
                                    onAddMoney = { amt, method -> viewModel.addMoney(amt, method) },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.OFFERS) {
                                OffersCouponsScreen(
                                    couponsState = couponsState,
                                    onApplyCoupon = { coupon ->
                                        preAppliedCoupon = coupon
                                        val targetService = safeEnum(coupon.serviceScope, ServiceType.MOBILE_PREPAID)
                                        navController.navigate(Routes.rechargeRoute(targetService))
                                    },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.NOTIFICATIONS) {
                                NotificationsScreen(
                                    notificationsState = notificationsState,
                                    onMarkRead = { viewModel.markNotificationRead(it) },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.SUPPORT) {
                                CustomerSupportScreen(
                                    ticketsState = ticketsState,
                                    isBusy = isBusy,
                                    onSubmitTicket = { subj, msg, tx -> viewModel.submitSupportTicket(subj, msg, tx) },
                                    onBack = { navController.popBackStack() },
                                )
                            }

                            composable(Routes.ADMIN) {
                                val usersState by viewModel.adminUsersState.collectAsStateWithLifecycle()
                                val allRechargesState by viewModel.adminRechargesState.collectAsStateWithLifecycle()
                                val allRefundsState by viewModel.adminRefundsState.collectAsStateWithLifecycle()
                                val allTicketsState by viewModel.adminTicketsState.collectAsStateWithLifecycle()
                                val configState by viewModel.adminConfigState.collectAsStateWithLifecycle()
                                val auditState by viewModel.adminAuditLogsState.collectAsStateWithLifecycle()

                                AdminConsoleScreen(
                                    isAdmin = isAdmin,
                                    usersState = usersState,
                                    rechargesState = allRechargesState,
                                    refundsState = allRefundsState,
                                    ticketsState = allTicketsState,
                                    couponsState = couponsState,
                                    configState = configState,
                                    auditLogsState = auditState,
                                    onReconcile = { o, st, note -> viewModel.adminReconcile(o, st, note) },
                                    onProcessRefund = { r, approve, note -> viewModel.adminProcessRefund(r, approve, note) },
                                    onAdjustWallet = { u, delta, reason -> viewModel.adminAdjustWallet(u, delta, reason) },
                                    onSaveCoupon = { viewModel.adminSaveCoupon(it) },
                                    onSaveConfig = { viewModel.adminSaveConfig(it) },
                                    onReplyTicket = { t, st, rep -> viewModel.adminReplyTicket(t, st, rep) },
                                    onSendNotification = { uid, title, body -> viewModel.adminSendNotification(uid, title, body) },
                                    onBack = { navController.popBackStack() },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
