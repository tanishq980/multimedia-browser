package com.multimediabrowser.browser

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class BrowserClient(private val started: () -> Unit, private val pageFailed: () -> Unit) : WebViewClient() {
    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
        started()
    }
    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
        if (request.isForMainFrame && error.errorCode in listOf(
                WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT,
                WebViewClient.ERROR_TIMEOUT, WebViewClient.ERROR_IO)) pageFailed()
    }

    override fun shouldOverrideUrlLoading(
        view: WebView,
        request: WebResourceRequest
    ): Boolean {

        val scheme = request.url.scheme

        return !scheme.equals("https", ignoreCase = true)
    }

    @Suppress("DEPRECATION")
    override fun shouldOverrideUrlLoading(
        view: WebView,
        url: String
    ): Boolean {

        return !url.startsWith(
            "https://",
            ignoreCase = true
        )
    }
}