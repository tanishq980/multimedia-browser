package com.multimediabrowser

import android.app.AlertDialog
import android.os.SystemClock
import android.widget.Toast

internal class ListeningRoom(private val host: LocalMusicActivity) {
    data class Frame(val track: Int, val duration: Int, val position: Int, val playing: Boolean) {
        fun wire() = "$track,$duration,$position," + if (playing) "1" else "0"
    }
    private val guests = mutableSetOf<LinkSession>()
    private val labels=mutableMapOf<LinkSession,String>()
    private var guestNumber=0
    private var upstream: LinkSession? = null
    private var pending: LinkSession? = null
    private var lastSent = 0L
    val following get() = upstream != null
    private fun note(text: String) = Toast.makeText(host,text,Toast.LENGTH_LONG).show()
    private fun update() {
        host.roomStatus(when {
            following -> "Guest"
            guests.isNotEmpty() -> "${guests.size}/4"
            else -> "Room"
        },following)
    }
    fun menu() {
        val options = linkedMapOf<String, () -> Unit>()
        if (!following && guests.size < 4) options["Invite one friend by QR"] = { connect(true) }
        if (!following && guests.isEmpty()) options["Join as guest"] = { connect(false) }
        if(guests.isNotEmpty()){
            options["Guests · "+guests.size+" of 4"]={members()}
            options["Sync everyone now"]={publish(true)}
            options["End room"]={close()}
        }
        if (following) options["Leave room"] = { close() }
        options["Sleep timer · " + SleepTimer.label()] = { SleepTimer.choose(host) }
        val density=host.resources.displayMetrics.density
        fun dp(n:Int)=(n*density).toInt()
        val box=android.widget.LinearLayout(host).apply {
            orientation=android.widget.LinearLayout.VERTICAL
            setPadding(dp(16),0,dp(16),0)
        }
        val dialog=AlertDialog.Builder(host).setTitle(if(following) "Following host" else "Sync Room  ·  ${guests.size}/4")
            .setView(android.widget.ScrollView(host).apply { addView(box) })
            .setNegativeButton("Close",null).create()
        box.addView(NightSky(host,null).apply { night=true },-1,dp(116))
        box.addView(android.widget.TextView(host).apply {
            text=if(following) "Playback follows the host" else "Same Wi-Fi  ·  Same local tracks in order"
            gravity=android.view.Gravity.CENTER
            setTextColor(0xffb4e9f4.toInt())
        },-1,dp(46))
        for ((title,action) in options) {
            box.addView(android.widget.TextView(host).apply {
                text=title
                isFocusable=true
                gravity=android.view.Gravity.CENTER
                setBackgroundResource(R.drawable.sg_chip)
                setTextColor(android.graphics.Color.WHITE)
                setOnClickListener { dialog.dismiss(); action() }
            },-1,dp(52))
        }
        dialog.show()
    }

    private fun members(){
        val people=guests.toList()
        if(people.isEmpty())return
        AlertDialog.Builder(host).setTitle("Connected guests")
            .setItems(people.map{labels[it]?:"Guest"}.toTypedArray()){_,i->
                val person=people[i]
                if(person in guests){
                    val edit=android.widget.EditText(host).apply{
                        setSingleLine(true)
                        filters=arrayOf(android.text.InputFilter.LengthFilter(24))
                        setText(labels[person].orEmpty())
                        selectAll()
                    }
                    AlertDialog.Builder(host).setTitle("Nickname · this room only").setView(edit)
                        .setPositiveButton("Rename"){_,_->
                            val name=edit.text.toString().trim()
                            if(person in guests && name.isNotBlank())labels[person]=name
                        }
                        .setNeutralButton("Remove"){_,_->
                            if(person in guests)AlertDialog.Builder(host).setTitle("Disconnect this guest?")
                                .setPositiveButton("Disconnect"){_,_->if(person in guests)person.disconnect()}
                                .setNegativeButton("Cancel",null).show()
                        }.setNegativeButton("Back",null).show()
                }
            }.setNegativeButton("Close",null).show()
    }
    private fun connect(inviting: Boolean) {
        if (host.snapshot() == null) { note("Open the same local tracks in the same order first"); return }
        if (pending != null) return
        val link = LinkSession(object: LinkSession.RoomCallbacks {
            override fun changed(link: LinkSession, online: Boolean) {
                if (pending === link) pending = null
                if (online) {
                    if (host.isDestroyed || host.isFinishing) { link.disconnect(); return }
                    if (inviting) {
                        if(guests.size>=4 || following){link.disconnect();return}
                        guests.add(link)
                        labels[link]="Guest "+(++guestNumber)
                        publish(true)
                    } else upstream = link
                } else {
                    labels.remove(link)
                    guests.remove(link)
                    if (upstream === link) { upstream = null; host.stopFollowing() }
                }
                if (!host.isDestroyed) update()
            }
            override fun state(frame: String) {
                if (!following) return
                val parts = frame.split(',')
                val values = parts.mapNotNull { it.toIntOrNull() }
                if (parts.size != 4 || values.size != 4 || values[0] !in 0..29 ||
                    values[1] <= 0 || values[2] !in 0..values[1] || values[3] !in 0..1) {
                    close()
                    return
                }
                host.follow(Frame(values[0],values[1],values[2],values[3] == 1))
            }
        })
        pending = link
        if (inviting) link.invite(host) else link.listen(host)
    }

    fun publish(force: Boolean = false) {
        if (guests.isEmpty()) return
        val now = SystemClock.elapsedRealtime()
        if (!force && now-lastSent < 2000) return
        val msg = host.snapshot()?.wire() ?: return
        lastSent = now
        guests.forEach { it.publish(msg) }
    }

    fun close() {
        val list = guests.toList() + listOfNotNull(upstream,pending)
        pending = null
        list.forEach { it.disconnect() }
        labels.clear()
        guestNumber=0
        guests.clear()
        upstream = null
        if (!host.isDestroyed) update()
    }
}
