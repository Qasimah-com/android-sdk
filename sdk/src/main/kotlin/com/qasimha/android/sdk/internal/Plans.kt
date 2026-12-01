package com.qasimha.android.sdk.internal

import org.json.JSONException
import org.json.JSONObject
import java.io.IOException
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.Locale

internal class Plan(
    val instalments: Int,
    val frequency: String,
    val instalmentAmount: Double,
    val firstInstalmentAmount: Double,
    val lastInstalmentAmount: Double,
    val feesIncludingVat: Double,
    val totalPayable: Double,
    val shariaCompliant: Boolean,
)

internal object PlansEndpoint {
    const val LIVE_API: String = "https://api.qasimha.com"
    const val TEST_API: String = "https://api-uat.qasimha.com"
    private const val PATH = "/api/v1/widget/plans"
    private val PUBLIC_KEY = Regex("^pk_(test|live)_[A-Za-z0-9]+$")
    private val AMOUNT = Regex("^\\d{1,9}(\\.\\d{1,2})?$")

    fun isPublicKey(key: String?): Boolean = key != null && PUBLIC_KEY.matches(key)

    fun baseUrl(publicKey: String): String? = when {
        !isPublicKey(publicKey) -> null
        publicKey.startsWith("pk_live_") -> LIVE_API
        else -> TEST_API
    }

    fun parseAmount(raw: String?): Double? {
        val s = raw?.trim() ?: return null
        if (!AMOUNT.matches(s)) return null
        val n = s.toDoubleOrNull() ?: return null
        return if (n.isFinite() && n > 0) n else null
    }

    fun amountParam(amount: Double): String = String.format(Locale.ROOT, "%.2f", amount)

    fun url(publicKey: String, amount: Double, lang: String): String? {
        val base = baseUrl(publicKey) ?: return null
        val language = if (lang == "en") "en" else "ar"
        return "$base$PATH?amount=${amountParam(amount)}&currency=SAR&lang=$language"
    }
}

internal object PlansClient {
    private const val TIMEOUT_MS = 5_000
    private const val MAX_BODY_BYTES = 64 * 1024

    fun get(url: String, publicKey: String): String? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                useCaches = false
                instanceFollowRedirects = false
                setRequestProperty("X-Public-Key", publicKey)
                setRequestProperty("Accept", "application/json")
            }
            if (connection.responseCode !in 200..299) return null
            connection.inputStream.use { readBounded(it) }
        } catch (e: IOException) {
            null
        } catch (e: RuntimeException) {
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun readBounded(input: InputStream): String? {
        val buffer = ByteArray(8 * 1024)
        val out = java.io.ByteArrayOutputStream()
        while (true) {
            val n = input.read(buffer)
            if (n < 0) break
            out.write(buffer, 0, n)
            if (out.size() > MAX_BODY_BYTES) return null
        }
        return out.toString("UTF-8")
    }
}

internal object PlansParser {
    private const val MAX_INSTALMENTS = 60

    fun headlinePlan(body: String, amount: Double): Plan? {
        val root = try {
            JSONObject(body)
        } catch (e: JSONException) {
            return null
        }
        if (root.opt("success") != true) return null
        val data = root.optJSONObject("data") ?: return null
        if (data.opt("currency") != "SAR") return null
        val min = money(data.opt("minAmount")) ?: return null
        val max = money(data.opt("maxAmount")) ?: return null
        if (amount < min || amount > max) return null
        val plans = data.optJSONArray("plans") ?: return null
        for (i in 0 until plans.length()) {
            val plan = plans.optJSONObject(i)?.let { parsePlan(it) }
            if (plan != null) return plan
        }
        return null
    }

    private fun parsePlan(raw: JSONObject): Plan? {
        val instalments = integer(raw.opt("instalments")) ?: return null
        if (instalments < 1 || instalments > MAX_INSTALMENTS) return null
        val instalmentAmount = money(raw.opt("instalmentAmount")) ?: return null
        val totalPayable = money(raw.opt("totalPayable")) ?: return null
        val first = optionalMoney(raw, "firstInstalmentAmount", instalmentAmount) ?: return null
        val last = optionalMoney(raw, "lastInstalmentAmount", instalmentAmount) ?: return null
        val fees = optionalMoney(raw, "feesIncludingVat", 0.0) ?: return null
        val frequency = (raw.opt("frequency") as? String)?.lowercase() ?: "monthly"
        return Plan(
            instalments = instalments,
            frequency = frequency,
            instalmentAmount = instalmentAmount,
            firstInstalmentAmount = first,
            lastInstalmentAmount = last,
            feesIncludingVat = fees,
            totalPayable = totalPayable,
            shariaCompliant = raw.opt("shariaCompliant") == true,
        )
    }

    private fun optionalMoney(raw: JSONObject, key: String, fallback: Double): Double? =
        if (!raw.has(key) || raw.isNull(key)) fallback else money(raw.opt(key))

    private fun money(value: Any?): Double? {
        val n = (value as? Number)?.toDouble() ?: return null
        return if (n.isFinite() && n >= 0) n else null
    }

    private fun integer(value: Any?): Int? {
        val n = (value as? Number)?.toDouble() ?: return null
        if (!n.isFinite() || n != Math.floor(n) || n > Int.MAX_VALUE) return null
        return n.toInt()
    }
}

internal object PromoResolver {
    fun resolve(body: String?, amount: Double, lang: String): PromoLine? {
        val plan = body?.let { PlansParser.headlinePlan(it, amount) } ?: return null
        return PromoText.compose(lang, plan)
    }
}
