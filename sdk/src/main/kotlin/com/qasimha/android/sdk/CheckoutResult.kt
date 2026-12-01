package com.qasimha.android.sdk

/**
 * Outcome of a checkout as reported by the return URL. It is a navigation, not a proof: confirm
 * the order with your server (`GET /merchant/orders/{orderId}`) before treating it as paid.
 */
public sealed class CheckoutResult {

    public data class Success(
        public val orderId: String,
        public val orderReferenceId: String?,
    ) : CheckoutResult()

    /**
     * [status] is `declined`, `expired` or `failed` from the checkout, or one of the SDK
     * statuses in the companion when the checkout could not run at all.
     */
    public data class Failure(
        public val status: String,
        public val orderId: String?,
        public val orderReferenceId: String?,
    ) : CheckoutResult() {
        public companion object {
            public const val STATUS_DECLINED: String = "declined"
            public const val STATUS_EXPIRED: String = "expired"
            public const val STATUS_FAILED: String = "failed"
            public const val STATUS_SSL_ERROR: String = "ssl_error"
            public const val STATUS_NETWORK_ERROR: String = "network_error"
            public const val STATUS_NO_BROWSER: String = "no_browser"
            public const val STATUS_MALFORMED: String = "malformed"
            public const val STATUS_UNKNOWN: String = "unknown"
        }
    }

    public data object Cancelled : CheckoutResult()
}
