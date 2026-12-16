package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.performTextReplacement
import com.example.data.AdminConfig
import com.example.data.ExecutionMode
import com.example.data.LedgerEntryType
import com.example.data.PaymentMethod
import com.example.data.PlansCatalog
import com.example.data.RechargeOrder
import com.example.data.ServiceType
import com.example.data.ThemePreference
import com.example.data.TxStatus
import com.example.data.UserProfile
import com.example.data.WalletLedgerEntry
import com.example.data.provider.DemoSandboxProviderAdapter
import com.example.data.provider.DuplicateRequestGuard
import com.example.data.provider.ProviderExecutionRequest
import com.example.ui.screens.AddMoneyScreen
import com.example.ui.screens.AdminConsoleScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.CustomerSupportScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.ProfileSettingsScreen
import com.example.ui.screens.RechargeServiceScreen
import com.example.ui.screens.TransactionsHistoryScreen
import com.example.ui.screens.WalletScreen
import com.example.ui.theme.RechargeHubTheme
import com.example.viewmodel.UiState
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class RechargeHubTests {

    @get:Rule
    val composeRule = createComposeRule()

    // --- 1. VALIDATION & CATALOG UNIT TESTS ---

    @Test
    fun `mobile number validation enforces Indian 10-digit rules`() {
        assertNull(PlansCatalog.validateIndianMobile("9876543210"))
        assertNull(PlansCatalog.validateIndianMobile("6000000000"))
        assertNotNull(PlansCatalog.validateIndianMobile(""))
        assertNotNull(PlansCatalog.validateIndianMobile("98765"))
        assertNotNull(PlansCatalog.validateIndianMobile("5876543210"))
        assertNotNull(PlansCatalog.validateIndianMobile("98765abcde"))
    }

    @Test
    fun `subscriber ID validation covers DTH, DataCard, Electricity, Gas, Broadband`() {
        assertNull(PlansCatalog.validateSubscriberId(ServiceType.DTH, "1234567890"))
        assertNotNull(PlansCatalog.validateSubscriberId(ServiceType.DTH, "123"))
        assertNull(PlansCatalog.validateSubscriberId(ServiceType.ELECTRICITY, "CA-9081234"))
        assertNotNull(PlansCatalog.validateSubscriberId(ServiceType.GAS, "12"))
        assertNull(PlansCatalog.validateSubscriberId(ServiceType.BROADBAND, "ACT90012"))
        assertNull(PlansCatalog.validateSubscriberId(ServiceType.DATA_CARD, "DC1234567890"))
    }

    @Test
    fun `amount validation enforces min and max bounds`() {
        assertNull(PlansCatalog.validateAmountPaise(29900L))
        assertNotNull(PlansCatalog.validateAmountPaise(500L))
        assertNotNull(PlansCatalog.validateAmountPaise(9_000_000L))
    }

    // --- 2. DUPLICATE REQUEST GUARD & PROVIDER ADAPTER TESTS ---

    @Test
    fun `duplicate request guard prevents accidental double submission`() {
        val guard = DuplicateRequestGuard(windowMillis = 45_000L)
        val fp = guard.buildFingerprint("user1", ServiceType.MOBILE_PREPAID, "9876543210", 29900L)
        assertTrue(guard.checkAndRegister(fp, nowMillis = 1000L))
        assertFalse(guard.checkAndRegister(fp, nowMillis = 15_000L))
        assertTrue(guard.checkAndRegister(fp, nowMillis = 50_000L))
    }

    @Test
    fun `demo sandbox provider returns deterministic FAILED, PENDING, and reconciled SUCCESS`() = runTest {
        val adapter = DemoSandboxProviderAdapter()

        val failRes = adapter.submitRecharge(
            ProviderExecutionRequest("tx1", "k1", ServiceType.MOBILE_PREPAID, "Jio", "Delhi NCR", "9876543000", 29900L)
        )
        assertEquals(TxStatus.FAILED, failRes.status)
        assertEquals(ExecutionMode.DEMO_SANDBOX, failRes.mode)

        val pendRes = adapter.submitRecharge(
            ProviderExecutionRequest("tx2", "k2", ServiceType.MOBILE_PREPAID, "Airtel", "Mumbai", "9876543999", 29900L)
        )
        assertEquals(TxStatus.PENDING, pendRes.status)

        val reconciled = adapter.reconcileStatus("tx2", pendRes.providerRef)
        assertEquals(TxStatus.SUCCESS, reconciled.status)
    }

    // --- 3. COMPOSE UI & CRITICAL USER JOURNEY TESTS ---

    @Test
    fun `onboarding renders and advances to completion`() {
        var completed = false
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                OnboardingScreen(onComplete = { completed = true })
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("onboarding_next_button").performClick()
        composeRule.waitForIdle()
        assertTrue(completed)
    }

    @Test
    fun `auth screen displays Google Sign-In button and Demo Sandbox banner`() {
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                AuthScreen(onAuthSuccess = {})
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("google_sign_in_button").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("DEMO SANDBOX MODE").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `home dashboard displays wallet balance and all service tiles`() {
        val profile = UserProfile(userId = "u1", displayName = "Kiruu", email = "k@test.com", walletBalancePaise = 125000L)
        val orders = listOf(
            RechargeOrder(
                id = "tx_100",
                userId = "u1",
                serviceType = ServiceType.MOBILE_PREPAID.name,
                operatorName = "Jio",
                subscriberNumber = "9876543210",
                payablePaise = 29900L,
                status = TxStatus.SUCCESS.name,
            )
        )
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                HomeDashboardScreen(
                    userProfileState = UiState.Success(profile),
                    rechargesState = UiState.Success(orders),
                    notificationsState = UiState.Success(emptyList()),
                    isAdmin = true,
                    onOpenService = {},
                    onOpenAddMoney = {},
                    onOpenWallet = {},
                    onOpenOffers = {},
                    onOpenNotifications = {},
                    onOpenSupport = {},
                    onOpenHistory = {},
                    onOpenAdmin = {},
                    onReconcileOrder = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_wallet_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("home_admin_button").assertIsDisplayed()

        composeRule.onNodeWithTag("home_lazy_list").performScrollToNode(hasTestTag("service_prepaid"))
        composeRule.onNodeWithTag("service_prepaid").assertIsDisplayed()
        composeRule.onNodeWithTag("service_dth").assertIsDisplayed()
        composeRule.onNodeWithTag("home_lazy_list").performScrollToNode(hasTestTag("service_electricity"))
        composeRule.onNodeWithTag("service_electricity").assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w800dp-h1024dp")
    fun `home dashboard adapts cleanly on large tablet screens`() {
        val profile = UserProfile(userId = "u1", displayName = "Kiruu", email = "k@test.com", walletBalancePaise = 250000L)
        composeRule.setContent {
            RechargeHubTheme(darkTheme = false) {
                HomeDashboardScreen(
                    userProfileState = UiState.Success(profile),
                    rechargesState = UiState.Success(emptyList()),
                    notificationsState = UiState.Success(emptyList()),
                    isAdmin = false,
                    onOpenService = {},
                    onOpenAddMoney = {},
                    onOpenWallet = {},
                    onOpenOffers = {},
                    onOpenNotifications = {},
                    onOpenSupport = {},
                    onOpenHistory = {},
                    onOpenAdmin = {},
                    onReconcileOrder = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("home_wallet_balance").assertIsDisplayed()
        composeRule.onNodeWithTag("service_prepaid").assertIsDisplayed()
        composeRule.onNodeWithTag("service_broadband").assertIsDisplayed()
    }

    @Test
    fun `recharge screen validates invalid mobile number and submits valid order`() {
        var submittedAmount = 0L
        var submittedOperator = ""
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                RechargeServiceScreen(
                    serviceType = ServiceType.MOBILE_PREPAID,
                    walletBalancePaise = 100_000L,
                    coupons = PlansCatalog.defaultCoupons,
                    initialSubscriberNumber = "",
                    initialCircle = "Delhi NCR",
                    preAppliedCoupon = null,
                    isBusy = false,
                    lastCompletedOrder = null,
                    onClearLastOrder = {},
                    onSubmitRecharge = { _, op, _, _, _, amt, _, _, _ ->
                        submittedOperator = op
                        submittedAmount = amt
                    },
                    onReconcileOrder = {},
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()

        composeRule.onNodeWithTag("subscriber_number_input").performTextReplacement("12345")
        composeRule.onNodeWithTag("proceed_pay_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("recharge_validation_error").assertIsDisplayed()

        composeRule.onNodeWithTag("subscriber_number_input").performTextReplacement("9876543210")
        composeRule.onNodeWithTag("recharge_lazy_list").performScrollToNode(hasTestTag("plan_card_jio_299"))
        composeRule.onNodeWithTag("plan_card_jio_299").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("proceed_pay_button").performClick()
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_recharge_button").performClick()
        composeRule.waitForIdle()
        assertEquals("Jio", submittedOperator)
        assertEquals(29900L, submittedAmount)
    }

    @Test
    fun `add money screen triggers demo credit with selected gateway method`() {
        var creditedPaise = 0L
        var creditedMethod: PaymentMethod? = null
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                AddMoneyScreen(
                    isBusy = false,
                    onAddMoney = { amt, method ->
                        creditedPaise = amt
                        creditedMethod = method
                    },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("confirm_add_money_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(50000L, creditedPaise)
        assertEquals(PaymentMethod.RAZORPAY_UPI, creditedMethod)
    }

    @Test
    fun `wallet screen displays balance and ledger entries`() {
        val profile = UserProfile(userId = "u1", displayName = "Kiruu", walletBalancePaise = 50000L)
        val ledger = listOf(
            WalletLedgerEntry(
                id = "led_1",
                userId = "u1",
                entryType = LedgerEntryType.CREDIT_ADD_MONEY.name,
                amountPaise = 50000L,
                balanceAfterPaise = 50000L,
                referenceId = "pay_1",
                description = "UPI Demo Top-Up",
            )
        )
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                WalletScreen(
                    profileState = UiState.Success(profile),
                    ledgerState = UiState.Success(ledger),
                    onOpenAddMoney = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("wallet_balance_text").assertIsDisplayed()
        composeRule.onNodeWithText("UPI Demo Top-Up").assertIsDisplayed()
    }

    @Test
    fun `transactions history reconciles pending orders`() {
        var reconciledId = ""
        val orders = listOf(
            RechargeOrder(
                id = "tx_pending_1",
                userId = "u1",
                serviceType = ServiceType.MOBILE_PREPAID.name,
                operatorName = "Airtel",
                subscriberNumber = "9876543999",
                payablePaise = 29900L,
                status = TxStatus.PENDING.name,
            ),
            RechargeOrder(
                id = "tx_ok_2",
                userId = "u1",
                serviceType = ServiceType.DTH.name,
                operatorName = "Tata Play",
                subscriberNumber = "1234567890",
                payablePaise = 35000L,
                status = TxStatus.SUCCESS.name,
            ),
        )
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                TransactionsHistoryScreen(
                    rechargesState = UiState.Success(orders),
                    onReconcileOrder = { reconciledId = it.id },
                    onRequestRefund = { _, _ -> },
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Reconcile Status").performClick()
        composeRule.waitForIdle()
        assertEquals("tx_pending_1", reconciledId)
    }

    @Test
    fun `admin console denies access when user is not admin`() {
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                AdminConsoleScreen(
                    isAdmin = false,
                    usersState = UiState.Success(emptyList()),
                    rechargesState = UiState.Success(emptyList()),
                    refundsState = UiState.Success(emptyList()),
                    ticketsState = UiState.Success(emptyList()),
                    couponsState = UiState.Success(emptyList()),
                    configState = UiState.Success(AdminConfig()),
                    auditLogsState = UiState.Success(emptyList()),
                    onReconcile = { _, _, _ -> },
                    onProcessRefund = { _, _, _ -> },
                    onAdjustWallet = { _, _, _ -> },
                    onSaveCoupon = {},
                    onSaveConfig = {},
                    onReplyTicket = { _, _, _ -> },
                    onSendNotification = { _, _, _ -> },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Admin Access Denied").assertIsDisplayed()
    }

    @Test
    fun `admin console displays analytics for verified admin`() {
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                AdminConsoleScreen(
                    isAdmin = true,
                    usersState = UiState.Success(listOf(UserProfile(userId = "u1", displayName = "Kiruu"))),
                    rechargesState = UiState.Success(emptyList()),
                    refundsState = UiState.Success(emptyList()),
                    ticketsState = UiState.Success(emptyList()),
                    couponsState = UiState.Success(emptyList()),
                    configState = UiState.Success(AdminConfig()),
                    auditLogsState = UiState.Success(emptyList()),
                    onReconcile = { _, _, _ -> },
                    onProcessRefund = { _, _, _ -> },
                    onAdjustWallet = { _, _, _ -> },
                    onSaveCoupon = {},
                    onSaveConfig = {},
                    onReplyTicket = { _, _, _ -> },
                    onSendNotification = { _, _, _ -> },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Admin Control Console").assertIsDisplayed()
        composeRule.onNodeWithText("Gross Volume").assertIsDisplayed()
    }

    @Test
    fun `profile screen changes theme preference`() {
        var selectedTheme: ThemePreference? = null
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                ProfileSettingsScreen(
                    profileState = UiState.Success(UserProfile(userId = "u1", displayName = "Kiruu", email = "chakub93@gmail.com")),
                    userEmail = "chakub93@gmail.com",
                    isAdmin = true,
                    themePreference = ThemePreference.DARK,
                    onChangeTheme = { selectedTheme = it },
                    onUpdateProfile = { _, _, _, _ -> },
                    onOpenAdminConsole = {},
                    onSignOut = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("theme_chip_light").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals(ThemePreference.LIGHT, selectedTheme)
    }

    @Test
    fun `support screen submits valid ticket`() {
        var submittedSubject = ""
        composeRule.setContent {
            RechargeHubTheme(darkTheme = true) {
                CustomerSupportScreen(
                    ticketsState = UiState.Success(emptyList()),
                    isBusy = false,
                    onSubmitTicket = { subj, _, _ -> submittedSubject = subj },
                    onBack = {},
                )
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithTag("support_subject_input").performTextReplacement("Pending topup")
        composeRule.onNodeWithTag("support_message_input").performTextReplacement("My demo topup needs review.")
        composeRule.onNodeWithTag("support_submit_button").performScrollTo().performClick()
        composeRule.waitForIdle()
        assertEquals("Pending topup", submittedSubject)
    }
}
