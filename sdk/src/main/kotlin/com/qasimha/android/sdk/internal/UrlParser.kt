package com.qasimha.android.sdk.internal

internal class ParsedUrl(
    val scheme: String,
    val authority: String?,
    val host: String?,
    val port: Int?,
    val path: String,
    val query: String?,
    val fragment: String?,
)

internal object UrlParser {
    private val SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*$")

    fun parse(raw: String): ParsedUrl? {
        val s = raw.trim()
        val colon = s.indexOf(':')
        if (colon <= 0) return null
        val scheme = s.substring(0, colon)
        if (!SCHEME.matches(scheme)) return null

        var rest = s.substring(colon + 1)
        var fragment: String? = null
        val hash = rest.indexOf('#')
        if (hash >= 0) {
            fragment = rest.substring(hash + 1)
            rest = rest.substring(0, hash)
        }
        var query: String? = null
        val q = rest.indexOf('?')
        if (q >= 0) {
            query = rest.substring(q + 1)
            rest = rest.substring(0, q)
        }

        var authority: String? = null
        val path: String
        if (rest.startsWith("//")) {
            val afterSlashes = rest.substring(2)
            val slash = afterSlashes.indexOf('/')
            if (slash >= 0) {
                authority = afterSlashes.substring(0, slash)
                path = afterSlashes.substring(slash)
            } else {
                authority = afterSlashes
                path = ""
            }
        } else {
            path = rest
        }

        val lowerScheme = scheme.lowercase()
        var host: String? = null
        var port: Int? = null
        if (authority != null) {
            val hostPort = authority.substringAfterLast('@')
            val rawHost: String
            val rawPort: String?
            if (hostPort.startsWith("[")) {
                val end = hostPort.indexOf(']')
                if (end < 0) return null
                rawHost = hostPort.substring(0, end + 1)
                val after = hostPort.substring(end + 1)
                rawPort = when {
                    after.isEmpty() -> null
                    after.startsWith(":") -> after.substring(1)
                    else -> return null
                }
            } else {
                val c = hostPort.lastIndexOf(':')
                rawHost = if (c >= 0) hostPort.substring(0, c) else hostPort
                rawPort = if (c >= 0) hostPort.substring(c + 1) else null
            }
            if (rawPort != null) {
                port = rawPort.toIntOrNull() ?: return null
                if (port !in 1..65535) return null
                if (port == defaultPort(lowerScheme)) port = null
            }
            val normalized = rawHost.lowercase().trimEnd('.')
            host = normalized.ifEmpty { null }
        }
        return ParsedUrl(lowerScheme, authority, host, port, path, query, fragment)
    }

    private fun defaultPort(scheme: String): Int? = when (scheme) {
        "https" -> 443
        "http" -> 80
        else -> null
    }
}
