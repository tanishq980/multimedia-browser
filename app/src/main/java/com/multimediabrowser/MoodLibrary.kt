package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.Spinner
import android.widget.Toast
import org.json.JSONArray
import org.json.JSONObject

internal class MoodLibrary(
    private val host: Activity,
    private val replaceQueue: (List<String>) -> Unit
) {
    private val prefs = Aurora.prefs(host)
    private val moods = listOf("Happy", "Chill", "Focus", "Party", "Romantic", "Sad", "Mixed")
    private val key = "localPlaylistsV1"
    private data class Saved(val name: String, val mood: String, val entries: List<String>, val localId:String="")

    private fun notice(text: String) {
        Toast.makeText(host, text, Toast.LENGTH_SHORT).show()
    }

    private fun read(): List<Saved>? = try {
        val data = JSONArray(prefs.getString(key, "[]") ?: "[]")
        List(data.length()) { i ->
            val item = data.getJSONObject(i)
            val entries = item.getJSONArray("entries")
            val mood = item.getString("mood")
            require(mood in moods && entries.length() in 1..30)
            val rows=List(entries.length()) { entries.getString(it) }
            val id=item.optString("localId","")
            if(id.isNotEmpty()) require(rows.all { it.startsWith("content://") })
            Saved(item.getString("name"),mood,rows,id)
        }
    } catch (_: Exception) {
        notice("Cannot read playlists. Saved data left unchanged.")
        null
    }

    private fun write(items: List<Saved>) {
        val data = JSONArray()
        items.forEach { item ->
            data.put(JSONObject().put("name", item.name).put("mood", item.mood)
                .put("entries", JSONArray(item.entries)).put("localId",item.localId))
        }
        prefs.edit().putString(key, data.toString()).apply()
    }

    fun finish(entries: List<String>, closeEditor: () -> Unit) {
        val form = host.layoutInflater.inflate(R.layout.mood_save, null)
        val name = form.findViewById<EditText>(R.id.moodName)
        val picker = form.findViewById<Spinner>(R.id.moodPicker)
        picker.adapter = ArrayAdapter<String>(host, android.R.layout.simple_spinner_dropdown_item, moods)
        picker.setSelection(moods.lastIndex)
        val prompt = AlertDialog.Builder(host)
            .setTitle("Save this session?")
            .setMessage("Save ${entries.size} searches on this device in order. Saving ends the session and clears the temporary queue.")
            .setView(form)
            .setPositiveButton("Save", null)
            .setNegativeButton("Cancel", null)
            .setNeutralButton("Discard") { _, _ ->
                AlertDialog.Builder(host).setMessage("End without saving? The draft and temporary queue will be cleared.")
                    .setNegativeButton("Cancel", null)
                    .setPositiveButton("Discard") { _, _ ->
                        closeEditor()
                        replaceQueue(emptyList())
                    }.show()
            }.show()
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val label = name.text.toString().trim()
            val current = read() ?: return@setOnClickListener
            val mood = moods[picker.selectedItemPosition.coerceIn(0, moods.lastIndex)]
            when {
                label.isEmpty() -> name.error = "Enter a name"
                current.size >= 50 -> name.error = "50 playlists saved. Remove one first."
                current.any { it.name.equals(label, ignoreCase = true) && it.mood == mood } ->
                    name.error = "Name already used in $mood"
                else -> {
                    write(current + Saved(label, mood, entries))
                    prompt.dismiss()
                    closeEditor()
                    replaceQueue(emptyList())
                    notice("Saved to Library · $mood")
                }
            }
        }
    }

    fun localTracks(id:String):List<android.net.Uri>? {
        if(id.isBlank())return null
        return read()?.firstOrNull { it.localId==id }?.entries?.map { android.net.Uri.parse(it) }
    }

    private fun releaseLinks(rows:List<String>) {
        for(link in rows) runCatching {
            host.contentResolver.releasePersistableUriPermission(android.net.Uri.parse(link),
                android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun saveAudio(tracks:List<android.net.Uri>, done:()->Unit) {
        if(tracks.size !in 1..30 || host.isFinishing || host.isDestroyed)return
        val form=host.layoutInflater.inflate(R.layout.mood_save,null)
        val name=form.findViewById<EditText>(R.id.moodName)
        val picker=form.findViewById<Spinner>(R.id.moodPicker)
        picker.adapter=ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,moods)
        picker.setSelection(moods.lastIndex)
        val dialog=AlertDialog.Builder(host).setTitle("Save local session?")
            .setMessage("Keep access to ${tracks.size} audio files in this order on this device. No audio is copied.")
            .setView(form).setPositiveButton("Save",null).setNegativeButton("Not now",null).show()
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val label=name.text.toString().trim()
            val mood=moods.getOrNull(picker.selectedItemPosition) ?: return@setOnClickListener
            val current=read() ?: return@setOnClickListener
            if(label.isBlank()){name.error="Enter a name";return@setOnClickListener}
            if(current.size>=50){notice("Library full. Remove one playlist first.");return@setOnClickListener}
            if(current.any { it.mood==mood && it.name.equals(label,true) }){
                name.error="Name already used in $mood";return@setOnClickListener
            }
            val added=mutableListOf<String>()
            val resolver=host.contentResolver
            val keep=current.filter { it.localId.isNotEmpty() }.flatMap { it.entries }.toSet()
            try {
                val before=resolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri }.toSet()
                val needed=tracks.distinct().filterNot { it in before }
                if(before.size+needed.size>100){
                    notice("Too many saved file links. Remove a local playlist first.");return@setOnClickListener
                }
                for(uri in needed){
                    resolver.takePersistableUriPermission(uri,android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    if(uri.toString() !in keep) added.add(uri.toString())
                }
                val after=resolver.persistedUriPermissions.filter { it.isReadPermission }.map { it.uri }.toSet()
                require(tracks.all { it in after })
                write(current+Saved(label,mood,tracks.map { it.toString() },java.util.UUID.randomUUID().toString()))
            } catch(_:Exception) {
                releaseLinks(added)
                notice("Cannot keep access. Select files from device storage and retry.")
                return@setOnClickListener
            }
            dialog.dismiss()
            done()
            notice("Saved to Library · $mood")
        }
    }

    fun browse(savedSearches: () -> Unit) {
        val items = read()
        if (items == null) { savedSearches(); return }
        val categories = moods.filter { mood -> items.any { it.mood == mood } }
        val labels = listOf("Saved searches") + categories.map { mood ->
            "$mood  ·  ${items.count { it.mood == mood }}"
        }
        val density=host.resources.displayMetrics.density
        val pad=(20*density).toInt()
        val heading=android.widget.LinearLayout(host).apply {
            orientation=android.widget.LinearLayout.VERTICAL
            setPadding(pad,pad,pad,pad/2)
            addView(android.widget.TextView(host).apply {
                text="Library"
                textSize=28f
                Studio20.title(this)
            })
            addView(android.widget.TextView(host).apply {
                text=if(items.isEmpty()) "Choose Finish session in Queue to save a playlist."
                    else "${items.size} saved  ·  ${categories.size} moods"
                textSize=14f
                setTextColor(Studio20.accent(host))
            })
        }
        val librarySheet=AlertDialog.Builder(host).setCustomTitle(heading)
            .setAdapter(SoundRows(host,labels)) { _, i ->
                if (i == 0) savedSearches()
                else {
                    val mood = categories[i - 1]
                    val group = items.filter { it.mood == mood }.reversed()
                    val rows = group.map { "${it.name}  ·  ${it.entries.size}" + if(it.localId.isEmpty()) " searches" else " local" }
                    AlertDialog.Builder(host).setTitle(mood)
                        .setAdapter(SoundRows(host,rows)) { _, j -> inspect(group[j]) }
                        .setNegativeButton("Back") { _, _ -> browse(savedSearches) }.show()
                }
            }.setNegativeButton("Close", null).show()
        librarySheet.window?.setGravity(android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
        librarySheet.window?.setBackgroundDrawable(android.graphics.drawable.ColorDrawable(0xFF0C191B.toInt()))
        librarySheet.getButton(AlertDialog.BUTTON_NEGATIVE).setTextColor(Studio20.accent(host))
    }

    private fun editPlaylist(item: Saved) {
        val form=host.layoutInflater.inflate(R.layout.mood_save,null)
        val name=form.findViewById<EditText>(R.id.moodName)
        val picker=form.findViewById<Spinner>(R.id.moodPicker)
        picker.adapter=ArrayAdapter<String>(host,android.R.layout.simple_spinner_dropdown_item,moods)
        picker.setSelection(moods.indexOf(item.mood))
        name.setText(item.name)
        val prompt=AlertDialog.Builder(host).setTitle("Edit playlist").setView(form)
            .setPositiveButton("Save",null).setNegativeButton("Cancel",null).show()
        prompt.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val label=name.text.toString().trim()
            val mood=moods.getOrNull(picker.selectedItemPosition) ?: return@setOnClickListener
            val current=read()?.toMutableList() ?: return@setOnClickListener
            val index=current.indexOf(item)
            when {
                index<0 -> notice("Playlist changed. Reopen Library.")
                label.isBlank() -> name.error="Enter a name"
                current.indices.any { it!=index && current[it].mood==mood && current[it].name.equals(label,true) } ->
                    name.error="Name already used in $mood"
                else -> {
                    current[index]=item.copy(name=label,mood=mood)
                    write(current)
                    prompt.dismiss()
                    notice("Saved to Library · $mood")
                }
            }
        }
    }

    private fun inspect(item: Saved) {
        if(item.localId.isNotEmpty()){
            AlertDialog.Builder(host).setTitle(item.name)
                .setMessage("${item.mood} · ${item.entries.size} local tracks")
                .setPositiveButton("Play"){_,_->
                    host.startActivity(android.content.Intent(host,LocalMusicActivity::class.java)
                        .putExtra("localSet26",item.localId))
                }
                .setNeutralButton("Manage"){_,_->
                    AlertDialog.Builder(host).setTitle(item.name)
                        .setItems(arrayOf("Edit name or mood","Delete playlist")){_,i->
                            if(i==0)editPlaylist(item) else confirmDelete(item)
                        }.setNegativeButton("Back"){_,_->inspect(item)}.show()
                }.setNegativeButton("Close",null).show()
            return
        }
        val lines = item.entries.mapIndexed { i, q -> "${i + 1}. $q" }
        AlertDialog.Builder(host).setTitle(item.name)
            .setMessage(lines.joinToString("\n"))
            .setPositiveButton("Load queue") { _, _ ->
                AlertDialog.Builder(host).setMessage("Replace the temporary queue with a copy of this playlist?")
                    .setPositiveButton("Load") { _, _ -> replaceQueue(item.entries) }
                    .setNegativeButton("Cancel", null).show()
            }
            .setNeutralButton("Manage") { _, _ ->
                AlertDialog.Builder(host).setTitle(item.name)
                    .setItems(arrayOf("Edit name or mood","Delete playlist")) { _, i ->
                        if(i==0) editPlaylist(item) else confirmDelete(item)
                    }.setNegativeButton("Back") { _, _ -> inspect(item) }.show()
            }.setNegativeButton("Close", null).show()
    }
    private fun confirmDelete(item: Saved) {
                AlertDialog.Builder(host).setMessage("Delete ${item.name} from ${item.mood}?")
                    .setPositiveButton("Delete") { _, _ ->
                        val current=read() ?: return@setPositiveButton
                        if(item !in current)return@setPositiveButton
                        val remaining=current-item
                        write(remaining)
                        if(item.localId.isNotEmpty()) {
                            val shared=remaining.filter { it.localId.isNotEmpty() }.flatMap { it.entries }
                            releaseLinks(BrowserRules.unusedAudio(item.entries,shared))
                        }
                        notice("Playlist deleted")
                    }.setNegativeButton("Cancel", null).show()
    }
}
