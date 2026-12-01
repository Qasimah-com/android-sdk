package com.qasimha.android.sdk

import android.app.Activity
import android.content.Intent
import android.net.Uri
import com.qasimha.android.sdk.internal.ActiveCheckout
import com.qasimha.android.sdk.internal.CheckoutIntents
import com.qasimha.android.sdk.internal.PendingCallbacks
import java.util.UUID

public object QasimhaCheckout {

    /**
     * Presents the checkout and invokes [callback] once on the main thread. The callback lives
     * in memory only: if the process is killed while the checkout is open it is lost, so prefer
     * [QasimhaCheckoutContract] with `registerForActivityResult` where you can.
     */
    @JvmStatic
    public fun start(activity: Activity, options: CheckoutOptions, callback: (CheckoutResult) -> Unit) {
        val requestId = UUID.randomUUID().toString()
        PendingCallbacks.register(requestId, callback)
        activity.startActivity(CheckoutIntents.launch(activity, options, requestId))
    }

    /**
     * Hands an App Link (`https` return URL received by one of your own activities) to the
     * checkout in progress. Returns `false`, doing nothing, when no Custom Tab checkout is open
     * or the URL is not one of its return URLs.
     */
    @JvmStatic
    public fun handleReturn(uri: Uri): Boolean {
        val context = ActiveCheckout.context ?: return false
        val matcher = ActiveCheckout.matcher ?: return false
        val url = uri.toString()
        if (!matcher.matches(url)) return false
        context.startActivity(
            CheckoutIntents.customTabReturn(context, url).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
        )
        return true
    }
}
