package com.qasimha.android.sdk

import android.content.Context
import android.text.SpannableString
import android.text.Spanned
import android.text.style.DynamicDrawableSpan
import android.text.style.ImageSpan
import android.util.AttributeSet
import android.view.View
import android.widget.FrameLayout
import android.widget.TextView
import androidx.appcompat.content.res.AppCompatResources
import androidx.appcompat.widget.AppCompatTextView
import com.qasimha.android.sdk.internal.PlansClient
import com.qasimha.android.sdk.internal.PlansEndpoint
import com.qasimha.android.sdk.internal.PromoLine
import com.qasimha.android.sdk.internal.PromoResolver
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors
import kotlin.math.roundToInt

/**
 * "Split into N payments of [symbol] X" fed by `GET /api/v1/widget/plans`. Needs a publishable
 * key (`pk_test_…` picks the sandbox API, `pk_live_…` production) and a strict decimal amount.
 * Renders nothing, and takes no space, until the API answers with a plan.
 */
public class QasimhaPromoView @JvmOverloads constructor(
    context: Context,
    attrs: AttributeSet? = null,
    defStyleAttr: Int = 0,
) : FrameLayout(context, attrs, defStyleAttr) {

    public val textView: TextView = AppCompatTextView(context)

    public var amount: String? = null
        set(value) {
            field = value
            refresh()
        }

    public var publicKey: String? = null
        set(value) {
            field = value
            refresh()
        }

    public var lang: String = "ar"
        set(value) {
            field = if (value == "en") "en" else "ar"
            refresh()
        }

    private var sequence = 0
    private var refreshPosted = false

    init {
        val a = context.obtainStyledAttributes(attrs, R.styleable.QasimhaPromoView, defStyleAttr, 0)
        try {
            amount = a.getString(R.styleable.QasimhaPromoView_qasimhaAmount)
            publicKey = a.getString(R.styleable.QasimhaPromoView_qasimhaPublicKey)
            lang = if (a.getInt(R.styleable.QasimhaPromoView_qasimhaLang, 0) == 1) "en" else "ar"
        } finally {
            a.recycle()
        }
        textView.textAlignment = View.TEXT_ALIGNMENT_VIEW_START
        addView(textView, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT))
        clear()
    }

    override fun onAttachedToWindow() {
        super.onAttachedToWindow()
        refresh()
    }

    override fun onDetachedFromWindow() {
        sequence++
        super.onDetachedFromWindow()
    }

    public fun refresh() {
        if (refreshPosted || !isAttachedToWindow) return
        refreshPosted = true
        post {
            refreshPosted = false
            load()
        }
    }

    private fun load() {
        val key = publicKey?.trim()
        val value = PlansEndpoint.parseAmount(amount)
        val url = if (key != null && value != null) PlansEndpoint.url(key, value, lang) else null
        if (key == null || value == null || url == null) {
            clear()
            return
        }
        val language = lang
        val ticket = ++sequence
        EXECUTOR.execute {
            val line = PromoResolver.resolve(PlansClient.get(url, key), value, language)
            post { if (ticket == sequence) render(line) }
        }
    }

    private fun render(line: PromoLine?) {
        val drawable = AppCompatResources.getDrawable(context, R.drawable.qasimha_riyal)?.mutate()
        if (line == null || line.symbolIndex < 0 || drawable == null) {
            clear()
            return
        }
        drawable.setTint(textView.currentTextColor)
        val height = textView.textSize * SYMBOL_HEIGHT_EM
        drawable.setBounds(0, 0, (height * SYMBOL_ASPECT).roundToInt(), height.roundToInt())
        val spannable = SpannableString(line.text)
        spannable.setSpan(
            ImageSpan(drawable, DynamicDrawableSpan.ALIGN_BASELINE),
            line.symbolIndex,
            line.symbolIndex + 1,
            Spanned.SPAN_EXCLUSIVE_EXCLUSIVE,
        )
        val rtl = lang == "ar"
        textView.layoutDirection = if (rtl) View.LAYOUT_DIRECTION_RTL else View.LAYOUT_DIRECTION_LTR
        textView.textDirection = if (rtl) View.TEXT_DIRECTION_RTL else View.TEXT_DIRECTION_LTR
        textView.setText(spannable, TextView.BufferType.SPANNABLE)
        textView.contentDescription = line.accessibleText
        visibility = View.VISIBLE
    }

    private fun clear() {
        textView.text = ""
        textView.contentDescription = null
        visibility = View.GONE
    }

    private companion object {
        const val SYMBOL_HEIGHT_EM = 0.82f
        const val SYMBOL_ASPECT = 1124.14f / 1256.39f
        val EXECUTOR: ExecutorService = Executors.newCachedThreadPool { runnable ->
            Thread(runnable, "qasimha-promo").apply { isDaemon = true }
        }
    }
}
