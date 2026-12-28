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
class LocalMusicActivity : Activity() {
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
    private val lyrics = mutableMapOf<Uri,List<Pair<Int,String>>>()
    private val room by lazy { ListeningRoom(this) }
    private var awaiting: ListeningRoom.Frame? = null
    private var index = 0
    private var player: MediaPlayer? = null
    private var eq: Equalizer? = null
    private var ready = false
    private var visible = false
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
        seek.isEnabled = false
        sky.lite = prefs.getBoolean("musicLite",(getSystemService(ACTIVITY_SERVICE) as ActivityManager).isLowRamDevice)
        sky.night = intent.getBooleanExtra("enableDj",false) || prefs.getBoolean("djNight",false)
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
        action(R.id.localLite) { sky.lite = !sky.lite; updateModes() }
        action(R.id.localFull) { expand(!expanded) }
        seek.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, user: Boolean) {
                if (user) sky.apply { time = value/1000f; invalidate() }
            }
            override fun onStartTrackingTouch(bar: SeekBar) { dragging = true }
            override fun onStopTrackingTouch(bar: SeekBar) {
                dragging = false
                if (ready) player?.seekTo(bar.progress)
            }
        })
        night = NightMode(this,true,{ gain ->
            if (ready) player?.setVolume(gain,gain)
        },::nightTransport)
        label(R.id.localOpen).requestFocus()
        if (state == null && intent.getBooleanExtra("nightMenu",false)) night.menu()
    }

    private fun updateModes() {
        label(R.id.localNight).text = if (sky.night) "DJ Night  •" else "DJ Night"
        label(R.id.localLite).text = if (sky.lite) "Lite  •" else "Lite"
        prefs.edit().putBoolean("musicLite",sky.lite).putBoolean("djNight",sky.night).apply()
        sky.invalidate()
    }

    private fun expand(on: Boolean) {
        expanded = on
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
                    parseLyrics(String(bytes,0,used,Charsets.UTF_8))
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

    private fun parseLyrics(text: String): List<Pair<Int,String>> {
        val tag = Regex("""\[(\d{1,3}):([0-5]\d)(?:[.:](\d{1,3}))?]""")
        val rows = mutableListOf<Pair<Int,String>>()
        for (line in text.lineSequence()) {
            val words = tag.replace(line,"").trim().take(250)
            for (m in tag.findAll(line)) {
                val g = m.groupValues
                val ms = (g[1].toInt()*60+g[2].toInt())*1000 + g[3].padEnd(3,'0').toInt()
                if (rows.size >= 5000) break
                rows.add(ms to words)
            }
        }
        return rows.sortedBy { it.first }
    }

    private fun load(position: Int, auto: Boolean) {
        releaseTrack()
        lastSecond = -1
        index = position
        val uri = tracks[index]
        label(R.id.localTitle).text = "Opening track ${index+1}…"
        label(R.id.localLine).text = ""
        val p = MediaPlayer()
        player = p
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
            seek.isEnabled = !room.following && p.duration > 0
            label(R.id.localPlay).text = "Play"
            restoreEq()
            if (room.following) awaiting?.let { follow(it) }
            else if (auto && visible) toggle()
            room.publish(true)
        }
        p.setOnCompletionListener {
            if (p === player && ready) {
                if (room.following) return@setOnCompletionListener
                if (index < tracks.lastIndex && visible) load(index+1,true)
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
        label(R.id.localTitle).text = "Cannot open track. Try another file."
    }
    private fun releaseTrack() {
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
        label(R.id.localPlay).text = "Pause"
        room.publish(true)
    }
    private fun lostFocus() { if (room.following) room.close(); pauseTrack() }
    private fun pauseTrack() {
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
                    val i = rows.binarySearchBy(pos) { it.first }
                    rows.getOrNull(if (i >= 0) i else -i-2)?.second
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
    override fun onResume() { super.onResume(); visible = true; night.resume(); clock.post(tick) }
    override fun onPause() { visible = false; night.pause(); clock.removeCallbacks(tick); pauseTrack(); super.onPause() }
    override fun onDestroy() { night.destroy(); SleepTimer.detach(this); room.close(); releaseTrack(); super.onDestroy() }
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
        val threshold = if (frame.playing && p.isPlaying) 650 else 120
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
