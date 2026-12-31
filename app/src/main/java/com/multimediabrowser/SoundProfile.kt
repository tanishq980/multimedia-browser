package com.multimediabrowser

import android.app.*
import android.content.Context
import android.os.Build
import android.util.Base64
import android.view.*
import android.widget.*
import java.security.MessageDigest
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Single device profile. Never used to authenticate to a web service. */
internal class SoundProfile(private val host: Activity) {
    private val prefs = host.getSharedPreferences("sound_local_v1",Context.MODE_PRIVATE)
    private var panel: Dialog? = null
    private val exists get() = prefs.contains("verifier")
    val blocked get() = exists && !prefs.getBoolean("remember",false)
    private fun refreshAvatar() {
        val button=host.findViewById<View>(R.id.profileShortcut) ?: return
        val initial=button.findViewById<TextView>(R.id.profileInitial)
        val guest=button.findViewById<View>(R.id.profileGuest)
        val signedIn=exists && !blocked
        val letter=if(signedIn) prefs.getString("email","").orEmpty()
            .substringBefore('@').firstOrNull { it.isLetterOrDigit() }?.uppercaseChar() else null
        initial.text=letter?.toString().orEmpty()
        initial.visibility=if(letter==null) View.GONE else View.VISIBLE
        guest.visibility=if(letter==null) View.VISIBLE else View.GONE
        button.contentDescription=if(signedIn) "My Sound profile" else "Open Sound profile"
    }
    fun welcome() {
        refreshAvatar()
        if (blocked || (!exists && !prefs.getBoolean("guest",false))) show()
    }
    fun account() {
        if (blocked || !exists) { show(); return }
        AlertDialog.Builder(host).setTitle("On this device")
            .setMessage(prefs.getString("email","").orEmpty()+"\n\nLocking this profile keeps music sites signed in. Sign out of each provider separately on a shared device.")
            .setPositiveButton("Lock profile") { _,_ ->
                ScreenLink.disconnect()
                prefs.edit().putBoolean("remember",false).apply()
                show()
            }.setNegativeButton("Close",null).show()
    }
    fun destroy() { panel?.dismiss(); panel=null }
    fun recovered() { if (blocked) show(true) }
    @Suppress("DEPRECATION")
    private fun show(reset: Boolean=false) {
        destroy()
        refreshAvatar()
        val newUser = !exists
        val creating = reset || newUser
        val dialog = Dialog(host,android.R.style.Theme_Material_NoActionBar)
        panel=dialog
        dialog.setContentView(R.layout.sg_login)
        dialog.setCancelable(false)
        dialog.window?.apply {
            addFlags(WindowManager.LayoutParams.FLAG_SECURE)
            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }
        fun label(id:Int)=requireNotNull(dialog.findViewById<TextView>(id))
        val email=requireNotNull(dialog.findViewById<EditText>(R.id.sgEmail))
        val password=requireNotNull(dialog.findViewById<EditText>(R.id.sgPass))
        val status=label(R.id.sgStatus)
        val submit=label(R.id.sgSubmit)
        val guest=label(R.id.sgGuest)
        val forgot=label(R.id.sgReset)
        val tone=Studio20.accent(host)
        Liquid29.backdrop(requireNotNull(dialog.findViewById<View>(android.R.id.content)).let {
            requireNotNull((it as ViewGroup).getChildAt(0))
        },tone,true)
        Liquid29.surface(email,tone)
        Liquid29.surface(password,tone)
        Studio20.primary(submit,tone)
        Studio20.title(label(R.id.sgHeading))
        val action=when { reset -> "Reset password"; newUser -> "Create profile"; else -> "Sign in" }
        submit.text=action
        if (creating) label(R.id.sgHeading).text=if(reset) "New password" else "Your music space"
        if (reset) { email.setText(prefs.getString("email","")); email.isEnabled=false }
        status.text=if(creating) "This device only. Use a new password, 10+ characters." else "Use your local profile, not a music service account."
        guest.visibility=if(newUser) View.VISIBLE else View.GONE
        guest.setOnClickListener { prefs.edit().putBoolean("guest",true).apply(); destroy() }
        forgot.visibility=if(newUser) View.GONE else View.VISIBLE
        if(reset) forgot.text="Cancel"
        forgot.setOnClickListener {
            if(reset) show() else {
                val km=host.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
                val intent=km.createConfirmDeviceCredentialIntent("Reset local password","Confirm the screen lock on this device")
                if(intent==null) status.text="No device credential available for recovery."
                else try { host.startActivityForResult(intent,5505) } catch (_:Exception) { status.text="Device verification unavailable." }
            }
        }
        if(Build.VERSION.SDK_INT<26) {
            submit.isEnabled=false
            status.text="Local profiles require Android 8 or later. Guest mode is available."
        }
        submit.setOnClickListener {
            val address=email.text.toString().trim().lowercase(java.util.Locale.ROOT)
            if(!android.util.Patterns.EMAIL_ADDRESS.matcher(address).matches()) {
                email.error="Enter an email address"; return@setOnClickListener
            }
            if(password.length()<10) { password.error="Use at least 10 characters"; return@setOnClickListener }
            val input = password.text ?: return@setOnClickListener
            val chars=CharArray(input.length) { input[it] }
            input.clear()
            val controls=listOf(submit,guest,forgot,password,email)
            controls.forEach { it.isEnabled=false }
            status.text="Checking…"
            kotlin.concurrent.thread {
                val result=runCatching {
                    val salt=if(creating) ByteArray(16).also { SecureRandom().nextBytes(it) }
                        else Base64.decode(prefs.getString("salt","").orEmpty(),Base64.NO_WRAP)
                    val spec=PBEKeySpec(chars,salt,600000,256)
                    val hash=try { SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded }
                        finally { spec.clearPassword() }
                    val ok=creating || (MessageDigest.isEqual(hash,Base64.decode(prefs.getString("verifier","").orEmpty(),Base64.NO_WRAP))
                        && address==prefs.getString("email",""))
                    if(ok) Pair(Base64.encodeToString(salt,Base64.NO_WRAP),Base64.encodeToString(hash,Base64.NO_WRAP)) else null
                }
                chars.fill(0.toChar())
                host.runOnUiThread {
                    if(host.isDestroyed || host.isFinishing || panel!==dialog) return@runOnUiThread
                    val credentials=result.getOrNull()
                    if(credentials!=null) {
                        prefs.edit().putString("email",address).putString("salt",credentials.first)
                            .putString("verifier",credentials.second).putBoolean("remember",true).remove("guest").apply()
                        refreshAvatar()
                        destroy()
                    } else {
                        controls.forEach { it.isEnabled=true }
                        email.isEnabled=!reset
                        status.text=if(result.isFailure) "Profile unavailable on this device." else "Check your email and password."
                    }
                }
            }
        }
        dialog.setOnKeyListener { _,key,event ->
            if(key!=KeyEvent.KEYCODE_BACK) false else {
                if(event.action==KeyEvent.ACTION_UP) { if(reset) show() else host.finish() }
                true
            }
        }
        dialog.show()
        dialog.window?.setLayout(-1,-1)
    }
}
