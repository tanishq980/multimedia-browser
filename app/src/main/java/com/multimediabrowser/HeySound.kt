package com.multimediabrowser

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.media.AudioRecord
import android.media.MediaRecorder
import android.os.*
import android.speech.*
import android.util.Base64
import android.view.View
import android.widget.Toast
import java.io.*
import java.util.concurrent.Executors

/** Microphone only while this activity has focus. No recording service. */
internal class HeySound(private val host:Activity,private val allowed:()->Boolean,
                        private val indicator:(Boolean)->Unit,private val command:(String)->Unit){
    companion object {
        private val worker=Executors.newSingleThreadExecutor()
        const val REQUEST=8108
    }
    private val prefs=Aurora.prefs(host)
    private val ui=Handler(Looper.getMainLooper())
    private var resumed=false
    private var training=false
    private var waiting=false
    private var wantQuick=false
    private var input:ParcelFileDescriptor?=null
    private var lastRoute=""
    private var lastStatus="No speech yet"
    private var clips=0
    private var hits=0
    private var lastEvent=""
    private fun trace(stage:String){
        if(stage!=lastEvent){
            lastEvent=stage
            android.util.Log.i("SoundVoice11",stage)
        }
    }
    private fun status(stage:String){lastStatus=stage;trace(stage)}
    private fun quick()=Build.VERSION.SDK_INT>=33 && prefs.getBoolean("quick9",false)
    private fun route(m:AudioRecord):String=when(m.routedDevice?.type){
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired mic"
        AudioDeviceInfo.TYPE_BUILTIN_MIC -> "Phone mic"
        null -> "Unknown mic"
        else -> "Other mic"
    }
    private var supported=false
    private var checked=false
    private var busy=false
    private var attempts=0
    private var speech:SpeechRecognizer?=null
    @Volatile private var generation=0
    private fun toast(s:String) { Toast.makeText(host,s,Toast.LENGTH_SHORT).show() }
    private fun supported():Boolean {
        if(!checked){
            supported=Build.VERSION.SDK_INT>=31 && runCatching { SpeechRecognizer.isOnDeviceRecognitionAvailable(host) }.getOrDefault(false)
            checked=true
        }
        return supported
    }
    private fun permission()=host.checkSelfPermission(Manifest.permission.RECORD_AUDIO)==PackageManager.PERMISSION_GRANTED
    private fun enabled()=prefs.getBoolean("wake8",false) && (local() || quick() || prefs.contains("shapes11"))
    private fun ready()=resumed && host.hasWindowFocus() && !host.isFinishing && !host.isDestroyed && allowed()
    private var teach=-1
    private var pendingLocal=false
    private val phrases=listOf("play the song","stop the song","volume down","volume up","next song","previous song")
    private fun local()=prefs.getBoolean("direct11",false)
    private var banner:android.widget.TextView?=null
    private fun prompt(text:String){
        val label=banner?:android.widget.TextView(host).apply{
            setBackgroundColor(0xFF10222A.toInt())
            setTextColor(0xFFABF9DC.toInt())
            textSize=17f
            gravity=android.view.Gravity.CENTER
            setPadding(20,26,20,26)
            val root=host.findViewById<android.view.ViewGroup>(android.R.id.content)
            root.addView(this,android.widget.FrameLayout.LayoutParams(-1,-2,android.view.Gravity.TOP))
            banner=this
        }
        label.text=text
    }
    private fun hidePrompt(){
        banner?.let { (it.parent as? android.view.ViewGroup)?.removeView(it) }
        banner=null
    }
    private fun localArm(){
        training=false
        attempts=0
        lastRoute=""
        prefs.edit().putBoolean("direct11",true).putBoolean("quick9",true).putBoolean("wake8",true).apply()
        refresh()
    }
    fun configure(){
        if(teach>=0)disable() else pauseListening()
        val names=phrases.mapIndexed { i,p -> (if(prefs.contains("local11_$i")) "✓ " else "")+"Train · $p" }
        val items=names+listOf("Enable trained shortcuts","Mic preference","Classic / Quick voice","Turn off","Forget shortcuts")
        val mode=when { !enabled()->"Off";local()->"Local";quick()->"Quick";else->"Classic" }
        val list=android.widget.ListView(host)
        list.addHeaderView(android.widget.TextView(host).apply{
            setPadding(36,18,36,16)
            text="Input · "+lastRoute.ifEmpty{"Not checked"}+"\n"+lastStatus+"\n\nLocal mode listens while Sound has focus on Home or a player. Training saves voice patterns on this device, not audio. Similar sounds can trigger controls. Pause music before training."
        },null,false)
        list.adapter=android.widget.ArrayAdapter<String>(host,android.R.layout.simple_list_item_1,items)
        val d=AlertDialog.Builder(host).setTitle("Voice shortcuts · $mode").setView(list).setNegativeButton("Close",null).create()
        d.setOnDismissListener {refresh()}
        list.setOnItemClickListener { _,_,position,_ ->
            val i=position-1
            d.dismiss()
            when(i){
                in 0..6 -> {
                    if(i==phrases.size && phrases.indices.none{prefs.contains("local11_$it")})toast("Train a shortcut first")
                    else {
                        teach=if(i==phrases.size)-1 else i
                        if(permission())localArm()
                        else {
                            waiting=true
                            pendingLocal=true
                            host.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),REQUEST)
                        }
                    }
                }
                7 -> AlertDialog.Builder(host).setTitle("Preferred microphone")
                    .setItems(arrayOf("Wired headset","Phone")){_,which->
                        prefs.edit().putBoolean("phoneMic10",which==1).apply()
                        lastRoute=""
                    }.setOnDismissListener{refresh()}.show()
                8 -> legacyOptions()
                9 -> disable()
                10 -> {
                    disable()
                    val edit=prefs.edit()
                    for(idx in phrases.indices)edit.remove("local11_$idx")
                    edit.apply()
                    toast("Shortcut patterns removed")
                }
            }
        }
        d.show()
        d.window?.setLayout(-1,(host.resources.displayMetrics.heightPixels*.89f).toInt())
    }
    private fun legacyOptions(){
        pauseListening()
        if(Build.VERSION.SDK_INT<33){classic();return}
        val label=when { !enabled()->"Off"; quick()->"Quick voice"; else->"Classic" }
        val micChoice=android.widget.CheckBox(host).apply {
            text="Prefer phone mic with wired earphones"
            isChecked=prefs.getBoolean("phoneMic10",false)
        }
        val message="Mode · $label\nLast input · "+lastRoute.ifEmpty{"Not checked"}+"\nClips $clips · Wake matches $hits\n$lastStatus\n\nSay Hey Sound, stop the song together. Quick voice processes nearby speech locally while Home, browser or local player has focus. No saved audio. Uses battery and may mishear. Tap Quick voice to apply mic preference. Android chooses the final input."
        val d=AlertDialog.Builder(host).setTitle("Hey Sound").setMessage(message).setView(micChoice)
            .setPositiveButton("Quick voice"){_,_->
                if(!supported())toast("Offline speech unavailable")
                else {
                    prefs.edit().putBoolean("phoneMic10",micChoice.isChecked).apply()
                    wantQuick=true
                    if(permission())arm()
                    else {waiting=true;host.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),REQUEST)}
                }
            }
            .setNeutralButton("Classic"){_,_->classic()}
        if(enabled())d.setNegativeButton("Turn off"){_,_->disable()} else d.setNegativeButton("Cancel",null)
        d.setOnDismissListener { refresh() }.show()
    }
    private fun classic(){
        wantQuick=false
        pauseListening()
        val dialog=AlertDialog.Builder(host).setTitle("Hey Sound · experimental")
            .setMessage("While Sound Home, its browser or local player has focus, your microphone listens for Hey Sound. Three voice patterns are kept on this device, not recordings. Commands use Android on-device recognition. Similar sounds may trigger commands. This uses battery. Pause music for setup. Wait for each prompt and say Hey Sound three times in total.")
            .setNegativeButton("Cancel",null)
        if(enabled() && !quick())dialog.setPositiveButton("Turn off"){_,_->disable()}
        else dialog.setPositiveButton(if(prefs.contains("shapes11")) "Enable" else "Set up"){_,_->
            if(!supported()) toast("On-device speech unavailable. Use the regular mic.")
            else if(permission()) arm()
            else {
                waiting=true
                host.requestPermissions(arrayOf(Manifest.permission.RECORD_AUDIO),REQUEST)
            }
        }
        if(prefs.contains("shapes11"))dialog.setNeutralButton("Forget voice"){_,_->
            disable()
            prefs.edit().remove("shapes11").remove("shapes8").apply()
            toast("Voice patterns removed")
        }
        dialog.setOnDismissListener { refresh() }.show()
    }
    fun permissionResult(){
        if(!waiting)return
        waiting=false
        if(pendingLocal){
            pendingLocal=false
            if(permission())localArm() else {teach=-1;toast("Microphone permission required")}
            return
        }
        if(permission())arm() else toast("Hands-free is off")
    }
    private fun arm(){
        teach=-1
        prefs.edit().putBoolean("direct11",false).putBoolean("quick9",wantQuick).putBoolean("wake8",false).apply()
        training=!wantQuick && !prefs.contains("shapes11")
        lastRoute=""
        clips=0;hits=0;status("Ready")
        attempts=0
        if(!training)prefs.edit().putBoolean("wake8",true).apply()
        refresh()
    }
    fun disable(){
        teach=-1
        training=false
        prefs.edit().putBoolean("wake8",false).apply()
        pauseListening()
    }
    fun resume(){resumed=true;refresh()}
    fun pauseFocus(){if(busy)pauseListening()}
    fun pause(){resumed=false;if(teach>=0 && !waiting)disable() else pauseListening()}
    private fun pauseListening(){
        hidePrompt()
        generation++
        busy=false
        ui.removeCallbacksAndMessages(null)
        runCatching { input?.close() }
        input=null
        val old=speech
        speech=null
        old?.cancel()
        old?.destroy()
        indicator(false)
    }
    fun refresh(){
        if(!ready() || !permission()){if(busy)pauseListening();return}
        if(busy || waiting || !(training||enabled()) || !permission() || (!local() && !supported()))return
        busy=true
        val token=++generation
        ui.postDelayed({if(token==generation && ready())start(token) else if(token==generation)busy=false},if(quick())100L else 450L)
    }
    private fun pack(samples:List<Array<FloatArray>>):String{
        val buf=ByteArrayOutputStream()
        DataOutputStream(buf).use { w->
            for(sample in samples){
                w.writeInt(sample.size)
                for(row in sample) for(x in row) w.writeFloat(x)
            }
        }
        return Base64.encodeToString(buf.toByteArray(),Base64.NO_WRAP)
    }
    private fun load(key:String="shapes11",count:Int=3):List<Array<FloatArray>>{
        val bytes=Base64.decode(prefs.getString(key,"").orEmpty(),Base64.NO_WRAP)
        return DataInputStream(ByteArrayInputStream(bytes)).use { r->
            List(count){Array(r.readInt().also{require(it in 17..165)}){FloatArray(WakeShape.K){r.readFloat()}}}
        }
    }
    private fun post(token:Int,fn:()->Unit){
        ui.post { if(token==generation && ready()) fn() }
    }
    @android.annotation.SuppressLint("MissingPermission")
    private fun start(token:Int){
        val setup=training
        val direct=local() && !setup
        val target=teach
        val fast=(quick() || direct) && !setup
        val preferPhone=prefs.getBoolean("phoneMic10",false)
        indicator(true)
        worker.execute {
            if(generation!=token)return@execute
            val samples=mutableListOf<Array<FloatArray>>()
            var hit=false
            var clip:ByteArray?=null
            try{
                if(!setup && !fast)samples.addAll(load())
                val fmt=AudioFormat.ENCODING_PCM_16BIT
                val mono=AudioFormat.CHANNEL_IN_MONO
                val size=AudioRecord.getMinBufferSize(16000,mono,fmt)
                require(size>0)
                val mic=AudioRecord(MediaRecorder.AudioSource.VOICE_RECOGNITION,16000,mono,fmt,maxOf(size,6400))
                try{
                    runCatching {
                        val manager=host.getSystemService(AudioManager::class.java)
                        manager?.getDevices(AudioManager.GET_DEVICES_INPUTS)?.firstOrNull {
                            it.isSource && it.type==(if(preferPhone)AudioDeviceInfo.TYPE_BUILTIN_MIC else AudioDeviceInfo.TYPE_WIRED_HEADSET)
                        }?.let { mic.setPreferredDevice(it) }
                    }
                    mic.startRecording()
                    check(mic.recordingState==AudioRecord.RECORDSTATE_RECORDING)
                    val detector=WakeShape()
                    val gate=if(fast)PhraseGate() else null
                    val chunk=ShortArray(WakeShape.N)
                    val indexes=phrases.indices.filter{prefs.contains("local11_$it")}
                    val refs=if(direct && target<0)indexes.flatMap{load("local11_$it",2)} else emptyList()
                    var frames=0
                    var nextPrompt=25
                    while(generation==token){
                        var filled=0
                        while(filled<chunk.size && token==generation){
                            val n=mic.read(chunk,filled,chunk.size-filled)
                            check(n>0)
                            filled+=n
                        }
                        if(token!=generation)break
                        frames++
                        if(frames==12 || frames%75==0){
                            val name=route(mic)
                            post(token){
                                if(name!=lastRoute){
                                    lastRoute=name
                                    if(fast){trace(name);if(!direct || target<0)toast(if(direct) "$name · Local voice" else "$name · Quick voice")}
                                }
                            }
                        }
                        if(direct && gate!=null){
                            if(target>=0 && frames==15)post(token){prompt("1/2  ·  Say Hey Sound, "+phrases[target])}
                            if(target>=0 && frames>1800){
                                post(token){disable();toast("Training timed out. Try again.")}
                                return@execute
                            }
                            val data=gate.accept(chunk)
                            if(frames%150==0 && gate.noInput())post(token){
                                status("No microphone signal")
                                if(target>=0)prompt("No signal · check microphone or change input")
                            }
                            if(data==null)continue
                            post(token){trace("Phrase captured")}
                            val sample=detector.shortcut(data)
                            data.fill(0)
                            if(sample.isEmpty()){
                                if(target>=0)post(token){prompt("Say the full phrase · Hey Sound, "+phrases[target])}
                                continue
                            }
                            if(target>=0){
                                if(samples.isEmpty()){
                                    samples.add(sample)
                                    post(token){prompt("2/2  ·  Repeat Hey Sound, "+phrases[target])}
                                }else if(WakeShape.score(samples.first(),sample)>.235){
                                    samples.clear()
                                    post(token){prompt("Retry 1/2 · Hey Sound, "+phrases[target])}
                                }else{
                                    samples.add(sample)
                                    val packed=pack(samples)
                                    post(token){
                                        prefs.edit().putString("local11_$target",packed).apply()
                                        teach=-1
                                        pauseListening()
                                        status("Shortcut saved")
                                        toast("Saved · "+phrases[target])
                                        refresh()
                                    }
                                    return@execute
                                }
                            }else{
                                val choice=WakeShape.choose(sample,refs)
                                post(token){
                                    if(choice>=0){
                                        status("Shortcut matched")
                                        command(phrases[indexes[choice]])
                                    }else status("Speech detected · no shortcut match")
                                }
                            }
                            continue
                        }
                        if(gate!=null){
                            val before=gate.capturing()
                            clip=gate.accept(chunk)
                            if(!before && gate.capturing())post(token){trace("Voice onset")}
                            if(before && !gate.capturing() && clip==null){
                                val reason=if(gate.waitingForQuiet()) "Continuous noise" else "Short sound"
                                post(token){trace(reason)}
                            }
                            if(frames%100==0 && gate.noInput())post(token){
                                if(lastStatus!="No mic signal"){
                                    status("No mic signal")
                                    toast("No mic signal · check microphone access or switch mic")
                                }
                            }
                            if(clip!=null)break
                            continue
                        }
                        if(setup && frames==nextPrompt){
                            val count=samples.size+1
                            post(token){toast("Say Hey Sound · $count of 3")}
                        }
                        if(setup && frames>2200)break
                        val shape=detector.accept(chunk) ?: continue
                        if(setup){
                            if(frames<nextPrompt+14)continue
                            if(samples.isEmpty() || WakeShape.distance(samples.first(),shape)<.18)samples.add(shape)
                            else post(token){toast("Try again in a quiet room")}
                            if(samples.size==3){hit=true;break}
                            nextPrompt=frames+55
                        }else if(WakeShape.match(shape,samples[0],samples[1],samples[2])){
                            hit=true
                            break
                        }
                    }
                } finally {
                    runCatching { mic.stop() }
                    mic.release()
                }
                post(token){
                    if(fast && clip!=null){clips++;status("Checking speech");listen(token,clip)}
                    else if(!hit){disable();toast("Setup timed out. Try again in a quiet room.")}
                    else if(setup){
                        prefs.edit().remove("shapes8").putString("shapes11",pack(samples)).putBoolean("wake8",true).apply()
                        training=false
                        busy=false
                        toast("Ready. Say Hey Sound, pause, then your command.")
                        refresh()
                    }else listen(token)
                }
            }catch(_:Exception){
                post(token){status("Microphone unavailable");disable();toast("Hands-free unavailable. Check microphone access.")}
            }
        }
    }
    private fun listen(token:Int,clip:ByteArray?=null){
        if(Build.VERSION.SDK_INT<31){disable();return}
        fun finish(text:String?,error:Int=0){
            if(token!=generation)return
            val ok=ready()
            pauseListening()
            if(!ok)return
            if(clip!=null){
                val phrase=PhraseGate.command(text.orEmpty())
                when {
                    phrase.isNotEmpty()->{
                        hits++;status("Wake phrase recognized")
                        attempts=0
                        command(phrase)
                    }
                    text.isNullOrBlank() && (error==SpeechRecognizer.ERROR_NO_MATCH || error==SpeechRecognizer.ERROR_SPEECH_TIMEOUT || error==0)->{
                        status("No clear command · listening again")
                        attempts=0
                    }
                    text!=null->{
                        status("Speech heard without Hey Sound")
                        attempts=0
                    }
                    else->{
                        status("Offline recognizer error $error")
                        if(++attempts>=3){
                            disable()
                            toast("Quick voice paused · error $error. Try Classic.")
                            return
                        }
                    }
                }
                refresh()
                return
            }
            if(!text.isNullOrBlank()){
                attempts=0
                command(text)
            }else{
                if(++attempts>=3){disable();toast("Hands-free paused. Check offline speech language.");return}
                toast("Didn't catch that. Say Hey Sound again.")
            }
            refresh()
        }
        try{
            val recognizer=SpeechRecognizer.createOnDeviceSpeechRecognizer(host)
            speech=recognizer
            recognizer.setRecognitionListener(object:RecognitionListener{
                override fun onReadyForSpeech(params:Bundle?){if(token==generation && clip==null)toast("Listening…")}
                override fun onBeginningOfSpeech(){}
                override fun onRmsChanged(rmsdB:Float){}
                override fun onBufferReceived(buffer:ByteArray?){}
                override fun onEndOfSpeech(){}
                override fun onPartialResults(partialResults:Bundle?){}
                override fun onEvent(eventType:Int,params:Bundle?){}
                override fun onError(error:Int){finish(null,error)}
                override fun onResults(results:Bundle?){
                    val choices=results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
                    val first=choices.firstOrNull { it.isNotBlank() }
                    val alternative=if(clip!=null && PhraseGate.command(first.orEmpty()).isEmpty()){
                        choices.take(3).firstOrNull {
                            val action=PhraseGate.transport(PhraseGate.command(it))
                            action.isNotEmpty() && action==PhraseGate.transport(first.orEmpty().lowercase(java.util.Locale.ROOT).substringAfter("sound ", ""))
                        }
                    } else null
                    finish(alternative?:first)
                }
            })
            ui.postDelayed({finish(null,-1)},if(clip==null)18000L else 9000L)
            val intent=Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
                .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL,RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                .putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE,true)
                .putExtra(RecognizerIntent.EXTRA_MAX_RESULTS,3)
            if(clip!=null && Build.VERSION.SDK_INT>=33){
                val pipe=ParcelFileDescriptor.createPipe()
                input=pipe[0]
                intent.putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE,pipe[0])
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_CHANNEL_COUNT,1)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_SAMPLING_RATE,16000)
                    .putExtra(RecognizerIntent.EXTRA_AUDIO_SOURCE_ENCODING,AudioFormat.ENCODING_PCM_16BIT)
                try { recognizer.startListening(intent) } catch(e:Exception){pipe[1].close();throw e}
                Thread({
                    try { ParcelFileDescriptor.AutoCloseOutputStream(pipe[1]).use { it.write(clip) } }
                    catch(_:IOException){} finally {clip.fill(0)}
                },"SoundPhrase").start()
            }else recognizer.startListening(intent)
        }catch(_:Exception){status("Offline voice unavailable");disable();toast("Offline voice unavailable")}
    }
}
