package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.PlansEndpoint
import com.qasimha.android.sdk.internal.PlansParser
import com.qasimha.android.sdk.internal.PromoResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlansParserTest {

    private fun envelope(plans: String, currency: String = "SAR", success: String = "true", min: String = "100", max: String = "20000") = """
        {"success":$success,"code":"OK","data":{"merchantName":"Demo Store","currency":"$currency",
         "minAmount":$min,"maxAmount":$max,"plans":$plans}}
    """.trimIndent()

    private val fourMonthly = """{"instalments":4,"frequency":"monthly","instalmentAmount":300,"firstInstalmentAmount":300,
        "lastInstalmentAmount":300,"feesIncludingVat":0,"totalPayable":1200,"shariaCompliant":true}"""

    @Test
    fun headlinePlanIsTheFirstValidEntry() {
        val plan = PlansParser.headlinePlan(envelope("[$fourMonthly]"), 1200.0)
        assertNotNull(plan)
        assertEquals(4, plan!!.instalments)
        assertEquals("monthly", plan.frequency)
        assertEquals(300.0, plan.instalmentAmount, 0.0)
        assertEquals(1200.0, plan.totalPayable, 0.0)
        assertTrue(plan.shariaCompliant)
    }

    @Test
    fun optionalFieldsDefaultLikeTheWidget() {
        val plan = PlansParser.headlinePlan(
            envelope("""[{"instalments":3,"instalmentAmount":400.5,"totalPayable":1201.5}]"""),
            1201.5,
        )!!
        assertEquals("monthly", plan.frequency)
        assertEquals(400.5, plan.firstInstalmentAmount, 0.0)
        assertEquals(400.5, plan.lastInstalmentAmount, 0.0)
        assertEquals(0.0, plan.feesIncludingVat, 0.0)
        assertEquals(false, plan.shariaCompliant)
    }

    @Test
    fun invalidEntriesAreSkippedNotRepaired() {
        val bad = """{"instalments":"4","instalmentAmount":300,"totalPayable":1200}"""
        val plan = PlansParser.headlinePlan(envelope("[$bad,$fourMonthly]"), 1200.0)
        assertEquals(4, plan!!.instalments)
        for (entry in listOf(
            """{"instalments":0,"instalmentAmount":300,"totalPayable":1200}""",
            """{"instalments":61,"instalmentAmount":300,"totalPayable":1200}""",
            """{"instalments":4.5,"instalmentAmount":300,"totalPayable":1200}""",
            """{"instalments":4,"instalmentAmount":-1,"totalPayable":1200}""",
            """{"instalments":4,"instalmentAmount":"300","totalPayable":1200}""",
            """{"instalments":4,"instalmentAmount":300}""",
            """{"instalments":4,"instalmentAmount":300,"totalPayable":1200,"feesIncludingVat":"x"}""",
            "null",
            "42",
        )) {
            assertNull(entry, PlansParser.headlinePlan(envelope("[$entry]"), 1200.0))
        }
    }

    @Test
    fun envelopeProblemsFailClosed() {
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]", success = "false"), 1200.0))
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]", success = "\"true\""), 1200.0))
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]", currency = "USD"), 1200.0))
        assertNull(PlansParser.headlinePlan(envelope("[]"), 1200.0))
        assertNull(PlansParser.headlinePlan(envelope("null"), 1200.0))
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]", min = "\"100\""), 1200.0))
        assertNull(PlansParser.headlinePlan("""{"success":true}""", 1200.0))
        assertNull(PlansParser.headlinePlan("""{"success":true,"data":{"currency":"SAR","plans":[$fourMonthly]}}""", 1200.0))
    }

    @Test
    fun amountOutsideTheMerchantLimitsRendersNothing() {
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]"), 99.99))
        assertNull(PlansParser.headlinePlan(envelope("[$fourMonthly]"), 20000.01))
        assertNotNull(PlansParser.headlinePlan(envelope("[$fourMonthly]"), 100.0))
        assertNotNull(PlansParser.headlinePlan(envelope("[$fourMonthly]"), 20000.0))
    }

    @Test
    fun malformedBodiesFailClosed() {
        assertNull(PlansParser.headlinePlan("", 1200.0))
        assertNull(PlansParser.headlinePlan("<html>", 1200.0))
        assertNull(PlansParser.headlinePlan("[]", 1200.0))
        assertNull(PlansParser.headlinePlan("{\"success\":true,\"data\":", 1200.0))
        assertNull(PromoResolver.resolve(null, 1200.0, "ar"))
        assertNull(PromoResolver.resolve("{}", 1200.0, "ar"))
        assertNotNull(PromoResolver.resolve(envelope("[$fourMonthly]"), 1200.0, "en"))
    }

    @Test
    fun endpointIsChosenByKeyPrefix() {
        assertEquals("https://api.qasimha.com", PlansEndpoint.baseUrl("pk_live_AbC123"))
        assertEquals("https://api-uat.qasimha.com", PlansEndpoint.baseUrl("pk_test_AbC123"))
        for (bad in listOf("", "pk_live_", "pk_prod_abc", "sk_live_abc", "pk_live_ab-c", "pk_test_abc ", "PK_LIVE_abc")) {
            assertNull(bad, PlansEndpoint.baseUrl(bad))
        }
        assertEquals(
            "https://api-uat.qasimha.com/api/v1/widget/plans?amount=1200.00&currency=SAR&lang=ar",
            PlansEndpoint.url("pk_test_abc", 1200.0, "ar"),
        )
        assertEquals(
            "https://api.qasimha.com/api/v1/widget/plans?amount=300.50&currency=SAR&lang=en",
            PlansEndpoint.url("pk_live_abc", 300.5, "en"),
        )
        assertEquals(
            "https://api.qasimha.com/api/v1/widget/plans?amount=300.50&currency=SAR&lang=ar",
            PlansEndpoint.url("pk_live_abc", 300.5, "fr"),
        )
        assertNull(PlansEndpoint.url("sk_live_abc", 300.5, "ar"))
    }

    @Test
    fun amountIsAStrictDecimal() {
        assertEquals(1200.0, PlansEndpoint.parseAmount("1200")!!, 0.0)
        assertEquals(300.5, PlansEndpoint.parseAmount(" 300.50 ")!!, 0.0)
        for (bad in listOf(null, "", "0", "0.00", "-5", "1,200", "1200.123", "1e3", "abc", "1234567890", "١٢٠٠", ".5", "5.")) {
            assertNull(bad, PlansEndpoint.parseAmount(bad))
        }
    }
}
