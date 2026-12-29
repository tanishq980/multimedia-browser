package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.net.Uri
import android.widget.EditText
import android.widget.Toast
import androidx.browser.customtabs.CustomTabsClient
import androidx.browser.customtabs.CustomTabsIntent

internal object Platforms {
    private val sites = linkedMapOf(
        "Spotify" to "https://open.spotify.com/",
        "Apple Music" to "https://music.apple.com/",
        "YouTube Music" to "https://music.youtube.com/",
        "SoundCloud" to "https://soundcloud.com/",
        "Bandcamp" to "https://bandcamp.com/",
        "Deezer" to "https://www.deezer.com/",
        "Mixcloud" to "https://www.mixcloud.com/",
        "YouTube" to "https://www.youtube.com/",
        "JioSaavn" to "https://www.jiosaavn.com/"
    )
    private val domain = Regex("""(?:[a-z0-9](?:[a-z0-9-]{0,61}[a-z0-9])?\.)+[a-z]{2,63}""")
    fun searchable(a:Activity)=sites.keys.filterNot { it in hidden(a) }
    private fun custom(a: Activity) = Aurora.prefs(a).getStringSet("hubDomains",emptySet<String>())
        .orEmpty().filter { it.length <= 120 && domain.matches(it) }.sorted()
    private fun names(a: Activity) = sites.keys.toList() + custom(a)
    private fun hidden(a: Activity) = Aurora.prefs(a).getStringSet("hubHidden",emptySet<String>()).orEmpty()
    fun selected(a: Activity): String {
        val prefs = Aurora.prefs(a)
        val saved = prefs.getString("hubSelected",null)
        return saved?.takeIf { it in names(a) && it !in hidden(a) } ?: Aurora.name(prefs.getBoolean("apple",false))
    }
    private fun recent(a: Activity): List<String> {
        val prefs=Aurora.prefs(a)
        if (!prefs.getBoolean("recentsOn3",true)) return emptyList()
        val listed=prefs.getString("recents3","").orEmpty().split('|')
        return BrowserRules.recent("",listed,names(a).filterNot { it in hidden(a) })
    }
    fun record(a: Activity,name: String) {
        val prefs=Aurora.prefs(a)
        if (!prefs.getBoolean("recentsOn3",true)) return
        val ordered=BrowserRules.recent(name,recent(a),names(a).filterNot { it in hidden(a) })
        prefs.edit().putString("recents3",ordered.joinToString("|")).apply()
    }
    fun previous(a:Activity):String? = Aurora.prefs(a).getString("lastPlatform56",null)
        ?.takeIf { it in names(a) && it !in hidden(a) && it != selected(a) }
    fun remember(a: Activity, name: String) {
        if (name !in names(a)) return
        val edit = Aurora.prefs(a).edit().putString("hubSelected",name)
        val previous = selected(a)
        if (Aurora.prefs(a).getBoolean("recentsOn3",true) && name != previous && previous !in hidden(a)) edit.putString("lastPlatform56",previous)
        if (name == "Spotify" || name == "Apple Music") edit.putBoolean("apple",name == "Apple Music")
        edit.apply()
    }
    fun detect(host: String) = sites.entries.firstOrNull { Uri.parse(it.value).host == host }?.key
    fun command(a: Activity, cmd: String) = names(a).firstOrNull {
        val n = it.lowercase(java.util.Locale.ROOT)
        it !in hidden(a) && cmd in listOf("open $n","$n kholo","$n खोलो")
    }
    fun url(name: String, query: String = ""): String {
        val base = sites[name] ?: if (domain.matches(name)) "https://$name/" else return "about:blank"
        val q = Uri.encode(query.trim())
        if (q.isEmpty()) return base
        return when (name) {
            "Spotify", "Apple Music" -> Aurora.url(name == "Apple Music",query)
            "YouTube Music" -> base+"search?q="+q
            "YouTube" -> base+"results?search_query="+q
            "SoundCloud", "Bandcamp" -> base+"search?q="+q
            "Mixcloud" -> base+"search/?q="+q
            "JioSaavn", "Deezer" -> base+"search/"+q
            else -> base
        }
    }

    fun browserMode(a: Activity, name: String) = name !in sites || Aurora.prefs(a).getBoolean("tab_$name",false)

