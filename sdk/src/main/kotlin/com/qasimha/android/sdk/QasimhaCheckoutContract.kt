package com.qasimha.android.sdk

import android.app.Activity
import android.content.Context
import android.content.Intent
import androidx.activity.result.contract.ActivityResultContract
import com.qasimha.android.sdk.internal.CheckoutIntents
import com.qasimha.android.sdk.internal.ResultCodec

/**
 * `registerForActivityResult(QasimhaCheckoutContract()) { result -> ... }` then `launch(options)`.
 */
public class QasimhaCheckoutContract : ActivityResultContract<CheckoutOptions, CheckoutResult>() {

    override fun createIntent(context: Context, input: CheckoutOptions): Intent =
        CheckoutIntents.launch(context, input, null)

    override fun parseResult(resultCode: Int, intent: Intent?): CheckoutResult =
        if (resultCode == Activity.RESULT_OK) ResultCodec.read(intent) ?: CheckoutResult.Cancelled
        else CheckoutResult.Cancelled
}
