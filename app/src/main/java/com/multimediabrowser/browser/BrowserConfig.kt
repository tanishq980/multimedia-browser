package com.multimediabrowser.browser

import android.webkit.CookieManager
import android.webkit.WebSettings
import android.webkit.WebView

object BrowserConfig {

    fun configure(webView: WebView) {

        webView.settings.apply {

            javaScriptEnabled = true
            domStorageEnabled = true

            cacheMode = WebSettings.LOAD_DEFAULT

            mediaPlaybackRequiresUserGesture = true

            allowFileAccess = false
            allowContentAccess = false

            mixedContentMode =
                WebSettings.MIXED_CONTENT_NEVER_ALLOW

            javaScriptCanOpenWindowsAutomatically = false
            setSupportMultipleWindows(false)

            useWideViewPort = true
            loadWithOverviewMode = true

            setSupportZoom(true)
            builtInZoomControls = true
            displayZoomControls = false
        }

        CookieManager.getInstance().apply {
            setAcceptCookie(true)
            setAcceptThirdPartyCookies(webView, false)
        }
    }
}