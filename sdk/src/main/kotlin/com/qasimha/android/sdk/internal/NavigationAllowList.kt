package com.qasimha.android.sdk.internal

import com.qasimha.android.sdk.CheckoutOptions

internal class NavigationAllowList(entries: Collection<String>) {
    private val exact = HashSet<String>()
    private val wildcard = HashSet<String>()

    init {
        for (entry in entries) {
            val host = entry.trim().lowercase().trimEnd('.')
            if (host.isEmpty()) continue
            if (host.startsWith("*.")) wildcard.add(host.substring(2)) else exact.add(host)
        }
    }

    fun allows(url: String): Boolean {
        val parsed = UrlParser.parse(url) ?: return false
        if (parsed.scheme != "https") return false
        val host = parsed.host ?: return false
        if (host in exact) return true
        for (suffix in wildcard) {
            if (host.length > suffix.length + 1 && host.endsWith(".$suffix")) return true
        }
        return false
    }

    companion object {
        fun forCheckout(options: CheckoutOptions): NavigationAllowList {
            val hosts = ArrayList<String>()
            UrlParser.parse(options.paymentUrl)?.host?.let { hosts.add(it) }
            for (url in listOf(options.merchantUrl.success, options.merchantUrl.failure, options.merchantUrl.cancel)) {
                val parsed = UrlParser.parse(url) ?: continue
                if (parsed.scheme == "https") parsed.host?.let { hosts.add(it) }
            }
            hosts.addAll(options.normalizedAllowedHosts)
            return NavigationAllowList(hosts)
        }
    }
}
