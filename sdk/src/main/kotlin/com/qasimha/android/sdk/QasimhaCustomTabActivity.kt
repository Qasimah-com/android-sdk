package com.qasimha.android.sdk

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import com.qasimha.android.sdk.internal.ActiveCheckout
import com.qasimha.android.sdk.internal.CheckoutIntents
import com.qasimha.android.sdk.internal.PendingCallbacks
import com.qasimha.android.sdk.internal.ResultCodec
import com.qasimha.android.sdk.internal.ReturnUrlMatcher

/** Internal host for [Presentation.CUSTOM_TAB]; do not start it yourself. */
public class QasimhaCustomTabActivity : Activity() {

    private var options: CheckoutOptions? = null
    private var matcher: ReturnUrlMatcher? = null
    private var requestId: String? = null
    private var tabLaunched = false
    private var returnUrl: String? = null
    private var delivered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val opts = CheckoutIntents.readOptions(intent)
        if (opts == null) {
            finish()
            return
        }
        options = opts
        requestId = intent.getStringExtra(CheckoutIntents.EXTRA_REQUEST_ID)
        tabLaunched = savedInstanceState?.getBoolean(STATE_TAB_LAUNCHED) ?: false
        val m = ReturnUrlMatcher(opts.merchantUrl)
        matcher = m
        ActiveCheckout.set(applicationContext, m)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.getStringExtra(CheckoutIntents.EXTRA_RETURN_URL)?.let { returnUrl = it }
    }

    override fun onResume() {
        super.onResume()
        val opts = options ?: return
        val url = returnUrl
        if (url != null) {
            deliver(matcher?.resultFor(url) ?: CheckoutResult.Cancelled)
            return
        }
        if (!tabLaunched) {
            tabLaunched = true
            launchTab(opts)
            return
        }
        deliver(CheckoutResult.Cancelled)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(STATE_TAB_LAUNCHED, tabLaunched)
    }

    override fun onDestroy() {
        if (isFinishing) ActiveCheckout.clear()
        super.onDestroy()
    }

    private fun launchTab(opts: CheckoutOptions) {
        val tab = CustomTabsIntent.Builder()
            .setShowTitle(false)
            .setShareState(CustomTabsIntent.SHARE_STATE_OFF)
            .setUrlBarHidingEnabled(false)
            .build()
        try {
            tab.launchUrl(this, opts.effectivePaymentUrl.toUri())
        } catch (e: ActivityNotFoundException) {
            deliver(CheckoutResult.Failure(CheckoutResult.Failure.STATUS_NO_BROWSER, null, null))
        }
    }

    private fun deliver(result: CheckoutResult) {
        if (delivered) return
        delivered = true
        ActiveCheckout.clear()
        setResult(RESULT_OK, ResultCodec.write(result))
        PendingCallbacks.deliver(requestId, result)
        finish()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            overrideActivityTransition(OVERRIDE_TRANSITION_CLOSE, 0, 0)
        } else {
            @Suppress("DEPRECATION")
            overridePendingTransition(0, 0)
        }
    }

    private companion object {
        const val STATE_TAB_LAUNCHED = "com.qasimha.android.sdk.TAB_LAUNCHED"
    }
}
