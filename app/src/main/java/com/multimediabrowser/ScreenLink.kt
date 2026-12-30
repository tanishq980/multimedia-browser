package com.multimediabrowser

import android.app.Activity
import android.app.AlertDialog
import android.graphics.Bitmap
import android.os.Handler
import android.os.Looper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.widget.*
import com.google.zxing.BarcodeFormat
import com.google.zxing.qrcode.QRCodeWriter
import java.io.*
import java.lang.ref.WeakReference
import java.net.*
import java.security.*
import java.security.cert.CertificateException
import java.security.cert.X509Certificate
import java.util.concurrent.Executors
import javax.net.ssl.*
import kotlin.concurrent.thread

internal object ScreenLink : LinkSession()

internal open class LinkSession(private val room: RoomCallbacks? = null) {
    interface RoomCallbacks {
        fun changed(link: LinkSession, online: Boolean)
        fun state(frame: String)
    }
    fun invite(host: Activity) { resume(host); hostScreen(host) }
    private var abandoned = false
    fun listen(host: Activity) { resume(host); scan(host) }
    private fun cancelPending() { if (room != null && current == null) room.changed(this,false) }
    fun publish(frame: String) {
        val s = current ?: return
        if (room != null && s.ready && s.tv) write(s, "STATE", frame)
    }
    private val prefix get() = if (room == null) "AURORA1" else "AURORA-ROOM1"

    interface Target {
        fun linkChanged()
        fun receive(action: String, query: String)
    }

    private val main = Handler(Looper.getMainLooper())
    private val writer by lazy { Executors.newSingleThreadExecutor() }
    private var target: WeakReference<Activity>? = null
    private class Session(val tv: Boolean) {
        @Volatile var server: ServerSocket? = null
        @Volatile var socket: SSLSocket? = null
        @Volatile var ready = false
        var prompt: AlertDialog? = null
    }
    @Volatile private var current: Session? = null
    val sending get() = current?.let { it.ready && !it.tv } == true
    fun label() = current?.let { if (!it.ready) "Pairing" else if (it.tv) "Phone linked" else "TV linked" } ?: "Connect TV"

    fun resume(host: Activity) {
        target = WeakReference(host)
        (host as? Target)?.linkChanged()
    }
    fun pause(host: Activity) {
        if (target?.get() === host) target = null
        val session = current ?: return
        main.postDelayed({ if (target?.get() == null && current === session) disconnect() }, 15000)
    }
    private fun notice(text: String) {
        target?.get()?.let { Toast.makeText(it, text, Toast.LENGTH_LONG).show() }
    }
    private fun refresh() { (target?.get() as? Target)?.linkChanged() }
    fun disconnect() {
        val s = current ?: run { if (room != null) abandoned = true; return }
        current = null
        if (room != null) {
            writer.shutdownNow()
            room.changed(this,false)
        }
        s.prompt?.dismiss()
        s.prompt = null
        if (room != null) main.removeCallbacksAndMessages(null)
        thread {
            runCatching { s.server?.close() }
            runCatching { s.socket?.close() }
        }
        refresh()
    }

    fun menu(host: Activity) {
        val s = current
        if (s != null) {
            val actions=linkedMapOf<String,String>()
            if(sending){
                actions["Play on TV"]="PLAY"
                actions["Pause on TV"]="PAUSE"
                actions["Next track"]="NEXT"
                actions["Previous track"]="PREV"
                actions["Back 10 seconds"]="BACK10"
                actions["Forward 10 seconds"]="AHEAD"
                actions["Volume down"]="VOLDOWN"
                actions["Volume up"]="VOLUP"
                actions["Dim TV player"]="DIM"
                actions["Restore TV brightness"]="LIGHT"
                actions["Open Spotify"]="SPOTIFY"
                actions["Open Apple Music"]="APPLE"
                actions["TV Home"]="HOME"
            }
            actions["Disconnect"]="EXIT"
            val choices=actions.keys.toTypedArray()
            val list=ListView(host)
            list.adapter=SoundRows(host,choices.toList())
            val remote=AlertDialog.Builder(host).setTitle(if(sending)"TV remote" else label())
                .setView(list).setNegativeButton("Close",null).show()
            remote.window?.setGravity(android.view.Gravity.BOTTOM or android.view.Gravity.CENTER_HORIZONTAL)
            list.setOnItemClickListener { _,_,i,_ ->
                val action=actions.getValue(choices[i])
                if(current!==s){remote.dismiss();return@setOnItemClickListener}
                if(action=="EXIT"){remote.dismiss();disconnect()}
                else if(sending)send(action,"")
            }
            return
        }
        AlertDialog.Builder(host).setTitle("Connect on the same Wi-Fi")
            .setItems(arrayOf("Show QR on this screen", "Scan TV QR", "Paste pairing text")) { _, i ->
                when (i) {
                    0 -> hostScreen(host)
                    1 -> scan(host)
                    else -> paste(host)
                }
            }.setNegativeButton("Cancel", null).show()
    }
    private fun scan(host: Activity) {
        try {
            com.google.mlkit.vision.codescanner.GmsBarcodeScanning.getClient(host)
                .startScan().addOnSuccessListener { barcode -> if (!abandoned && !host.isDestroyed && !host.isFinishing) join(host, barcode.rawValue.orEmpty()) }
                .addOnCanceledListener { cancelPending() }
                .addOnFailureListener { if (!abandoned && !host.isDestroyed && !host.isFinishing) paste(host) }
        } catch (_: Exception) { paste(host) }
    }
    private fun paste(host: Activity) {
        val box = EditText(host).apply { hint = "$prefix|..."; setSingleLine(true) }
        AlertDialog.Builder(host).setTitle("Paste QR text")
            .setMessage("Scan the QR with your phone camera, then paste its text here.")
            .setView(box).setPositiveButton("Connect") { _, _ -> join(host, box.text.toString().trim()) }
            .setNegativeButton("Cancel") { _, _ -> cancelPending() }.setOnCancelListener { cancelPending() }.show()
    }
    private fun start(host: Activity, tv: Boolean): Session {
        if (current != null) disconnect()
        val s = Session(tv)
        current = s
        val prompt = AlertDialog.Builder(host).setTitle(if (tv) "Scan within 2 minutes" else "Connecting")
            .setView(ImageView(host).apply { adjustViewBounds = true; id = R.id.linkQr })
            .setNegativeButton("Cancel", null).show()
        s.prompt = prompt
        prompt.setOnDismissListener { if (current === s && !s.ready) disconnect() }
        refresh()
        main.postDelayed({
            if (current === s && !s.ready) { disconnect(); notice("Pairing timed out. Try again.") }
        }, if (tv) 120000L else 18000L)
        return s
    }

