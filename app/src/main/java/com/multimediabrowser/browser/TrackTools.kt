package com.multimediabrowser.browser

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.view.*
import android.webkit.WebView
import android.widget.*
import com.multimediabrowser.Aurora
import com.multimediabrowser.Platforms
import com.multimediabrowser.R
import org.json.JSONObject

internal class TrackTools(
    private val host:Activity, private val web:WebView, private val service:String,
    private val queue:MutableList<String>, private val publish:()->Unit,
    private val openQueue:()->Unit, private val search:(String,String)->Unit
){
    private val mint=Color.parseColor("#A3F1E2")
    private val cream=Color.parseColor("#FFE5B6")
    private fun dp(n:Int)=(host.resources.displayMetrics.density*n+.5f).toInt()
    private fun layout()=LinearLayout(host).apply{orientation=LinearLayout.VERTICAL}
    private fun label(s:String,size:Float,color:Int)=TextView(host).apply{
        text=s;textSize=size;setTextColor(color);setPadding(0,dp(5),0,dp(5))
    }
    fun show(saved:String?){
        val dialog=Dialog(host)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        val body=layout().apply{
            setPadding(dp(18),dp(14),dp(18),dp(16))
            setBackgroundResource(R.drawable.sg_panel)
        }
        val scroll=ScrollView(host).apply{addView(body)}
        dialog.setContentView(scroll)
        val info=label("Add a search without leaving the player",14f,mint)
        val box=EditText(host).apply{
            id=R.id.term12
            hint="Song or artist"
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#AEC2CC"))
            setSingleLine(true)
            setBackgroundResource(R.drawable.sg_field)
            setPadding(dp(14),0,dp(14),0)
            setText(saved.orEmpty())
        }
        fun row()=layout().apply{
            orientation=LinearLayout.HORIZONTAL
            body.addView(this)
        }
        fun button(parent:LinearLayout,caption:String,idValue:Int,click:()->Unit):Button{
            val btn=Button(host).apply{
                id=idValue;text=caption;textSize=15f;isAllCaps=false;isFocusable=true
                setTextColor(cream)
                setBackgroundResource(R.drawable.track_button12)
                setPadding(dp(6),0,dp(6),0)
                setOnClickListener{click()}
            }
            parent.addView(btn,LinearLayout.LayoutParams(0,dp(52),1f).apply{setMargins(dp(3),dp(4),dp(3),dp(4))})
            return btn
        }
        val header=row()
        header.addView(label("Track tools",23f,cream),LinearLayout.LayoutParams(0,dp(52),2f))
        val close=button(header,"Close",R.id.closeTrack12){dialog.dismiss()}
        body.addView(info)
        body.addView(box,LinearLayout.LayoutParams(-1,dp(56)))
        fun term()=TrackRules.clean(box.text.toString())
        val edit=row()
        val count=label("Temporary queue · "+queue.size+"/30",14f,mint)
        button(edit,"+ Queue",R.id.addTrack12){
            val q=term()
            val error=TrackRules.problem(queue,q,30)
            if(error.isNotEmpty())info.text=error
            else{
                queue.add(q)
                publish()
                info.text="Added to temporary queue"
                count.text="Temporary queue · "+queue.size+"/30"
            }
        }
        button(edit,"Save search",R.id.saveTrack12){
            val prefs=Aurora.prefs(host)
            val old=prefs.getStringSet("library",emptySet<String>()).orEmpty()
            val q=term()
            val error=TrackRules.problem(old,q,40)
            if(error.isNotEmpty())info.text=error
            else{
                prefs.edit().putStringSet("library",old+q).apply()
                info.text="Saved in Library · Saved searches"
            }
        }
        body.addView(count)
        val actions=row()
        button(actions,"View queue",R.id.viewQueue12){dialog.dismiss();openQueue()}
        button(actions,"Search on…",R.id.findTrack12){
            val q=term()
            val targets=Platforms.searchable(host)
            if(q.isEmpty())info.text="Enter a song or artist (up to 120 characters)"
            else if(targets.isEmpty())info.text="Enable a music platform first"
            else{
                val names=targets.map{it+if(it==service)" · current" else ""}
                AlertDialog.Builder(host).setTitle("Search · $q")
                    .setItems(names.toTypedArray()){_,i->dialog.dismiss();search(targets[i],q)}
                    .setNegativeButton("Cancel",null).show()
            }
        }
        body.addView(label("Searching may interrupt playback. Saving keeps this page open.",13f,Color.LTGRAY))
        dialog.window?.apply{
            setGravity(Gravity.BOTTOM or Gravity.CENTER_HORIZONTAL)
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN)
        }
        close.requestFocus()
        dialog.show()
        dialog.window?.setLayout(minOf(dp(500),host.resources.displayMetrics.widthPixels),ViewGroup.LayoutParams.WRAP_CONTENT)
        if(saved!=null)return
        val page=web.url?:return
        val uri=Uri.parse(page)
        if(uri.scheme!="https" || uri.port !in listOf(-1,443) || Platforms.detect(uri.host.orEmpty())!=service)return
        val origin=JSONObject.quote("https://"+uri.host)
        web.evaluateJavascript("""(function(){
            if(location.origin!==$origin)return null;
            const m=navigator.mediaSession && navigator.mediaSession.metadata;
            return m && m.title ? {title:String(m.title).slice(0,121),artist:String(m.artist||'').slice(0,121)} : null;
        })()"""){raw->
            if(dialog.isShowing && page==web.url && !box.hasFocus() && box.text.isEmpty()){
                val meta=runCatching{JSONObject(raw.orEmpty())}.getOrNull()
                val name=TrackRules.suggestion(meta?.optString("title"),meta?.optString("artist"))
                if(name.isNotEmpty()){
                    box.setText(name)
                    info.text="From $service · edit before adding"
                }
            }
        }
    }
}
