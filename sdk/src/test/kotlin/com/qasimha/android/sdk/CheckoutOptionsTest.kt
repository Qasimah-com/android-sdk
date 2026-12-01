package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.UrlParser
import com.qasimha.android.sdk.internal.UrlRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class CheckoutOptionsTest {

    private val payment = "https://pay.qasimha.example/pay/7e0f5d2a"

    private fun urls(success: String, failure: String = success, cancel: String = success) =
        MerchantUrl(success, failure, cancel)

    private fun rejects(message: String, block: () -> Unit) {
        try {
            block()
            fail("expected IllegalArgumentException: $message")
        } catch (e: IllegalArgumentException) {
            assertNotNull(e.message)
        }
    }

    @Test
    fun httpsReturnUrlsAreAccepted() {
        val options = CheckoutOptions(payment, urls("https://shop.example/qasimha/return?order=1001", cancel = "https://shop.example/cart"))
        assertEquals(Presentation.CUSTOM_TAB, options.presentation)
        assertEquals("ar", options.language)
        assertTrue(options.webViewAllowedHosts.isEmpty())
    }

    @Test
    fun customSchemeReturnUrlsAreAccepted() {
        CheckoutOptions(payment, urls("myshop://qasimha/return", "myshop://qasimha/return", "myshop://qasimha/cancel"))
        CheckoutOptions(payment, urls("com.example.shop://qasimha/return"))
        CheckoutOptions(payment, urls("app-link+shop.v2://qasimha/return"))
    }

    @Test
    fun plainHttpReturnUrlsAreRejected() {
        rejects("http") { CheckoutOptions(payment, urls("http://shop.example/qasimha/return")) }
        rejects("http localhost") { CheckoutOptions(payment, urls("http://localhost:3000/return")) }
    }

    @Test
    fun dangerousSchemesAreRejected() {
        for (url in listOf(
            "javascript:alert(1)",
            "data:text/html,hi",
            "file:///sdcard/x",
            "blob:https://shop.example/x",
            "vbscript:msgbox",
            "intent://qasimha/return#Intent;end",
            "content://com.example/return",
            "android-app://com.example",
            "about:blank",
        )) {
            rejects(url) { CheckoutOptions(payment, urls(url)) }
        }
    }

    @Test
    fun customSchemeNeedsThreeCharactersAndSomethingAfterIt() {
        rejects("2-char scheme") { CheckoutOptions(payment, urls("ab://qasimha/return")) }
        rejects("empty after scheme") { CheckoutOptions(payment, urls("myshop:")) }
        rejects("empty authority and path") { CheckoutOptions(payment, urls("myshop://")) }
    }

    @Test
    fun fragmentsRelativeUrlsAndBlanksAreRejected() {
        rejects("fragment") { CheckoutOptions(payment, urls("https://shop.example/return#done")) }
        rejects("relative") { CheckoutOptions(payment, urls("/qasimha/return")) }
        rejects("blank") { CheckoutOptions(payment, urls("")) }
        rejects("no host") { CheckoutOptions(payment, urls("https:///return")) }
        rejects("too long") { CheckoutOptions(payment, urls("https://shop.example/" + "a".repeat(1024))) }
    }

    @Test
    fun eachOfTheThreeUrlsIsValidated() {
        val ok = "https://shop.example/return"
        rejects("failure") { CheckoutOptions(payment, MerchantUrl(ok, "http://shop.example/x", ok)) }
        rejects("cancel") { CheckoutOptions(payment, MerchantUrl(ok, ok, "javascript:void(0)")) }
    }

    @Test
    fun cancelDefaultsToFailure() {
        val merchantUrl = MerchantUrl("https://shop.example/return", "https://shop.example/failed")
        assertEquals("https://shop.example/failed", merchantUrl.cancel)
        assertEquals(MerchantUrl("https://shop.example/return", "https://shop.example/failed", "https://shop.example/failed"), merchantUrl)
        assertEquals("https://shop.example/failed", CheckoutOptions(payment, merchantUrl).merchantUrl.cancel)
        rejects("failure") { CheckoutOptions(payment, MerchantUrl("https://shop.example/return", "http://shop.example/x")) }
    }

    @Test
    fun explicitCancelIsKept() {
        val merchantUrl = MerchantUrl("https://shop.example/return", "https://shop.example/failed", "https://shop.example/cart")
        assertEquals("https://shop.example/cart", merchantUrl.cancel)
        assertEquals("https://shop.example/cart", CheckoutOptions(payment, merchantUrl).merchantUrl.cancel)
    }

    @Test
    fun paymentUrlMustBeHttps() {
        rejects("http") { CheckoutOptions("http://pay.qasimha.example/pay/x", urls("https://shop.example/return")) }
        rejects("custom") { CheckoutOptions("myshop://pay", urls("https://shop.example/return")) }
        rejects("blank") { CheckoutOptions("", urls("https://shop.example/return")) }
        rejects("no host") { CheckoutOptions("https://", urls("https://shop.example/return")) }
    }

    @Test
    fun languageMustBeArabicOrEnglish() {
        CheckoutOptions(payment, urls("https://shop.example/return"), language = "en")
        rejects("fr") { CheckoutOptions(payment, urls("https://shop.example/return"), language = "fr") }
        rejects("AR") { CheckoutOptions(payment, urls("https://shop.example/return"), language = "AR") }
    }

    @Test
    fun languageIsAppendedToThePaymentUrl() {
        assertEquals("$payment?lang=ar", CheckoutOptions(payment, urls("https://shop.example/return")).effectivePaymentUrl)
        assertEquals(
            "$payment?lang=en",
            CheckoutOptions(payment, urls("https://shop.example/return"), language = "en").effectivePaymentUrl,
        )
        assertEquals(
            "$payment?x=1&lang=en",
            CheckoutOptions("$payment?x=1&lang=ar", urls("https://shop.example/return"), language = "en").effectivePaymentUrl,
        )
        assertEquals("https://a.example/p?lang=ar#top", UrlRules.withLanguage("https://a.example/p#top", "ar"))
        assertEquals("https://a.example/p?lang=ar", UrlRules.withLanguage("https://a.example/p?lang", "ar"))
    }

    @Test
    fun allowedHostsMustLookLikeHostNames() {
        val options = CheckoutOptions(
            payment,
            urls("https://shop.example/return"),
            presentation = Presentation.WEB_VIEW,
            webViewAllowedHosts = listOf("Checkout.PSP.example", "*.nafath.example"),
        )
        assertEquals(listOf("checkout.psp.example", "*.nafath.example"), options.normalizedAllowedHosts)
        for (bad in listOf("", "psp", "https://psp.example", "psp.example/path", "*.", "*psp.example", "-a.example", "a..example")) {
            rejects(bad) {
                CheckoutOptions(payment, urls("https://shop.example/return"), webViewAllowedHosts = listOf(bad))
            }
        }
    }

    @Test
    fun parserNormalisesHostPortAndScheme() {
        val parsed = UrlParser.parse("HTTPS://user:pw@Shop.Example.:443/Path/x?a=1#frag")
        assertNotNull(parsed)
        assertEquals("https", parsed!!.scheme)
        assertEquals("shop.example", parsed.host)
        assertNull(parsed.port)
        assertEquals("/Path/x", parsed.path)
        assertEquals("a=1", parsed.query)
        assertEquals("frag", parsed.fragment)
        assertEquals(8443, UrlParser.parse("https://shop.example:8443/")!!.port)
        assertEquals("[::1]", UrlParser.parse("https://[::1]:8443/")!!.host)
        assertNull(UrlParser.parse("https://shop.example:abc/"))
        assertNull(UrlParser.parse("https://shop.example:0/"))
        assertNull(UrlParser.parse("1https://shop.example/"))
        assertNull(UrlParser.parse("shop.example/path"))
    }
}
