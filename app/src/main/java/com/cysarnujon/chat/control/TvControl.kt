package com.cysarnujon.chat.control

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.HttpURLConnection
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.KeyPairGenerator
import java.security.KeyStore
import java.security.MessageDigest
import java.security.cert.X509Certificate
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import javax.security.auth.x500.X500Principal

/**
 * Controle da TV (v3.16 — pedido dele: "será que a gente
 * consegue fazer ela controlar minha TV também?"; a TV
 * dele é Philips com sistema do Google).
 *
 * Dois caminhos locais, sem serviço pago e sem chave:
 * 1. Android TV Remote v2 (o protocolo do aplicativo
 *    oficial do Google TV): descoberta mDNS
 *    _androidtvremote2._tcp, pareamento na porta 6467 com
 *    o código de 6 caracteres que a TV mostra (ele digita
 *    no aplicativo, nunca no chat) e controle na 6466,
 *    tudo TLS com certificado próprio guardado no
 *    AndroidKeyStore do aparelho. Mensagens protobuf
 *    escritas à mão (varint + campos), sem biblioteca nova.
 * 2. JointSpace da Philips (HTTP 1925) como reserva para
 *    modelos que aceitam sem pareamento.
 *
 * Só rede local: endereço público é recusado. Limites
 * honestos: ligar TV em standby profundo pode não
 * responder (rede desligada); trocar entrada depende do
 * modelo aceitar a tecla; aplicativo abre por link
 * (app_link) quando a TV aceita, senão ela navega com as
 * setinhas. Nada é afirmado sem a TV responder.
 */
object TvControl {

    val toolNames = setOf(
        "tv_status", "tv_tecla", "tv_volume",
        "tv_ligar_desligar", "tv_abrir_aplicativo",
        "tv_entrada"
    )

    fun instruction(context: Context): String {
        val paired = isPaired(context)
        val name = tvName(context)
        return "Você controla a TV Philips com sistema " +
            "do Google dele na rede local com as " +
            "ferramentas tv_*: ligar/desligar, volume, " +
            "setinhas/OK/voltar/home, abrir aplicativos " +
            "como YouTube e trocar entrada. " +
            if (paired) {
                "A TV está pareada" +
                    if (name.isNotBlank()) " ($name)." else "."
            } else {
                "A TV ainda não está pareada: diga curto " +
                    "para ele parear em Configurações, TV, " +
                    "com a TV ligada no mesmo Wi-Fi. Nunca " +
                    "peça o código de pareamento na " +
                    "conversa; ele digita no aplicativo."
            } +
            " Só diga que fez na TV o que a ferramenta " +
            "confirmou."
    }

    private const val PREFS = "chat_tv"
    private const val KEY_ALIAS = "chat_tv_remote"
    private const val PAIR_PORT = 6467
    private const val REMOTE_PORT = 6466
    // PING|KEY|POWER|VOLUME|APP_LINK
    private const val FEATURES = 1 or 2 or 32 or 64 or 512

    data class FoundTv(val name: String, val host: String)

    // ---------- estado guardado ----------

    private fun prefs(context: Context) =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun host(context: Context): String =
        prefs(context).getString("host", "") ?: ""

    fun tvName(context: Context): String =
        prefs(context).getString("name", "") ?: ""

    fun isPaired(context: Context): Boolean =
        prefs(context).getBoolean("paired", false) &&
            host(context).isNotBlank()

    fun saveAddress(context: Context, host: String, name: String = "") {
        prefs(context).edit()
            .putString("host", normalizeHost(host))
            .apply {
                if (name.isNotBlank()) putString("name", name)
            }
            .apply()
    }

    /** Desconecta neste aparelho (mantém o certificado). */
    fun disconnect(context: Context) {
        closeRemote()
        prefs(context).edit().putBoolean("paired", false).apply()
    }

    /** Revoga: apaga também o certificado de pareamento. */
    fun revoke(context: Context) {
        disconnect(context)
        try {
            val ks = KeyStore.getInstance("AndroidKeyStore")
            ks.load(null)
            if (ks.containsAlias(KEY_ALIAS)) {
                ks.deleteEntry(KEY_ALIAS)
            }
        } catch (_: Exception) {
        }
        prefs(context).edit().clear().apply()
    }

