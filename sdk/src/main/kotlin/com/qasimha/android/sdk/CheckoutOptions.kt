package com.qasimha.android.sdk

import com.qasimha.android.sdk.internal.UrlRules

public enum class Presentation {
    CUSTOM_TAB,
    WEB_VIEW,
}

/** Where the hosted checkout hands the shopper back. [cancel] defaults to [failure]. */
public data class MerchantUrl @JvmOverloads constructor(
    public val success: String,
    public val failure: String,
    public val cancel: String = failure,
)

/**
 * What to present and where the hosted checkout hands the shopper back.
 *
 * [paymentUrl] is created by the merchant's server; the SDK never holds a secret key.
 * [merchantUrl] values are absolute `https` URLs or custom app-scheme URLs (`myshop://qasimha/return`).
 * [webViewAllowedHosts] only applies to [Presentation.WEB_VIEW]: extra hosts the embedded page may
 * navigate to (PSP, Nafath); `*.example.com` allows every subdomain. Throws
 * [IllegalArgumentException] when a value breaks the rules.
 */
public class CheckoutOptions(
    public val paymentUrl: String,
    public val merchantUrl: MerchantUrl,
    public val presentation: Presentation = Presentation.CUSTOM_TAB,
    public val language: String = "ar",
    public val webViewAllowedHosts: List<String> = emptyList(),
) {
    init {
        UrlRules.requirePaymentUrl(paymentUrl)
        UrlRules.requireReturnUrl("merchantUrl.success", merchantUrl.success)
        UrlRules.requireReturnUrl("merchantUrl.failure", merchantUrl.failure)
        UrlRules.requireReturnUrl("merchantUrl.cancel", merchantUrl.cancel)
        require(language == "ar" || language == "en") { "language must be \"ar\" or \"en\"" }
        for (host in webViewAllowedHosts) UrlRules.requireHostPattern(host)
    }

    internal val effectivePaymentUrl: String = UrlRules.withLanguage(paymentUrl, language)

    internal val normalizedAllowedHosts: List<String> = webViewAllowedHosts.map { it.trim().lowercase() }

    override fun toString(): String =
        "CheckoutOptions(paymentUrl=$paymentUrl, merchantUrl=$merchantUrl, presentation=$presentation, " +
            "language=$language, webViewAllowedHosts=$webViewAllowedHosts)"
}
