package com.multimediabrowser

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import android.widget.Button
import com.multimediabrowser.browser.BrowserActivity

class MainActivity : Activity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        setContentView(R.layout.activity_main)

        val launchButton =
            findViewById<Button>(R.id.launchBrowserButton)

        launchButton.setOnClickListener {

            val intent = Intent(
                this,
                BrowserActivity::class.java
            )

            startActivity(intent)
        }
    }
}