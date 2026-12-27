package com.multimediabrowser.browser

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class BrowserClient : WebViewClient() {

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