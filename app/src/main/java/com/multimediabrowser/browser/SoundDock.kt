package com.multimediabrowser.browser

import android.app.Activity
import android.view.View
import android.webkit.WebView
import android.widget.*
import com.multimediabrowser.R
import org.json.JSONObject
import java.util.Locale

internal class SoundDock(private val host:Activity, private val web:WebView, root:View) {
    private val mini=host.findViewById<View>(R.id.mini19)
    private val miniInfo=host.findViewById<View>(R.id.miniInfo25)
    private val miniTime=host.findViewById<TextView>(R.id.miniTime25)
    private val miniProgress=host.findViewById<ProgressBar>(R.id.miniProgress25)
    private val miniTitle=host.findViewById<TextView>(R.id.miniTitle19)
    private val miniPlay=host.findViewById<Button>(R.id.miniPlay19)
    private val miniNext=host.findViewById<Button>(R.id.miniNext19)
    private val panel=root.findViewById<View>(R.id.soundDock6)
    private val title=root.findViewById<TextView>(R.id.soundTrack6)
    private val hint=root.findViewById<TextView>(R.id.soundHint6)
    private val bar=root.findViewById<SeekBar>(R.id.soundSeek6)
    private val play=root.findViewById<Button>(R.id.soundToggle6)
    private val prev=root.findViewById<Button>(R.id.soundPrev6)
    private val next=root.findViewById<Button>(R.id.soundNext6)
    private val back=root.findViewById<Button>(R.id.soundBack6)
    private val ahead=root.findViewById<Button>(R.id.soundAhead6)
    private val js by lazy { host.assets.open("sound-controls.js").bufferedReader().use { it.readText() } }
    private val lite by lazy { com.multimediabrowser.BrowserPreferences.lite(host) }
    var report="Waiting for player"
        private set
    private var live=false
    private var dragging=false
    private var sequence=0L
    private var pendingCheck=""
    private var expected=0.0
    private var checkTime=0L
    private val poll=Runnable { send("read") }
    private val commit=Runnable { send("seek",bar.progress) }
    private fun available():Boolean {
        val u=android.net.Uri.parse(web.url.orEmpty())
        return u.scheme=="https" && u.host in listOf("open.spotify.com","music.apple.com") &&
            (u.port==-1 || u.port==443) && web.isShown
    }
    private var trackSeconds=0
    init {
        val tone=com.multimediabrowser.Studio20.accent(host)
        miniTime.setTextColor(tone)
        miniProgress.progressTintList=android.content.res.ColorStateList.valueOf(tone)
        miniPlay.setOnClickListener { send("toggle") }
        miniNext.setOnClickListener { send("next") }
        bar.progressTintList=android.content.res.ColorStateList.valueOf(com.multimediabrowser.Studio20.accent(host))
        bar.thumbTintList=android.content.res.ColorStateList.valueOf(0xFFFFEDCB.toInt())
        title.setTypeface(android.graphics.Typeface.create("sans-serif-medium",android.graphics.Typeface.NORMAL))
        hint.letterSpacing=0.035f
        prev.contentDescription="Previous track"
        next.contentDescription="Next track"
        for((item,cmd) in listOf(play to "toggle",prev to "prev",next to "next",back to "back",ahead to "ahead")){
            item.setOnClickListener { send(cmd) }
        }
        bar.max=1000
        bar.keyProgressIncrement=25
        bar.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(b:SeekBar){dragging=true;web.removeCallbacks(commit)}
            override fun onStopTrackingTouch(b:SeekBar){dragging=false;send("seek",b.progress)}
            override fun onProgressChanged(b:SeekBar,v:Int,user:Boolean){
                if(user && dragging && trackSeconds>0)hint.text=clock((trackSeconds*v/1000.0).toInt())+" / "+clock(trackSeconds)
                if(user && !dragging){web.removeCallbacks(poll);sequence++;web.removeCallbacks(commit);web.postDelayed(commit,300)}
            }
        })
        reset()
    }
    private fun enable(v:View,ok:Boolean){
        v.isEnabled=ok
        v.visibility=if(ok) View.VISIBLE else View.GONE
    }
    private fun reset(){
        mini.visibility=View.GONE
        panel.visibility=View.GONE
        report="Waiting for player"
        title.text="sound.  ·  Web player"
        hint.text="Start a track on the website"
        bar.progress=0
        play.text="Play"
        for(v in listOf<View>(play,prev,next,back,ahead,bar)) enable(v,false)
    }
    fun pageChanged(){
        voiceSeq++
        sequence++
        pendingCheck=""
        dragging=false
        web.removeCallbacks(commit)
        panel.visibility=View.GONE
        reset()
        schedule(450)
    }
    fun start(delay:Long=0L){lastProbe="";live=true;schedule(delay)}
    fun stop(){voiceSeq++;mini.visibility=View.GONE;panel.visibility=View.GONE;live=false;pendingCheck="";sequence++;dragging=false;web.removeCallbacks(poll);web.removeCallbacks(commit)}
    private fun schedule(delay:Long){
        web.removeCallbacks(poll)
        if(live) web.postDelayed(poll,delay)
    }
    private fun clock(seconds:Int)=String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60)
    private var voiceSeq=0L
    fun voice(op:String){
        if(op !in setOf("play","pause","next","prev","back","ahead"))return
        val page=web.url
        val token=++voiceSeq
        val url=android.net.Uri.parse(page.orEmpty())
        fun message(text:String){Toast.makeText(host,text,Toast.LENGTH_SHORT).show()}
        if(url.scheme!="https" || url.host !in listOf("open.spotify.com","music.apple.com") || url.port !in listOf(-1,443)){
            message("Playback controls unavailable on this page");return
        }
        fun current()=token==voiceSeq && web.url==page && web.isShown && host.hasWindowFocus() && !host.isFinishing && !host.isDestroyed
        fun applyCommand(action:String){
            if(!current())return
            web.evaluateJavascript(js+"('"+action+"',0)"){raw ->
                if(!current())return@evaluateJavascript
                val data=runCatching{JSONObject(raw.orEmpty())}.getOrNull()
                if(action in setOf("next","prev","back","ahead")){
                    if(data==null || data.optString("note").isNotEmpty())message("This player does not offer that control")
                    if(live)schedule(400L)
                    return@evaluateJavascript
                }
                if(data==null || !data.optBoolean("play")){
                    message("No accessible playback control. Open the service’s player.")
                }else if(data.optBoolean("active")==(op=="play")){
                    message(if(op=="play") "Playing" else "Paused")
                }else if(action=="check"){
                    message("Playback change unconfirmed. Use the page controls.")
                }else web.postDelayed({applyCommand("check")},850L)
            }
        }
        applyCommand(op)
    }
    private fun send(cmd:String,units:Int=0){
        if(!live)return
        if(!available()){reset();if(web.isShown) schedule(8000L);return}
        if(dragging){schedule(500);return}
        val stamp=++sequence
        val url=web.url
        if(cmd!="read") pendingCheck=""
        schedule(3500)
        web.evaluateJavascript(js+"('"+cmd+"',"+(units.coerceIn(0,1000)/1000.0)+")") { raw ->
            if(!live || stamp!=sequence || url!=web.url || !available())return@evaluateJavascript
            val data=runCatching { JSONObject(raw ?: "") }.getOrNull()
            if(data==null){
                reset()
                report="No page response"
                hint.text="No page response · try reload"
            }else if(cmd=="read" && !dragging){
                render(data)
            }else if(data.optString("note").isNotEmpty()){
                Toast.makeText(host,"Control unavailable. Try the website player.",Toast.LENGTH_SHORT).show()
            } else if(cmd=="toggle" || cmd=="seek" || cmd=="back" || cmd=="ahead"){
                pendingCheck=cmd
                checkTime=android.os.SystemClock.elapsedRealtime()
                val step=10.0/data.optInt("length",1).coerceAtLeast(1)
                expected=when(cmd){
                    "toggle" -> if(data.optBoolean("active")) 0.0 else 1.0
                    "seek" -> units/1000.0
                    else -> (data.optDouble("ratio",0.0)+(if(cmd=="ahead") step else -step)).coerceIn(0.0,1.0)
                }
            }
            schedule(com.multimediabrowser.BrowserRules.nextProbe(
                cmd!="read",pendingCheck.isNotEmpty(),panel.isShown,mini.isShown,lite))
        }
    }
    private var lastProbe=""
    private fun render(data:JSONObject){
        val len=data.optInt("length",0).coerceAtLeast(0)
        trackSeconds=len
        val pos=data.optInt("pos",0).coerceIn(0,len)
        val canSeek=data.optBoolean("seek")
        val active=data.optBoolean("active")
        val canPlay=data.optBoolean("play")
        val canPrev=data.optBoolean("prev")
        val canNext=data.optBoolean("next")
        if(pendingCheck.isNotEmpty() && android.os.SystemClock.elapsedRealtime()-checkTime>=1300L){
            val changed=if(pendingCheck=="toggle") active==(expected==1.0)
                else kotlin.math.abs(data.optDouble("ratio",0.0)-expected)<= (if(len>0) 5.0/len else .025)
            if(!changed) Toast.makeText(host,"Change not confirmed. Use the website player.",Toast.LENGTH_SHORT).show()
            pendingCheck=""
        }
        val service=if(android.net.Uri.parse(web.url.orEmpty()).host=="music.apple.com") "Apple Music" else "Spotify"
        val status=if(!canPlay) "Player" else if(active) "Playing" else "Paused"
        title.text=data.optString("title").take(100).ifBlank { "$service  ·  $status" }
        play.text=if(active) "Pause" else "Play"
        val caption=com.multimediabrowser.BrowserRules.compactStatus(active,canPlay,pos,len)
        val track=data.optString("title").replace('\n',' ').trim().take(100).ifBlank { service }
        if(miniTitle.text.toString()!=track) miniTitle.text=track
        if(miniTime.text.toString()!=caption) miniTime.text=caption
        val point=com.multimediabrowser.BrowserRules.timeline(pos,len)
        miniProgress.visibility=if(point<0) View.GONE else View.VISIBLE
        if(point>=0) miniProgress.progress=point
        miniInfo.contentDescription="Open Sound controls. $track. $status. $caption"
        miniNext.contentDescription="Next track on $service"
        miniPlay.contentDescription=play.text.toString()+" on "+service
        miniPlay.text=play.text
        enable(miniPlay,canPlay)
        enable(miniNext,canNext)
        mini.visibility=if(canPlay || canNext || canPrev || canSeek) View.VISIBLE else View.GONE
        enable(play,canPlay);enable(prev,canPrev);enable(next,canNext)
        val jumps=data.optBoolean("showJumps") && canSeek && len>0
        enable(bar,canSeek);enable(back,jumps);enable(ahead,jumps)
        bar.progress=(1000*data.optDouble("ratio",0.0)).toInt().coerceIn(0,1000)
        val flags=data.optString("flags")
        report=if (flags.matches(Regex("M[0-9]+ P[01] S[01] B[01] N[01]"))) flags else "Unknown"
        val counts=data.optString("diagnostic")
        if(counts.matches(Regex("[0-9]{1,3}(/[0-9]{1,3}){7}"))){
            val extra=data.optString("probe").takeIf { it.matches(Regex("[0-9]{1,3}(/[0-9]{1,3}){5}")) } ?: "0/0/0/0/0/0"
            val mode=data.optString("mode").takeIf { it in listOf("none","unknown","disabled","range","media","display","ambiguous") } ?: "unknown"
            val prior=data.optString("prior").takeIf { it in listOf("absent","ready","disabled","ambiguous") } ?: "absent"
            val copies=data.optString("copies").takeIf { it.matches(Regex("[0-9]{1,3}(/[0-9]{1,3}){3}")) } ?: "0/0/0/0"
            val probe="$report | $counts | $extra | seek=$mode previous=$prior copies=$copies"
            if(probe!=lastProbe){
                android.util.Log.i("SoundDock21",probe)
                lastProbe=probe
            }
            report+=" · $counts"
        }
        val show=data.optBoolean("showDock") && (canPlay || canPrev || canNext || canSeek)
        if(!show){
            for(button in listOf<View>(play,prev,next,back,ahead,bar)) enable(button,false)
            title.text="Website controls only"
            hint.text="Use $service for playback. Queue and timer are still available."
            hint.visibility=View.VISIBLE
            panel.visibility=View.VISIBLE
            report+=" · No supported Sound controls. Use the website player."
            pendingCheck=""
            return
        }
        hint.text=when {
            len>0 -> clock(pos)+" / "+clock(len)
            canSeek -> "Drag to seek"
            else -> ""
        }
        hint.visibility=if(len>0 || canSeek) View.VISIBLE else View.GONE
        panel.visibility=View.VISIBLE
    }
}
