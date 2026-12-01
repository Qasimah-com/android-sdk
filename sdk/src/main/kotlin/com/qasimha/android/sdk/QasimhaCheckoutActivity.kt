package com.qasimha.android.sdk

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.GeolocationPermissions
import android.webkit.HttpAuthHandler
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import android.widget.ProgressBar
import androidx.activity.OnBackPressedCallback
import androidx.appcompat.app.AppCompatActivity
import com.qasimha.android.sdk.internal.CheckoutIntents
import com.qasimha.android.sdk.internal.NavigationAllowList
import com.qasimha.android.sdk.internal.PendingCallbacks
import com.qasimha.android.sdk.internal.ResultCodec
import com.qasimha.android.sdk.internal.ReturnUrlMatcher

/** Internal host for [Presentation.WEB_VIEW]; do not start it yourself. */
public class QasimhaCheckoutActivity : AppCompatActivity() {

    private var matcher: ReturnUrlMatcher? = null
    private var allowList: NavigationAllowList? = null
    private var requestId: String? = null
    private var webView: WebView? = null
    private var progress: ProgressBar? = null
    private var delivered = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val options = CheckoutIntents.readOptions(intent)
        if (options == null) {
            finish()
            return
        }
        requestId = intent.getStringExtra(CheckoutIntents.EXTRA_REQUEST_ID)
        matcher = ReturnUrlMatcher(options.merchantUrl)
        allowList = NavigationAllowList.forCheckout(options)

        val root = FrameLayout(this)
        val web = WebView(this)
        val bar = ProgressBar(this).apply { isIndeterminate = true }
        root.addView(web, FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT))
        root.addView(
            bar,
            FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.CENTER),
        )
        setContentView(root)
        webView = web
        progress = bar
        harden(web)
        web.webViewClient = Client()
        web.webChromeClient = ChromeClient()

        onBackPressedDispatcher.addCallback(
            this,
            object : OnBackPressedCallback(true) {
                override fun handleOnBackPressed() {
                    if (web.canGoBack()) web.goBack() else deliver(CheckoutResult.Cancelled)
                }
            },
        )

        if (savedInstanceState == null || web.restoreState(savedInstanceState) == null) {
            web.loadUrl(options.effectivePaymentUrl)
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        webView?.saveState(outState)
    }

    override fun onDestroy() {
        webView?.let {
            it.stopLoading()
            it.webViewClient = WebViewClient()
            it.destroy()
        }
        webView = null
        super.onDestroy()
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun harden(web: WebView) {
        web.settings.apply {
            javaScriptEnabled = true
            domStorageEnabled = true
            allowFileAccess = false
            allowContentAccess = false
            mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
            setSupportMultipleWindows(false)
            javaScriptCanOpenWindowsAutomatically = false
            setGeolocationEnabled(false)
            setSupportZoom(false)
            builtInZoomControls = false
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) safeBrowsingEnabled = true
        }
        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(web, false)
        }
    }

    private fun deliver(result: CheckoutResult) {
        if (delivered) return
        delivered = true
        setResult(RESULT_OK, ResultCodec.write(result))
        PendingCallbacks.deliver(requestId, result)
        finish()
    }

    private inner class Client : WebViewClient() {
        override fun shouldOverrideUrlLoading(view: WebView, request: WebResourceRequest): Boolean {
            val url = request.url.toString()
            matcher?.resultFor(url)?.let {
                deliver(it)
                return true
            }
            return allowList?.allows(url) != true
        }

        override fun onReceivedSslError(view: WebView, handler: SslErrorHandler, error: SslError) {
            handler.cancel()
            deliver(CheckoutResult.Failure(CheckoutResult.Failure.STATUS_SSL_ERROR, null, null))
        }

        override fun onReceivedHttpAuthRequest(view: WebView, handler: HttpAuthHandler, host: String, realm: String) {
            handler.cancel()
        }

        override fun onReceivedError(view: WebView, request: WebResourceRequest, error: WebResourceError) {
            if (request.isForMainFrame && error.errorCode in FATAL_ERRORS) {
                deliver(CheckoutResult.Failure(CheckoutResult.Failure.STATUS_NETWORK_ERROR, null, null))
            }
        }

        override fun onPageStarted(view: WebView, url: String, favicon: Bitmap?) {
            progress?.visibility = View.VISIBLE
        }

        override fun onPageFinished(view: WebView, url: String) {
            progress?.visibility = View.GONE
        }
    }

    private class ChromeClient : WebChromeClient() {
        override fun onPermissionRequest(request: PermissionRequest) {
            request.deny()
        }

        override fun onGeolocationPermissionsShowPrompt(origin: String, callback: GeolocationPermissions.Callback) {
            callback.invoke(origin, false, false)
        }
    }

    private companion object {
        val FATAL_ERRORS = setOf(
            WebViewClient.ERROR_HOST_LOOKUP,
            WebViewClient.ERROR_CONNECT,
            WebViewClient.ERROR_TIMEOUT,
            WebViewClient.ERROR_IO,
            WebViewClient.ERROR_FAILED_SSL_HANDSHAKE,
        )
    }
}
