package com.multimediabrowser.browser

import com.multimediabrowser.Studio20
import android.widget.Button
import android.app.Activity
import android.app.Dialog
import android.content.Intent
import android.view.Gravity
import android.view.Window
import android.speech.RecognizerIntent
import com.multimediabrowser.MoodLibrary
import com.multimediabrowser.QueueEditor
import com.multimediabrowser.PlaybackRules
import com.multimediabrowser.VoiceRules
import com.multimediabrowser.HeySound
import android.app.AlertDialog
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.webkit.WebChromeClient
import android.webkit.PermissionRequest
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
    private lateinit var dock: SoundDock
    private lateinit var night: NightMode

    @Deprecated("Platform result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: android.content.Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 7008 && resultCode == RESULT_OK) {
            val words=data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if(!words.isNullOrBlank()) runVoice(words)
        }
        if (requestCode == 5454) night.result(resultCode,data)
    }

    private lateinit var web: WebView
    private lateinit var recovery: View
    private var rendererLost=false
    private fun rendererExited(dead:WebView) {
        if(rendererLost)return
        rendererLost=true
        cancelRetry()
        dock.stop()
        closePrompt(true)
        controls.dismiss()
        if(edited)publishQueue()
        (dead.parent as? ViewGroup)?.removeView(dead)
        dead.destroy()
        finish()
        Toast.makeText(applicationContext,"Player closed. Reopen the service from Home.",Toast.LENGTH_LONG).show()
    }
    private var attempts23=0
    private var delay23=0L
    private val retry23=Runnable {
        if(foreground19 && !rendererLost && !isFinishing && !isDestroyed &&
            recovery.visibility==View.VISIBLE && delay23>0L) {
            attempts23++
            navigate(service,lastSearch,true)
        }
    }
    private fun cancelRetry() {
        recovery.removeCallbacks(retry23)
        delay23=0L
    }
    private fun pageFailed23(url:String,method:String) {
        if(rendererLost || isFinishing || isDestroyed || recovery.visibility==View.VISIBLE)return
        if(pendingPlatform!=null && url!=Platforms.url(service,lastSearch) && url!=web.url)return
        showRecovery(true)
        delay23=BrowserRules.retryDelay(Platforms.url(service,lastSearch),url,method,attempts23)
        if(delay23>0L) {
            findViewById<TextView>(R.id.recoveryText3).text="Connection interrupted. Retrying $service shortly."
            if(foreground19) recovery.postDelayed(retry23,delay23)
        }
    }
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
        queue.addAll(state?.getStringArrayList("queue7") ?: intent.getStringArrayListExtra("queue7") ?: arrayListOf<String>())
        if (state?.getBoolean("queueEdited7")==true) publishQueue()
        setupPanel()
        recovery = findViewById(R.id.recovery3)
        Aurora.style(recovery)
        lastSearch = if (state==null) intent.getStringExtra("query").orEmpty() else ""
        Platforms.record(this,service)
        findViewById<View>(R.id.retry3).setOnClickListener { navigate(service,lastSearch) }
        findViewById<View>(R.id.switch3).setOnClickListener { switchService() }
        findViewById<View>(R.id.tab3).setOnClickListener {
            if (Platforms.tab(this,service)) finish()
        }
        web.webViewClient = BrowserClient({ cancelRetry(); dock.pageChanged(); closePrompt(); showRecovery(false) },::pageFailed23,::rendererExited)
        web.webChromeClient = object : WebChromeClient() {
            override fun onPermissionRequest(request: PermissionRequest) {
                askMedia(request)
            }
            override fun onPermissionRequestCanceled(request: PermissionRequest) {
                if (pendingMedia === request) closePrompt(true)
            }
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
        val bar = listOf(R.id.backButton,R.id.webSwitch,R.id.reload,R.id.homeButton,R.id.soundFloat7)
        for ((index,id) in bar.withIndex()) {
            val control=findViewById<View>(id)
            control.nextFocusLeftId=bar.getOrNull(index-1) ?: id
            control.nextFocusRightId=bar.getOrNull(index+1) ?: id
            control.nextFocusDownId=R.id.browserWebView
        }
        web.nextFocusUpId=R.id.soundFloat7
        statusEvent("BUILT_IN")
        findViewById<View>(R.id.reload).setOnClickListener { if(recovery.visibility==View.VISIBLE) navigate(service,lastSearch) else web.reload() }
        findViewById<View>(R.id.homeButton).setOnClickListener { finish() }
        if (Build.VERSION.SDK_INT >= 33) {
            onBackInvokedDispatcher.registerOnBackInvokedCallback(
                android.window.OnBackInvokedDispatcher.PRIORITY_DEFAULT
            ) {
                android.util.Log.i("SoundBack28", if (!rendererLost && web.canGoBack()) "system_history" else "system_exit")
                back()
            }
        }
        val savedBrowser=state?.getBundle("browser22")
        val restored=savedBrowser!=null && runCatching { web.restoreState(savedBrowser)!=null }.getOrDefault(false)
        if (!restored) {
            web.loadUrl(Platforms.url(service,lastSearch))
        }
        updateTitle(web.url)
        night = NightMode(this,false,{ _ -> },{ _ -> })
        SleepTimer.attach(this)
    }

    private val hands by lazy {
        HeySound(this,{ ::web.isInitialized && !rendererLost && web.isShown && com.multimediabrowser.Platforms.detect(android.net.Uri.parse(web.url.orEmpty()).host.orEmpty())!=null },{ on ->
            findViewById<TextView>(R.id.soundFloat7)?.text=if(on) "● sound." else "sound."
        },::runVoice)
    }

    @Suppress("DEPRECATION")
    override fun onRequestPermissionsResult(requestCode:Int, permissions:Array<out String>, grantResults:IntArray) {
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==HeySound.REQUEST) hands.permissionResult()
    }

    private fun runVoice(words:String) {
        val text=VoiceRules.clean(words)
        val cmd=text.lowercase(java.util.Locale.ROOT)
        val entries=VoiceRules.entries(text,queue.size)
        val minutes=VoiceRules.minutes(cmd)
        fun notifyVoice(t:String) { Toast.makeText(this,t,Toast.LENGTH_SHORT).show() }
        val name=Platforms.command(this,cmd)
        when {
            cmd in listOf("stop listening","hands free off","hey sound off","mic band karo") -> { hands.disable();notifyVoice("Hey Sound off") }
            cmd in listOf("open queue","queue kholo","queue खोलो","क्यू खोलो") -> editQueue()
            cmd in listOf("undo last song","last song hatao") -> if(queue.isNotEmpty()) {
                queue.removeAt(queue.lastIndex)
                publishQueue()
                notifyVoice("Removed last queue entry")
            } else notifyVoice("Queue empty")
            entries!=null && entries.isEmpty() -> notifyVoice("Queue limit: 30 entries, 120 characters each")
            entries!=null -> {
                queue.addAll(entries)
                publishQueue()
                notifyVoice("Added ${entries.size} · Temporary queue ${queue.size}")
            }
            cmd in listOf("volume up","volume badhao","awaz badhao","आवाज बढ़ाओ","वॉल्यूम बढ़ाओ") -> volume(true)
            cmd in listOf("volume down","volume kam karo","awaz kam karo","आवाज कम करो","वॉल्यूम कम करो") -> volume(false)
            cmd in listOf("cancel timer","timer band karo") -> SleepTimer.set(this,0)
            com.multimediabrowser.PhraseGate.transport(cmd).isNotEmpty() -> dock.voice(com.multimediabrowser.PhraseGate.transport(cmd))
            minutes>=0 -> SleepTimer.set(this,minutes)
            cmd in listOf("timer","sleep timer") -> SleepTimer.choose(this)
            cmd.startsWith("night mode") || cmd in listOf("dim screen","lights on","night off","screen dim karo","light badhao") -> night.handle(cmd)
            name!=null -> pick(name)
            cmd.startsWith("search ") && text.length>7 -> navigate(service,text.drop(7).take(120))
            else -> notifyVoice("Try volume down, timer 15, search, or queue Alpha then Beta")
        }
    }

    override fun onResume() {
        super.onResume()
        foreground19=true
        if(controls.isShowing) updateTimer25.run()
        hands.resume()
        if(rendererLost)return
        if(delay23>0L) recovery.postDelayed(retry23,delay23)
        if(controls.isShowing || !miniHidden19) dock.start(220L)
        night.resume()
        ScreenLink.resume(this)
    }

    override fun onWindowFocusChanged(hasFocus:Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) hands.refresh() else hands.pauseFocus()
    }

    override fun onPause() {
        foreground19=false
        panelRoot.removeCallbacks(updateTimer25)
        recovery.removeCallbacks(retry23)
        hands.pause()
        closePrompt()
        if(!rendererLost)dock.stop()
        night.pause()
        ScreenLink.pause(this)
        super.onPause()
    }

    override fun onStop() {
        super.onStop()
        // Brief focus changes need not initiate a disk flush.
        BrowserPreferences.flushCookies()
    }

    override fun linkChanged() {
        if(controls.isShowing) panelRoot.findViewById<TextView>(R.id.tv7).text=ScreenLink.label()
    }

    override fun receive(action: String, query: String) {
        if (action == "HOME") { finish(); return }
        when(action){
            "PLAY","PAUSE","PREV","NEXT","AHEAD" -> dock.voice(action.lowercase(java.util.Locale.ROOT))
            "BACK10" -> dock.voice("back")
            "VOLUP","VOLDOWN" -> volume(action=="VOLUP")
            "DIM" -> night.handle("dim screen")
            "LIGHT" -> night.handle("lights on")
            "APPLE","SPOTIFY" -> navigate(Aurora.name(action=="APPLE"),query)
        }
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
        hands.refresh()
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
        for (id in listOf(R.id.soundFloat7)) {
            findViewById<View>(id).nextFocusDownId = if(failed) R.id.retry3 else R.id.browserWebView
        }
        if(failed) {
            pendingPlatform=null
            findViewById<TextView>(R.id.recoveryText3).text =
                "Check your network, then retry $service. A browser tab uses a separate session."
            findViewById<View>(R.id.retry3).requestFocus()
        } else if (!web.isInTouchMode) web.requestFocus()
    }

    private fun navigate(name: String, query: String, automatic:Boolean=false) {
        cancelRetry()
        if(!automatic) attempts23=0
        if(rendererLost || isFinishing || isDestroyed)return
        if(!automatic && pendingPlatform==name && lastSearch==query && recovery.visibility!=View.VISIBLE)return
        val active=Platforms.detect(Uri.parse(web.url.orEmpty()).host.orEmpty())
        val failed=recovery.visibility==View.VISIBLE
        val sameResults=pendingPlatform==null && active==name &&
            BrowserRules.sameSearch(web.url,Platforms.url(name,query),query,failed)
        if (sameResults || BrowserRules.keepPage(active,name,query,failed,pendingPlatform!=null)) {
            Platforms.remember(this,name)
            Platforms.record(this,name)
            service=name
            return
        }
        showRecovery(false)
        lastSearch=query
        Platforms.record(this,name)
        dock.pageChanged()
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

    private var pendingMedia: PermissionRequest? = null
    private var prompt: AlertDialog? = null
    private var mediaStatus = "No protected media request seen"
        set(value) {
            field = value
            statusEvent(when(value) {
                "Permission granted" -> "GRANTED"
                "Permission declined" -> "DECLINED"
                "Request outside allowed scope" -> "OUT_OF_SCOPE"
                "Waiting for choice" -> "PROMPT"
                else -> "INTERRUPTED"
            })
        }

    private fun statusEvent(code:String) {
        android.util.Log.i("SoundCheck41","RC41 " + code)
    }
    private var declined = false

    private fun eligible(r: PermissionRequest) =
        !isFinishing && !isDestroyed && web.isShown &&
        BrowserRules.canAskForMedia(web.url, r.origin.toString(), r.resources)

    private fun closePrompt(canceled: Boolean = false) {
        val r = pendingMedia ?: return
        pendingMedia = null
        prompt?.dismiss()
        prompt = null
        mediaStatus = "Request interrupted"
        if (!canceled) r.deny()
    }

    private fun decide(r: PermissionRequest, allow: Boolean) {
        if (pendingMedia !== r) return
        pendingMedia = null
        prompt = null
        if (allow && eligible(r)) {
            r.grant(arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
            mediaStatus = "Permission granted"
        } else {
            declined = !allow
            mediaStatus = if (allow) "Page changed" else "Permission declined"
            r.deny()
        }
    }

    private fun askMedia(r: PermissionRequest) {
        if (!eligible(r) || pendingMedia != null || declined) {
            if (!declined && pendingMedia == null && r.resources.contains(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))
                mediaStatus = "Request outside allowed scope"
            r.deny()
            return
        }
        pendingMedia = r
        mediaStatus = "Waiting for choice"
        prompt = AlertDialog.Builder(this)
            .setTitle("Allow Spotify protected playback?")
            .setMessage("open.spotify.com wants to use a protected media identifier to request playback licenses. This may identify your device to this site. Access is limited to this WebView.")
            .setPositiveButton("Allow") { _, _ -> decide(r,true) }
            .setNegativeButton("Decline") { _, _ -> decide(r,false) }
            .setOnCancelListener { decide(r,false) }
            .show()
    }

    private var monitoring = false
    // Optional, one-shot, event-only observation. No polling and no audio access.
    private fun checkReturn() {
        val page = web.url
        if (!BrowserRules.canAskForMedia(page,"https://open.spotify.com",arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))) {
            monitoring = false
            Toast.makeText(this,"Open Spotify in the built-in player first.",Toast.LENGTH_LONG).show()
            return
        }
        val reading = monitoring
        val script = if (reading) """(function(){
            if(location.origin!=='https://open.spotify.com')return -1;
            var f=window.__soundCheck5;
            return typeof f==='function'?f():-1;
        })()""" else """(function(){
            if(location.origin!=='https://open.spotify.com')return -1;
            if(typeof window.__soundCheck5==='function')window.__soundCheck5();
            var bits=document.querySelector('audio,video')?1:0;
            var names=['pause','waiting','playing','stalled'], until=Date.now()+120000;
            function observe(e){
                if(!(e.target instanceof HTMLMediaElement))return;
                bits|=1|(2<<names.indexOf(e.type));
            }
            names.forEach(function(n){document.addEventListener(n,observe,true)});
            var timer=setTimeout(finish,120000);
            function finish(){
                clearTimeout(timer);
                names.forEach(function(n){document.removeEventListener(n,observe,true)});
                delete window.__soundCheck5;
                return Date.now()>=until?-1:bits;
            }
            window.__soundCheck5=finish;
            return 1;
        })()"""
        web.evaluateJavascript(script) { value ->
            if (isFinishing || isDestroyed || page!=web.url) return@evaluateJavascript
            val flags=value?.toIntOrNull() ?: -1
            monitoring=!reading && flags==1
            if(monitoring) {
                Toast.makeText(this,"Lock for 30 seconds. Unlock, then Playback status → View check within 2 minutes.",Toast.LENGTH_LONG).show()
            } else {
                AlertDialog.Builder(this).setTitle("Unlock check")
                    .setMessage(BrowserRules.returnSummary(flags)+"\n\nEvents cover the whole check. They cannot confirm what you heard or identify the cause.")
                    .setPositiveButton("Close",null).show()
            }
        }
    }

    private fun showPlaybackStatus() {
        val summary = "Spotify protected media in this player: $mediaStatus.\nControls: ${dock.report}"
        val sheet = AlertDialog.Builder(this).setTitle("Sound RC8 · Built-in")
            .setNeutralButton(if (monitoring) "View check" else "Unlock check") { _,_ -> checkReturn() }
            .setMessage(summary)
            .setPositiveButton("Close",null).show()
        if (!BrowserRules.canAskForMedia(web.url,"https://open.spotify.com",arrayOf(PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID))) {
            statusEvent("OTHER_PAGE")
            sheet.setMessage(summary + "\n\nOpen the Spotify player page first.")
            return
        }
        val before = web.url
        // Only inspect browser capabilities and exposed element state, never account or track data.
        val query = """(function(){
            if (location.origin !== 'https://open.spotify.com') return 0;
            var eme = typeof navigator.requestMediaKeySystemAccess === 'function';
            var media = document.querySelectorAll('audio,video'), state=0;
            for(var i=0;i<media.length;i++){
                var m=media[i];
                if(!m.paused && !m.ended && m.readyState>=2){state=3;break;}
                state=Math.max(state,m.error ? 2 : 1);
            }
            return (eme ? 20 : 10) + state;
        })()"""
        web.evaluateJavascript(query) { result ->
            if (isFinishing || isDestroyed || !sheet.isShowing || before != web.url) return@evaluateJavascript
            val code = result?.toIntOrNull() ?: 0
            if (code !in 10..13 && code !in 20..23) {
                statusEvent("UNKNOWN")
                sheet.setMessage(summary + "\n\nCould not read player state.")
                return@evaluateJavascript
            }
            val api = if (code >= 20) "available" else "unavailable"
            val state = listOf("No exposed media element","Idle or loading","Media element error","Active media element")[code%10]
            statusEvent("CHECK_" + code)
            sheet.setMessage(summary + "\n\nProtected media API: $api\n$state\n\nThese signals cannot confirm a license or audible playback.")
        }
    }

    private lateinit var panelRoot: View
    private lateinit var controls: Dialog
    private val queue= arrayListOf<String>()
    private var edited=false
    private fun publishQueue() {
        edited=true
        setResult(RESULT_OK,Intent().putStringArrayListExtra("queue7",ArrayList(queue)))
    }
    private fun inPlayerLibrary(){
        MoodLibrary(this){ entries ->
            queue.clear()
            queue.addAll(entries)
            publishQueue()
            Toast.makeText(this,"Loaded · "+queue.size+" in queue",Toast.LENGTH_SHORT).show()
            editQueue()
        }.browse {
            val names=Aurora.prefs(this).getStringSet("library",emptySet<String>()).orEmpty().sorted()
            if(names.isEmpty())Toast.makeText(this,"Use Track tools to save a search",Toast.LENGTH_SHORT).show()
            else AlertDialog.Builder(this).setTitle("Saved searches")
                .setItems(names.toTypedArray()){_,i->trackTools(names[i])}
                .setNegativeButton("Close",null).show()
        }
    }
    private fun trackTools(saved:String?=null){
        TrackTools(this,web,service,queue,{publishQueue()},{editQueue()}){ name,query ->
            if(Platforms.browserMode(this,name)){
                if(Platforms.tab(this,name,query)) Platforms.remember(this,name)
            }else navigate(name,query)
        }.show(saved)
    }
    private fun editQueue(extra:List<String> = emptyList()) {
        val moods=MoodLibrary(this) { entries ->
            queue.clear()
            queue.addAll(entries)
            publishQueue()
        }
        QueueEditor(this,queue+extra,service,{ entries ->
            queue.clear()
            queue.addAll(entries)
            publishQueue()
        },{ term -> navigate(service,term) },moods).show()
    }

    private fun volume(up:Boolean) {
        val a=getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        try {
            if(!a.isVolumeFixed){
                val dir=if(up) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER
                a.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC,dir,android.media.AudioManager.FLAG_SHOW_UI)
                return
            }
        }catch(_:SecurityException){}
        Toast.makeText(this,"Use the device volume keys",Toast.LENGTH_SHORT).show()
    }

    @Suppress("DEPRECATION")
    private fun speak() {
        val i=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT,"Search, volume up, timer 15, queue Alpha then Beta")
        try { startActivityForResult(i,7008) } catch(_:Exception) { review("") }
    }

    private fun review(words:String) {
        val box=android.widget.EditText(this).apply {
            hint="Command or search"
            setText(words)
            setSingleLine(true)
        }
        AlertDialog.Builder(this).setTitle("Review voice command")
            .setMessage("Try volume down, night mode, timer 15 or open queue. Search and platform changes can stop the current track.")
            .setView(box).setNegativeButton("Cancel",null)
            .setPositiveButton("Continue"){ _,_ ->
                val raw=box.text.toString().trim().trimEnd('.','!','?')
                if(raw.isBlank()) return@setPositiveButton
                val cmd=raw.lowercase(java.util.Locale.ROOT)
                val draft=PlaybackRules.draft(raw,queue.size)
                val timer=Regex("""(?:sleep )?timer (\d{1,3})(?: minutes?| min)?""").matchEntire(cmd)
                val platform=Platforms.command(this,cmd)
                when {
                    draft!=null && draft.isEmpty() -> Toast.makeText(this,"Check queue length and song names",Toast.LENGTH_SHORT).show()
                    draft!=null -> { queue.addAll(draft);publishQueue();editQueue() }
                    cmd in listOf("open queue","queue kholo","queue खोलो") -> editQueue()
                    cmd in listOf("volume up","volume badhao","awaz badhao","आवाज बढ़ाओ") -> volume(true)
                    cmd in listOf("volume down","volume kam karo","awaz kam karo","आवाज कम करो") -> volume(false)
                    cmd in listOf("night mode","night mode kholo") -> night.menu()
                    cmd in listOf("timer","sleep timer") -> SleepTimer.choose(this)
                    cmd in listOf("cancel timer","timer band karo") -> SleepTimer.set(this,0)
                    timer!=null -> SleepTimer.set(this,timer.groupValues[1].toInt())
                    platform!=null -> pick(platform)
                    cmd in listOf("play","pause","stop","skip","next","previous","next song","previous song","agla gana","pause karo") ->
                        Toast.makeText(this,"Use the service's own playback controls",Toast.LENGTH_SHORT).show()
                    else -> {
                        val term=raw.replaceFirst(Regex("""(?i)^search\s+"""),"").take(120)
                        AlertDialog.Builder(this).setTitle("Search $service?")
                            .setMessage("Searching for $term replaces this page.")
                            .setPositiveButton("Search"){ _,_ -> navigate(service,term) }
                            .setNegativeButton("Stay here",null).show()
                    }
                }
            }.show()
    }

    private var miniHidden19=false
    private var foreground19=false
    private fun setupPanel() {
        val button=findViewById<View>(R.id.soundFloat7)
        button.setOnClickListener { openPanel() }
        button.setOnLongClickListener { hands.configure(); true }
        val body=layoutInflater.inflate(R.layout.panel7,null)
        panelRoot=body
        controls=Dialog(this)
        controls.requestWindowFeature(Window.FEATURE_NO_TITLE)
        controls.setContentView(body)
        controls.setCanceledOnTouchOutside(true)
        controls.window?.apply {
            setBackgroundDrawable(android.graphics.drawable.ColorDrawable(android.graphics.Color.TRANSPARENT))
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            setDimAmount(.34f)
        }
        dock=SoundDock(this,web,body)
        val tone=Studio20.accent(this)
        Studio20.glass(body,tone)
        Studio20.glass(findViewById<View>(R.id.mini19),tone)
        Studio20.primary(findViewById<TextView>(R.id.miniPlay19),tone)
        Studio20.primary(body.findViewById<TextView>(R.id.soundToggle6),tone)
        Studio20.title(body.findViewById<TextView>(R.id.soundTrack6))
        val full=body.findViewById<Button>(R.id.full20)
        val cover=body.findViewById<View>(R.id.cover20)
        cover.clipToOutline=true
        full.setOnClickListener {
            val large=cover.visibility!=View.VISIBLE
            val dm=resources.displayMetrics
            cover.layoutParams=cover.layoutParams.apply { height=minOf((dm.heightPixels*.39f).toInt(),(350*dm.density).toInt()) }
            cover.visibility=if(large) View.VISIBLE else View.GONE
            full.text=if(large) "Mini" else "Full"
            val width=if(large) ViewGroup.LayoutParams.MATCH_PARENT else minOf((480*dm.density).toInt(),(dm.widthPixels*.95f).toInt())
            controls.window?.setLayout(width,if(large) ViewGroup.LayoutParams.MATCH_PARENT else ViewGroup.LayoutParams.WRAP_CONTENT)
            (body as? android.widget.ScrollView)?.scrollTo(0,0)
        }
        val extras=body.findViewById<View>(R.id.extras19)
        val expand=body.findViewById<Button>(R.id.expand19)
        expand.setOnClickListener {
            val opening=extras.visibility!=View.VISIBLE
            extras.visibility=if(opening) View.VISIBLE else View.GONE
            expand.text=if(opening) "Less" else "More controls"
        }
        findViewById<View>(R.id.miniInfo25).setOnClickListener { openPanel() }
        findViewById<View>(R.id.miniHide19).setOnClickListener {
            miniHidden19=true
            if(!rendererLost)dock.stop()
        }
        controls.setOnDismissListener {
            panelRoot.removeCallbacks(updateTimer25)
            if(!rendererLost && (!foreground19 || miniHidden19)) dock.stop()
        }
        fun bind(id:Int,action:()->Unit){
            body.findViewById<View>(id).setOnClickListener { controls.dismiss();action() }
        }
        bind(R.id.wake8) { hands.configure() }
        bind(R.id.close7) {}
        bind(R.id.soundNight41) { night.menu() }
        bind(R.id.soundTimer41) { SleepTimer.choose(this) }
        bind(R.id.soundStatus41) { showPlaybackStatus() }
        bind(R.id.trackTools12) { trackTools() }
        bind(R.id.library12) { inPlayerLibrary() }
        bind(R.id.queue7) { editQueue() }
        bind(R.id.switch7) { switchService() }
        bind(R.id.tv7) { ScreenLink.menu(this) }
        bind(R.id.voice7) { speak() }
        bind(R.id.more7) { menu() }
        body.findViewById<View>(R.id.down7).setOnClickListener { volume(false) }
        body.findViewById<View>(R.id.up7).setOnClickListener { volume(true) }
    }

    private val updateTimer25=object:Runnable {
        override fun run(){
            panelRoot.removeCallbacks(this)
            if(!foreground19 || !controls.isShowing || rendererLost || isDestroyed || isFinishing)return
            val left=SleepTimer.remaining()
            panelRoot.findViewById<TextView>(R.id.detail7).text=if(left>0L)
                "$service  ·  Sleep in "+SleepTimer.label().removeSuffix(" left") else service
            if(left>0L) panelRoot.postDelayed(this,(left-1L)%60000L+100L)
        }
    }
    private fun openPanel(){
        if(rendererLost || isFinishing || isDestroyed || controls.isShowing)return
        val metrics=resources.displayMetrics
        val width=minOf((480*metrics.density).toInt(),(metrics.widthPixels*.95f).toInt())
        panelRoot.findViewById<TextView>(R.id.wake8).text=if(Aurora.prefs(this).getBoolean("wake8",false)) "Hey Sound · On" else "Hey Sound · Set up"
        panelRoot.findViewById<View>(R.id.extras19).visibility=View.GONE
        panelRoot.findViewById<Button>(R.id.expand19).text="More controls"
        (panelRoot as? android.widget.ScrollView)?.scrollTo(0,0)
        miniHidden19=false
        panelRoot.findViewById<View>(R.id.cover20).visibility=View.GONE
        panelRoot.findViewById<Button>(R.id.full20).text="Full"
        controls.show()
        controls.window?.setLayout(width,ViewGroup.LayoutParams.WRAP_CONTENT)
        updateTimer25.run()
        panelRoot.findViewById<TextView>(R.id.queue7).text="Queue  ·  "+queue.size
        panelRoot.findViewById<TextView>(R.id.tv7).text=ScreenLink.label()
        panelRoot.findViewById<View>(R.id.queue7).requestFocus()
        dock.start()
    }

    private fun menu() {
        val previous = Platforms.previous(this)
        val actions = mutableListOf("Forward", "Switch platform", "Website address", "Sleep timer · " + SleepTimer.label(), ScreenLink.label(), "Login mode", "Night mode", "Playback status", "Storage & sign-in")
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
                    7 -> showPlaybackStatus()
                    8 -> com.multimediabrowser.StoragePanel.show(this,web)
                    9 -> previous?.let { pick(it) }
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
        cancelRetry()
        if (!rendererLost && web.canGoBack()) web.goBack() else finish()
    }

    @Deprecated("Legacy Android back dispatch. API 33+ uses OnBackInvokedCallback.")
    override fun onBackPressed() = back()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("queue7",ArrayList(queue))
        outState.putBoolean("queueEdited7",edited)
        outState.putString("platform",service)
        super.onSaveInstanceState(outState)
        if(rendererLost)return
        val browser=Bundle()
        runCatching {
            if(web.saveState(browser)!=null){
                val parcel=android.os.Parcel.obtain()
                try {
                    parcel.writeBundle(browser)
                    if(BrowserRules.retainHistory(parcel.dataSize()))outState.putBundle("browser22",browser)
                } finally { parcel.recycle() }
            }
        }
    }

    override fun onDestroy() {
        cancelRetry()
        closePrompt()
        if(!rendererLost)dock.stop()
        controls.dismiss()
        night.destroy()
        SleepTimer.detach(this)
        if(rendererLost){ super.onDestroy(); return }
        web.stopLoading()
        (web.parent as? ViewGroup)?.removeView(web)
        BrowserPreferences.cleanup(this,web)
        web.destroy()
        super.onDestroy()
    }
}
