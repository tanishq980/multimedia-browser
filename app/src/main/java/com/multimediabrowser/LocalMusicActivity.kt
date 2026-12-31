package com.multimediabrowser

import android.app.*
import android.content.*
import android.media.*
import android.media.audiofx.Equalizer
import android.net.Uri
import android.os.*
import android.provider.OpenableColumns
import android.view.*
import android.widget.*
import java.security.MessageDigest
import kotlin.concurrent.thread

@Suppress("DEPRECATION")
class LocalMusicActivity : Activity(), LinkSession.Target {
    private lateinit var night: NightMode
    private fun nightTransport(action: String) {
        if (action == "remember") { night.remember(ready && player?.isPlaying == true); return }
        if (room.following) { note("Leave the room to control playback"); return }
        if (!ready) return
        when (action) {
            "pause" -> pauseTrack()
            "resume" -> if (player?.isPlaying == false) toggle()
            else -> if (tracks.isNotEmpty()) {
                val delta = if (action.startsWith("next")) 1 else -1
                load((index + delta + tracks.size) % tracks.size, action.endsWith("Play"))
            }
        }
    }
    private val prefs by lazy { Aurora.prefs(this) }
    private val audio by lazy { getSystemService(AUDIO_SERVICE) as AudioManager }
    private val focus = AudioManager.OnAudioFocusChangeListener { if (it < 0) lostFocus() }
    private val clock = Handler(Looper.getMainLooper())
    private val tracks = mutableListOf<Uri>()
    private val lyrics = mutableMapOf<Uri,List<PlaybackRules.Cue>>()
    private val room by lazy { ListeningRoom(this) }
    private var awaiting: ListeningRoom.Frame? = null
    private val localSets by lazy { MoodLibrary(this) { _ -> } }
    private val completed26=mutableSetOf<Int>()
    private var asked26=false
    private var pendingSave26=false
    private var autoOpen26=false
    private fun offerSave26(){
        if(!pendingSave26 || !visible || isFinishing || isDestroyed || room.following)return
        pendingSave26=false
        localSets.saveAudio(tracks.toList()) { asked26=true }
    }
    private var index = 0
    private var player: MediaPlayer? = null
    private var eq: Equalizer? = null
    private var ready = false
    private var visible = false
    private var routeRegistered=false
    private var pauseSession:android.media.session.MediaSession?=null
    private val noisyRoute=object:BroadcastReceiver(){
        override fun onReceive(context:Context,intent:Intent){
            if(intent.action==AudioManager.ACTION_AUDIO_BECOMING_NOISY && ready) lostFocus()
        }
    }
    private fun endBackground() {
        pauseSession?.let {
            LocalPlaybackService.end(this,it)
            it.release()
        }
        pauseSession=null
        if(!visible && ::night.isInitialized) night.pause()
    }
    private fun armBackground() {
        if(!visible || room.hosting || pauseSession!=null) return
        if(!routeRegistered || !BrowserRules.keepLocal(prefs.getBoolean("background24",false),
                ready && player?.isPlaying==true,room.following,isFinishing,isChangingConfigurations))return
        runCatching {
            val session=android.media.session.MediaSession(this,"SoundLocal")
            pauseSession=session
            session.setCallback(object:android.media.session.MediaSession.Callback(){
                override fun onPause(){ if(pauseSession===session) pauseTrack() }
                override fun onStop(){ onPause() }
            },clock)
            session.setMetadata(android.media.MediaMetadata.Builder()
                .putString(android.media.MediaMetadata.METADATA_KEY_TITLE,"Sound · Local music")
                .putLong(android.media.MediaMetadata.METADATA_KEY_DURATION,seek.max.toLong())
                .build())
            session.setPlaybackState(android.media.session.PlaybackState.Builder()
                .setActions(android.media.session.PlaybackState.ACTION_PAUSE or android.media.session.PlaybackState.ACTION_STOP)
                .setState(android.media.session.PlaybackState.STATE_PLAYING,player!!.currentPosition.toLong(),1f)
                .build())
            session.isActive=true
            LocalPlaybackService.begin(this,session)
        }.onFailure {
            endBackground()
            note("Background playback unavailable")
        }
    }
    private var dragging = false
    private var expanded = false
    private lateinit var sky: NightSky
    private lateinit var seek: SeekBar
    private fun label(id: Int) = findViewById<TextView>(id)
    private fun note(text: String) = Toast.makeText(this,text,Toast.LENGTH_SHORT).show()
    private fun action(id: Int, block: () -> Unit) {
        findViewById<View>(id).setOnClickListener { block() }
    }

