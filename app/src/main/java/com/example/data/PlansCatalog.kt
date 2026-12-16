package com.example.data

import java.text.NumberFormat
import java.util.Locale

enum class PlanCategory(val label: String) {
    UNLIMITED("Unlimited"),
    DATA("Data"),
    TALKTIME("Talktime"),
}

data class RechargePlan(
    val id: String,
    val operator: String,
    val category: PlanCategory,
    val title: String,
    val validity: String,
    val dataBenefit: String,
    val amountPaise: Long,
    val highlights: String,
)

data class OperatorInfo(
    val name: String,
    val code: String,
    val serviceType: ServiceType,
    val badgeColorHex: Long,
)

object PlansCatalog {
    val mobileOperators = listOf(
        OperatorInfo("Jio", "JIO", ServiceType.MOBILE_PREPAID, 0xFF0A2885),
        OperatorInfo("Airtel", "AIRTEL", ServiceType.MOBILE_PREPAID, 0xFFD50000),
        OperatorInfo("Vi", "VI", ServiceType.MOBILE_PREPAID, 0xFFEE0055),
        OperatorInfo("BSNL", "BSNL", ServiceType.MOBILE_PREPAID, 0xFF00796B),
    )

    val telecomCircles = listOf(
        "Delhi NCR",
        "Mumbai",
        "Maharashtra & Goa",
        "Karnataka",
        "Tamil Nadu",
        "Andhra Pradesh & Telangana",
        "Gujarat",
        "UP East",
        "UP West",
        "Rajasthan",
        "West Bengal",
        "Kerala",
    )

    val serviceOperators: Map<ServiceType, List<String>> = mapOf(
        ServiceType.MOBILE_PREPAID to listOf("Jio", "Airtel", "Vi", "BSNL"),
        ServiceType.MOBILE_POSTPAID to listOf("Jio Postpaid", "Airtel Postpaid", "Vi Postpaid", "BSNL Postpaid"),
        ServiceType.DTH to listOf("Tata Play", "Airtel Digital TV", "Dish TV", "Sun Direct", "d2h"),
        ServiceType.DATA_CARD to listOf("JioFi", "Airtel 4G Hotspot", "Vi Dongle", "BSNL Data Card"),
        ServiceType.ELECTRICITY to listOf("Tata Power DDL", "BSES Rajdhani", "MSEB Maharashtra", "BESCOM Bangalore", "TANGEDCO"),
        ServiceType.GAS to listOf("Indraprastha Gas (IGL)", "Mahanagar Gas (MGL)", "Adani Total Gas", "Gujarat Gas"),
        ServiceType.BROADBAND to listOf("JioFiber", "Airtel Xstream Fiber", "ACT Fibernet", "BSNL Bharat Fiber", "Hathway"),
    )

    val mobilePlans: List<RechargePlan> = listOf(
        // Jio
        RechargePlan("jio_299", "Jio", PlanCategory.UNLIMITED, "True 5G Unlimited", "28 Days", "1.5 GB/day", 29900, "Unlimited Voice + 100 SMS/day + JioTV"),
        RechargePlan("jio_349", "Jio", PlanCategory.UNLIMITED, "Hero 5G Pack", "28 Days", "2 GB/day", 34900, "Unlimited 5G Data + Unlimited Calls"),
        RechargePlan("jio_899", "Jio", PlanCategory.UNLIMITED, "90 Days Super Pack", "90 Days", "2 GB/day + 20 GB", 89900, "True 5G Unlimited + Extra 20 GB"),
        RechargePlan("jio_19", "Jio", PlanCategory.DATA, "1 GB Data Booster", "1 Day", "1 GB", 1900, "High-speed data add-on"),
        RechargePlan("jio_175", "Jio", PlanCategory.DATA, "OTT Data Pack", "28 Days", "10 GB", 17500, "10 GB Data + 10 OTT Apps"),
        RechargePlan("jio_100", "Jio", PlanCategory.TALKTIME, "Top-up ₹100", "Unlimited", "₹81.75 Talktime", 10000, "Standard top-up balance"),

        // Airtel
        RechargePlan("air_299", "Airtel", PlanCategory.UNLIMITED, "Unlimited 5G", "28 Days", "1 GB/day", 29900, "Unlimited Calls + Wynk Music + Apollo"),
        RechargePlan("air_379", "Airtel", PlanCategory.UNLIMITED, "1 Month Power", "1 Month", "2 GB/day", 37900, "Unlimited 5G + Free Hellotunes"),
        RechargePlan("air_979", "Airtel", PlanCategory.UNLIMITED, "Xstream 84D", "84 Days", "2 GB/day", 97900, "Airtel Xstream Play + Unlimited 5G"),
        RechargePlan("air_22", "Airtel", PlanCategory.DATA, "1 Day 1 GB", "1 Day", "1 GB", 2200, "Quick 4G/5G Data Booster"),
        RechargePlan("air_161", "Airtel", PlanCategory.DATA, "12 GB Data Add-On", "30 Days", "12 GB", 16100, "Works with active base plan"),
        RechargePlan("air_100", "Airtel", PlanCategory.TALKTIME, "Talktime ₹100", "NA", "₹81.75 Talktime", 10000, "Core talktime balance"),

        // Vi
        RechargePlan("vi_299", "Vi", PlanCategory.UNLIMITED, "Hero Unlimited", "28 Days", "1 GB/day", 29900, "Weekend Data Rollover + Binge All Night"),
        RechargePlan("vi_369", "Vi", PlanCategory.UNLIMITED, "Super Hero 2GB", "28 Days", "2 GB/day", 36900, "12AM-6AM Unlimited Data"),
        RechargePlan("vi_859", "Vi", PlanCategory.UNLIMITED, "84D Value Pack", "84 Days", "1.5 GB/day", 85900, "Weekend Rollover + Vi Movies"),
        RechargePlan("vi_25", "Vi", PlanCategory.DATA, "1.1 GB Night Pack", "1 Day", "1.1 GB", 2500, "Instant Data Add-on"),
        RechargePlan("vi_99", "Vi", PlanCategory.TALKTIME, "Talktime ₹99", "28 Days", "₹99 Talktime", 9900, "200 MB Data + Full Talktime"),

        // BSNL
        RechargePlan("bsnl_199", "BSNL", PlanCategory.UNLIMITED, "BSNL STV 199", "30 Days", "2 GB/day", 19900, "Unlimited Voice + 100 SMS/day"),
        RechargePlan("bsnl_397", "BSNL", PlanCategory.UNLIMITED, "150D Validity Pack", "150 Days", "2 GB/day (30D)", 39700, "Long validity starter pack"),
        RechargePlan("bsnl_98", "BSNL", PlanCategory.DATA, "Data Tsunami 98", "18 Days", "2 GB/day", 9800, "Pure high-speed data pack"),
        RechargePlan("bsnl_110", "BSNL", PlanCategory.TALKTIME, "Top-up ₹110", "Unlimited", "₹110 Talktime", 11000, "Full talktime promotional top-up"),
    )

