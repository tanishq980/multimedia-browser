package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.content.Context
import android.graphics.Typeface
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.TextView

object Aurora {
    private var body: Typeface? = null
    private var title: Typeface? = null

    fun style(v: View) {
        if (body == null) body = Typeface.createFromAsset(v.context.assets, "aurora/manrope.ttf")
        if (title == null) title = Typeface.createFromAsset(v.context.assets, "aurora/playfair.ttf")
        if (v is TextView) v.typeface =
            if (v.id == R.id.wordmark || v.id == R.id.featureName) title else body
        if (v is ViewGroup) for (i in 0 until v.childCount) style(v.getChildAt(i))
    }

    fun name(apple: Boolean) = if (apple) "Apple Music" else "Spotify"

    fun url(apple: Boolean, query: String): String {
        val q = Uri.encode(query.trim())
        return if (apple) {
            if (q.isEmpty()) "https://music.apple.com/" else "https://music.apple.com/in/search?term=$q"
        } else {
            if (q.isEmpty()) "https://open.spotify.com/" else "https://open.spotify.com/search/$q"
        }
    }

    fun prefs(context: Context) = context.getSharedPreferences("aurora_ui", Context.MODE_PRIVATE)

    fun choose(activity: Activity, current: Boolean, select: (Boolean) -> Unit) {
        AlertDialog.Builder(activity)
            .setTitle(R.string.au_providers)
            .setSingleChoiceItems(arrayOf(name(false), name(true)), if (current) 1 else 0) { d, i ->
                d.dismiss()
                select(i == 1)
            }.setNegativeButton(R.string.au_cancel, null).show()
    }
}
