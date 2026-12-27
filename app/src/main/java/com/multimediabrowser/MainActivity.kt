package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.ActivityNotFoundException
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.text.InputFilter
import android.view.View
import android.view.inputmethod.EditorInfo
import android.widget.*
import com.multimediabrowser.browser.BrowserActivity

class MainActivity : Activity() {
    private val prefs by lazy { Aurora.prefs(this) }
    private val apple get() = prefs.getBoolean("apple", false)
    private val bookmarks get() = prefs.getStringSet("library", emptySet<String>()).orEmpty().sorted()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        Aurora.style(findViewById<View>(android.R.id.content))
        fun tap(id: Int, action: () -> Unit) {
            findViewById<View>(id).setOnClickListener { action() }
        }
        tap(R.id.provider) { choose() }
        tap(R.id.launchBrowserButton) { open() }
        tap(R.id.searchPrompt) { search() }
        tap(R.id.nav_search) { search() }
        tap(R.id.nav_home) {
            findViewById<ScrollView>(R.id.homeScroll).smoothScrollTo(0, 0)
            findViewById<View>(R.id.provider).requestFocus()
        }
        tap(R.id.nav_voice) { speak() }
        tap(R.id.nav_library) { library() }
        tap(R.id.nav_more) { more() }
        tap(R.id.m_chill) { search("Late night chill") }
        tap(R.id.m_happy) { search("Feel good") }
        tap(R.id.m_focus) { search("Deep focus") }
        tap(R.id.m_mix) { search("Dance party") }
    }

    override fun onResume() {
        super.onResume()
        refresh()
    }

    private fun refresh() {
        findViewById<TextView>(R.id.provider).text = Aurora.name(apple)
        findViewById<TextView>(R.id.featureName).text = Aurora.name(apple)
        findViewById<View>(R.id.launchBrowserButton).contentDescription =
            getString(R.string.aurora_open, Aurora.name(apple))
    }

    private fun choose() = Aurora.choose(this, apple) {
        prefs.edit().putBoolean("apple", it).apply()
        refresh()
        open()
    }

    private fun open(query: String = "") {
        startActivity(Intent(this, BrowserActivity::class.java)
            .putExtra("apple", apple).putExtra("query", query))
    }

    private fun message(id: Int) = Toast.makeText(this, id, Toast.LENGTH_SHORT).show()

    private fun search(initial: String = "") {
        val box = EditText(this).apply {
            setSingleLine(true)
            hint = getString(R.string.au_hint)
            filters = arrayOf(InputFilter.LengthFilter(120))
            setText(initial)
            setSelection(text.length)
            imeOptions = EditorInfo.IME_ACTION_SEARCH
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle("Search · " + Aurora.name(apple))
            .setView(box)
            .setPositiveButton(R.string.au_find, null)
            .setNeutralButton("Save", null)
            .setNegativeButton(R.string.au_cancel, null).show()
        val submit = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
        submit.setOnClickListener {
            val q = box.text.toString().trim()
            if (q.isEmpty()) box.error = getString(R.string.au_invalid)
            else { dialog.dismiss(); open(q) }
        }
        dialog.getButton(AlertDialog.BUTTON_NEUTRAL).setOnClickListener {
            val q = box.text.toString().trim()
            val previous = bookmarks
            when {
                q.isEmpty() -> box.error = getString(R.string.au_invalid)
                q in previous -> message(R.string.au_saved_already)
                previous.size >= 40 -> message(R.string.au_saved_limit)
                else -> {
                    prefs.edit().putStringSet("library", (previous + q).toSet()).apply()
                    message(R.string.au_saved)
                }
            }
        }
        box.setOnEditorActionListener { _, code, _ ->
            if (code == EditorInfo.IME_ACTION_SEARCH) submit.performClick() else false
        }
        box.requestFocus()
    }

    private fun library() {
        val names = bookmarks
        val list = AlertDialog.Builder(this).setTitle("Library · Saved searches")
            .setNegativeButton(R.string.au_close, null)
        if (names.isEmpty()) list.setMessage("Choose Save in Search to keep a shortcut on this device.")
        else list.setItems(names.toTypedArray()) { _, i ->
            val q = names[i]
            AlertDialog.Builder(this).setTitle(q)
                .setPositiveButton("Open in " + Aurora.name(apple)) { _, _ -> open(q) }
                .setNeutralButton(R.string.au_remove) { _, _ ->
                    prefs.edit().putStringSet("library", (names - q).toSet()).apply()
                    library()
                }.setNegativeButton(R.string.au_cancel, null).show()
        }
        list.show()
    }

    private fun more() {
        AlertDialog.Builder(this).setTitle(R.string.au_settings)
            .setItems(arrayOf("Switch platform", "Clear saved searches", "About this build")) { _, item ->
                when (item) {
                    0 -> choose()
                    1 -> AlertDialog.Builder(this).setMessage(R.string.au_confirm)
                        .setNegativeButton(R.string.au_cancel, null)
                        .setPositiveButton(R.string.au_clear) { _, _ ->
                            prefs.edit().remove("library").apply()
                            message(R.string.au_cleared)
                        }.show()
                    2 -> AlertDialog.Builder(this).setMessage(R.string.au_info)
                        .setPositiveButton(R.string.au_close, null).show()
                }
            }.show()
    }

    @Suppress("DEPRECATION")
    private fun speak() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            .putExtra(RecognizerIntent.EXTRA_PROMPT, getString(R.string.au_speak))
        try {
            startActivityForResult(intent, 39)
        } catch (_: ActivityNotFoundException) {
            message(R.string.au_unsupported)
            search()
        } catch (_: SecurityException) {
            message(R.string.au_unsupported)
            search()
        }
    }

    @Deprecated("Platform Activity result callback for the system voice search")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == 39 && resultCode == RESULT_OK) {
            val q = data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
            search(q.orEmpty())
        }
    }
}