    override fun onCreate(state: Bundle?) {
        super.onCreate(state)
        theme.applyStyle(R.style.SoundOverlay, true)
        setContentView(R.layout.local_music)
        Aurora.style(findViewById<View>(android.R.id.content))
        sky = findViewById(R.id.localSky)
        seek = findViewById(R.id.localSeek)
        val tone=Studio20.accent(this)
        val localRoot=sky.parent as View
        Liquid29.backdrop(localRoot,tone,true)
        Liquid29.surface(label(R.id.localOpen),tone)
        Liquid29.surface(label(R.id.localRoom),tone)
        Studio20.title(label(R.id.localTitle))
        Studio20.glass(label(R.id.localPlay).parent as View,tone)
        Studio20.glass(findViewById<View>(R.id.localTools),tone)
        Studio20.primary(label(R.id.localPlay),tone)
        label(R.id.localLine).setTextColor(tone)
        seek.progressTintList=android.content.res.ColorStateList.valueOf(tone)
        seek.isEnabled = false
        sky.lite = prefs.getBoolean("musicLite",BrowserPreferences.lite(this))
        sky.night = intent.getBooleanExtra("enableDj",false) || prefs.getBoolean("djNight",false)
        sky.scene=prefs.getInt("studioScene",0).coerceIn(0,2)
        routeRegistered=runCatching {
            val filter=IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY)
            if(Build.VERSION.SDK_INT>=33) registerReceiver(noisyRoute,filter,Context.RECEIVER_NOT_EXPORTED)
            else registerReceiver(noisyRoute,filter)
            true
        }.getOrDefault(false)
        action(R.id.studio14){studio()}
        updateModes()
        SleepTimer.attach(this)
        action(R.id.localRoom) { room.menu() }
        action(R.id.localExit) { finish() }
        action(R.id.localOpen) { pick(61) }
        action(R.id.localLrc) { if (ready) pick(62) else note("Open music first") }
        action(R.id.localEq) { equalizer() }
        action(R.id.localPlay) { if (!room.following) toggle() }
        action(R.id.localPrev) { step(-1) }
        action(R.id.localNext) { step(1) }
        action(R.id.localNight) { sky.night = !sky.night; updateModes() }
        action(R.id.localLite) { sky.lite = !sky.lite; prefs.edit().putBoolean("musicLite",sky.lite).apply(); updateModes() }
        action(R.id.localFull) { expand(!expanded) }
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                if (user && ready && !room.following) {
                    sky.apply { time = value/1000f; invalidate() }
                    label(R.id.localLine).text=stamp(value)+"  /  "+stamp(bar.max)
                    lastSecond=-1
                }
                if(BrowserRules.keySeek(user,dragging,ready,room.following)) player?.seekTo(value)
            }
            override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                if (ready && !room.following) player?.seekTo(bar.progress)
            }
        })
        night = NightMode(this,true,{ gain ->
            if (ready) player?.setVolume(gain,gain)
        },::nightTransport)
        label(R.id.localOpen).requestFocus()
        val restored=state?.getStringArrayList("localUris28")?.map { Uri.parse(it) }.orEmpty()
        if(state!=null && restored.isNotEmpty() && restored.size<=30 && restored.all { it.scheme=="content" }){
            tracks.addAll(restored)
            repeatMode=state.getInt("repeat28").coerceIn(0,2)
            asked26=state.getBoolean("asked28")
            completed26.addAll(state.getIntArray("done28")?.filter { it in tracks.indices }.orEmpty())
            updateModes()
            load(state.getInt("index28").coerceIn(tracks.indices),false,state.getInt("position28"))
        } else intent.getStringExtra("localSet26")?.let { saved ->
            val items=localSets.localTracks(saved)
            if(items.isNullOrEmpty()) note("Local playlist unavailable")
            else {
                asked26=true
                tracks.addAll(items)
                autoOpen26=state==null
                load(0,false)
            }
        }
        if (state == null && intent.getBooleanExtra("nightMenu",false)) night.menu()
    }

    private var repeatMode=0
    private var lyricDelay=0
    private val repeats=listOf("Off","One track","All tracks")
    private val scenes=listOf("Aurora","Amber vinyl","Neon orbit")
    private fun studio(){
        val choices=listOf("Repeat · "+repeats[repeatMode],"DJ scene · "+scenes[sky.scene],
            "Lyrics timing · "+lyricDelay+" ms","Back 10 seconds","Forward 10 seconds",
            "Track EQ & presets","Night timer","Sync Room",
            "Background track · "+(if(prefs.getBoolean("background24",false)) "On" else "Off"),
            "Save local playlist","Hey Sound settings",ScreenLink.label())
        AlertDialog.Builder(this).setTitle("Studio").setAdapter(SoundRows(this,choices)){_,which->
            when(which){
                0 -> if(room.following)note("Host controls repeat") else
                    AlertDialog.Builder(this).setTitle("Repeat this session")
                        .setSingleChoiceItems(repeats.toTypedArray(),repeatMode){d,i->repeatMode=i;d.dismiss()}
                        .setNegativeButton("Cancel",null).show()
                1 -> AlertDialog.Builder(this).setTitle("DJ scene")
                    .setSingleChoiceItems(scenes.toTypedArray(),sky.scene){d,i->
                        sky.scene=i
                        sky.night=true
                        prefs.edit().putInt("studioScene",i).apply()
                        updateModes()
                        d.dismiss()
                    }.setNegativeButton("Cancel",null).show()
                2 -> timing()
                3,4 -> {
                    val snapshot=snapshot()
                    if(snapshot==null)note("Open a local track first")
                    else if(room.following)note("Host controls position")
                    else player?.seekTo(StudioRules.jump(snapshot.position,snapshot.duration,which==4))
                }
                5 -> equalizer()
                6 -> night.menu()
                7 -> room.menu()
                10 -> quickVoice.configure()
                11 -> ScreenLink.menu(this)
                9 -> when {
                    tracks.isEmpty() -> note("Open local songs first")
                    room.following -> note("Leave the room before saving")
                    else -> {
                        asked26=true
                        pendingSave26=true
                        offerSave26()
                    }
                }
                8 -> AlertDialog.Builder(this).setTitle("Background track")
                    .setMessage("Keep this local track playing when you lock the screen or switch apps. Stops at track end or when Sound closes. Android may stop playback. Room guests pause.")
                    .setPositiveButton("On"){_,_->prefs.edit().putBoolean("background24",true).apply();armBackground()}
                    .setNegativeButton("Off"){_,_->prefs.edit().putBoolean("background24",false).apply();endBackground()}
                    .setNeutralButton("Cancel",null).show()
            }
        }.setNegativeButton("Close",null).show()
    }
    private fun timing(){
        if(!ready || lyrics[tracks[index]]==null){note("Load timed lyrics with LRC first");return}
        val song=tracks[index]
        val key="delay14_"+eqKey()
        val base=lyricDelay
        val box=LinearLayout(this).apply{orientation=LinearLayout.VERTICAL;setPadding(32,18,32,18)}
        val display=TextView(this)
        val bar=SeekBar(this).apply{max=100;progress=50+base/100;contentDescription="Lyrics delay"}
        box.addView(display)
        box.addView(bar)
        fun preview(value:Int){
            display.text=when{
                value==0 -> "Original timing"
                value<0 -> "Earlier by "+(-value)+" ms"
                else -> "Later by "+value+" ms"
            }
            if(tracks.getOrNull(index)==song){lyricDelay=value;lastSecond=-1}
        }
        preview(base)
        bar.setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener{
            override fun onProgressChanged(b:SeekBar,n:Int,user:Boolean){preview((n-50)*100)}
            override fun onStartTrackingTouch(b:SeekBar){}
            override fun onStopTrackingTouch(b:SeekBar){}
        })
        var saved=false
        val dialog=AlertDialog.Builder(this).setTitle("Lyrics timing").setView(box)
            .setPositiveButton("Save for track"){_,_->
                val value=(bar.progress-50)*100
                prefs.edit().putInt(key,value).apply()
                saved=true
            }.setNegativeButton("Cancel",null).setNeutralButton("Reset",null).create()
        dialog.setOnDismissListener{if(!saved && tracks.getOrNull(index)==song)preview(base)}
        dialog.show()
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener{bar.progress=50}
    }
    private fun updateModes() {
        label(R.id.localNight).text = if (sky.night) "DJ Night  •" else "DJ Night"
        label(R.id.localLite).text = if (sky.lite) "Lite  •" else "Lite"
        prefs.edit().putBoolean("djNight",sky.night).apply()
        sky.invalidate()
    }

    private fun expand(on: Boolean) {
        expanded = on
        sky.wideCover=on
        findViewById<View>(R.id.localTools).visibility = if (on) View.GONE else View.VISIBLE
        label(R.id.localFull).text = if (on) "Restore" else "Full"
        window.decorView.systemUiVisibility = if (on)
            View.SYSTEM_UI_FLAG_FULLSCREEN or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
            else View.SYSTEM_UI_FLAG_VISIBLE
    }

    private fun pick(request: Int) {
        if (request == 61 && room.following) return
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(if (request == 61) "audio/*" else "*/*")
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE, request == 61)
        try { startActivityForResult(intent,request) }
        catch (_: ActivityNotFoundException) { note("No document picker on this device") }
    }

    @Deprecated("Platform result callback")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode,resultCode,data)
        if (requestCode == 5454) { night.result(resultCode,data); return }
        if (resultCode != RESULT_OK || data == null) return
        if (requestCode == 61) {
            val clip = data.clipData
            val selected = if (clip == null) listOfNotNull(data.data) else
                (0 until minOf(30,clip.itemCount)).mapNotNull { clip.getItemAt(it).uri }
            val allowed = selected.filter { it.scheme == "content" }
            if (allowed.isEmpty()) return
            if ((clip?.itemCount ?: 0)>30) note("Using the first 30 items")
            room.close()
            completed26.clear()
            pendingSave26=false
            autoOpen26=false
            asked26=false
            tracks.clear(); tracks.addAll(allowed); lyrics.clear()
            load(0,false)
        } else if (requestCode == 62) {
            val song = tracks.getOrNull(index) ?: return
            val file = data.data ?: return
            if (file.scheme != "content") return
            thread {
                val lines = runCatching {
                    val bytes = ByteArray(262145)
                    var used = 0
                    contentResolver.openInputStream(file)!!.use { stream ->
                        while (used < bytes.size) {
                            val n = stream.read(bytes,used,bytes.size-used)
                            if (n <= 0) break
                            used += n
                        }
                    }
                    require(used < bytes.size)
                    PlaybackRules.parseLyrics(String(bytes,0,used,Charsets.UTF_8))
                }.getOrNull()
                runOnUiThread {
                    if (!isFinishing && !isDestroyed && song in tracks) {
                        if (lines.isNullOrEmpty()) note("Choose a timed UTF-8 LRC file up to 256 KiB")
                        else { lyrics[song] = lines; note("Timed lyrics loaded") }
                    }
                }
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        val items=ArrayList(tracks.map { it.toString() })
        if(items.isEmpty() || items.size>30 || items.sumOf { it.length }>64000) return
        outState.putStringArrayList("localUris28",items)
        outState.putInt("index28",index)
        outState.putInt("position28",if(ready) runCatching { player?.currentPosition ?: 0 }.getOrDefault(0) else 0)
        outState.putInt("repeat28",repeatMode)
        outState.putBoolean("asked28",asked26)
        outState.putIntArray("done28",completed26.toIntArray())
    }

    private fun load(position: Int, auto: Boolean, resumeMs: Int = 0) {
        releaseTrack()
        lastSecond = -1
        index = position
        lyricDelay=prefs.getInt("delay14_"+eqKey(),0).coerceIn(-5000,5000)
        val uri = tracks[index]
        label(R.id.localTitle).text = "Opening track ${index+1}…"
        label(R.id.localLine).text = ""
        val p = MediaPlayer()
        player = p
        p.setWakeMode(applicationContext,PowerManager.PARTIAL_WAKE_LOCK)
        p.setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_MEDIA)
            .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build())
        p.setOnErrorListener { failed, _, _ ->
            if (failed === player) failedTrack()
            true
        }
        p.setOnSeekCompleteListener { if (it === player && ready) room.publish(true) }
        p.setOnPreparedListener {
            if (player !== p) return@setOnPreparedListener
            ready = true
            seek.max = p.duration.coerceAtLeast(1)
            seek.keyProgressIncrement=minOf(10000,seek.max).coerceAtLeast(1)
            seek.isEnabled = !room.following && p.duration > 0
            label(R.id.localPlay).text = "Play"
            restoreEq()
            if(resumeMs>0 && p.duration>0 && !room.following) p.seekTo(resumeMs.coerceAtMost(p.duration-1))
            if (room.following) awaiting?.let { follow(it) }
            else if ((auto || autoOpen26) && visible) {
                autoOpen26=false
                toggle()
            }
            room.publish(true)
        }
        p.setOnCompletionListener {
            if (p === player && ready) {
                endBackground()
                if (room.following) return@setOnCompletionListener
                completed26.add(index)
                if(BrowserRules.promptSession(tracks.size,completed26.size,index,repeatMode,asked26,room.following)){
                    asked26=true
                    pendingSave26=true
                    offerSave26()
                }
                val nextIndex=StudioRules.advance(index,tracks.size,repeatMode)
                if (nextIndex>=0 && visible) load(nextIndex,true)
                else {
                    audio.abandonAudioFocus(focus)
                    label(R.id.localPlay).text = "Replay"
                    room.publish(true)
                }
            }
        }
        thread {
            val name = runCatching {
                contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
            }.getOrNull()
            runOnUiThread {
                if (player === p) {
                    label(R.id.localTitle).text = "${index+1}/${tracks.size}   ${name ?: "Local audio"}"
                    try { p.setDataSource(this,uri); p.prepareAsync() }
                    catch (_: Exception) { failedTrack() }
                }
            }
        }
    }

    private fun failedTrack() {
        // Room callbacks must not query an errored MediaPlayer.
        ready = false
        awaiting = null
        releaseTrack()
        room.close()
        label(R.id.localLine).text = ""
        autoOpen26=false
        label(R.id.localTitle).text = "Cannot open track. Re-select the file or use Next."
    }
    private fun releaseTrack() {
        endBackground()
        eqDialog?.dismiss(); eqDialog = null
        ready = false
        dragging = false
        runCatching { eq?.release() }
        eq = null
        player?.release()
        player = null
        audio.abandonAudioFocus(focus)
        seek.isEnabled = false
        seek.progress = 0
        label(R.id.localPlay).text = "Play"
    }
    private fun step(dir: Int) {
        if (tracks.isEmpty()) { note("Open music first"); return }
        if (room.following) return
        load((index+dir+tracks.size)%tracks.size,ready && player?.isPlaying == true)
    }
    private fun toggle() {
        if (!ready) { if (player == null) pick(61) else note("Opening track"); return }
        val p = player ?: return
        if (p.isPlaying) { pauseTrack(); return }
        if (audio.requestAudioFocus(focus,AudioManager.STREAM_MUSIC,AudioManager.AUDIOFOCUS_GAIN) != AudioManager.AUDIOFOCUS_REQUEST_GRANTED) {
            note("Audio focus unavailable"); return
        }
        p.setVolume(night.gain(),night.gain())
        p.start()
        armBackground()
        label(R.id.localPlay).text = "Pause"
        room.publish(true)
    }
    private fun lostFocus() { if (room.following) room.close(); pauseTrack() }
    private fun pauseTrack() {
        endBackground()
        if (ready && player?.isPlaying == true) {
            player?.pause()
            label(R.id.localPlay).text = "Play"
        }
        audio.abandonAudioFocus(focus)
        room.publish(true)
    }
    private fun stamp(ms: Int) = "%d:%02d".format(ms/60000,ms/1000%60)
    private var lastSecond = -1
    private val tick = object: Runnable {
        override fun run() {
            if (!visible) return
            val p = player
            if (ready && p != null && !dragging) {
                room.publish()
                val pos = p.currentPosition.coerceAtLeast(0)
                seek.progress = pos
                val t = pos/1000f
                if (sky.night && sky.time != t) { sky.time = t; sky.invalidate() }
                val line = lyrics[tracks[index]]?.let { rows ->
                    PlaybackRules.lineAt(rows,StudioRules.lyricTime(pos,lyricDelay))
                }
                if (line != null || pos/1000 != lastSecond) {
                    val display = line ?: (stamp(pos) + "  /  " + stamp(seek.max))
                    if (label(R.id.localLine).text.toString() != display) label(R.id.localLine).text = display
                    lastSecond = if (line == null) pos/1000 else -1
                }
            }
            clock.postDelayed(this, if (!ready || p?.isPlaying != true) 250L else if (sky.lite) 100L else 40L)
        }
    }
    private val quickVoice:HeySound by lazy {
        HeySound(this,{visible},{ on ->
            label(R.id.studio14).text=if(on) "Studio · Mic" else "Studio"
        }){ words ->
            val op=PhraseGate.transport(words)
            when {
                words.trim().equals("stop listening",true) -> stopVoice()
                words.trim().lowercase(java.util.Locale.ROOT) in listOf("volume up","volume down") -> {
                    val direction=if(words.trim().endsWith("up",true)) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                    try { audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,direction,AudioManager.FLAG_SHOW_UI) }
                    catch(_:SecurityException){note("Use the device volume keys")}
                }
                VoiceRules.minutes(VoiceRules.clean(words).lowercase(java.util.Locale.ROOT)) in 1..180 ->
                    SleepTimer.set(this,VoiceRules.minutes(VoiceRules.clean(words).lowercase(java.util.Locale.ROOT)))
                op.isEmpty() -> note("Try play, pause, next song or previous song")
                room.following -> note("The room host controls playback")
                !ready || player==null -> note("Choose a local track first")
                op=="next" || op=="prev" -> step(if(op=="next")1 else -1)
                op=="back" || op=="ahead" -> player?.seekTo(StudioRules.jump(seek.progress,seek.max,op=="ahead"))
                op=="play" && player?.isPlaying!=true -> toggle()
                op=="pause" && player?.isPlaying==true -> pauseTrack()
                else -> note(if(op=="play") "Already playing" else "Already paused")
            }
        }
    }
    override fun onRequestPermissionsResult(requestCode:Int,permissions:Array<out String>,grantResults:IntArray){
        super.onRequestPermissionsResult(requestCode,permissions,grantResults)
        if(requestCode==HeySound.REQUEST)quickVoice.permissionResult()
    }
    private fun stopVoice(){quickVoice.disable();note("Hey Sound off")}
    override fun onWindowFocusChanged(hasFocus:Boolean){
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus)quickVoice.refresh() else quickVoice.pauseFocus()
    }
    override fun linkChanged() {}
    override fun receive(action:String,query:String) {
        if(!visible || isFinishing || isDestroyed)return
        when(action){
            "HOME" -> { finish();return }
            "DIM","LIGHT" -> { night.handle(if(action=="DIM")"dim screen" else "lights on");return }
            "VOLUP","VOLDOWN" -> {
                val direction=if(action=="VOLUP")AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
                try {
                    if(!audio.isVolumeFixed) audio.adjustStreamVolume(AudioManager.STREAM_MUSIC,direction,AudioManager.FLAG_SHOW_UI)
                    else note("Use the TV volume keys")
                }catch(_:SecurityException){note("Use the TV volume keys")}
                return
            }
            "APPLE","SPOTIFY" -> { note("Return to Home before opening a website");return }
        }
        if(room.following){note("Room host controls playback");return}
        if(!ready){note("Choose a local track first");return}
        when(action){
            "PLAY" -> if(player?.isPlaying==false)toggle()
            "PAUSE" -> pauseTrack()
            "NEXT","PREV" -> step(if(action=="NEXT")1 else -1)
            "BACK10","AHEAD" -> player?.seekTo(StudioRules.jump(seek.progress,seek.max,action=="AHEAD"))
        }
    }
    override fun onResume() {
        super.onResume()
        visible=true
        ScreenLink.resume(this)
        armBackground()
        quickVoice.resume()
        night.resume()
        offerSave26()
        if(autoOpen26 && ready && !room.following){
            autoOpen26=false
            if(player?.isPlaying==false) toggle()
        }
        clock.post(tick)
    }
    override fun onPause() {
        visible=false
        ScreenLink.pause(this)
        quickVoice.pause()
        clock.removeCallbacks(tick)
        if(room.hosting || room.following || pauseSession==null || isFinishing ||
            isChangingConfigurations || !ready || player?.isPlaying!=true) pauseTrack()
        else night.continueFade()
        super.onPause()
    }
    override fun onDestroy() {
        if(routeRegistered) unregisterReceiver(noisyRoute)
        night.destroy()
        SleepTimer.detach(this)
        room.close()
        releaseTrack()
        super.onDestroy()
    }
    override fun onKeyDown(keyCode: Int, event: KeyEvent): Boolean {
        if (keyCode in listOf(KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,KeyEvent.KEYCODE_MEDIA_NEXT,
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,KeyEvent.KEYCODE_MEDIA_PLAY,KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_STOP) && (room.following || event.repeatCount > 0)) return true
        when (keyCode) {
            KeyEvent.KEYCODE_MEDIA_PLAY -> if (!ready || player?.isPlaying != true) toggle()
            KeyEvent.KEYCODE_MEDIA_STOP, KeyEvent.KEYCODE_MEDIA_PAUSE -> if (ready) pauseTrack()
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> toggle()
            KeyEvent.KEYCODE_MEDIA_NEXT -> step(1)
            KeyEvent.KEYCODE_MEDIA_PREVIOUS -> step(-1)
            else -> return super.onKeyDown(keyCode,event)
        }
        return true
    }
    internal fun roomStatus(status: String, follower: Boolean) {
        label(R.id.localRoom).text = status
        for (id in listOf(R.id.localPlay,R.id.localNext,R.id.localPrev,R.id.localOpen)) {
            label(id).isEnabled = !follower
            label(id).alpha = if (follower) .5f else 1f
        }
        seek.isEnabled = ready && !follower && (player?.duration ?: 0) > 0
    }

    internal fun snapshot(): ListeningRoom.Frame? {
        val p = player ?: return null
        if (!ready || p.duration <= 0) return null
        return ListeningRoom.Frame(index,p.duration,p.currentPosition.coerceIn(0,p.duration),p.isPlaying)
    }

    internal fun stopFollowing() {
        awaiting = null
        pauseTrack()
    }

    internal fun sleepNow() {
        pauseTrack()
        room.close()
        night.expired()
        note("Sleep timer finished")
    }

    internal fun follow(frame: ListeningRoom.Frame) {
        if (!visible || !room.following) return
        if (frame.track !in tracks.indices) {
            room.close()
            note("Missing track. Select the same queue as the host.")
            return
        }
        awaiting = frame
        if (!ready) return
        if (index != frame.track) { load(frame.track,false); return }
        val p = player ?: return
        if (kotlin.math.abs(p.duration.toLong() - frame.duration) > 750L) {
            room.close()
            note("Track duration mismatch. Check the file and order.")
            return
        }
        val threshold = if (frame.playing && p.isPlaying) 400 else 120
        if (kotlin.math.abs(p.currentPosition - frame.position) > threshold)
            p.seekTo(frame.position.coerceIn(0,p.duration))
        if (frame.playing && !p.isPlaying && frame.position < p.duration) toggle()
        if (!frame.playing && p.isPlaying) pauseTrack()
    }

    private fun eqKey(): String {
        val hash = MessageDigest.getInstance("SHA-256").digest(tracks[index].toString().toByteArray())
        return "eq_" + android.util.Base64.encodeToString(hash,android.util.Base64.NO_WRAP)
    }
    private fun effect(): Equalizer {
        val current = eq ?: Equalizer(0,requireNotNull(player).audioSessionId).also { eq = it }
        check(current.hasControl() && current.numberOfBands.toInt() > 0)
        check(current.setEnabled(true) == 0)
        return current
    }
    private fun restoreEq() {
        val saved = prefs.getString(eqKey(),null) ?: return
        runCatching {
            val unit = effect()
            val limits = unit.bandLevelRange
            val values = saved.split(",")
            if (unit.numberOfBands.toInt() == values.size) values.forEachIndexed { i, v ->
                unit.setBandLevel(i.toShort(), v.toShort().coerceIn(limits[0],limits[1]))
            }
        }
    }
    private fun equalizer() {
        if (!ready) { note("Open music first"); return }
        try {
            val p = player
            val unit = effect()
            val range = unit.bandLevelRange
            val panel = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(36,16,36,16) }
            val sliders = mutableListOf<SeekBar>()
            for (i in 0 until unit.numberOfBands.toInt()) {
                val band = i.toShort()
                val hz = unit.getCenterFreq(band)/1000
                val title = TextView(this)
                panel.addView(title)
                val slider = SeekBar(this)
                sliders.add(slider)
                slider.max = range[1].toInt()-range[0].toInt()
                slider.progress = unit.getBandLevel(band).toInt()-range[0].toInt()
                fun caption(level: Int) { title.text = "$hz Hz    ${level/100f} dB" }
                caption(slider.progress+range[0])
                slider.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                        val level = value+range[0]
                        if (player === p) runCatching { unit.setBandLevel(band,level.toShort()); caption(level) }
                    }
                    override fun onStartTrackingTouch(bar: SeekBar) {}
                    override fun onStopTrackingTouch(bar: SeekBar) {}
                })
                panel.addView(slider)
            }
            val presets=Button(this).apply{
                text="Presets · preview"
                isAllCaps=false
                setOnClickListener{
                    if(player===p){
                        val names=arrayOf("Balanced","Bass","Vocal","Air")
                        AlertDialog.Builder(this@LocalMusicActivity).setTitle("EQ preset")
                            .setItems(names){_,choice->
                                if(player===p && eq===unit) runCatching{
                                    sliders.forEachIndexed{i,bar->
                                        val hz=unit.getCenterFreq(i.toShort())/1000
                                        val level=StudioRules.band(choice,hz).coerceIn(range[0].toInt(),range[1].toInt())
                                        bar.progress=level-range[0].toInt()
                                    }
                                }.onFailure{note("Preset unavailable on this output")}
                            }.setNegativeButton("Cancel",null).show()
                    }
                }
            }
            panel.addView(presets,0)
            val dialog = AlertDialog.Builder(this).setTitle("Track EQ")
                .setView(ScrollView(this).apply { addView(panel) })
                .setPositiveButton("Save for track") { _, _ ->
                    if (player === p) prefs.edit().putString(eqKey(),sliders.joinToString(",") { (it.progress+range[0]).toString() }).apply()
                }.setNeutralButton("Flat",null).setNegativeButton("Close",null).show()
            dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener { sliders.forEach { it.progress = -range[0].toInt() } }
            eqDialog = dialog
        } catch (_: Exception) { note("EQ unavailable on this device or audio output") }
    }
    private var eqDialog: AlertDialog? = null
}
