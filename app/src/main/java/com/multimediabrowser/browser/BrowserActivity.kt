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
import com.multimediabrowser.BrowserRules
import com.multimediabrowser.BrowserPreferences
import com.multimediabrowser.Platforms
import com.multimediabrowser.R
import com.multimediabrowser.SleepTimer
import com.multimediabrowser.NightMode
import com.multimediabrowser.Palette
import com.multimediabrowser.ScreenLink
import com.multimediabrowser.LinkSession

class BrowserActivity : Activity(), LinkSession.Target {
    private lateinit var night: NightMode

    @Deprecated("Platform result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 5454) night.result(resultCode,data)
    }

    private lateinit var web: WebView
    private lateinit var recovery: View
    private var lastSearch = ""
    private var service = "Spotify"
    private var pendingPlatform: String? = null

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        theme.applyStyle(R.style.SoundOverlay, true)
        setContentView(R.layout.activity_browser)
        findViewById<View>(R.id.auroraBar).setBackgroundColor(Palette.bar(this))
        web = findViewById(R.id.browserWebView)
        service = state?.getString("platform") ?: intent.getStringExtra("platform") ?: Platforms.selected(this)
        val progress = findViewById<ProgressBar>(R.id.loadingProgress)
        Aurora.style(findViewById<View>(R.id.webSwitch))
        BrowserConfig.configure(web)
        recovery = findViewById(R.id.recovery3)
        Aurora.style(recovery)
        lastSearch = if (state==null) intent.getStringExtra("query").orEmpty() else ""
        Platforms.record(this,service)
        findViewById<View>(R.id.retry3).setOnClickListener { navigate(service,lastSearch) }
        findViewById<View>(R.id.switch3).setOnClickListener { switchService() }
        findViewById<View>(R.id.tab3).setOnClickListener {
            if (Platforms.tab(this,service)) finish()
        }
        web.webViewClient = BrowserClient({ showRecovery(false) },{ showRecovery(true) })
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                progress.progress = newProgress
                progress.visibility = if (newProgress < 100) View.VISIBLE else View.GONE
                updateTitle(view?.url)
            }
        }
        findViewById<View>(R.id.backButton).setOnClickListener { back() }
        findViewById<View>(R.id.webSwitch).setOnClickListener { switchService() }
        findViewById<View>(R.id.webSwitch).setOnLongClickListener {
            val previous = Platforms.previous(this)
            if(previous==null) switchService() else pick(previous)
            true
        }
        val bar = listOf(R.id.backButton,R.id.webSwitch,R.id.reload,R.id.homeButton,R.id.options)
        for ((index,id) in bar.withIndex()) {
            val control=findViewById<View>(id)
            control.nextFocusLeftId=bar.getOrNull(index-1) ?: id
            control.nextFocusRightId=bar.getOrNull(index+1) ?: id
            control.nextFocusDownId=R.id.browserWebView
        }
        web.nextFocusUpId=R.id.webSwitch
        findViewById<View>(R.id.reload).setOnClickListener { if(recovery.visibility==View.VISIBLE) navigate(service,lastSearch) else web.reload() }
        findViewById<View>(R.id.homeButton).setOnClickListener { finish() }
        findViewById<View>(R.id.options).setOnClickListener { menu() }
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) { back() }
        }
        if (state == null || web.restoreState(state) == null) {
            web.loadUrl(Platforms.url(service,lastSearch))
        }
        updateTitle(web.url)
        night = NightMode(this,false,{ _ -> },{ _ -> })
        SleepTimer.attach(this)
    }

    override fun onResume() {
        super.onResume()
        night.resume()
        ScreenLink.resume(this)
    }

    override fun onPause() {
        night.pause()
        BrowserPreferences.flushCookies()
        ScreenLink.pause(this)
        super.onPause()
    }

    override fun linkChanged() {
        findViewById<View>(R.id.options).contentDescription = "Options · " + ScreenLink.label()
    }

    override fun receive(action: String, query: String) {
        if (action == "HOME") { finish(); return }
        navigate(Aurora.name(action == "APPLE"),query)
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
        val detected = Platforms.detect(host)
        if (pendingPlatform==detected || web.progress==100) pendingPlatform=null
        if (pendingPlatform==null && detected != null && service != detected && web.progress==100) {
            lastSearch = ""
            Platforms.record(this,detected)
            service = detected
            Platforms.remember(this,service)
        }
        val label = detected ?: if (host.isEmpty()) service else "Web"
        findViewById<TextView>(R.id.webService).text = "$label  ▾"
        findViewById<TextView>(R.id.webHost).text = host
        findViewById<View>(R.id.webSwitch).contentDescription = "$label, $host, switch platform"
    }

    private fun showRecovery(failed: Boolean) {
        if (isFinishing || isDestroyed) return
        val visible = recovery.visibility == View.VISIBLE
        if (visible == failed) return
        recovery.animate().cancel()
        recovery.alpha = 1f
        if (failed && !BrowserPreferences.lite(this)) {
            recovery.alpha = 0.65f
            recovery.animate().alpha(1f).setDuration(180L).start()
        }
        recovery.visibility = if(failed) View.VISIBLE else View.GONE
        web.visibility = if(failed) View.INVISIBLE else View.VISIBLE
        for (id in listOf(R.id.backButton,R.id.webSwitch,R.id.reload,R.id.homeButton,R.id.options)) {
            findViewById<View>(id).nextFocusDownId = if(failed) R.id.retry3 else R.id.browserWebView
        }
        if(failed) {
            pendingPlatform=null
            findViewById<TextView>(R.id.recoveryText3).text =
                "Check your network, then retry $service. A browser tab uses a separate session."
            findViewById<View>(R.id.retry3).requestFocus()
        } else if (!web.isInTouchMode) web.requestFocus()
    }

    private fun navigate(name: String, query: String) {
        val active=Platforms.detect(Uri.parse(web.url.orEmpty()).host.orEmpty())
        if (BrowserRules.keepPage(active,name,query,recovery.visibility==View.VISIBLE,pendingPlatform!=null)) {
            Platforms.remember(this,name)
            Platforms.record(this,name)
            service=name
            return
        }
        showRecovery(false)
        lastSearch=query
        Platforms.record(this,name)
        web.stopLoading()
        BrowserPreferences.flushCookies()
        pendingPlatform = name
        service = name
        Platforms.remember(this,name)
        web.loadUrl(Platforms.url(name,query))
    }

    private fun pick(name: String) {
        if (Platforms.browserMode(this,name)) {
            if (Platforms.tab(this,name)) {
                Platforms.remember(this,name)
                finish()
            }
        } else navigate(name,"")
    }

    private fun switchService() = Platforms.picker(this,{
        val selected=Platforms.selected(this)
        if (Platforms.browserMode(this,selected)) finish()
        else if (selected!=service) navigate(selected,"")
    },::pick)

    private fun menu() {
        val previous = Platforms.previous(this)
        val actions = mutableListOf("Forward", "Switch platform", "Website address", "Sleep timer · " + SleepTimer.label(), ScreenLink.label(), "Login mode", "Night mode")
        if(previous!=null) actions.add("Return to $previous")
        AlertDialog.Builder(this).setTitle(R.string.au_settings)
            .setItems(actions.toTypedArray()) { _, i ->
                when (i) {
                    0 -> if (web.canGoForward()) web.goForward()
                        else Toast.makeText(this, R.string.au_no_forward, Toast.LENGTH_SHORT).show()
                    1 -> switchService()
                    3 -> SleepTimer.choose(this)
                    4 -> ScreenLink.menu(this)
                    6 -> night.menu()
                    7 -> previous?.let { pick(it) }
                    5 -> Platforms.mode(this,service,{ finish() },::pick)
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
        outState.putString("platform",service)
        web.saveState(outState)
        super.onSaveInstanceState(outState)
    }

    override fun onDestroy() {
        night.destroy()
        SleepTimer.detach(this)
        web.stopLoading()
        (web.parent as? ViewGroup)?.removeView(web)
        BrowserPreferences.cleanup(this,web)
        web.destroy()
        super.onDestroy()
    }
}
