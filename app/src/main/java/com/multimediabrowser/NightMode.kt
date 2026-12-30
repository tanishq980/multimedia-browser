package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.speech.RecognizerIntent
import android.view.View
import android.view.ViewGroup
import android.widget.*
import java.util.Locale

@Suppress("DEPRECATION")
internal class NightMode(
    private val host: Activity,
    private val local: Boolean,
    private val volume: (Float) -> Unit,
    private val transport: (String) -> Unit
) {
    private val handler = Handler(Looper.getMainLooper())
    private val shade = View(host).apply {
        setBackgroundColor(Color.BLACK)
        importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
        isClickable = false
        isFocusable = false
        alpha = 0f
    }
    private var active = false
    private var since = 0L
    private var targetShade = 0f
    private var limit = 1f
    private val settings = Aurora.prefs(host)
    private var fade = settings.getFloat("nightFade56",.55f).coerceIn(0f,.95f)
    private var selectedDim=settings.getFloat("nightDim56",.58f).coerceIn(0f,.8f)
    private var timer = 0L
    private var lastGain = 1f
    private var resumeAudio = false
    private var spoken: String? = null
    private var visible = false
    private var audioOnly=false
    private val pulse = object : Runnable {
        override fun run() {
            if (!visible && !audioOnly) return
            val left = SleepTimer.remaining()
            if (timer > 0 && left == 0L) {
                active = false
                timer = 0L
                resumeAudio = false
                targetShade = 0f
                limit = 1f
                SleepTimer.check()
            }
            val elapsed = (SystemClock.elapsedRealtime()-since).coerceAtLeast(0)
            val desired = PlaybackRules.gain(active,elapsed,left,fade,limit)
            if (lastGain != desired) {
                val step=if(audioOnly) .025f else .0125f
                lastGain = desired.coerceIn(lastGain-step,lastGain+step)
                volume(lastGain)
            }
            if(audioOnly) {
                if(active || lastGain!=desired) handler.postDelayed(this,BrowserRules.fadeDelay(false,true).toLong())
                return
            }
            if (!visible) return
            if (shade.alpha != targetShade) shade.alpha = targetShade.coerceIn(shade.alpha-.006f,shade.alpha+.006f)
            val button = host.findViewById<TextView>(R.id.nightControl)
            val title = if (active) "Sleep " + ((left+59999)/60000) + "m" else "Night"
            if (button != null && button.text.toString()!=title) button.text = title
            val moving=shade.alpha != targetShade || lastGain != desired
            if (active || moving) handler.postDelayed(this,BrowserRules.fadeDelay(moving,false).toLong())
        }
    }
    init {
        host.addContentView(shade,ViewGroup.LayoutParams(-1,-1))
        host.findViewById<View>(R.id.nightControl)?.apply {
            setOnClickListener { menu() }
            setOnLongClickListener { mic(); true }
        }
    }
    fun gain(): Float = lastGain
    private fun refresh() { handler.removeCallbacks(pulse); if (visible) pulse.run() }
    fun resume() {
        audioOnly=false
        visible = true
        SleepTimer.check()
        if (BrowserRules.needsNightRefresh(active,timer,shade.alpha,targetShade,lastGain,limit)) refresh()
        val command = spoken
        spoken = null
        if (command != null) handle(command)
        if (resumeAudio && local) transport("resume")
        resumeAudio = false
    }
    fun continueFade() {
        pause()
        if(local && active) {
            audioOnly=true
            handler.post(pulse)
        }
    }
    fun pause() { visible = false; audioOnly=false; handler.removeCallbacks(pulse) }
    fun destroy() { pause(); if (active) SleepTimer.cancelNight() }
    fun expired() {
        active = false
        resumeAudio = false
        timer = 0
        targetShade = 0f
        limit = 1f
        refresh()
    }
    private fun note(msg: String) = Toast.makeText(host,msg,Toast.LENGTH_SHORT).show()
    private fun start(minutes: Int) {
        if (minutes !in 1..180) { note("Choose 1 to 180 minutes"); return }
        since = SystemClock.elapsedRealtime()
        active = true
        timer = minutes.toLong()
        targetShade = selectedDim
        SleepTimer.set(host,minutes)
        refresh()
    }
    private fun off() {
        SleepTimer.cancelNight()
        active = false
        timer = 0
        targetShade = 0f
        limit = 1f
        refresh()
    }
    fun menu() {
        val density = host.resources.displayMetrics.density
        fun dp(n:Int) = (density*n).toInt()
        val body=LinearLayout(host).apply {
            orientation=LinearLayout.VERTICAL
            setPadding(dp(18),dp(8),dp(18),0)
        }
        fun text(value:String, size:Float)=TextView(host).apply {
            text=value
            textSize=size
            gravity=android.view.Gravity.CENTER
            setTextColor(Color.WHITE)
        }
        val gold=Color.parseColor("#FFD293")
        Studio20.glass(body,gold,true)
        val countdown=text("",30f).also { Studio20.title(it) }
        val moon=ImageView(host).apply { setImageResource(R.drawable.sg_moon); setColorFilter(gold) }
        body.addView(moon,-1,dp(36))
        body.addView(text(if(local) "Screen dimming and local audio fade" else "Screen dimming only",13f).apply { setTextColor(gold) },-1,dp(34))
        body.addView(countdown,-1,dp(48))
        val choices=LinearLayout(host)
        body.addView(choices,-1,dp(52))
        val dialog=AlertDialog.Builder(host).setTitle("Night mode")
            .setView(ScrollView(host).apply { addView(body) })
            .setNegativeButton("Close",null).create()
        fun button(parent:LinearLayout,title:String,action:()->Unit) {
            val label=text(title,14f).apply {
                setBackgroundResource(R.drawable.sg_chip)
                isFocusable=true
                setOnClickListener { dialog.dismiss(); action() }
            }
            val lp=LinearLayout.LayoutParams(if(parent===body) -1 else 0,dp(48),if(parent===body) 0f else 1f)
            lp.setMargins(dp(2),dp(2),dp(2),dp(2))
            parent.addView(label,lp)
        }
        for(minutes in listOf(15,30,60)) button(choices,"$minutes min"){ start(minutes) }
        button(body,"Custom timer · 1 to 180 minutes"){
            val input=EditText(host).apply{
                inputType=android.text.InputType.TYPE_CLASS_NUMBER
                hint="Minutes"
                filters=arrayOf(android.text.InputFilter.LengthFilter(3))
            }
            val custom=AlertDialog.Builder(host).setTitle("Night timer").setView(input)
                .setPositiveButton("Start",null).setNegativeButton("Cancel",null).show()
            custom.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener{
                val length=input.text.toString().toIntOrNull()?:0
                if(length in 1..180){custom.dismiss();start(length)}
                else input.error="Enter 1 to 180 minutes"
            }
        }
        fun slider(title:String,maxValue:Int,initial:Int,change:(Int)->Unit) {
            val caption=text(title,14f)
            body.addView(caption,-1,dp(28))
            val bar=SeekBar(host).apply {
                progressTintList=android.content.res.ColorStateList.valueOf(gold)
                thumbTintList=android.content.res.ColorStateList.valueOf(gold)
                contentDescription=title
                max=maxValue
                progress=initial
                caption.text="$title   $initial%"
                setOnSeekBarChangeListener(object:SeekBar.OnSeekBarChangeListener {
                    override fun onProgressChanged(v:SeekBar,value:Int,user:Boolean) {
                        if(user) { caption.text="$title   $value%"; change(value); refresh() }
                    }
                    override fun onStartTrackingTouch(v:SeekBar) {}
                    override fun onStopTrackingTouch(v:SeekBar) {}
                })
            }
            body.addView(bar,-1,dp(42))
        }
        if(local) slider("Volume fade",95,(fade*100).toInt()){ fade=it/100f }
        slider("Screen dim",80,(selectedDim*100).toInt()){ selectedDim=it/100f; if(active) targetShade=selectedDim }
        val commands=LinearLayout(host)
        body.addView(commands,-1,dp(52))
        button(commands,"Voice command"){ mic() }
        button(commands,"1 minute test"){ start(1) }
        button(body,"End timer and restore"){ off() }
        val ticker=object:Runnable {
            override fun run() {
                if(!dialog.isShowing) return
                val seconds=(SleepTimer.remaining()+999)/1000
                countdown.text=if(seconds>0) "%02d:%02d".format(seconds/60,seconds%60) else "Sleep timer"
                handler.postDelayed(this,1000)
            }
        }
        dialog.setOnDismissListener {
            handler.removeCallbacks(ticker)
            settings.edit().putFloat("nightFade56",fade).putFloat("nightDim56",selectedDim).apply()
        }
        dialog.show()
        dialog.window?.setGravity(android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
        dialog.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(Color.parseColor("#1B120E")))
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(gold)
        ticker.run()
    }
    private fun mic() {
        val speech = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT,"Night mode 30 minutes, dim screen, night off")
        try {
            if (local) transport("remember")
            host.startActivityForResult(speech,5454)
        } catch (_: Exception) { resumeAudio = false; note("Voice unavailable. Use the Night menu.") }
    }
    fun remember(playing: Boolean) { resumeAudio = playing }
    fun result(code: Int, data: Intent?) {
        if (code == Activity.RESULT_OK) spoken = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (visible) resume()
    }
    fun handle(raw: String) {
        val cmd = raw.lowercase(Locale.ROOT).trim().trimEnd('.','!','?').replace(Regex("""\s+""")," ")
        when (cmd) {
            "night off","night mode off","night mode band karo","नाइट मोड बंद करो","cancel timer" -> off()
            "dim screen","lights dim","screen dim karo","light kam karo","लाइट कम करो","स्क्रीन डिम करो" -> targetShade = .58f
            "lights on","restore screen","light badhao","लाइट बढ़ाओ" -> targetShade = 0f
            "volume down","volume kam karo","awaz kam karo","aawaz kam karo","आवाज कम करो","आवाज़ कम करो","वॉल्यूम कम करो" ->
                if (local) limit = (limit-.2f).coerceAtLeast(.05f) else note("Use device volume keys for websites")
            "volume up","volume badhao","आवाज़ बढ़ाओ","वॉल्यूम बढ़ाओ" ->
                if (local) limit = (limit+.2f).coerceAtMost(1f) else note("Use device volume keys for websites")
            "pause","stop","pause karo","रुको" -> if (local) { resumeAudio=false; transport("pause") } else note("Use the website player")
            "play","resume","play karo","चलाओ" -> if (local) { resumeAudio=false; transport("resume") } else note("Use the website player")
            "next","next song","agla gana","अगला गाना","previous","previous song","पिछला गाना" ->
                if (local) {
                    val direction = if (cmd.startsWith("prev") || cmd.startsWith("पिछला")) "prev" else "next"
                    transport(direction + if (resumeAudio) "Play" else "")
                    resumeAudio = false
                } else note("Use the website player")
            else -> {
                val match = Regex("""(?:night mode|sleep timer|नाइट मोड)(?: (?:on|chalu karo|चालू करो))?(?: ([0-9]{1,3})(?: minutes?| mins?| मिनट)?)?""").matchEntire(cmd)
                if (match == null) note("Try Night mode 30 minutes, dim screen or night off")
                else start(match.groupValues[1].toIntOrNull() ?: 30)
            }
        }
        refresh()
    }
}
