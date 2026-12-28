package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import com.multimediabrowser.browser.BrowserActivity

internal object Places {
    private val sites = linkedMapOf(
        "YouTube Music" to "https://music.youtube.com/",
        "SoundCloud" to "https://soundcloud.com/",
        "Bandcamp" to "https://bandcamp.com/",
        "Deezer" to "https://www.deezer.com/",
        "Mixcloud" to "https://www.mixcloud.com/"
    )
    fun url(name: String?): String? = if (name == null) null else sites[name]

    fun show(host: Activity) {
        val prefs = Aurora.prefs(host)
        val enabled = prefs.getStringSet("extraSites",emptySet<String>()).orEmpty()
        val names = sites.keys.filter { it in enabled }
        AlertDialog.Builder(host).setTitle("Platform shortcuts")
            .setItems((names + "Add or remove shortcuts").toTypedArray()) { _, i ->
                if (i < names.size) host.startActivity(Intent(host, BrowserActivity::class.java).putExtra("shortcut",names[i]))
                else {
                    val available = sites.keys.toTypedArray()
                    val selected = BooleanArray(available.size) { available[it] in enabled }
                    AlertDialog.Builder(host).setTitle("Choose websites")
                        .setMultiChoiceItems(available,selected) { _, j, checked -> selected[j] = checked }
                        .setPositiveButton("Apply") { _, _ ->
                            prefs.edit().putStringSet("extraSites",available.filterIndexed { j,_ -> selected[j] }.toSet()).apply()
                            show(host)
                        }.setNegativeButton("Cancel",null).show()
                }
            }.setNegativeButton("Close",null).show()
    }
}
