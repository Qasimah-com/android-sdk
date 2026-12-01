package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.NavigationAllowList
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NavigationAllowListTest {

    private val list = NavigationAllowList(listOf("pay.qasimha.example", "shop.example", "*.psp.example"))

    @Test
    fun exactHostsAreAllowed() {
        assertTrue(list.allows("https://pay.qasimha.example/pay/abc?lang=ar"))
        assertTrue(list.allows("https://shop.example/"))
        assertTrue(list.allows("https://SHOP.EXAMPLE/cart"))
        assertTrue(list.allows("https://shop.example:443/cart"))
    }

    @Test
    fun subdomainsNeedAWildcard() {
        assertFalse(list.allows("https://api.shop.example/"))
        assertTrue(list.allows("https://checkout.psp.example/3ds"))
        assertTrue(list.allows("https://a.b.psp.example/"))
    }

    @Test
    fun wildcardDoesNotMatchTheApexOrLookalikes() {
        assertFalse(list.allows("https://psp.example/"))
        assertFalse(list.allows("https://notpsp.example/"))
        assertFalse(list.allows("https://psp.example.evil.example/"))
    }

    @Test
    fun onlyHttpsIsAllowed() {
        assertFalse(list.allows("http://shop.example/"))
        assertFalse(list.allows("myshop://shop.example/"))
        assertFalse(list.allows("intent://shop.example/#Intent;end"))
        assertFalse(list.allows("javascript:alert(1)"))
        assertFalse(list.allows("file:///etc/hosts"))
    }

    @Test
    fun userInfoCannotSpoofTheHost() {
        assertFalse(list.allows("https://shop.example@evil.example/"))
        assertFalse(list.allows("https://shop.example:443@evil.example/"))
    }

    @Test
    fun garbageIsRejected() {
        assertFalse(list.allows(""))
        assertFalse(list.allows("shop.example"))
        assertFalse(list.allows("https://"))
    }

    @Test
    fun builtFromOptionsIncludesCheckoutAndHttpsReturnHostsOnly() {
        val options = CheckoutOptions(
            paymentUrl = "https://pay.qasimha.example/pay/abc",
            merchantUrl = MerchantUrl(
                success = "https://shop.example/qasimha/return",
                failure = "https://shop.example/qasimha/return",
                cancel = "myshop://qasimha/cancel",
            ),
            presentation = Presentation.WEB_VIEW,
            webViewAllowedHosts = listOf("*.PSP.example", "nafath.example"),
        )
        val built = NavigationAllowList.forCheckout(options)
        assertTrue(built.allows("https://pay.qasimha.example/anything"))
        assertTrue(built.allows("https://shop.example/other"))
        assertTrue(built.allows("https://secure.psp.example/"))
        assertTrue(built.allows("https://nafath.example/"))
        assertFalse(built.allows("https://qasimha/cancel"))
        assertFalse(built.allows("https://elsewhere.example/"))
    }
}
