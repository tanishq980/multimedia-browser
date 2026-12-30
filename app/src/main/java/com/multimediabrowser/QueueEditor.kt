package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.app.Dialog
import android.view.View
import android.view.Window
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView

internal class QueueEditor(
    private val host: Activity,
    initial: List<String>,
    private val provider: String,
    private val commit: (List<String>) -> Unit,
    private val search: (String) -> Unit,
    private val moods: MoodLibrary
) {
    private val draft = initial.toMutableList()
    private val history = mutableListOf<List<String>>()
    private val dialog = Dialog(host)
    private val root = host.layoutInflater.inflate(R.layout.queue_sheet, null)
    private val list = root.findViewById<ListView>(R.id.qList)

    fun show() {
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(root)
        dialog.setCanceledOnTouchOutside(false)
        Aurora.style(root)
        val tone=Studio20.accent(host)
        Studio20.glass(root,tone)
        Studio20.title(root.findViewById<TextView>(R.id.qTitle))
        root.findViewById<TextView>(R.id.qAdd).setTextColor(tone)
        Studio20.primary(root.findViewById<TextView>(R.id.qFinish),tone)
        fun bind(id: Int, action: () -> Unit) {
            root.findViewById<View>(id).setOnClickListener { action() }
        }
        bind(R.id.qCancel) { dialog.dismiss() }
        bind(R.id.qFinish) {
            if (draft.isNotEmpty()) moods.finish(draft.toList()) { dialog.dismiss() }
        }
        bind(R.id.qApply) { applyDraft() }
        bind(R.id.qAdd) { edit(null) }
        bind(R.id.qUndo) {
            if (history.isNotEmpty()) {
                draft.clear()
                draft.addAll(history.removeAt(history.lastIndex))
                commit(draft.toList())
                render()
            }
        }
        fun confirmClear() {
            AlertDialog.Builder(host).setMessage("Clear this temporary queue? You can undo before closing.")
                .setPositiveButton("Clear") { _, _ -> change(0) { draft.clear() } }
                .setNegativeButton("Cancel", null).show()
        }
        root.findViewById<TextView>(R.id.qClear).apply {
            text = "Manage"
            setTextColor(tone)
        }
        bind(R.id.qClear) {
            val clean=BrowserRules.uniqueQueue(draft)
            val removed=draft.size-clean.size
            val choices=mutableListOf("Clear queue")
            if(removed>0) choices.add("Remove repeats ($removed)")
            AlertDialog.Builder(host).setTitle("Temporary queue")
                .setItems(choices.toTypedArray()) { _, n ->
                    if(n==0) confirmClear() else change(0) { draft.clear(); draft.addAll(clean) }
                }.setNegativeButton("Back",null).show()
        }
        list.setOnItemClickListener { _, _, i, _ -> actions(i) }
        render()
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)
        dialog.show()
        val screen = host.resources.displayMetrics
        dialog.window?.setLayout(minOf((screen.widthPixels * .94f).toInt(), (520 * screen.density).toInt()),
            (screen.heightPixels * .82f).toInt())
        root.findViewById<View>(if(draft.size<30) R.id.qAdd else R.id.qList).requestFocus()
    }

    private fun applyDraft() {
        commit(draft.toList())
        dialog.dismiss()
    }

    private fun render(position: Int = 0) {
        root.findViewById<TextView>(R.id.qTitle).text = "Temporary queue  ·  ${draft.size}/30"
        root.findViewById<TextView>(R.id.queueHelp20).text=if(draft.isEmpty())
            "Add songs in listening order" else if(draft.size>=30)
            "Queue full · Manage repeats or remove an entry" else "$provider  ·  Select a search to edit or move it"
        list.adapter = ArrayAdapter<String>(host, R.layout.queue_entry,
            draft.mapIndexed { i, song -> "${i + 1}.  $song" })
        if (draft.isNotEmpty()) list.setSelection(position.coerceIn(0, draft.lastIndex))
        fun enabled(id: Int, active: Boolean) {
            root.findViewById<View>(id).apply {
                isEnabled = active
                alpha = if (active) 1f else .38f
            }
        }
        enabled(R.id.qFinish, draft.isNotEmpty())
        enabled(R.id.qAdd, draft.size < 30)
        enabled(R.id.qClear, draft.isNotEmpty())
        enabled(R.id.qUndo, history.isNotEmpty())
    }

    private fun change(position: Int, operation: () -> Unit) {
        if (history.size >= 30) history.removeAt(0)
        history.add(draft.toList())
        operation()
        commit(draft.toList())
        render(position)
    }

    private fun actions(i: Int) {
        val options = linkedMapOf<String, () -> Unit>()
        options["Search in $provider"] = { applyDraft(); search(draft[i]) }
        options["Edit"] = { edit(i) }
        fun move(to: Int) = change(to) { draft.add(to, draft.removeAt(i)) }
        if (i > 0) options["Move up"] = { move(i - 1) }
        if (i < draft.lastIndex) options["Move down"] = { move(i + 1) }
        if (i < draft.lastIndex - 1) options["Move to end"] = { move(draft.lastIndex) }
        if (i > 1) options["Move to top"] = { move(0) }
        options["Remove"] = { change(i) { draft.removeAt(i) } }
        AlertDialog.Builder(host).setTitle(draft[i])
            .setItems(options.keys.toTypedArray()) { _, which -> options.values.elementAt(which).invoke() }
            .setNegativeButton("Back", null).show()
    }

    private fun edit(index: Int?) {
        val box = EditText(host).apply {
            id = R.id.qInput
            setSingleLine(index != null)
            maxLines = if (index == null) 5 else 1
            hint = if (index == null) "One song per line or separate with |" else "Song or artist"
            if (index != null) setText(draft[index])
        }
        val popup = AlertDialog.Builder(host).setView(box)
            .setTitle(if (index == null) "Add songs in order" else "Edit search")
            .setPositiveButton(if (index == null) "Add" else "Done", null)
            .setNegativeButton("Cancel", null).show()
        popup.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val raw = box.text.toString()
            val entries = if (index == null) raw.split('\n', '|').map { it.trim() }.filter { it.isNotEmpty() }
                else listOf(raw.trim())
            when {
                entries.isEmpty() || entries.any { it.isBlank() } -> box.error = "Enter a song or artist"
                entries.any { it.length > 120 } -> box.error = "Maximum 120 characters per search"
                index == null && draft.size + entries.size > 30 -> box.error = "Only ${30 - draft.size} spaces left"
                else -> {
                    if (index == null) change(draft.size) { draft.addAll(entries) }
                    else change(index) { draft[index] = entries.first() }
                    popup.dismiss()
                }
            }
        }
        box.requestFocus()
    }
}
