package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.text.format.Formatter
import android.view.Gravity
import android.view.ViewGroup
import android.view.Window
import android.webkit.WebView
import android.widget.*
import java.io.File
import java.text.DateFormat
import java.util.Date
import java.util.concurrent.Executors

internal object StoragePanel {
    private val worker=Executors.newSingleThreadExecutor()
    private val modes=arrayOf("Manual","Daily","Below 1 GiB free","Below 2 GiB free","Below 5 GiB free")
    fun policy(a:Activity):Int{
        val p=Aurora.prefs(a)
        return BrowserRules.cachePolicy(p.getInt("cachePolicy13",-1),p.getBoolean("clean3",false))
    }
    fun label(a:Activity)=modes[policy(a)]
    fun choose(a:Activity,changed:()->Unit){
        AlertDialog.Builder(a).setTitle("Clear web cache on player exit")
            .setSingleChoiceItems(modes,policy(a)){d,index->
                d.dismiss()
                val text=when(index){
                    0 -> "Only clear cached web resources when you ask."
                    1 -> "Clear cached web resources when you exit the built-in player, at most once in 24 hours."
                    else -> "On player exit, clear cached web resources only when device space is below the selected level. Once per 24 hours at most."
                }
                AlertDialog.Builder(a).setTitle(modes[index])
                    .setMessage(text+"\n\nWebsites may download resources again. No cookies or playlists will be cleared.")
                    .setPositiveButton("Apply"){_,_->
                        Aurora.prefs(a).edit().putInt("cachePolicy13",index).putBoolean("clean3",index==1).apply()
                        changed()
                    }.setNegativeButton("Cancel",null).show()
            }.setNegativeButton("Close",null).show()
    }
    private fun providers(a:Activity){
        val names=Platforms.searchable(a)
        val modeNames=arrayOf("Built-in","Browser tab")
        val rows=names.map{it+"  ·  "+modeNames[if(Platforms.browserMode(a,it))1 else 0]}
        AlertDialog.Builder(a).setTitle("Where sites open")
            .setItems(rows.toTypedArray()){_,i->
                val name=names[i]
                val selected=if(Platforms.browserMode(a,name))1 else 0
                AlertDialog.Builder(a).setTitle(name+" · next launch")
                    .setSingleChoiceItems(modeNames,selected){d,choice->
                        d.dismiss()
                        if(choice!=selected){
                            AlertDialog.Builder(a).setTitle("Use "+modeNames[choice]+"?")
                                .setMessage("Built-in and browser tabs use separate sessions. You may need to sign in again. Sound controls are available in the built-in player only. The current page stays open.")
                                .setPositiveButton("Apply"){_,_->
                                    Aurora.prefs(a).edit().putBoolean("tab_$name",choice==1).apply()
                                    Platforms.note(a,"Saved for next launch")
                                }.setNegativeButton("Cancel",null).show()
                        }
                    }.setNegativeButton("Cancel",null).show()
            }.setNegativeButton("Close",null).show()
    }
    fun show(a:Activity,web:WebView?=null){
        if(a.isFinishing || a.isDestroyed)return
        val d=Dialog(a)
        d.requestWindowFeature(Window.FEATURE_NO_TITLE)
        fun dp(n:Int)=(a.resources.displayMetrics.density*n+.5f).toInt()
        val body=LinearLayout(a).apply{
            orientation=LinearLayout.VERTICAL
            setPadding(dp(20),dp(16),dp(20),dp(16))
            setBackgroundResource(R.drawable.sg_panel)
        }
        val scroll=ScrollView(a).apply{addView(body)}
        d.setContentView(scroll)
        fun line(value:String,size:Float,color:String)=TextView(a).apply{
            text=value;textSize=size;setTextColor(Color.parseColor(color))
            setPadding(0,dp(4),0,dp(8))
            body.addView(this)
        }
        fun action(title:String,runAction:()->Unit)=Button(a).apply{
            text=title;isAllCaps=false;isFocusable=true;textSize=15f
            setBackgroundResource(R.drawable.track_button12)
            setTextColor(Color.parseColor("#FFDFAC"))
            setPadding(dp(10),dp(6),dp(10),dp(6))
            minHeight=dp(48)
            setOnClickListener{runAction()}
            body.addView(this,LinearLayout.LayoutParams(-1,-2).apply{bottomMargin=dp(9)})
        }
        line("Storage & sign-in",24f,"#FFF0D9")
        val usage=line("Measuring…",16f,"#AAECDC")
        val stamp=line("",13f,"#BDCDDB")
        var scan=0
        fun refresh(){
            val key=++scan
            val time=Aurora.prefs(a).getLong("lastClean3",0)
            stamp.text=if(time>0)"Last cleanup · "+DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(Date(time)) else "No web cleanup recorded"
            worker.execute{
                val space=runCatching{a.filesDir.usableSpace}.getOrDefault(0L)
                val apk=runCatching{File(a.applicationInfo.sourceDir).length()}.getOrDefault(0L)
                val bytes=runCatching{
                    a.cacheDir.walkTopDown().onFail{_,e->throw e}.filter{it.isFile}.sumOf{it.length()}
                }.getOrNull()
                a.runOnUiThread{
                    if(d.isShowing && !a.isFinishing && !a.isDestroyed && key==scan){
                        fun size(n:Long?)=if(n==null)"Unknown" else Formatter.formatFileSize(a,n)
                        usage.text="Free space    "+size(space.takeIf{it>0})+"\nBase APK    "+size(apk.takeIf{it>0})+"\nApp cache folder    "+size(bytes)
                    }
                }
            }
        }
        lateinit var policyButton:Button
        policyButton=action("Cleanup · "+label(a)){
            choose(a){policyButton.text="Cleanup · "+label(a)}
        }
        action("Clear web cache"){
            AlertDialog.Builder(a).setTitle("Clear built-in web cache?")
                .setMessage("Clears shared web resources for all built-in sites. The cache folder above also includes other files. Cookies, library, local songs and external browser data are left alone. Sites may download resources again.")
                .setPositiveButton("Clear"){_,_->
                    if(d.isShowing && !a.isFinishing && !a.isDestroyed){
                        runCatching{
                            val view=web?:WebView(a)
                            try {view.clearCache(true)} finally {if(web==null)view.destroy()}
                        }.onSuccess{
                            Aurora.prefs(a).edit().putLong("lastClean3",System.currentTimeMillis()).apply()
                            Platforms.note(a,"Web cache cleared")
                            refresh()
                            scroll.postDelayed({if(d.isShowing)refresh()},1500L)
                        }.onFailure{Platforms.note(a,"Web cache unavailable")}
                    }
                }.setNegativeButton("Cancel",null).show()
        }
        line("Each service manages its own sign-in. Sound's local profile is separate. Browser tabs use your browser's session.",14f,"#BDCDDB")
        action("Login mode by platform"){providers(a)}
        action("Refresh storage"){refresh()}
        action("Close"){d.dismiss()}
        d.window?.apply{setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL);setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))}
        d.show()
        d.window?.setLayout(minOf(dp(500),a.resources.displayMetrics.widthPixels),ViewGroup.LayoutParams.WRAP_CONTENT)
        policyButton.requestFocus()
        refresh()
    }
}
