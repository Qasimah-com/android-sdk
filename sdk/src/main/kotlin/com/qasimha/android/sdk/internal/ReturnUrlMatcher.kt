package com.qasimha.android.sdk.internal

import com.qasimha.android.sdk.CheckoutResult
import com.qasimha.android.sdk.MerchantUrl

internal enum class ReturnKind { SUCCESS, FAILURE, CANCEL }

internal class ReturnUrlMatcher(success: String, failure: String, cancel: String) {

    constructor(merchantUrl: MerchantUrl) : this(merchantUrl.success, merchantUrl.failure, merchantUrl.cancel)

    private val targets: List<Pair<ReturnKind, ParsedUrl>> = listOfNotNull(
        UrlParser.parse(success)?.let { ReturnKind.SUCCESS to it },
        UrlParser.parse(failure)?.let { ReturnKind.FAILURE to it },
        UrlParser.parse(cancel)?.let { ReturnKind.CANCEL to it },
    )

    fun kindsFor(url: String): Set<ReturnKind> {
        val navigated = UrlParser.parse(url) ?: return emptySet()
        val kinds = LinkedHashSet<ReturnKind>()
        for ((kind, target) in targets) if (prefixMatches(target, navigated)) kinds.add(kind)
        return kinds
    }

    fun matches(url: String): Boolean = kindsFor(url).isNotEmpty()

    fun resultFor(url: String): CheckoutResult? {
        val kinds = kindsFor(url)
        if (kinds.isEmpty()) return null
        val params = QueryParams.parse(UrlParser.parse(url)?.query)
        val status = params["status"]?.trim()?.lowercase().orEmpty()
        val orderId = params["orderId"]?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_ID }
        val reference = params["orderReferenceId"]?.trim()?.takeIf { it.isNotEmpty() && it.length <= MAX_ID }
        val cancelOnly = kinds.size == 1 && ReturnKind.CANCEL in kinds
        return when (status) {
            STATUS_CONFIRMED ->
                if (orderId != null) CheckoutResult.Success(orderId, reference)
                else CheckoutResult.Failure(CheckoutResult.Failure.STATUS_MALFORMED, null, reference)
            CheckoutResult.Failure.STATUS_DECLINED,
            CheckoutResult.Failure.STATUS_EXPIRED,
            CheckoutResult.Failure.STATUS_FAILED,
            -> CheckoutResult.Failure(status, orderId, reference)
            STATUS_CANCELLED -> CheckoutResult.Cancelled
            "" -> if (cancelOnly) CheckoutResult.Cancelled
            else CheckoutResult.Failure(CheckoutResult.Failure.STATUS_UNKNOWN, orderId, reference)
            else -> if (cancelOnly) CheckoutResult.Cancelled
            else CheckoutResult.Failure(status.take(MAX_STATUS), orderId, reference)
        }
    }

    companion object {
        private const val STATUS_CONFIRMED = "confirmed"
        private const val STATUS_CANCELLED = "cancelled"
        private const val MAX_ID = 256
        private const val MAX_STATUS = 64

        fun prefixMatches(target: ParsedUrl, navigated: ParsedUrl): Boolean {
            if (target.scheme != navigated.scheme) return false
            if (target.host != navigated.host) return false
            if (target.port != navigated.port) return false
            val targetPath = target.path.trimEnd('/')
            val navigatedPath = navigated.path.trimEnd('/')
            return targetPath.isEmpty() || navigatedPath == targetPath || navigatedPath.startsWith("$targetPath/")
        }
    }
}