    fun tab(a: Activity, name: String, query: String = ""): Boolean {
        if (name !in names(a)) return false
        return try {
            val pkg = CustomTabsClient.getPackageName(a, null)
            if (pkg == null) {
                note(a,"No compatible browser found. Try the built-in player for listed services.")
                false
            } else {
                val tab = CustomTabsIntent.Builder().setShowTitle(true).build()
                tab.intent.setPackage(pkg)
                tab.launchUrl(a,Uri.parse(url(name,query)))
                record(a,name)
                true
            }
        } catch (_: Exception) { note(a,"Could not open the browser tab"); false }
    }
    fun launchTabIfNeeded(a: Activity, name: String, query: String): Boolean {
        if (!browserMode(a,name)) return false
        if (name !in sites && query.isNotBlank()) note(a,"Use the website search for custom domains")
        tab(a,name,query)
        return true
    }
    fun note(a: Activity, text: String) = Toast.makeText(a,text,Toast.LENGTH_LONG).show()

    fun picker(a: Activity, update: () -> Unit, open: (String) -> Unit) {
        val recent=recent(a)
        val options = (recent + names(a).filterNot { it in hidden(a) }).distinct()
        val labels = options.map {
            it + (if (it in recent && it!=selected(a)) "  ·  Recent" else "") +
                (if (browserMode(a,it)) "  ·  Browser" else "")
        }
        AlertDialog.Builder(a).setTitle("Choose platform")
            .setAdapter(SoundRows(a,labels,options.indexOf(selected(a)))) { dialog,i ->
                dialog.dismiss()
                open(options[i])
            }.setNeutralButton("Manage") { _,_ -> manage(a,update,open) }
            .setPositiveButton("Login mode") { _,_ -> mode(a,selected(a),update,open) }
            .setNegativeButton("Close",null).show()
    }
    fun mode(a: Activity, name: String, update: () -> Unit, open: (String) -> Unit) {
        if (name !in sites) { note(a,"Custom websites always use a browser tab"); return }
        AlertDialog.Builder(a).setTitle("$name · Login mode")
            .setMessage("Built-in uses sound. cookies. Browser tab uses your browser session and may support more sign-in options. Use Back to return. The app cannot control playback in a browser tab.")
            .setPositiveButton("Browser tab") { _,_ ->
                if (tab(a,name)) {
                    remember(a,name)
                    Aurora.prefs(a).edit().putBoolean("tab_$name",true).apply()
                    update()
                }
            }.setNeutralButton("Built-in") { _,_ ->
                Aurora.prefs(a).edit().putBoolean("tab_$name",false).apply()
                open(name)
            }.setNegativeButton("Cancel",null).show()
    }
    fun manage(a: Activity, update: () -> Unit, open: (String) -> Unit) {
        val list = names(a).drop(2)
        val state = BooleanArray(list.size) { list[it] !in hidden(a) }
        AlertDialog.Builder(a).setTitle("Show in switcher")
            .setMultiChoiceItems(list.toTypedArray(),state) { _,i,checked -> state[i]=checked }
            .setPositiveButton("Apply") { _,_ ->
                val disabled = list.filterIndexed { i,_ -> !state[i] }.toSet()
                val active = selected(a)
                Aurora.prefs(a).edit().putStringSet("hubHidden",disabled).apply()
                if (active in disabled) remember(a,"Spotify")
                update()
                picker(a,update,open)
            }.setNeutralButton("Add site") { _,_ -> add(a,update,open) }
            .setNegativeButton("Cancel",null).show()
    }
    private fun add(a: Activity, update: () -> Unit, open: (String) -> Unit) {
        val box = EditText(a).apply { setSingleLine(true); hint = "example.com" }
        val dialog = AlertDialog.Builder(a).setTitle("Add website")
            .setMessage("Enter a trusted domain only. Opens in a browser tab via HTTPS.")
            .setView(box).setPositiveButton("Add",null).setNegativeButton("Cancel",null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = box.text.toString().trim().lowercase(java.util.Locale.ROOT).removePrefix("https://").trimEnd('/')
            val old = custom(a)
            when {
                name.length > 120 || !domain.matches(name) -> box.error = "Enter a domain without a path, port or login"
                detect(name) != null -> box.error = "Already listed. Enable it in Manage."
                old.size >= 25 && name !in old -> box.error = "Limit of 25 custom domains reached"
                else -> {
                    Aurora.prefs(a).edit().putStringSet("hubDomains",(old + name).toSet())
                        .putStringSet("hubHidden",hidden(a)-name).apply()
                    dialog.dismiss()
                    update()
                    picker(a,update,open)
                }
            }
        }
    }
}
