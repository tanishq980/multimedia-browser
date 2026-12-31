package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.multimediabrowser.browser.BrowserActivity

class MainActivity : Activity(), LinkSession.Target {
    private val profile by lazy { SoundProfile(this) }
    private val prefs by lazy { Aurora.prefs(this) }
    private val service get() = Platforms.selected(this)
    private val bookmarks get() = prefs.getStringSet("library", emptySet<String>()).orEmpty().sorted()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        theme.applyStyle(R.style.SoundOverlay, true)
        setContentView(R.layout.activity_main)
        Aurora.style(findViewById<View>(android.R.id.content))
        fun tap(id: Int, action: () -> Unit) {
            findViewById<View>(id).setOnClickListener { action() }
        }
        savedInstanceState?.getStringArrayList("sessionQueue")?.let { queue.addAll(it) }
        updateQueue()
        applyAccent()
        tap(R.id.sessionQueue) { showQueue() }
        findViewById<View>(R.id.pairPhone)?.let { pair ->
            pair.setOnClickListener { ScreenLink.menu(this) }
            val launch = findViewById<View>(R.id.launchBrowserButton)
            launch.nextFocusRightId = R.id.provider
            launch.nextFocusUpId = R.id.pairPhone
            pair.nextFocusDownId = R.id.launchBrowserButton
            pair.nextFocusRightId = R.id.provider
            val rows = listOf(
                listOf(R.id.provider),
                listOf(R.id.nav_search,R.id.searchPrompt,R.id.nav_voice),
                listOf(R.id.m_chill,R.id.m_focus,R.id.m_happy,R.id.m_mix),
                listOf(R.id.sessionQueue),
                listOf(R.id.nav_home,R.id.dockQueue,R.id.dockPlayer,R.id.nav_library,R.id.nav_more)
            )
            for ((i,row) in rows.withIndex()) {
                for ((k,id) in row.withIndex()) {
                    val cell = findViewById<View>(id)
                    cell.nextFocusLeftId = row.getOrNull(k-1) ?: if(i==0) R.id.pairPhone else R.id.launchBrowserButton
                    cell.nextFocusRightId = row.getOrNull(k+1) ?: id
                    cell.nextFocusUpId = rows.getOrNull(i-1)?.let { it[k.coerceAtMost(it.lastIndex)] } ?: id
                    cell.nextFocusDownId = rows.getOrNull(i+1)?.let { it[k.coerceAtMost(it.lastIndex)] } ?: id
                }
            }
            findViewById<View>(R.id.provider).requestFocus()
        }
        findViewById<View>(R.id.nav_home).setOnLongClickListener {
            storage()
            true
        }
        tap(R.id.dockQueue) { showQueue() }
        tap(R.id.dockPlayer) { startActivity(Intent(this,LocalMusicActivity::class.java)) }
        findViewById<View>(R.id.castShortcut)?.setOnClickListener { ScreenLink.menu(this) }
        findViewById<View>(R.id.profileShortcut)?.setOnClickListener { profile.account() }
        tap(R.id.provider) { choose() }
        findViewById<View>(R.id.provider).setOnLongClickListener {
            Platforms.mode(this,service,{ refresh() },::selectService)
            true
        }
        tap(R.id.launchBrowserButton) { open() }
        tap(R.id.searchPrompt) { search() }
        tap(R.id.nav_search) { search() }
        tap(R.id.nav_home) {
            findViewById<ScrollView>(R.id.homeScroll).smoothScrollTo(0, 0)
            findViewById<View>(R.id.provider).requestFocus()
        }
        tap(R.id.nav_voice) { speak() }
        findViewById<View>(R.id.nav_voice).setOnLongClickListener { hands.configure(); true }
        tap(R.id.nav_library) { moods.browse { library() } }
        tap(R.id.nav_more) { more() }
        tap(R.id.m_chill) { search("Late night chill") }
        tap(R.id.m_happy) { search("Feel good") }
        tap(R.id.m_focus) { search("Deep focus") }
        tap(R.id.m_mix) { search("Dance party") }
        profile.welcome()
    }

    private fun openNight() {
        startActivity(Intent(this,LocalMusicActivity::class.java).putExtra("nightMenu",true))
    }

    override fun onDestroy() {
        profile.destroy()
        super.onDestroy()
    }

    private val hands by lazy {
        HeySound(this,{ !profile.blocked },{ on ->
            findViewById<View>(R.id.nav_voice)?.apply {
                contentDescription=if(on) "Hey Sound active. Hold for settings" else "Voice. Hold for Hey Sound"
                isActivated=on
                alpha=if(on) .82f else 1f
            }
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
            cmd in listOf("open queue","queue kholo","queue खोलो","क्यू खोलो") -> showQueue()
            cmd in listOf("undo last song","last song hatao") -> if(queue.isNotEmpty()) {
                queue.removeAt(queue.lastIndex)
                updateQueue()
                notifyVoice("Removed last queue entry")
            } else notifyVoice("Queue empty")
            entries!=null && entries.isEmpty() -> notifyVoice("Queue limit: 30 entries, 120 characters each")
            entries!=null -> {
                queue.addAll(entries)
                updateQueue()
                notifyVoice("Added ${entries.size} · Temporary queue ${queue.size}")
            }
            cmd in listOf("volume up","volume badhao","awaz badhao","आवाज बढ़ाओ","वॉल्यूम बढ़ाओ") ->
                if(ScreenLink.sending)ScreenLink.send("VOLUP","") else changeVolume(true)
            cmd in listOf("volume down","volume kam karo","awaz kam karo","आवाज कम करो","वॉल्यूम कम करो") ->
                if(ScreenLink.sending)ScreenLink.send("VOLDOWN","") else changeVolume(false)
            cmd in listOf("cancel timer","timer band karo") -> SleepTimer.set(this,0)
            ScreenLink.sending && PhraseGate.transport(cmd).isNotEmpty() -> {
                val op=PhraseGate.transport(cmd)
                ScreenLink.send(if(op=="back")"BACK10" else op.uppercase(java.util.Locale.ROOT),"")
            }
            PhraseGate.transport(cmd).isNotEmpty() -> notifyVoice("Open a song in Sound’s local or built-in player first")
            minutes>=0 -> SleepTimer.set(this,minutes)
            cmd in listOf("timer","sleep timer") -> SleepTimer.choose(this)
            cmd=="night mode" -> openNight()
            name!=null -> selectService(name)
            cmd.startsWith("search ") && text.length>7 -> open(text.drop(7).take(120))
            else -> notifyVoice("Try volume down, timer 15, search, or queue Alpha then Beta")
        }
    }

    override fun onResume() {
        super.onResume()
        hands.resume()
        ScreenLink.resume(this)
        refresh()
    }

    override fun onPause() {
        hands.pause()
        ScreenLink.pause(this)
        super.onPause()
    }

    override fun linkChanged() {
        findViewById<TextView>(R.id.pairPhone)?.text =
            if (ScreenLink.label() == "Connect TV") "Pair phone" else ScreenLink.label()
        refresh()
    }

    override fun receive(action: String, query: String) {
        if (profile.blocked || action == "HOME") return
        if(action=="VOLUP" || action=="VOLDOWN"){changeVolume(action=="VOLUP");return}
        if(action!="APPLE" && action!="SPOTIFY"){
            Platforms.note(this,"Open a built-in music player on this screen first")
            return
        }
        Platforms.remember(this, Aurora.name(action == "APPLE"))
        open(query, true)
    }

    private val queue = arrayListOf<String>()

    override fun onSaveInstanceState(outState: Bundle) {
        outState.putStringArrayList("sessionQueue", ArrayList(queue))
        super.onSaveInstanceState(outState)
    }

    private fun tintQueue25() {
        val button=findViewById<View>(R.id.dockQueue) as? ImageButton ?: return
        button.contentDescription=if(queue.isEmpty()) "Temporary queue, empty" else "Temporary queue, ${queue.size} entries"
        button.imageTintList=android.content.res.ColorStateList.valueOf(
            if(queue.isEmpty()) 0xFFF0F9FF.toInt() else Studio20.accent(this))
    }
    private fun updateQueue() {
        tintQueue25()
        findViewById<TextView>(R.id.sessionQueue).text =
            if (queue.isEmpty()) "Start a temporary queue" else "Temporary queue  ·  ${queue.size}"
    }

    private val moods by lazy {
        MoodLibrary(this) { entries ->
            queue.clear()
            queue.addAll(entries)
            updateQueue()
            if (entries.isNotEmpty()) showQueue()
        }
    }

    private fun showQueue(extra: List<String> = emptyList()) {
        QueueEditor(this, queue + extra, service, { entries ->
            queue.clear()
            queue.addAll(entries)
            updateQueue()
        }, { query -> open(query) }, moods).show()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if(hasFocus) hands.refresh() else hands.pauseFocus()
        val mic = findViewById<View>(R.id.nav_voice) ?: return
        mic.animate().cancel()
        mic.scaleX = 1f
        mic.scaleY = 1f
        if (hasFocus && !mic.isFocused && !BrowserPreferences.lite(this) && prefs.getBoolean("micMotion", true)) {
            mic.animate().scaleX(1.07f).scaleY(1.07f).setDuration(380L)
                .withEndAction {
                    mic.animate().scaleX(1f).scaleY(1f).setDuration(440L).start()
                }.start()
        }
    }

    private fun refresh() {
        findViewById<TextView>(R.id.provider).apply {
            if (this is Button) text = service
            contentDescription = "$service, choose platform"
        }
        findViewById<TextView>(R.id.featureName).apply {
            maxLines = 1
            ellipsize = android.text.TextUtils.TruncateAt.END
        }.text = service + if (ScreenLink.sending) "  ·  TV" else ""
        findViewById<View>(R.id.launchBrowserButton).contentDescription =
            getString(R.string.aurora_open, service)
    }

    private fun choose() = Platforms.picker(this, { refresh() }, ::selectService)

    private fun selectService(name: String) {
        Platforms.remember(this,name)
        refresh()
        open()
    }

    private fun open(query: String = "", remote: Boolean = false) {
        val name = service
        if (ScreenLink.sending) {
            if (name == "Spotify" || name == "Apple Music") {
                ScreenLink.send(if (name == "Apple Music") "APPLE" else "SPOTIFY", query)
            } else Platforms.note(this,"TV control supports Spotify and Apple Music. Disconnect to open locally.")
            return
        }
        if (!remote && Platforms.launchTabIfNeeded(this,name,query)) return
        launchPlayer(name,query)
    }

    @Suppress("DEPRECATION")
    private fun launchPlayer(name:String,query:String="") {
        val player=Intent(this,BrowserActivity::class.java)
            .putExtra("platform",name).putExtra("query",query)
            .putStringArrayListExtra("queue7",ArrayList(queue))
        startActivityForResult(player,7007)
    }

    private fun message(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()

    private fun search(initial: String = "") {
        val box = EditText(this).apply {
            setSingleLine(true)
            hint = getString(R.string.au_hint)
            filters = arrayOf(InputFilter.LengthFilter(120))
            setText(initial)
            setSelection(text.length)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Search · " + service)
            .setView(box)
            .setPositiveButton(R.string.au_find, null)
            .setNeutralButton("Save", null)
            .setNegativeButton("Add to queue", null).show()
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener {
            val q = box.text.toString().trim()
            when {
                q.isBlank() -> box.error = getString(R.string.au_invalid)
                queue.size >= 30 -> box.error = "Queue full · remove an entry first"
                else -> {
                    queue.add(q)
                    updateQueue()
                    dialog.dismiss()
                    Toast.makeText(this, "Added to temporary queue", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val q = box.text.toString().trim()
            if (q.isEmpty()) box.error = getString(R.string.au_invalid)
            else { dialog.dismiss(); open(q) }
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val q = box.text.toString().trim()
            val previous = bookmarks
            when {
                q.isEmpty() -> box.error = getString(R.string.au_invalid)
                q in previous -> message(R.string.au_saved_already)
                previous.size >= 40 -> message(R.string.au_saved_limit)
                else -> {
                    prefs.edit().putStringSet("library", (previous + q).toSet()).apply()
                    message(R.string.au_saved)
                }
            }
        }
        box.setOnEditorActionListener { _, code, _ ->
            if (code == EditorInfo.IME_ACTION_SEARCH) submit.performClick() else false
        }
        box.requestFocus()
    }

    private fun library() {
        val names = bookmarks
        val list = AlertDialog.Builder(this).setTitle("Library · Saved searches")
            .setNegativeButton(R.string.au_close, null)
        if (names.isEmpty()) list.setMessage("Choose Save in Search to keep a shortcut on this device.")
        else list.setItems(names.toTypedArray()) { _, i ->
            val q = names[i]
            AlertDialog.Builder(this).setTitle(q)
                .setPositiveButton("Open in " + service) { _, _ -> open(q) }
                .setNeutralButton(R.string.au_remove) { _, _ ->
                    prefs.edit().putStringSet("library", (names - q).toSet()).apply()
                    library()
                }.setNegativeButton(R.string.au_cancel, null).show()
        }
        list.show()
    }

    private val accents = arrayOf("Aurora", "Lavender", "Peach", "Ice", "Custom")
    private val accentIndex get() = prefs.getInt("accentIndex", 0).coerceIn(0, accents.lastIndex)

    private fun applyAccent() {
        tintQueue25()
        val index = accentIndex
        val color = android.graphics.Color.parseColor(
            arrayOf("#A4F7EE", "#D2B7FF", "#FFB591", "#9EE0FF", prefs.getString("customAccent", "#8DF0CA") ?: "#8DF0CA")[index]
        )
        Palette.home(this, index, color)
        val tone=Studio20.accent(this)
        Liquid29.home(this,tone)
        findViewById<View>(R.id.auroraArt).clipToOutline=false
        (findViewById<View>(R.id.auroraArt).parent as? android.widget.FrameLayout)?.let {
            if(it.background!=null)it.clipToOutline=true
        }
        findViewById<TextView>(R.id.sessionQueue).setTextColor(tone)
        val home = findViewById<TextView>(R.id.nav_home)
        home.setTextColor(color)
        home.compoundDrawableTintList = android.content.res.ColorStateList.valueOf(color)
        val tint = if (index == 0) null else android.content.res.ColorStateList(
            arrayOf(intArrayOf(android.R.attr.state_pressed), intArrayOf(android.R.attr.state_focused), intArrayOf()),
            intArrayOf(android.graphics.Color.WHITE, android.graphics.Color.WHITE, color)
        )
        findViewById<ImageButton>(R.id.nav_voice).imageTintList = android.content.res.ColorStateList.valueOf(color)
        findViewById<View>(R.id.launchBrowserButton).backgroundTintList = tint
        if(resources.configuration.orientation==android.content.res.Configuration.ORIENTATION_PORTRAIT)
            (findViewById<View>(R.id.launchBrowserButton) as? TextView)?.let { Studio20.primary(it,tone) }
    }

    private fun bright(hex: String): Boolean {
        val c = android.graphics.Color.parseColor(hex)
        return 299 * android.graphics.Color.red(c) + 587 * android.graphics.Color.green(c) +
            114 * android.graphics.Color.blue(c) >= 155000
    }

    private fun customAccent() {
        val input = EditText(this).apply {
            setSingleLine(true)
            setText(prefs.getString("customAccent", "#8DF0CA"))
            selectAll()
        }
        val prompt = AlertDialog.Builder(this).setTitle("Custom accent")
            .setMessage("Choose a light hex colour, for example #FFB4EA")
            .setView(input).setNegativeButton("Cancel",null).setPositiveButton("Apply",null).show()
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val hex = input.text.toString().trim()
            if (!hex.matches(Regex("#[A-Fa-f0-9]{6}")) || !bright(hex)) {
                input.error = "Use a lighter #RRGGBB colour"
            } else {
                prefs.edit().putString("customAccent",hex).putInt("accentIndex",4).apply()
                applyAccent()
                prompt.dismiss()
            }
        }
    }

    private fun storage() = StoragePanel.show(this)

    private fun more() {
        val sheet = android.app.Dialog(this)
        sheet.requestWindowFeature(android.view.Window.FEATURE_NO_TITLE)
        val panel = layoutInflater.inflate(R.layout.aurora_more, null)
        sheet.setContentView(panel)
        Aurora.style(panel)
        Studio20.glass(panel,Studio20.accent(this))
        fun row(id: Int, detail: String = "", action: () -> Unit) {
            val item = panel.findViewById<TextView>(id)
            if (detail.isNotEmpty()) item.append("  ·  $detail")
            item.setOnClickListener {
                sheet.dismiss()
                action()
            }
        }
        row(R.id.sgAccount) { profile.account() }
        row(R.id.sgStorage) { storage() }
        row(R.id.browserPrefs3, if (BrowserPreferences.lite(this)) "Lite" else "Standard") { BrowserPreferences.options(this) }
        row(R.id.sgNight) { openNight() }
        row(R.id.am_close) { }
        row(R.id.am_switch, service) { choose() }
        row(R.id.soundSpotify41) {
            launchPlayer("Spotify")
        }
        row(R.id.am_link, ScreenLink.label()) { ScreenLink.menu(this) }
        row(R.id.am_queue, queue.size.toString()) { showQueue() }
        row(R.id.am_music) { startActivity(Intent(this, LocalMusicActivity::class.java)) }
        row(R.id.am_places) { Platforms.manage(this,{ refresh() },::selectService) }
        row(R.id.am_timer, SleepTimer.label()) { SleepTimer.choose(this) }
        row(R.id.am_command) { commandBox("") }
        row(R.id.am_saved, bookmarks.size.toString()) { library() }
        row(R.id.am_accent, accents[accentIndex]) {
            val picker=AlertDialog.Builder(this).setTitle(R.string.am_accent)
                .setSingleChoiceItems(accents, accentIndex) { dialog, i ->
                    if (i == 4) {
                        dialog.dismiss()
                        customAccent()
                        return@setSingleChoiceItems
                    }
                    prefs.edit().putInt("accentIndex", i).apply()
                    applyAccent()
                    dialog.dismiss()
                }.setNegativeButton(R.string.au_cancel, null).show()
            picker.listView.post {
                val list=picker.listView
                val swatches=listOf("#A0F3CC","#D2B7FF","#FFB591","#9EE0FF",prefs.getString("customAccent","#8DF0CA")?:"#8DF0CA")
                for(i in 0 until list.childCount){
                    val row=list.getChildAt(i) as? TextView ?: continue
                    val hex=swatches.getOrNull(i+list.firstVisiblePosition) ?: continue
                    row.setTextColor(android.graphics.Color.parseColor(hex))
                }
            }
        }
        val motion = prefs.getBoolean("micMotion", true)
        row(R.id.am_motion, if (motion) "On" else "Off") {
            prefs.edit().putBoolean("micMotion", !motion).apply()
            more()
        }
        row(R.id.am_clear) {
            AlertDialog.Builder(this).setMessage(R.string.au_confirm)
                .setNegativeButton(R.string.au_cancel, null)
                .setPositiveButton(R.string.au_clear) { _, _ ->
                    prefs.edit().remove("library").apply()
                    message(R.string.au_cleared)
                }.show()
        }
        row(R.id.am_about) {
            AlertDialog.Builder(this).setTitle("sound.  ·  "+packageManager.getPackageInfo(packageName,0).versionName).setMessage("Music browser for Android phone and TV. Local profile and library on this device. Each music service manages its own sign-in and playback.")
                .setPositiveButton(R.string.au_close, null).show()
        }
        val density = resources.displayMetrics.density
        val width = minOf(resources.displayMetrics.widthPixels - (24 * density).toInt(), (460 * density).toInt())
        sheet.window?.apply {
            setBackgroundDrawableResource(android.R.color.transparent)
            setGravity(if (resources.configuration.smallestScreenWidthDp >= 600)
                android.view.Gravity.CENTER else android.view.Gravity.BOTTOM)
            setDimAmount(0.6f)
        }
        sheet.show()
        sheet.window?.setLayout(width, android.view.ViewGroup.LayoutParams.WRAP_CONTENT)
        panel.findViewById<View>(R.id.am_switch).requestFocus()
    }

    @Suppress("DEPRECATION")
    private fun speak() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song or command")
        try {
            startActivityForResult(intent, 39)
        } catch (_: ActivityNotFoundException) {
            message(R.string.au_unsupported)
            commandBox("")
        } catch (_: SecurityException) {
            message(R.string.au_unsupported)
            commandBox("")
        }
    }

    @Deprecated("Platform Activity result callback for the system voice search")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 7007 && resultCode == RESULT_OK) {
            data?.getStringArrayListExtra("queue7")?.let { rows ->
                queue.clear()
                queue.addAll(rows)
                updateQueue()
            }
            return
        }
        if (requestCode == 5505) {
            if (resultCode == RESULT_OK) profile.recovered()
            return
        }
        if (requestCode == 39 && resultCode == RESULT_OK) {
            val q = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            if(!q.isNullOrBlank()) runVoice(q)
        }
    }

    private fun commandBox(initial: String) {
        val input = EditText(this).apply {
            id = R.id.auroraCommand
            hint = "Song or command"
            setSingleLine(true)
            filters = arrayOf(InputFilter.LengthFilter(1000))
            setText(initial)
            setSelection(text.length)
        }
        val review = AlertDialog.Builder(this)
            .setTitle("Review command")
            .setMessage("Try: open Spotify, Apple Music kholo, queue A then B, timer 15, volume down, open library. Other text opens Search.")
            .setView(input).setNegativeButton("Cancel", null)
            .setPositiveButton("Continue", null).show()
        review.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val raw = input.text.toString().trim()
            if (raw.isBlank()) {
                input.error = "Enter a song or command"
                return@setOnClickListener
            }
            val command = raw.lowercase(java.util.Locale.ROOT).trimEnd('.', '?', '!')
            val entries = PlaybackRules.draft(raw, queue.size)
            if (entries != null) {
                if (entries.isEmpty()) {
                    input.error = "Up to 30 searches in total, 120 characters each"
                    return@setOnClickListener
                }
                review.dismiss()
                queue.addAll(entries)
                updateQueue()
                showQueue()
                return@setOnClickListener
            }
            review.dismiss()
            val requested = Platforms.command(this,command)
            if (requested != null) {
                selectService(requested)
                return@setOnClickListener
            }
            when (command) {
                "night mode", "night mode kholo" -> openNight()
                "dj night", "dj night kholo" -> startActivity(Intent(this, LocalMusicActivity::class.java).putExtra("enableDj",true))
                "local music", "local music kholo" -> startActivity(Intent(this, LocalMusicActivity::class.java))
                "open library", "library kholo", "library खोलो" -> moods.browse { library() }
                "open queue", "queue kholo", "queue खोलो" -> showQueue()
                "volume up", "volume badhao", "volume बढ़ाओ" -> changeVolume(true)
                "volume down", "volume kam karo", "volume कम करो" -> changeVolume(false)
                "cancel timer", "timer band karo" -> SleepTimer.set(this, 0)
                "sleep timer", "timer" -> SleepTimer.choose(this)
                else -> {
                    val time = Regex("""(?:sleep )?timer (\d{1,3})(?: min| minutes?)?""").matchEntire(command)
                    if (time != null) SleepTimer.set(this, time.groupValues[1].toInt())
                    else search(raw.replaceFirst(Regex("""(?i)^search\s+"""), ""))
                }
            }
        }
    }

    private fun changeVolume(up: Boolean) {
        val audio = getSystemService(android.content.Context.AUDIO_SERVICE) as android.media.AudioManager
        try {
            if (audio.isVolumeFixed) {
                Toast.makeText(this, "Use device volume controls", Toast.LENGTH_SHORT).show()
            } else {
                val direction = if (up) android.media.AudioManager.ADJUST_RAISE else android.media.AudioManager.ADJUST_LOWER
                audio.adjustStreamVolume(android.media.AudioManager.STREAM_MUSIC, direction, android.media.AudioManager.FLAG_SHOW_UI)
            }
        } catch (_: SecurityException) {
            Toast.makeText(this, "Use device volume controls", Toast.LENGTH_SHORT).show()
        }
    }
}