    val quickDthPlans = listOf(
        RechargePlan("dth_285", "DTH", PlanCategory.UNLIMITED, "Family HD Pack", "30 Days", "110+ HD Channels", 28500, "Sports + News + Entertainment"),
        RechargePlan("dth_420", "DTH", PlanCategory.UNLIMITED, "Mega Sports HD", "30 Days", "180+ Channels", 42000, "All Cricket & Football HD"),
        RechargePlan("dth_999", "DTH", PlanCategory.UNLIMITED, "Quarterly Super", "90 Days", "140+ Channels", 99900, "3 Months Saver Pack"),
    )

    val defaultCoupons = listOf(
        CouponOffer(
            id = "WELCOME20",
            code = "WELCOME20",
            title = "Flat ₹20 Off Mobile Recharge",
            description = "Valid on Mobile Prepaid orders of ₹199 or more (Demo Sandbox).",
            discountPaise = 2000L,
            minOrderPaise = 19900L,
            serviceScope = "MOBILE_PREPAID",
            active = true,
        ),
        CouponOffer(
            id = "BILL50",
            code = "BILL50",
            title = "Save ₹50 on Utility Bills",
            description = "Applicable on Electricity, Gas & Broadband bills above ₹500.",
            discountPaise = 5000L,
            minOrderPaise = 50000L,
            serviceScope = "ALL",
            active = true,
        ),
        CouponOffer(
            id = "DTH30",
            code = "DTH30",
            title = "₹30 Instant DTH Discount",
            description = "Valid on DTH & Data Card recharges above ₹250.",
            discountPaise = 3000L,
            minOrderPaise = 25000L,
            serviceScope = "DTH",
            active = true,
        ),
    )

    fun validateIndianMobile(number: String): String? {
        val cleaned = number.trim()
        return when {
            cleaned.isEmpty() -> "Mobile number is required."
            !cleaned.all { it.isDigit() } -> "Mobile number must contain only digits."
            cleaned.length != 10 -> "Mobile number must be exactly 10 digits."
            cleaned.first() !in '6'..'9' -> "Indian mobile numbers must start with 6, 7, 8, or 9."
            else -> null
        }
    }

    fun validateSubscriberId(serviceType: ServiceType, input: String): String? {
        val cleaned = input.trim()
        return when (serviceType) {
            ServiceType.MOBILE_PREPAID, ServiceType.MOBILE_POSTPAID -> validateIndianMobile(cleaned)
            ServiceType.DTH -> if (cleaned.length in 8..14 && cleaned.all { it.isDigit() }) null else "Enter a valid 8-14 digit Subscriber / VC ID."
            ServiceType.DATA_CARD -> if (cleaned.length in 10..15 && cleaned.all { it.isLetterOrDigit() }) null else "Enter a valid 10-15 character Data Card number."
            ServiceType.ELECTRICITY, ServiceType.GAS, ServiceType.BROADBAND ->
                if (cleaned.length in 6..20 && cleaned.all { it.isLetterOrDigit() || it == '-' }) null else "Enter a valid 6-20 character Consumer / Account ID."
        }
    }

    fun validateAmountPaise(amountPaise: Long, minPaise: Long = 1000L, maxPaise: Long = 5000000L): String? {
        return when {
            amountPaise < minPaise -> "Minimum amount is ${formatPaise(minPaise)}."
            amountPaise > maxPaise -> "Maximum single transaction is ${formatPaise(maxPaise)}."
            else -> null
        }
    }

    fun formatPaise(paise: Long): String {
        val rupees = paise / 100.0
        val formatter = NumberFormat.getCurrencyInstance(Locale.Builder().setLanguage("en").setRegion("IN").build())
        formatter.maximumFractionDigits = if (paise % 100L == 0L) 0 else 2
        return formatter.format(rupees)
    }
}