    private fun runSession(s: Session, connect: () -> SSLSocket) {
        thread(name = "Aurora-Link") {
            var reason = "Could not pair. Check Wi-Fi, then show a new QR."
            try {
                val socket = connect()
                if (current !== s) return@thread
                socket.soTimeout = 20 * 60 * 1000
                reason = if (room != null) "Room connection ended" else "Screen disconnected"
                main.post {
                    if (current === s) {
                        s.ready = true
                        s.prompt?.dismiss()
                        s.prompt = null
                        refresh()
                        if (room != null) room.changed(this,true)
                        else notice(if (s.tv) "Phone connected" else "Connected. Open a player or search to send to TV.")
                    }
                }
                val input = DataInputStream(socket.inputStream)
                while (current === s) {
                    val action = input.readUTF()
                    if (room != null) {
                        if (s.tv) require(action == "ACK")
                        else {
                            require(action == "STATE")
                            val frame = input.readUTF()
                            require(frame.length <= 64)
                            main.post {
                                if (current === s) {
                                    room.state(frame)
                                    if (current === s) write(s,"ACK",null)
                                }
                            }
                        }
                        continue
                    }
                    if (!s.tv) {
                        require(action == "OK" || action == "BUSY")
                        if (action == "BUSY") main.post { if (current === s) notice("Bring the TV app to the front and retry") }
                        continue
                    }
                    require(StudioRules.remote(action))
                    val query = input.readUTF()
                    require(query.length <= 120 && query.none { it.isISOControl() })
                    require(query.isEmpty() || action=="APPLE" || action=="SPOTIFY")
                    main.post {
                        if (current === s) {
                            val receiver = target?.get() as? Target
                            receiver?.receive(action, query)
                            write(s, if (receiver == null) "BUSY" else "OK", null)
                        }
                    }
                }
            } catch (_: Exception) {
                // Do not log pairing text, queries or tokens.
            } finally {
                runCatching { s.server?.close() }
                runCatching { s.socket?.close() }
                main.post { if (current === s) { disconnect(); notice(reason) } }
            }
        }
    }
    private fun write(s: Session, action: String, query: String?) {
        writer.execute {
            if (current === s) try {
                val out = DataOutputStream(requireNotNull(s.socket).outputStream)
                out.writeUTF(action)
                if (query != null) out.writeUTF(query)
                out.flush()
            } catch (_: Exception) { main.post { if (current === s) { disconnect(); notice("Connection lost") } } }
        }
    }
    fun send(action: String, query: String) {
        val s = current ?: return
        if(!StudioRules.remote(action) || (query.isNotEmpty() && action!="APPLE" && action!="SPOTIFY"))return
        if (s.ready && !s.tv) write(s, action, query.take(120).filterNot { it.isISOControl() })
    }

    private fun encode(bytes: ByteArray) = Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    private fun digest(cert: X509Certificate) = MessageDigest.getInstance("SHA-256").digest(cert.encoded)
    private fun localIp(): InetAddress = NetworkInterface.getNetworkInterfaces().toList()
        .filter { it.isUp && !it.isLoopback }
        .sortedBy { if (it.name.startsWith("wlan") || it.name.startsWith("eth")) 0 else 1 }
        .flatMap { it.inetAddresses.toList() }.first { it is Inet4Address && it.isSiteLocalAddress }

