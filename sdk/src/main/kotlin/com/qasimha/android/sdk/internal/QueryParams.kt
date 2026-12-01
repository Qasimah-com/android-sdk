package com.qasimha.android.sdk.internal

import java.net.URLDecoder

internal object QueryParams {
    fun parse(query: String?): Map<String, String> {
        if (query.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in query.split('&')) {
            if (pair.isEmpty()) continue
            val eq = pair.indexOf('=')
            val name = decode(if (eq >= 0) pair.substring(0, eq) else pair)
            val value = if (eq >= 0) decode(pair.substring(eq + 1)) else ""
            if (!out.containsKey(name)) out[name] = value
        }
        return out
    }

    private fun decode(s: String): String = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (e: IllegalArgumentException) {
        s
    }
}
