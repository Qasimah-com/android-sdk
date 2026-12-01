package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.ReturnKind
import com.qasimha.android.sdk.internal.ReturnUrlMatcher
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReturnUrlMatcherTest {

    private val https = ReturnUrlMatcher(
        success = "https://shop.example/qasimha/return?order=1001",
        failure = "https://shop.example/qasimha/return?order=1001",
        cancel = "https://shop.example/cart",
    )

    private val custom = ReturnUrlMatcher(
        success = "myshop://qasimha/return",
        failure = "myshop://qasimha/failed",
        cancel = "myshop://qasimha/cancel",
    )

    private val withoutCancel = ReturnUrlMatcher(
        MerchantUrl(success = "myshop://qasimha/return", failure = "myshop://qasimha/failed"),
    )

    private val orderId = "7e0f5d2a-3c1b-4b2e-9c6d-1f2a3b4c5d6e"

    @Test
    fun confirmedOnSuccessUrlIsSuccess() {
        val result = https.resultFor(
            "https://shop.example/qasimha/return?order=1001&orderId=$orderId&orderReferenceId=INV-42&status=confirmed",
        )
        assertEquals(CheckoutResult.Success(orderId, "INV-42"), result)
    }

    @Test
    fun preservedQueryStringDoesNotBreakMatching() {
        val kinds = https.kindsFor("https://shop.example/qasimha/return?order=1001&orderId=$orderId&status=confirmed")
        assertTrue(kinds.contains(ReturnKind.SUCCESS))
        assertTrue(kinds.contains(ReturnKind.FAILURE))
        assertFalse(kinds.contains(ReturnKind.CANCEL))
    }

    @Test
    fun everyFailureStatusMapsToFailure() {
        for (status in listOf("declined", "expired", "failed")) {
            val result = https.resultFor("https://shop.example/qasimha/return?order=1001&orderId=$orderId&status=$status")
            assertEquals(CheckoutResult.Failure(status, orderId, null), result)
        }
    }

    @Test
    fun cancelledStatusIsCancelled() {
        val result = https.resultFor("https://shop.example/cart?orderId=$orderId&orderReferenceId=INV-42&status=cancelled")
        assertEquals(CheckoutResult.Cancelled, result)
    }

    @Test
    fun cancelUrlWithoutStatusIsCancelled() {
        assertEquals(CheckoutResult.Cancelled, https.resultFor("https://shop.example/cart"))
    }

    @Test
    fun omittedCancelIsDetectedOnTheFailureUrl() {
        assertEquals(
            setOf(ReturnKind.FAILURE, ReturnKind.CANCEL),
            withoutCancel.kindsFor("myshop://qasimha/failed?status=cancelled"),
        )
        assertEquals(
            CheckoutResult.Cancelled,
            withoutCancel.resultFor("myshop://qasimha/failed?orderId=$orderId&status=cancelled"),
        )
        assertEquals(CheckoutResult.Cancelled, withoutCancel.resultFor("myshop://qasimha/return?status=cancelled"))
    }

    @Test
    fun omittedCancelLeavesTheFailureUrlAFailure() {
        assertEquals(
            CheckoutResult.Failure("declined", orderId, null),
            withoutCancel.resultFor("myshop://qasimha/failed?orderId=$orderId&status=declined"),
        )
        assertEquals(
            CheckoutResult.Failure(CheckoutResult.Failure.STATUS_UNKNOWN, orderId, null),
            withoutCancel.resultFor("myshop://qasimha/failed?orderId=$orderId"),
        )
        assertEquals(
            CheckoutResult.Success(orderId, null),
            withoutCancel.resultFor("myshop://qasimha/return?orderId=$orderId&status=confirmed"),
        )
        assertNull(withoutCancel.resultFor("myshop://qasimha/cancel?status=cancelled"))
    }

    @Test
    fun successUrlWithoutStatusIsUnknownFailure() {
        val result = https.resultFor("https://shop.example/qasimha/return?order=1001&orderId=$orderId")
        assertEquals(CheckoutResult.Failure(CheckoutResult.Failure.STATUS_UNKNOWN, orderId, null), result)
    }

    @Test
    fun confirmedWithoutOrderIdNeverBecomesSuccess() {
        val result = https.resultFor("https://shop.example/qasimha/return?order=1001&status=confirmed&orderReferenceId=INV-42")
        assertEquals(CheckoutResult.Failure(CheckoutResult.Failure.STATUS_MALFORMED, null, "INV-42"), result)
    }

    @Test
    fun unknownStatusIsPassedThroughAsFailure() {
        val result = https.resultFor("https://shop.example/qasimha/return?orderId=$orderId&status=Pending")
        assertEquals(CheckoutResult.Failure("pending", orderId, null), result)
    }

    @Test
    fun orderReferenceIdIsUrlDecoded() {
        val result = https.resultFor(
            "https://shop.example/qasimha/return?orderId=$orderId&orderReferenceId=INV%2F2026%2F42%20A&status=confirmed",
        )
        assertEquals(CheckoutResult.Success(orderId, "INV/2026/42 A"), result)
    }

    @Test
    fun customSchemeMatchesAndParses() {
        assertEquals(
            CheckoutResult.Success(orderId, "ref-1"),
            custom.resultFor("myshop://qasimha/return?orderId=$orderId&orderReferenceId=ref-1&status=confirmed"),
        )
        assertEquals(
            CheckoutResult.Failure("declined", orderId, null),
            custom.resultFor("myshop://qasimha/failed?orderId=$orderId&status=declined"),
        )
        assertEquals(CheckoutResult.Cancelled, custom.resultFor("myshop://qasimha/cancel?status=cancelled"))
        assertEquals(CheckoutResult.Cancelled, custom.resultFor("myshop://qasimha/cancel"))
    }

    @Test
    fun customSchemeIsCaseInsensitive() {
        assertTrue(custom.matches("MyShop://QASIMHA/return?status=confirmed&orderId=$orderId"))
    }

    @Test
    fun otherHostsDoNotMatch() {
        assertNull(https.resultFor("https://evil.example/qasimha/return?orderId=$orderId&status=confirmed"))
        assertNull(https.resultFor("https://shop.example.evil.example/qasimha/return?status=confirmed"))
        assertNull(https.resultFor("https://shop.example@evil.example/qasimha/return?status=confirmed"))
        assertNull(custom.resultFor("otherapp://qasimha/return?status=confirmed"))
    }

    @Test
    fun schemeMustMatch() {
        assertNull(https.resultFor("http://shop.example/qasimha/return?orderId=$orderId&status=confirmed"))
        assertNull(https.resultFor("myshop://shop.example/qasimha/return?status=confirmed"))
    }

    @Test
    fun portMustMatch() {
        assertNull(https.resultFor("https://shop.example:8443/qasimha/return?status=confirmed&orderId=$orderId"))
        assertTrue(https.matches("https://shop.example:443/qasimha/return?status=confirmed"))
    }

    @Test
    fun pathPrefixStopsAtSegmentBoundary() {
        assertTrue(https.matches("https://shop.example/qasimha/return/extra?status=confirmed"))
        assertTrue(https.matches("https://shop.example/qasimha/return/?status=confirmed"))
        assertFalse(https.matches("https://shop.example/qasimha/returned?status=confirmed"))
        assertFalse(https.matches("https://shop.example/qasimha?status=confirmed"))
        assertFalse(https.matches("https://shop.example/cartography"))
    }

    @Test
    fun hostIsCaseInsensitive() {
        assertTrue(https.matches("https://SHOP.EXAMPLE/qasimha/return"))
    }

    @Test
    fun unparseableUrlsNeverMatch() {
        assertNull(https.resultFor(""))
        assertNull(https.resultFor("not a url"))
        assertNull(https.resultFor("/qasimha/return?status=confirmed"))
    }

    @Test
    fun firstOccurrenceOfAParameterWins() {
        val result = https.resultFor("https://shop.example/qasimha/return?status=confirmed&orderId=$orderId&status=declined")
        assertEquals(CheckoutResult.Success(orderId, null), result)
    }
}
