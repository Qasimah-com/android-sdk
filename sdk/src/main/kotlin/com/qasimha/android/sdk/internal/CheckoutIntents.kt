package com.qasimha.android.sdk.internal

import android.content.Context
import android.content.Intent
import com.qasimha.android.sdk.CheckoutOptions
import com.qasimha.android.sdk.CheckoutResult
import com.qasimha.android.sdk.MerchantUrl
import com.qasimha.android.sdk.Presentation
import com.qasimha.android.sdk.QasimhaCheckoutActivity
import com.qasimha.android.sdk.QasimhaCustomTabActivity

internal object CheckoutIntents {
    private const val PREFIX = "com.qasimha.android.sdk."
    const val EXTRA_PAYMENT_URL: String = PREFIX + "PAYMENT_URL"
    const val EXTRA_SUCCESS_URL: String = PREFIX + "SUCCESS_URL"
    const val EXTRA_FAILURE_URL: String = PREFIX + "FAILURE_URL"
    const val EXTRA_CANCEL_URL: String = PREFIX + "CANCEL_URL"
    const val EXTRA_PRESENTATION: String = PREFIX + "PRESENTATION"
    const val EXTRA_LANGUAGE: String = PREFIX + "LANGUAGE"
    const val EXTRA_ALLOWED_HOSTS: String = PREFIX + "ALLOWED_HOSTS"
    const val EXTRA_REQUEST_ID: String = PREFIX + "REQUEST_ID"
    const val EXTRA_RETURN_URL: String = PREFIX + "RETURN_URL"

    fun launch(context: Context, options: CheckoutOptions, requestId: String?): Intent {
        val target = when (options.presentation) {
            Presentation.CUSTOM_TAB -> QasimhaCustomTabActivity::class.java
            Presentation.WEB_VIEW -> QasimhaCheckoutActivity::class.java
        }
        return Intent(context, target)
            .putExtra(EXTRA_PAYMENT_URL, options.paymentUrl)
            .putExtra(EXTRA_SUCCESS_URL, options.merchantUrl.success)
            .putExtra(EXTRA_FAILURE_URL, options.merchantUrl.failure)
            .putExtra(EXTRA_CANCEL_URL, options.merchantUrl.cancel)
            .putExtra(EXTRA_PRESENTATION, options.presentation.name)
            .putExtra(EXTRA_LANGUAGE, options.language)
            .putStringArrayListExtra(EXTRA_ALLOWED_HOSTS, ArrayList(options.webViewAllowedHosts))
            .putExtra(EXTRA_REQUEST_ID, requestId)
    }

    fun readOptions(intent: Intent?): CheckoutOptions? {
        if (intent == null) return null
        val paymentUrl = intent.getStringExtra(EXTRA_PAYMENT_URL) ?: return null
        val success = intent.getStringExtra(EXTRA_SUCCESS_URL) ?: return null
        val failure = intent.getStringExtra(EXTRA_FAILURE_URL) ?: return null
        val cancel = intent.getStringExtra(EXTRA_CANCEL_URL) ?: return null
        val presentation = intent.getStringExtra(EXTRA_PRESENTATION)?.let { name ->
            Presentation.entries.firstOrNull { it.name == name }
        } ?: return null
        val language = intent.getStringExtra(EXTRA_LANGUAGE) ?: return null
        val hosts = intent.getStringArrayListExtra(EXTRA_ALLOWED_HOSTS) ?: emptyList<String>()
        return try {
            CheckoutOptions(paymentUrl, MerchantUrl(success, failure, cancel), presentation, language, hosts)
        } catch (e: IllegalArgumentException) {
            null
        }
    }

    fun customTabReturn(context: Context, returnUrl: String): Intent =
        Intent(context, QasimhaCustomTabActivity::class.java)
            .putExtra(EXTRA_RETURN_URL, returnUrl)
            .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
}

internal object ResultCodec {
    private const val PREFIX = "com.qasimha.android.sdk.result."
    private const val EXTRA_KIND = PREFIX + "KIND"
    private const val EXTRA_ORDER_ID = PREFIX + "ORDER_ID"
    private const val EXTRA_ORDER_REFERENCE_ID = PREFIX + "ORDER_REFERENCE_ID"
    private const val EXTRA_STATUS = PREFIX + "STATUS"
    private const val KIND_SUCCESS = "success"
    private const val KIND_FAILURE = "failure"
    private const val KIND_CANCELLED = "cancelled"

    fun write(result: CheckoutResult): Intent {
        val intent = Intent()
        when (result) {
            is CheckoutResult.Success -> intent
                .putExtra(EXTRA_KIND, KIND_SUCCESS)
                .putExtra(EXTRA_ORDER_ID, result.orderId)
                .putExtra(EXTRA_ORDER_REFERENCE_ID, result.orderReferenceId)
            is CheckoutResult.Failure -> intent
                .putExtra(EXTRA_KIND, KIND_FAILURE)
                .putExtra(EXTRA_STATUS, result.status)
                .putExtra(EXTRA_ORDER_ID, result.orderId)
                .putExtra(EXTRA_ORDER_REFERENCE_ID, result.orderReferenceId)
            CheckoutResult.Cancelled -> intent.putExtra(EXTRA_KIND, KIND_CANCELLED)
        }
        return intent
    }

    fun read(intent: Intent?): CheckoutResult? {
        if (intent == null) return null
        val orderId = intent.getStringExtra(EXTRA_ORDER_ID)
        val reference = intent.getStringExtra(EXTRA_ORDER_REFERENCE_ID)
        return when (intent.getStringExtra(EXTRA_KIND)) {
            KIND_SUCCESS -> orderId?.let { CheckoutResult.Success(it, reference) }
            KIND_FAILURE -> CheckoutResult.Failure(
                intent.getStringExtra(EXTRA_STATUS) ?: CheckoutResult.Failure.STATUS_UNKNOWN,
                orderId,
                reference,
            )
            KIND_CANCELLED -> CheckoutResult.Cancelled
            else -> null
        }
    }
}
