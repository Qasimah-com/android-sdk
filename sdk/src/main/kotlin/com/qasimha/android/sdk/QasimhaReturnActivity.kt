package com.qasimha.android.sdk

import android.app.Activity
import android.os.Bundle
import com.qasimha.android.sdk.internal.ActiveCheckout
import com.qasimha.android.sdk.internal.CheckoutIntents

/** Receives the custom-scheme return URL (`${qasimhaReturnScheme}://qasimha/...`) and closes at once. */
public class QasimhaReturnActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val data = intent?.data
        if (data != null && ActiveCheckout.matcher != null) {
            startActivity(CheckoutIntents.customTabReturn(this, data.toString()))
        }
        finish()
    }
}
