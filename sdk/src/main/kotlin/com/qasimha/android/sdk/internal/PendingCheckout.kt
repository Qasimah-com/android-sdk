package com.qasimha.android.sdk.internal

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.qasimha.android.sdk.CheckoutResult
import java.util.concurrent.ConcurrentHashMap

internal object PendingCallbacks {
    private val callbacks = ConcurrentHashMap<String, (CheckoutResult) -> Unit>()
    private val main = Handler(Looper.getMainLooper())

    fun register(requestId: String, callback: (CheckoutResult) -> Unit) {
        callbacks[requestId] = callback
    }

    fun deliver(requestId: String?, result: CheckoutResult) {
        val callback = requestId?.let { callbacks.remove(it) } ?: return
        main.post { callback(result) }
    }
}

internal object ActiveCheckout {
    private class Entry(val context: Context, val matcher: ReturnUrlMatcher)

    @SuppressLint("StaticFieldLeak")
    @Volatile
    private var current: Entry? = null

    val context: Context? get() = current?.context
    val matcher: ReturnUrlMatcher? get() = current?.matcher

    fun set(appContext: Context, matcher: ReturnUrlMatcher) {
        current = Entry(appContext, matcher)
    }

    fun clear() {
        current = null
    }
}
