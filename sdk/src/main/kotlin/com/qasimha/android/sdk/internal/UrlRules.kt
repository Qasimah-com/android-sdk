package com.qasimha.android.sdk.internal

internal object UrlRules {
    private const val MAX_PAYMENT_URL = 2048
    private const val MAX_RETURN_URL = 1024
    private const val MIN_CUSTOM_SCHEME = 3

    private val FORBIDDEN_RETURN_SCHEMES = setOf(
        "http", "javascript", "data", "file", "blob", "vbscript", "intent", "content", "android-app", "about",
    )

    private val HOST_PATTERN = Regex("^(\\*\\.)?[a-z0-9]([a-z0-9-]*[a-z0-9])?(\\.[a-z0-9]([a-z0-9-]*[a-z0-9])?)+$")

    fun requirePaymentUrl(url: String) {
        require(url.isNotBlank() && url.length <= MAX_PAYMENT_URL) { "paymentUrl must be 1–$MAX_PAYMENT_URL characters" }
        val parsed = UrlParser.parse(url)
        require(parsed != null && parsed.scheme == "https" && parsed.host != null) {
            "paymentUrl must be an absolute https URL"
        }
    }

    fun requireReturnUrl(name: String, url: String) {
        require(url.isNotBlank() && url.length <= MAX_RETURN_URL) { "$name must be 1–$MAX_RETURN_URL characters" }
        val parsed = UrlParser.parse(url) ?: throw IllegalArgumentException("$name must be an absolute URL")
        require(parsed.fragment == null) { "$name must not contain a fragment" }
        if (parsed.scheme == "https") {
            require(parsed.host != null) { "$name must have a host" }
            return
        }
        require(parsed.scheme !in FORBIDDEN_RETURN_SCHEMES) {
            "$name: scheme \"${parsed.scheme}\" is not allowed; use https or a custom app scheme"
        }
        require(parsed.scheme.length >= MIN_CUSTOM_SCHEME) {
            "$name: a custom scheme needs at least $MIN_CUSTOM_SCHEME characters"
        }
        require(!parsed.authority.isNullOrEmpty() || parsed.path.isNotEmpty()) {
            "$name must have a host or a path after the scheme"
        }
    }

    fun requireHostPattern(host: String) {
        require(HOST_PATTERN.matches(host.trim().lowercase())) {
            "webViewAllowedHosts entry \"$host\" is not a host name"
        }
    }

    fun withLanguage(url: String, language: String): String {
        var base = url.trim()
        var fragment = ""
        val hash = base.indexOf('#')
        if (hash >= 0) {
            fragment = base.substring(hash)
            base = base.substring(0, hash)
        }
        var query = ""
        val q = base.indexOf('?')
        if (q >= 0) {
            query = base.substring(q + 1)
            base = base.substring(0, q)
        }
        val kept = query.split('&').filter { it.isNotEmpty() && it != "lang" && !it.startsWith("lang=") }
        return base + "?" + (kept + "lang=$language").joinToString("&") + fragment
    }
}
