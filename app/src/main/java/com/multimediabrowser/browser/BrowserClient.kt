package com.multimediabrowser.browser

import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient

class BrowserClient(private val started: () -> Unit, private val pageFailed: (String,String) -> Unit, private val exited: (WebView) -> Unit) : WebViewClient() {
    private val persist=Runnable { com.multimediabrowser.BrowserPreferences.flushCookies() }
    @android.annotation.TargetApi(26)
    override fun onRenderProcessGone(view:WebView,detail:android.webkit.RenderProcessGoneDetail):Boolean {
        view.removeCallbacks(persist)
        exited(view)
        return true
    }
    override fun doUpdateVisitedHistory(view:WebView,url:String,isReload:Boolean) {
        super.doUpdateVisitedHistory(view,url,isReload)
        if(url.startsWith("https://",true)){
            view.removeCallbacks(persist)
            view.postDelayed(persist,1500L)
        }
    }
    override fun onPageFinished(view:WebView,url:String) {
        super.onPageFinished(view,url)
        if(url.startsWith("https://",true) && url==view.url){
            view.removeCallbacks(persist)
            view.postDelayed(persist,650L)
        }
    }
    override fun onPageStarted(view: WebView, url: String, favicon: android.graphics.Bitmap?) {
        view.removeCallbacks(persist)
        started()
    }
    override fun onReceivedError(view: WebView, request: WebResourceRequest, error: android.webkit.WebResourceError) {
        if (request.isForMainFrame && error.errorCode in listOf(
                WebViewClient.ERROR_HOST_LOOKUP, WebViewClient.ERROR_CONNECT,
                WebViewClient.ERROR_TIMEOUT, WebViewClient.ERROR_IO)) pageFailed(request.url.toString(),request.method)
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