    fun normalizeHost(raw: String): String {
        var h = raw.trim()
            .removePrefix("http://").removePrefix("https://")
        h = h.substringBefore("/").substringBefore(":").trim()
        return h
    }

    private fun isLocalHost(host: String): Boolean {
        if (host.isBlank()) return false
        if (host.endsWith(".local")) return true
        val parts = host.split(".")
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it !in 0..255 }) return false
        return nums[0] == 10 ||
            (nums[0] == 172 && nums[1] in 16..31) ||
            (nums[0] == 192 && nums[1] == 168) ||
            nums[0] == 127
    }

    // ---------- descoberta (mDNS) ----------

    /**
     * Procura TVs Google/Android na rede local por alguns
     * segundos. Bloqueante: chamar fora da thread principal.
     */
    fun discover(context: Context, timeoutMs: Long = 4500): List<FoundTv> {
        val found = LinkedHashMap<String, FoundTv>()
        val latch = CountDownLatch(1)
        val nsd = context.applicationContext
            .getSystemService(NsdManager::class.java)
            ?: return emptyList()
        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(serviceType: String) {}
            override fun onDiscoveryStopped(serviceType: String) {}
            override fun onStartDiscoveryFailed(
                serviceType: String, errorCode: Int
            ) {
                latch.countDown()
            }

            override fun onStopDiscoveryFailed(
                serviceType: String, errorCode: Int
            ) {}

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {}
            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                try {
                    nsd.resolveService(
                        serviceInfo,
                        object : NsdManager.ResolveListener {
                            override fun onResolveFailed(
                                info: NsdServiceInfo, errorCode: Int
                            ) {}

                            override fun onServiceResolved(
                                info: NsdServiceInfo
                            ) {
                                val ip = info.host?.hostAddress
                                    ?: return
                                synchronized(found) {
                                    found[ip] = FoundTv(
                                        info.serviceName
                                            .ifBlank { "TV" },
                                        ip
                                    )
                                }
                            }
                        }
                    )
                } catch (_: Exception) {
                }
            }
        }
        try {
            nsd.discoverServices(
                "_androidtvremote2._tcp",
                NsdManager.PROTOCOL_DNS_SD,
                listener
            )
            latch.await(timeoutMs, TimeUnit.MILLISECONDS)
        } catch (_: Exception) {
        } finally {
            try {
                nsd.stopServiceDiscovery(listener)
            } catch (_: Exception) {
            }
        }
        // Espera resoluções atrasadas um instante.
        Thread.sleep(400)
        return synchronized(found) { found.values.toList() }
    }

    // ---------- certificado próprio ----------

    private fun ensureKeyPair() {
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        if (ks.containsAlias(KEY_ALIAS)) return
        val generator = KeyPairGenerator.getInstance(
            KeyProperties.KEY_ALGORITHM_RSA, "AndroidKeyStore"
        )
        val now = System.currentTimeMillis()
        generator.initialize(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_SIGN or
                    KeyProperties.PURPOSE_VERIFY
            )
                .setKeySize(2048)
                .setCertificateSubject(
                    X500Principal("CN=Chat, O=Cysarnujon, C=BR")
                )
                .setCertificateSerialNumber(BigInteger.ONE)
                .setCertificateNotBefore(
                    java.util.Date(now - 86_400_000L)
                )
                .setCertificateNotAfter(
                    java.util.Date(now + 10L * 365 * 86_400_000L)
                )
                .setDigests(
                    KeyProperties.DIGEST_SHA256,
                    KeyProperties.DIGEST_SHA1
                )
                .setSignaturePaddings(
                    KeyProperties.SIGNATURE_PADDING_RSA_PKCS1,
                    // TLS 1.3 assina com RSA-PSS; sem isto o
                    // handshake morria com erro RSA interno
                    // (teste real dele, 2026-12-25).
                    KeyProperties.SIGNATURE_PADDING_RSA_PSS
                )
                .build()
        )
        generator.generateKeyPair()
    }

    private fun clientCertificate(): X509Certificate? {
        ensureKeyPair()
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        return ks.getCertificate(KEY_ALIAS) as? X509Certificate
    }

    private fun sslContext(): SSLContext {
        ensureKeyPair()
        val ks = KeyStore.getInstance("AndroidKeyStore")
        ks.load(null)
        val kmf = KeyManagerFactory.getInstance(
            KeyManagerFactory.getDefaultAlgorithm()
        )
        kmf.init(ks, null)
        // A TV usa certificado autoassinado: aceitar é o
        // desenho do protocolo; a confiança vem do código
        // de pareamento, não de uma autoridade.
        val trustAll = arrayOf<TrustManager>(
            object : X509TrustManager {
                override fun checkClientTrusted(
                    chain: Array<out X509Certificate>?,
                    authType: String?
                ) {}

                override fun checkServerTrusted(
                    chain: Array<out X509Certificate>?,
                    authType: String?
                ) {}

                override fun getAcceptedIssuers():
                    Array<X509Certificate> = emptyArray()
            }
        )
        return SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, trustAll, null)
        }
    }

    private fun connectTls(host: String, port: Int): SSLSocket {
        val socket = sslContext().socketFactory
            .createSocket() as SSLSocket
        // O protocolo da TV é TLS 1.2 (como nas
        // implementações conhecidas do Android TV Remote
        // v2). Com TLS 1.3 o certificado cliente teria
        // que assinar em RSA-PSS e a chave já criada no
        // aparelho dele (só PKCS1) fazia o handshake
        // falhar com "RSA routines internal error".
        socket.enabledProtocols = arrayOf("TLSv1.2")
        socket.connect(InetSocketAddress(host, port), 8000)
        socket.soTimeout = 12000
        socket.startHandshake()
        return socket
    }

    // ---------- protobuf mínimo ----------

    private fun varint(value: Long): ByteArray {
        val out = ArrayList<Byte>()
        var v = value
        while (true) {
            val b = (v and 0x7F).toInt()
            v = v ushr 7
            if (v == 0L) {
                out.add(b.toByte())
                break
            }
            out.add((b or 0x80).toByte())
        }
        return out.toByteArray()
    }

    private fun intField(field: Int, value: Long): ByteArray =
        varint((field shl 3).toLong()) + varint(value)

    private fun bytesField(field: Int, bytes: ByteArray): ByteArray =
        varint(((field shl 3) or 2).toLong()) +
            varint(bytes.size.toLong()) + bytes

    private fun stringField(field: Int, text: String): ByteArray =
        bytesField(field, text.toByteArray(Charsets.UTF_8))

    private fun frame(message: ByteArray): ByteArray =
        varint(message.size.toLong()) + message

    /** Lê uma mensagem enquadrada; null se a conexão fechou. */
    private fun readMessage(input: InputStream): ByteArray? {
        var length = 0L
        var shift = 0
        while (true) {
            val b = input.read()
            if (b < 0) return null
            length = length or ((b and 0x7F).toLong() shl shift)
            if (b and 0x80 == 0) break
            shift += 7
            if (shift > 28) return null
        }
        if (length <= 0 || length > 1_000_000) return null
        val buffer = ByteArray(length.toInt())
        var read = 0
        while (read < buffer.size) {
            val n = input.read(buffer, read, buffer.size - read)
            if (n < 0) return null
            read += n
        }
        return buffer
    }

    /** Campos de uma mensagem: número -> valores crus. */
    private fun parseFields(
        bytes: ByteArray
    ): Map<Int, List<Any>> {
        val result = HashMap<Int, MutableList<Any>>()
        var i = 0
        fun readVarint(): Long {
            var value = 0L
            var shift = 0
            while (i < bytes.size) {
                val b = bytes[i++].toInt() and 0xFF
                value = value or
                    ((b and 0x7F).toLong() shl shift)
                if (b and 0x80 == 0) break
                shift += 7
            }
            return value
        }
        while (i < bytes.size) {
            val tag = readVarint()
            val field = (tag ushr 3).toInt()
            when ((tag and 7).toInt()) {
                0 -> result.getOrPut(field) { mutableListOf() }
                    .add(readVarint())
                2 -> {
                    val len = readVarint().toInt()
                    if (len < 0 || i + len > bytes.size) {
                        return result
                    }
                    result.getOrPut(field) { mutableListOf() }
                        .add(bytes.copyOfRange(i, i + len))
                    i += len
                }
                1 -> i += 8
                5 -> i += 4
                else -> return result
            }
        }
        return result
    }

    // ---------- pareamento ----------

    /**
     * Sessão de pareamento aberta esperando o código que a
     * TV mostra. Ele digita o código no aplicativo e a
     * tela chama finishPairing.
     */
    class PairingSession internal constructor(
        val host: String,
        internal val socket: SSLSocket,
        internal val input: BufferedInputStream,
        internal val serverCert: X509Certificate?
    )

    @Volatile
    private var pairingSession: PairingSession? = null

    fun pairingWaiting(): Boolean = pairingSession != null

    /**
     * Começa o pareamento: a TV deve mostrar o código.
     * Bloqueante. Resultado em JSON (ok/erro).
     */
    fun startPairing(context: Context, rawHost: String): JSONObject {
        val host = normalizeHost(rawHost)
        if (!isLocalHost(host)) {
            return err(
                "Endereço da TV inválido ou fora da rede " +
                    "local. Confira o IP da TV no mesmo Wi-Fi."
            )
        }
        cancelPairing()
        return try {
            val socket = connectTls(host, PAIR_PORT)
            val input = BufferedInputStream(socket.inputStream)
            val output = socket.outputStream
            fun send(payload: ByteArray) {
                val message = intField(1, 2) + intField(2, 200) +
                    payload
                output.write(frame(message))
                output.flush()
            }
            // PairingRequest (campo 10).
            send(
                bytesField(
                    10,
                    stringField(1, "com.cysarnujon.chat") +
                        stringField(2, "Chat")
                )
            )
            // PairingOption (campo 20): código hexadecimal
            // de 6 caracteres, papel de entrada.
            val encoding = intField(1, 3) + intField(2, 6)
            send(
                bytesField(
                    20,
                    bytesField(1, encoding) + intField(3, 1)
                )
            )
            // PairingConfiguration (campo 30).
            send(
                bytesField(
                    30,
                    bytesField(1, encoding) + intField(2, 1)
                )
            )
            // Lê respostas até o ack da configuração (campo
            // 31): é quando a TV mostra o código.
            var acked = false
            val deadline = System.currentTimeMillis() + 15000
            while (System.currentTimeMillis() < deadline) {
                val message = readMessage(input) ?: break
                val fields = parseFields(message)
                val status = (fields[2]?.firstOrNull() as? Long)
                    ?: 200L
                if (status != 200L) {
                    socket.close()
                    return err(
                        "A TV recusou o pareamento " +
                            "(código $status). Confira se ela " +
                            "está ligada e tente de novo."
                    )
                }
                if (fields.containsKey(31)) {
                    acked = true
                    break
                }
            }
            if (!acked) {
                socket.close()
                return err(
                    "A TV não mostrou o código de pareamento. " +
                        "Confira se ela está ligada, no mesmo " +
                        "Wi-Fi, e tente de novo."
                )
            }
            val serverCert = try {
                socket.session.peerCertificates
                    .firstOrNull() as? X509Certificate
            } catch (_: Exception) {
                null
            }
            pairingSession = PairingSession(host, socket, input, serverCert)
            saveAddress(context, host)
            JSONObject().put("ok", true).put(
                "mensagem",
                "A TV deve estar mostrando um código de 6 " +
                    "caracteres. Digite ele aqui no aplicativo."
            )
        } catch (_: Exception) {
            err(
                "Não consegui falar com a TV em $host. " +
                    "Confira se ela está ligada e no mesmo " +
                    "Wi-Fi, e toque em Parear de novo."
            )
        }
    }

    /** Termina o pareamento com o código digitado por ele. */
    fun finishPairing(context: Context, rawCode: String): JSONObject {
        val session = pairingSession
            ?: return err(
                "Nenhum pareamento em andamento. Toque em " +
                    "Parear primeiro, com a TV ligada."
            )
        val code = rawCode.trim().replace(" ", "")
            .replace("-", "").uppercase()
        if (code.length != 6 ||
            !code.all { it in '0'..'9' || it in 'A'..'F' }
        ) {
            return err(
                "O código tem 6 caracteres (números e letras " +
                    "de A a F). Confira o que a TV mostra."
            )
        }
        return try {
            val clientKey = clientCertificate()?.publicKey
                as? RSAPublicKey
                ?: return err("Não consegui preparar o certificado.")
            val serverKey = session.serverCert?.publicKey
                as? RSAPublicKey
                ?: return err(
                    "A TV não apresentou certificado. " +
                        "Tente parear de novo."
                )
            fun unsigned(value: BigInteger): ByteArray {
                val bytes = value.toByteArray()
                return if (bytes.size > 1 &&
                    bytes[0].toInt() == 0
                ) {
                    bytes.copyOfRange(1, bytes.size)
                } else {
                    bytes
                }
            }
            val codeBytes = ByteArray(3) { i ->
                code.substring(i * 2, i * 2 + 2)
                    .toInt(16).toByte()
            }
            val digest = MessageDigest.getInstance("SHA-256").run {
                update(unsigned(clientKey.modulus))
                update(unsigned(clientKey.publicExponent))
                update(unsigned(serverKey.modulus))
                update(unsigned(serverKey.publicExponent))
                update(codeBytes, 1, 2)
                digest()
            }
            if (digest[0] != codeBytes[0]) {
                return err(
                    "Esse código não confere com o da TV. " +
                        "Confira os 6 caracteres na tela dela."
                )
            }
            val output = session.socket.outputStream
            // Mesmo fluxo da abertura: criar outro
            // BufferedInputStream perderia bytes já lidos.
            val input = session.input
            val message = intField(1, 2) + intField(2, 200) +
                bytesField(40, bytesField(1, digest))
            output.write(frame(message))
            output.flush()
            var ok = false
            val deadline = System.currentTimeMillis() + 12000
            while (System.currentTimeMillis() < deadline) {
                val reply = readMessage(input) ?: break
                val fields = parseFields(reply)
                val status = (fields[2]?.firstOrNull() as? Long)
                    ?: 200L
                if (fields.containsKey(41) && status == 200L) {
                    ok = true
                    break
                }
                if (status != 200L) break
            }
            try {
                session.socket.close()
            } catch (_: Exception) {
            }
            pairingSession = null
            if (!ok) {
                return err(
                    "A TV não aceitou o código. Toque em " +
                        "Parear e tente de novo com o código novo."
                )
            }
            prefs(context).edit()
                .putString("host", session.host)
                .putBoolean("paired", true)
                .apply()
            JSONObject().put("ok", true).put(
                "mensagem",
                "TV pareada. Agora ela pode controlar a TV " +
                    "quando você pedir."
            )
        } catch (_: Exception) {
            cancelPairing()
            err(
                "O pareamento falhou. Toque em Parear e " +
                    "tente de novo com a TV ligada."
            )
        }
    }

    fun cancelPairing() {
        try {
            pairingSession?.socket?.close()
        } catch (_: Exception) {
        }
        pairingSession = null
    }

    // ---------- controle (porta 6466) ----------

    @Volatile
    private var remoteSocket: SSLSocket? = null
    @Volatile
    private var remoteHost: String = ""
    @Volatile
    var tvIsOn: Boolean? = null
        private set
    @Volatile
    var currentApp: String = ""
        private set
    private val remoteLock = Any()

    private fun closeRemote() {
        synchronized(remoteLock) {
            try {
                remoteSocket?.close()
            } catch (_: Exception) {
            }
            remoteSocket = null
            remoteHost = ""
        }
    }

    /**
     * Garante a sessão de controle aberta (com leitor de
     * ping/estado). Bloqueante; null se não conectar.
     */
    private fun ensureRemote(host: String): SSLSocket? {
        synchronized(remoteLock) {
            val current = remoteSocket
            if (current != null && !current.isClosed &&
                remoteHost == host
            ) {
                return current
            }
            try {
                current?.close()
            } catch (_: Exception) {
            }
            remoteSocket = null
            val socket = try {
                connectTls(host, REMOTE_PORT)
            } catch (_: Exception) {
                return null
            }
            socket.soTimeout = 0
            remoteSocket = socket
            remoteHost = host
            Thread {
                try {
                    val input = BufferedInputStream(
                        socket.inputStream
                    )
                    while (true) {
                        val message = readMessage(input) ?: break
                        val fields = parseFields(message)
                        when {
                            // remote_configure: responde com
                            // os recursos e ativa.
                            fields.containsKey(1) -> {
                                val deviceInfo =
                                    stringField(1, "Chat") +
                                        stringField(2, "Cysarnujon") +
                                        intField(3, 1) +
                                        stringField(
                                            5, "com.cysarnujon.chat"
                                        ) +
                                        stringField(6, "3.16.1")
                                sendRemote(
                                    socket,
                                    bytesField(
                                        1,
                                        intField(
                                            1, FEATURES.toLong()
                                        ) + bytesField(2, deviceInfo)
                                    )
                                )
                                sendRemote(
                                    socket,
                                    bytesField(
                                        2,
                                        intField(
                                            1, FEATURES.toLong()
                                        )
                                    )
                                )
                            }
                            // ping -> pong com o mesmo valor.
                            fields.containsKey(8) -> {
                                val inner = fields[8]
                                    ?.firstOrNull() as? ByteArray
                                val value = inner?.let {
                                    parseFields(it)[1]
                                        ?.firstOrNull() as? Long
                                } ?: 0L
                                sendRemote(
                                    socket,
                                    bytesField(
                                        9, intField(1, value)
                                    )
                                )
                            }
                            // remote_start: ligada/desligada.
                            fields.containsKey(40) -> {
                                val inner = fields[40]
                                    ?.firstOrNull() as? ByteArray
                                val started = inner?.let {
                                    parseFields(it)[1]
                                        ?.firstOrNull() as? Long
                                }
                                if (started != null) {
                                    tvIsOn = started != 0L
                                }
                            }
                        }
                    }
                } catch (_: Exception) {
                } finally {
                    synchronized(remoteLock) {
                        if (remoteSocket === socket) {
                            remoteSocket = null
                            remoteHost = ""
                        }
                    }
                }
            }.apply {
                isDaemon = true
                name = "tv-remote-reader"
                start()
            }
            // Dá um instante para o configure/ativar.
            Thread.sleep(450)
            return socket
        }
    }

    private fun sendRemote(socket: SSLSocket, payload: ByteArray) {
        synchronized(socket) {
            val output: OutputStream = socket.outputStream
            output.write(frame(payload))
            output.flush()
        }
    }

    private fun sendKey(host: String, keyCode: Int): Boolean {
        val socket = ensureRemote(host) ?: return false
        return try {
            // remote_key_inject (campo 10), direção SHORT=3.
            sendRemote(
                socket,
                bytesField(
                    10,
                    intField(1, keyCode.toLong()) +
                        intField(2, 3)
                )
            )
            true
        } catch (_: Exception) {
            closeRemote()
            false
        }
    }

    private fun launchAppLink(host: String, link: String): Boolean {
        val socket = ensureRemote(host) ?: return false
        return try {
            // remote_app_link_launch_request (campo 90).
            sendRemote(
                socket,
                bytesField(90, stringField(1, link))
            )
            true
        } catch (_: Exception) {
            closeRemote()
            false
        }
    }

    // ---------- JointSpace (reserva Philips) ----------

    private fun jointSpaceKey(host: String, key: String): Boolean {
        return try {
            val conn = URL("http://$host:1925/6/input/key")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            conn.requestMethod = "POST"
            conn.setRequestProperty(
                "Content-Type", "application/json"
            )
            conn.doOutput = true
            conn.outputStream.use {
                it.write(
                    JSONObject().put("key", key).toString()
                        .toByteArray(Charsets.UTF_8)
                )
            }
            val code = conn.responseCode
            conn.disconnect()
            code in 200..299
        } catch (_: Exception) {
            false
        }
    }

    private fun jointSpaceSystem(host: String): JSONObject? {
        return try {
            val conn = URL("http://$host:1925/6/system")
                .openConnection() as HttpURLConnection
            conn.connectTimeout = 4000
            conn.readTimeout = 4000
            val text = conn.inputStream.bufferedReader()
                .readText()
            val code = conn.responseCode
            conn.disconnect()
            if (code in 200..299) JSONObject(text) else null
        } catch (_: Exception) {
            null
        }
    }

    // ---------- ferramentas tv_* ----------

    private fun err(message: String): JSONObject =
        JSONObject().put("ok", false).put("erro", message)

    private fun ok(message: String): JSONObject =
        JSONObject().put("ok", true).put("mensagem", message)

    private val keyCodes = mapOf(
        "ligar_desligar" to 26, "power" to 26,
        "volume_mais" to 24, "volume_menos" to 25,
        "mudo" to 164,
        "cima" to 19, "baixo" to 20,
        "esquerda" to 21, "direita" to 22,
        "ok" to 23, "confirmar" to 23, "enter" to 66,
        "voltar" to 4, "home" to 3, "inicio" to 3,
        "menu" to 82, "play_pause" to 85,
        "play" to 126, "pause" to 127, "parar" to 86,
        "proximo" to 87, "anterior" to 88,
        "entrada" to 178, "source" to 178,
        "hdmi1" to 243, "hdmi2" to 244,
        "hdmi3" to 245, "hdmi4" to 246,
        "canal_mais" to 166, "canal_menos" to 167,
        "guia" to 172, "info" to 165,
        "pesquisar" to 84, "configuracoes" to 176
    )

    private val jointSpaceKeys = mapOf(
        "ligar_desligar" to "Standby", "power" to "Standby",
        "volume_mais" to "VolumeUp",
        "volume_menos" to "VolumeDown",
        "mudo" to "Mute",
        "cima" to "CursorUp", "baixo" to "CursorDown",
        "esquerda" to "CursorLeft",
        "direita" to "CursorRight",
        "ok" to "Confirm", "confirmar" to "Confirm",
        "voltar" to "Back", "home" to "Home",
        "inicio" to "Home", "menu" to "Options",
        "play_pause" to "PlayPause", "play" to "Play",
        "pause" to "Pause", "parar" to "Stop",
        "proximo" to "Next", "anterior" to "Previous",
        "entrada" to "Source", "source" to "Source",
        "canal_mais" to "ChannelStepUp",
        "canal_menos" to "ChannelStepDown"
    )

    private val appLinks = mapOf(
        "youtube" to
            "https://www.youtube.com/tv",
        "netflix" to "https://www.netflix.com/title",
        "prime" to "https://app.primevideo.com",
        "amazon" to "https://app.primevideo.com",
        "disney" to "https://www.disneyplus.com",
        "globoplay" to "https://globoplay.globo.com",
        "spotify" to "https://open.spotify.com",
        "max" to "https://play.max.com",
        "hbo" to "https://play.max.com"
    )

    /**
     * Executa uma ferramenta tv_* (bloqueante). Devolve
     * JSON ok/mensagem/erro, sem afirmar o que a TV não
     * confirmou.
     */
    fun execute(
        context: Context, name: String, args: JSONObject
    ): JSONObject {
        val host = normalizeHost(
            args.optString("endereco").ifBlank { host(context) }
        )
        return when (name) {
            "tv_status" -> status(context, host)
            "tv_tecla" -> {
                val key = args.optString("tecla").trim()
                    .lowercase().replace(" ", "_")
                val repeat = args.optInt("vezes", 1)
                    .coerceIn(1, 20)
                keyAction(context, host, key, repeat)
            }
            "tv_volume" -> {
                val delta = args.optInt("passos", 0)
                when {
                    args.has("mudo") -> keyAction(
                        context, host, "mudo", 1
                    )
                    delta > 0 -> keyAction(
                        context, host, "volume_mais", delta
                    )
                    delta < 0 -> keyAction(
                        context, host, "volume_menos", -delta
                    )
                    else -> err(
                        "Faltou quantos passos de volume " +
                            "(positivo sobe, negativo desce)."
                    )
                }
            }
            "tv_ligar_desligar" -> {
                val wantOn = when (
                    args.optString("acao").lowercase()
                ) {
                    "ligar" -> true
                    "desligar" -> false
                    else -> null
                }
                if (wantOn != null && tvIsOn == wantOn) {
                    ok(
                        if (wantOn) {
                            "A TV já está ligada."
                        } else {
                            "A TV já está desligada."
                        }
                    )
                } else {
                    keyAction(
                        context, host, "ligar_desligar", 1
                    )
                }
            }
            "tv_abrir_aplicativo" -> {
                val app = args.optString("aplicativo").trim()
                if (app.isBlank()) {
                    err("Faltou o nome do aplicativo da TV.")
                } else {
                    openApp(context, host, app)
                }
            }
            "tv_entrada" -> {
                val input = args.optString("entrada").trim()
                    .lowercase().replace(" ", "")
                val key = when {
                    input.contains("hdmi1") -> "hdmi1"
                    input.contains("hdmi2") -> "hdmi2"
                    input.contains("hdmi3") -> "hdmi3"
                    input.contains("hdmi4") -> "hdmi4"
                    else -> "entrada"
                }
                keyAction(context, host, key, 1)
            }
            else -> err("Ferramenta de TV desconhecida: $name")
        }
    }

    private fun notReady(context: Context, host: String): JSONObject? {
        if (host.isBlank()) {
            return err(
                "A TV ainda não está conectada. Conecte em " +
                    "Configurações, em TV, com ela ligada no " +
                    "mesmo Wi-Fi."
            )
        }
        if (!isLocalHost(host)) {
            return err(
                "O endereço da TV não é da rede local. " +
                    "Confira em Configurações, em TV."
            )
        }
        if (!CommandToggles.isOn(context, "tv")) {
            return err(
                "O controle da TV está desligado em " +
                    "Configurações, em Comandos ativos."
            )
        }
        return null
    }

    private fun status(context: Context, host: String): JSONObject {
        notReady(context, host)?.let { return it }
        val paired = isPaired(context)
        val remote = ensureRemote(host)
        if (remote != null) {
            Thread.sleep(300)
            return ok(
                "TV conectada em $host" +
                    (tvName(context).takeIf { it.isNotBlank() }
                        ?.let { " ($it)" } ?: "") +
                    when (tvIsOn) {
                        true -> ", ligada."
                        false -> ", desligada (standby)."
                        null -> "."
                    }
            ).put("pareada", paired)
        }
        val system = jointSpaceSystem(host)
        if (system != null) {
            val model = system.optString("model")
                .ifBlank { system.optString("name") }
            return ok(
                "A TV respondeu em $host" +
                    (if (model.isNotBlank()) " ($model)" else "") +
                    " pelo caminho Philips. Se ela pedir " +
                    "pareamento, conecte em Configurações, em TV."
            )
        }
        return err(
            "A TV não respondeu em $host. Confira se ela " +
                "está ligada e no mesmo Wi-Fi do celular" +
                (if (!paired) {
                    ", e pareie em Configurações, em TV."
                } else {
                    "."
                })
        )
    }

    private fun keyAction(
        context: Context, host: String, key: String, repeat: Int
    ): JSONObject {
        notReady(context, host)?.let { return it }
        val code = keyCodes[key]
            ?: return err(
                "Tecla \"$key\" não conhecida. Use cima, " +
                    "baixo, esquerda, direita, ok, voltar, " +
                    "home, volume_mais, volume_menos, mudo, " +
                    "ligar_desligar, entrada, hdmi1 a hdmi4."
            )
        var sent = 0
        repeat(repeat) {
            if (sendKey(host, code)) {
                sent++
                if (repeat > 1) Thread.sleep(220)
            }
        }
        if (sent == repeat) {
            if (key == "ligar_desligar") {
                Thread.sleep(600)
            }
            return ok(
                "Mandei ${key.replace("_", " ")} para a TV" +
                    (if (repeat > 1) " ($repeat vezes)" else "") +
                    "."
            )
        }
        // Reserva Philips (JointSpace sem pareamento).
        val jsKey = jointSpaceKeys[key]
        if (jsKey != null) {
            var jsSent = 0
            repeat(repeat) {
                if (jointSpaceKey(host, jsKey)) {
                    jsSent++
                    if (repeat > 1) Thread.sleep(220)
                }
            }
            if (jsSent == repeat) {
                return ok(
                    "Mandei ${key.replace("_", " ")} para a " +
                        "TV pelo caminho Philips."
                )
            }
        }
        return err(
            "A TV não aceitou o comando. Confira se ela " +
                "está ligada, no mesmo Wi-Fi" +
                (if (!isPaired(context)) {
                    " e pareada em Configurações, em TV."
                } else {
                    "."
                })
        )
    }

    private fun openApp(
        context: Context, host: String, app: String
    ): JSONObject {
        notReady(context, host)?.let { return it }
        val normalized = app.lowercase()
            .replace(" ", "").replace("+", "")
        val link = appLinks.entries.firstOrNull {
            normalized.contains(it.key)
        }?.value ?: if (app.startsWith("http")) {
            app
        } else {
            null
        }
        if (link != null && launchAppLink(host, link)) {
            Thread.sleep(800)
            return ok("Pedi para a TV abrir $app.")
        }
        // Sem link conhecido: home + dizer honesto, sem
        // fingir que abriu.
        val home = keyAction(context, host, "home", 1)
        return if (home.optBoolean("ok", false)) {
            ok(
                "Não tenho caminho direto para abrir $app " +
                    "nesta TV; deixei ela na tela inicial " +
                    "para escolher com as setinhas."
            )
        } else {
            home
        }
    }
}
