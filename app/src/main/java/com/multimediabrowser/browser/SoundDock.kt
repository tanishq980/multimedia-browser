package com.multimediabrowser.browser

import android.app.Activity
import android.view.View
import android.webkit.WebView
import android.widget.*
import com.multimediabrowser.R
import org.json.JSONObject
import java.util.Locale

internal class SoundDock(private val host:Activity, private val web:WebView, root:View) {
    private val panel=root.findViewById<View>(R.id.soundDock6)
    private val title=root.findViewById<TextView>(R.id.soundTrack6)
    private val hint=root.findViewById<TextView>(R.id.soundHint6)
    private val bar=root.findViewById<SeekBar>(R.id.soundSeek6)
    private val play=root.findViewById<Button>(R.id.soundToggle6)
    private val prev=root.findViewById<Button>(R.id.soundPrev6)
    private val next=root.findViewById<Button>(R.id.soundNext6)
    private val back=root.findViewById<Button>(R.id.soundBack6)
    private val ahead=root.findViewById<Button>(R.id.soundAhead6)
    private val js=host.assets.open("sound-controls.js").bufferedReader().use { it.readText() }
    var report="Waiting for Spotify"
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
        return u.scheme=="https" && u.host=="open.spotify.com" &&
            (u.port==-1 || u.port==443) && web.isShown
    }
    init {
        for((item,cmd) in listOf(play to "toggle",prev to "prev",next to "next",back to "back",ahead to "ahead")){
            item.setOnClickListener { send(cmd) }
        }
        bar.max=1000
        bar.keyProgressIncrement=25
        bar.setOnSeekBarChangeListener(object: SeekBar.OnSeekBarChangeListener {
            override fun onStartTrackingTouch(b:SeekBar){dragging=true;web.removeCallbacks(commit)}
            override fun onStopTrackingTouch(b:SeekBar){dragging=false;send("seek",b.progress)}
            override fun onProgressChanged(b:SeekBar,v:Int,user:Boolean){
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
        panel.visibility=View.GONE
        report="Waiting for Spotify"
        title.text="sound.  ·  Spotify"
        hint.text="Start a track in Spotify"
        bar.progress=0
        play.text="Play"
        for(v in listOf<View>(play,prev,next,back,ahead,bar)) enable(v,false)
    }
    fun pageChanged(){
        sequence++
        pendingCheck=""
        dragging=false
        web.removeCallbacks(commit)
        panel.visibility=View.GONE
        reset()
        schedule(450)
    }
    fun start(){live=true;schedule(0)}
    fun stop(){panel.visibility=View.GONE;live=false;pendingCheck="";sequence++;dragging=false;web.removeCallbacks(poll);web.removeCallbacks(commit)}
    private fun schedule(delay:Long){
        web.removeCallbacks(poll)
        if(live) web.postDelayed(poll,delay)
    }
    private fun clock(seconds:Int)=String.format(Locale.ROOT,"%d:%02d",seconds/60,seconds%60)
    private var voiceSeq=0L
    fun voice(op:String){
        if(op!="play" && op!="pause")return
        val page=web.url
        val token=++voiceSeq
        val url=android.net.Uri.parse(page.orEmpty())
        fun message(text:String){Toast.makeText(host,text,Toast.LENGTH_SHORT).show()}
        if(url.scheme!="https" || url.host !in listOf("open.spotify.com","music.apple.com") || url.port !in listOf(-1,443)){
            message("Voice playback unavailable on this page");return
        }
        fun current()=token==voiceSeq && web.url==page && web.isShown && host.hasWindowFocus() && !host.isFinishing && !host.isDestroyed
        fun applyCommand(action:String){
            if(!current())return
            web.evaluateJavascript(js+"('"+action+"',0)"){raw ->
                if(!current())return@evaluateJavascript
                val data=runCatching{JSONObject(raw.orEmpty())}.getOrNull()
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
        if(!available()){reset();schedule(1500);return}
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
                Toast.makeText(host,"Control unavailable. Try Spotify's player.",Toast.LENGTH_SHORT).show()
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
            schedule(if(cmd!="read") 400L else if(panel.visibility==View.VISIBLE) 1200L else 2500L)
        }
    }
    private fun render(data:JSONObject){
        val len=data.optInt("length",0).coerceAtLeast(0)
        val pos=data.optInt("pos",0).coerceIn(0,len)
        val canSeek=data.optBoolean("seek")
        val active=data.optBoolean("active")
        val canPlay=data.optBoolean("play")
        val canPrev=data.optBoolean("prev")
        val canNext=data.optBoolean("next")
        if(pendingCheck.isNotEmpty() && android.os.SystemClock.elapsedRealtime()-checkTime>=1300L){
            val changed=if(pendingCheck=="toggle") active==(expected==1.0)
                else kotlin.math.abs(data.optDouble("ratio",0.0)-expected)<= (if(len>0) 5.0/len else .025)
            if(!changed) Toast.makeText(host,"Change not confirmed. Use Spotify’s player.",Toast.LENGTH_SHORT).show()
            pendingCheck=""
        }
        title.text=data.optString("title").take(100).ifBlank { if(active) "Spotify · Playing" else "sound.  ·  Spotify" }
        play.text=if(active) "Pause" else "Play"
        enable(play,canPlay);enable(prev,canPrev);enable(next,canNext)
        val jumps=data.optBoolean("showJumps") && canSeek && len>0
        enable(bar,canSeek);enable(back,jumps);enable(ahead,jumps)
        bar.progress=(1000*data.optDouble("ratio",0.0)).toInt().coerceIn(0,1000)
        val flags=data.optString("flags")
        report=if (flags.matches(Regex("M[0-9]+ P[01] S[01] B[01] N[01]"))) flags else "Unknown"
        val show=data.optBoolean("showDock") && (canPlay || canPrev || canNext || canSeek)
        if(!show){
            panel.visibility=View.GONE
            report+=" · No supported Sound controls. Use Spotify's player."
            pendingCheck=""
            return
        }
        hint.text=if(len>0) clock(pos)+" / "+clock(len) else "Drag to seek"
        hint.visibility=if(len>0 || canSeek) View.VISIBLE else View.GONE
        panel.visibility=View.VISIBLE
    }
}
