package com.multimediabrowser.browser

import android.app.Activity
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.Button
import android.widget.ProgressBar
import android.widget.Toast
import com.multimediabrowser.R

class BrowserActivity : Activity() {

    private lateinit var webView: WebView
    private lateinit var progressBar: ProgressBar

    companion object {
        private const val SPOTIFY_URL =
            "https://open.spotify.com/"

        private const val APPLE_MUSIC_URL =
            "https://music.apple.com/"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_browser)

        webView = findViewById(R.id.browserWebView)
        progressBar = findViewById(R.id.loadingProgress)

        setupBrowser()
        setupButtons()

        if (savedInstanceState == null ||
            webView.restoreState(savedInstanceState) == null
        ) {
            webView.loadUrl(SPOTIFY_URL)
        }
    }

    private fun setupBrowser() {

        BrowserConfig.configure(webView)

        webView.webViewClient = BrowserClient()

        webView.webChromeClient =
            object : WebChromeClient() {

                override fun onProgressChanged(
                    view: WebView?,
                    newProgress: Int
                ) {
                    progressBar.progress = newProgress

                    progressBar.visibility =
                        if (newProgress < 100) {
                            View.VISIBLE
                        } else {
                            View.GONE
                        }
                }
            }
    }

    private fun setupButtons() {

        findViewById<Button>(R.id.spotifyButton)
            .setOnClickListener {
                webView.loadUrl(SPOTIFY_URL)
            }

        findViewById<Button>(R.id.appleMusicButton)
            .setOnClickListener {
                webView.loadUrl(APPLE_MUSIC_URL)
            }

        findViewById<Button>(R.id.backButton)
            .setOnClickListener {

                if (webView.canGoBack()) {
                    webView.goBack()
                } else {
                    showMessage("No previous page")
                }
            }

        findViewById<Button>(R.id.forwardButton)
            .setOnClickListener {

                if (webView.canGoForward()) {
                    webView.goForward()
                } else {
                    showMessage("No next page")
                }
            }

        findViewById<Button>(R.id.refreshButton)
            .setOnClickListener {
                webView.reload()
            }

        findViewById<Button>(R.id.homeButton)
            .setOnClickListener {
                finish()
            }
    }

    private fun showMessage(message: String) {

        Toast.makeText(
            this,
            message,
            Toast.LENGTH_SHORT
        ).show()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        webView.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    @Suppress("DEPRECATION")
    override fun onBackPressed() {

        if (webView.canGoBack()) {
            webView.goBack()
        } else {
            super.onBackPressed()
        }
    }

    override fun onDestroy() {

        webView.stopLoading()

        (webView.parent as? ViewGroup)
            ?.removeView(webView)

        webView.destroy()

        super.onDestroy()
    }
}