package com.multimediabrowser.browser

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.WebView
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import com.multimediabrowser.Aurora
import com.multimediabrowser.R
import com.multimediabrowser.SleepTimer
import com.multimediabrowser.Palette
import com.multimediabrowser.ScreenLink

class BrowserActivity : Activity(), ScreenLink.Target {
    private lateinit var web: WebView
    private var apple = false

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        setContentView(R.layout.activity_browser)
        findViewById<View>(R.id.auroraBar).setBackgroundColor(Palette.bar(this))
        web = findViewById(R.id.browserWebView)
        apple = state?.getBoolean("apple") ?: intent.getBooleanExtra("apple", false)
        val progress = findViewById<ProgressBar>(R.id.loadingProgress)
        Aurora.style(findViewById<View>(R.id.webSwitch))
        BrowserConfig.configure(web)
        web.webViewClient = BrowserClient()
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                updateTitle(view?.url)
            }
        }
        findViewById<View>(R.id.backButton).setOnClickListener { back() }
        findViewById<View>(R.id.webSwitch).setOnClickListener { switchService() }
        findViewById<View>(R.id.reload).setOnClickListener { web.reload() }
        findViewById<View>(R.id.homeButton).setOnClickListener { finish() }
        findViewById<View>(R.id.options).setOnClickListener { menu() }
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { back() }
        }
        if (state == null || web.restoreState(state) == null) {
            web.loadUrl(Aurora.url(apple, intent.getStringExtra("query").orEmpty()))
        }
        updateTitle(web.url)
        SleepTimer.attach(this)
    }

    override fun onResume() {
        super.onResume()
        SleepTimer.check()
        ScreenLink.resume(this)
    }

    override fun onPause() {
        ScreenLink.pause(this)
        super.onPause()
    }

    override fun linkChanged() {
        findViewById<View>(R.id.options).contentDescription = "Options · " + ScreenLink.label()
    }

    override fun receive(action: String, query: String) {
        if (action == "HOME") { finish(); return }
        apple = action == "APPLE"
        Aurora.prefs(this).edit().putBoolean("apple", apple).apply()
        web.stopLoading()
        web.loadUrl(Aurora.url(apple, query))
    }

    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (keyCode == android.view.KeyEvent.KEYCODE_MENU) {
            findViewById<View>(R.id.webSwitch).requestFocus()
            menu()
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    internal fun expire() {
        if (isFinishing || isDestroyed) return
        web.stopLoading()
        web.loadUrl("about:blank")
        web.onPause()
        finish()
    }

    private fun updateTitle(url: String?) {
        val host = url?.let { Uri.parse(it).host }.orEmpty()
        val detected = when (host) {
            "music.apple.com" -> true
            "open.spotify.com" -> false
            else -> null
        }
        if (detected != null && detected != apple) {
            apple = detected
            Aurora.prefs(this).edit().putBoolean("apple", apple).apply()
        }
        val label = if (detected == null && host.isNotEmpty()) "Web" else Aurora.name(apple)
        findViewById<TextView>(R.id.webService).text = "$label  ▾"
        findViewById<TextView>(R.id.webHost).text = host
        findViewById<View>(R.id.webSwitch).contentDescription = "$label, $host, switch platform"
    }

    private fun switchService() = Aurora.choose(this, apple) { selected ->
        if (selected != apple) {
            apple = selected
            Aurora.prefs(this).edit().putBoolean("apple", apple).apply()
            web.loadUrl(Aurora.url(apple, ""))
        }
    }

    private fun menu() {
        AlertDialog.Builder(this).setTitle(R.string.au_settings)
            .setItems(arrayOf("Forward", "Switch platform", "Website address", "Sleep timer · " + SleepTimer.label(), ScreenLink.label())) { _, i ->
                when (i) {
                    0 -> if (web.canGoForward()) web.goForward()
                        else Toast.makeText(this, R.string.au_no_forward, Toast.LENGTH_SHORT).show()
                    1 -> switchService()
                    3 -> SleepTimer.choose(this)
                    4 -> ScreenLink.menu(this)
                    2 -> {
                        val uri = Uri.parse(web.url.orEmpty())
                        AlertDialog.Builder(this).setTitle("Website origin")
                            .setMessage(if (uri.host == null) "Loading…" else
                                uri.scheme + "://" + uri.host + if (uri.port == -1) "" else ":" + uri.port)
                            .setPositiveButton(R.string.au_close, null).show()
                    }
                }
            }.show()
    }

    private fun back() {
        if (web.canGoBack()) web.goBack() else finish()
    }

    @Deprecated("Legacy Android back dispatch. API 33+ uses OnBackInvokedCallback.")
    override fun onBackPressed() = back()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putBoolean("apple", apple)
        web.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        SleepTimer.detach(this)
        web.stopLoading()
        (web.parent as? ViewGroup)?.removeView(web)
        web.destroy()
        super.onDestroy()
    }
}