    private fun hostScreen(host: Activity) {
        val s = start(host, true)
        runSession(s) {
            val ip = localIp()
            val alias = "auroraScreenLink1"
            val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
            if (!store.containsAlias(alias)) {
                val generator = KeyPairGenerator.getInstance(KeyProperties.KEY_ALGORITHM_EC, "AndroidKeyStore")
                generator.initialize(KeyGenParameterSpec.Builder(alias, KeyProperties.PURPOSE_SIGN or KeyProperties.PURPOSE_VERIFY)
                    .setDigests(KeyProperties.DIGEST_SHA256, KeyProperties.DIGEST_SHA384, KeyProperties.DIGEST_SHA512)
                    .setKeySize(256).build())
                generator.generateKeyPair()
            }
            val cert = store.getCertificate(alias) as X509Certificate
            val key = store.getKey(alias, null) as PrivateKey
            val keys = object : X509ExtendedKeyManager() {
                override fun chooseServerAlias(type: String?, issuers: Array<out Principal>?, socket: Socket?) = if (type == "EC") alias else null
                override fun chooseEngineServerAlias(type: String?, issuers: Array<out Principal>?, engine: SSLEngine?) = if (type == "EC") alias else null
                override fun getServerAliases(type: String?, issuers: Array<out Principal>?) = if (type == "EC") arrayOf(alias) else null
                override fun getPrivateKey(name: String?) = if (name == alias) key else null
                override fun getCertificateChain(name: String?) = if (name == alias) arrayOf(cert) else null
                override fun getClientAliases(type: String?, issuers: Array<out Principal>?): Array<String>? = null
                override fun chooseClientAlias(types: Array<out String>?, issuers: Array<out Principal>?, socket: Socket?): String? = null
            }
            val tls = SSLContext.getInstance("TLS").apply { init(arrayOf<KeyManager>(keys), null, null) }
            val server = tls.serverSocketFactory.createServerSocket(0, 1, ip) as SSLServerSocket
            s.server = server
            require(current === s)
            server.soTimeout = 120000
            val token = encode(ByteArray(24).also { SecureRandom().nextBytes(it) })
            val payload = "$prefix|${ip.hostAddress}|${server.localPort}|${encode(digest(cert))}|$token"
            val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, 512, 512)
            val pixels = IntArray(512 * 512) { if (matrix[it % 512, it / 512]) -16777216 else -1 }
            val bmp = Bitmap.createBitmap(pixels, 512, 512, Bitmap.Config.RGB_565)
            main.post { if (current === s) s.prompt?.findViewById<ImageView>(R.id.linkQr)?.setImageBitmap(bmp) }
            val peer = server.accept() as SSLSocket
            s.socket = peer
            server.close()
            peer.soTimeout = 9000
            peer.startHandshake()
            require(DataInputStream(peer.inputStream).readUTF() == token)
            DataOutputStream(peer.outputStream).apply { writeUTF("LINKED"); flush() }
            peer
        }
    }

    private fun join(host: Activity, text: String) {
        if(abandoned || host.isFinishing || host.isDestroyed)return
        val parts = text.split('|')
        val port = parts.getOrNull(2)?.toIntOrNull() ?: 0
        if (parts.size != 5 || parts[0] != prefix || !Regex("""\d{1,3}(\.\d{1,3}){3}""").matches(parts[1]) ||
            port !in 1024..65535 || !parts[3].matches(Regex("[A-Za-z0-9_-]{43}")) ||
            !parts[4].matches(Regex("[A-Za-z0-9_-]{32}"))) {
            cancelPending()
            notice("Invalid Aurora QR code")
            return
        }
        val s = start(host, false)
        runSession(s) {
            val address = InetAddress.getByAddress(parts[1].split('.').map { it.toInt().also { n -> require(n in 0..255) }.toByte() }.toByteArray())
            require(address.isSiteLocalAddress)
            val pin = Base64.decode(parts[3], Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
            val trust = object : X509TrustManager {
                override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
                override fun checkClientTrusted(chain: Array<out X509Certificate>?, type: String?) { throw CertificateException() }
                override fun checkServerTrusted(chain: Array<out X509Certificate>?, type: String?) {
                    val cert = chain?.firstOrNull() ?: throw CertificateException()
                    if (!MessageDigest.isEqual(pin, digest(cert))) throw CertificateException("Wrong screen")
                    cert.checkValidity()
                }
            }
            val tls = SSLContext.getInstance("TLS").apply { init(null, arrayOf<TrustManager>(trust), null) }
            val peer = tls.socketFactory.createSocket() as SSLSocket
            s.socket = peer
            peer.soTimeout = 9000
            peer.connect(InetSocketAddress(address, port), 5000)
            peer.startHandshake()
            DataOutputStream(peer.outputStream).apply { writeUTF(parts[4]); flush() }
            require(DataInputStream(peer.inputStream).readUTF() == "LINKED")
            peer
        }
    }
}
