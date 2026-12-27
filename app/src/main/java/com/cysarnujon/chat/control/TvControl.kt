package com.cysarnujon.chat.control

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.InputStream
import java.io.OutputStream
import java.math.BigInteger
import java.net.ConnectException
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.HttpURLConnection
import java.net.InetAddress
import java.net.SocketTimeoutException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.URL
import java.security.KeyFactory
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.security.KeyStore
import java.security.MessageDigest
import java.security.SecureRandom
import java.security.cert.CertificateFactory
import java.security.cert.X509Certificate
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Calendar
import java.util.Date
import java.util.TimeZone
import java.security.interfaces.RSAPublicKey
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec
import javax.net.ssl.HttpsURLConnection
import javax.net.ssl.KeyManagerFactory
import javax.net.ssl.SSLException
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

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
 *    arquivo PKCS12 interno do aplicativo, do mesmo
 *    jeito do teclado dele que já conecta nesta TV
 *    (v3.16.3; protocolo conferido de novo contra o
 *    repositório teclado: pareamento, certificado,
 *    handshake, timeouts e status iguais aos dele).
 *    Mensagens protobuf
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
        "tv_entrada", "tv_texto", "tv_sequencia"
    )

    fun instruction(context: Context?): String {
        if (context == null) return ""
        // TV desativada (v3.23.30): instrução é só o registro.
        return "\nTV: está DESATIVADA no aplicativo, a " +
            "pedido dele, com registro em Avisos. Se ele " +
            "pedir para controlar a TV, diga curto que está " +
            "desativada; não tente outro caminho."
    }

    private fun instructionDesativada(context: Context?): String {
        if (context == null) return ""
        val paired = isPaired(context)
        val name = tvName(context)
        return "Você controla a TV Philips com sistema " +
            "do Google dele na rede local com as " +
            "ferramentas tv_*: ligar/desligar, volume, " +
            "setinhas/OK/voltar/home, abrir aplicativos " +
            "como YouTube, trocar entrada, digitar texto " +
            "na busca da TV (tv_texto, nunca senha, " +
            "código ou PIN) e fazer sequência pronta " +
            "numa chamada só (tv_sequencia, passos " +
            "separados por ponto e vírgula). Para " +
            "pesquisar no YouTube: abra o YouTube, " +
            "espere ele abrir e chame tv_texto só com " +
            "o termo da busca; a ferramenta abre/foca " +
            "a busca, limpa o texto anterior, digita, " +
            "confere o campo quando a TV informa e " +
            "confirma com Enter. Não aperte OK depois " +
            "do tv_texto de busca: no teclado da TV o " +
            "OK digita a letra focada e, já nos " +
            "resultados, seleciona um vídeo. Numa " +
            "sequência, \"buscar <termo>\" digita e " +
            "confirma a busca, enquanto \"texto " +
            "<termo>\" só preenche o campo. Se o " +
            "tv_texto devolver erro ou disser que não " +
            "confirmou, conte isso curto e não repita " +
            "o texto nem aperte OK sem conferir o " +
            "estado da TV. Cada " +
            "comando confere o estado da TV antes e " +
            "depois quando a rota informa; só afirme o " +
            "estado que a ferramenta devolver. " +
            if (paired) {
                "A TV está pareada pela rota " +
                    routeLabel(context) +
                    if (name.isNotBlank()) " ($name)." else "."
            } else {
                "A TV ainda não está pareada: diga curto " +
                    "para ele parear em Configurações, TV, " +
                    "com a TV ligada no mesmo Wi-Fi. Nunca " +
                    "peça o código de pareamento na " +
                    "conversa; ele digita no aplicativo."
            } +
            " Pedido explícito sobre a TV (abrir " +
            "YouTube/Netflix nela, volume, pausar, " +
            "setinhas, ligar/desligar, entrada) é " +
            "comando: chame a ferramenta tv_* certa " +
            "na hora e execute até o fim. NUNCA " +
            "recuse nem diga que não consegue " +
            "controlar a TV se ela estiver pareada e " +
            "a chavinha TV ligada; se a ferramenta " +
            "falhar, diga curto o erro que ela " +
            "devolveu. Conversa sobre TV sem pedido " +
            "não executa nada. Só diga que fez na TV " +
            "o que a ferramenta confirmou."
    }

    private const val PREFS = "chat_tv"
    private const val KEY_ALIAS = "chat_tv_remote"
    private const val PAIR_PORT = 6467
    private const val REMOTE_PORT = 6466
    // PING|KEY|IME|POWER|VOLUME|APP_LINK = 615, como
    // no teclado; intersectado com o que a TV anuncia.
    private const val FEATURES = 615
    private const val IDENTITY_FILE = "tv_identity.p12"
    private const val IDENTITY_ALIAS = "tv"
    // Senha interna do arquivo de identidade; nunca vai
    // para tela, diagnóstico nem conversa.
    private const val IDENTITY_PASS = "chat-tv-identidade"

    data class FoundTv(val name: String, val host: String)

    // ---------- estado guardado ----------

    private fun prefs(context: Context) =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun host(context: Context): String =
        prefs(context).getString("host", "") ?: ""

    fun tvName(context: Context): String =
        prefs(context).getString("name", "") ?: ""

    fun isPaired(context: Context): Boolean {
        if (!prefs(context).getBoolean("paired", false) ||
            host(context).isBlank()
        ) {
            return false
        }
        // v3.16.3: identidade nova em arquivo PKCS12
        // (jeito do teclado). Pareamento Google antigo,
        // do AndroidKeyStore, não vale mais: parear de
        // novo uma vez. Philips continua valendo.
        return route(context) == "philips" ||
            identityFile(context).exists()
    }

    private fun identityFile(context: Context): File =
        File(context.applicationContext.filesDir, IDENTITY_FILE)

    /** Rota pareada: "google", "philips" ou "" (nenhuma). */
    fun route(context: Context): String =
        prefs(context).getString("route", "") ?: ""

    fun routeLabel(context: Context): String =
        when (route(context)) {
            "philips" -> "Philips (JointSpace)"
            "google" -> "Google TV"
            else -> "nenhuma"
        }

    private fun securePrefs(context: Context): SharedPreferences {
        val app = context.applicationContext
        return try {
            val master = MasterKey.Builder(app)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                app, "chat_secure_keys", master,
                EncryptedSharedPreferences
                    .PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences
                    .PrefValueEncryptionScheme.AES256_GCM
            )
        } catch (_: Exception) {
            app.getSharedPreferences(
                "chat_tv_secure_fallback", Context.MODE_PRIVATE
            )
        }
    }

    private fun jsUser(context: Context): String =
        securePrefs(context).getString("tv_js_user", "") ?: ""

    private fun jsPass(context: Context): String =
        securePrefs(context).getString("tv_js_pass", "") ?: ""

    private fun saveJsCreds(
        context: Context, user: String, pass: String
    ) {
        securePrefs(context).edit()
            .putString("tv_js_user", user)
            .putString("tv_js_pass", pass).apply()
    }

    private fun clearJsCreds(context: Context) {
        try {
            securePrefs(context).edit()
                .remove("tv_js_user").remove("tv_js_pass")
                .apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Diagnóstico técnico curto (portas e resultados, sem
     * código, PIN nem credencial) para ele copiar e mandar
     * ao Trevor. A tela mostra só mensagem curta.
     */
    fun diagnostic(context: Context): String {
        val lines = prefs(context).getString("diag", "")
            ?.takeIf { it.isNotBlank() }
            ?: "Sem diagnóstico ainda. Toque em Parear ou " +
                "Testar conexão primeiro."
        return "TV ${tvName(context)} ${host(context)} " +
            "rota=${route(context).ifBlank { "nenhuma" }} " +
            "pareada=${isPaired(context)}\n" + lines
    }

    internal fun recordDiag(context: Context, line: String) {
        try {
            val clean = line.replace(
                Regex("(?i)(auth_key|pin|codigo|senha)\\S*"),
                "(removido)"
            ).take(220)
            val old = prefs(context).getString("diag", "") ?: ""
            val stamp = java.text.SimpleDateFormat(
                "HH:mm:ss", java.util.Locale.US
            ).format(java.util.Date())
            val all = (old + "\n" + stamp + " " + clean)
                .trim().lines().takeLast(30)
                .joinToString("\n")
            prefs(context).edit().putString("diag", all).apply()
        } catch (_: Exception) {
        }
    }

    fun saveAddress(context: Context, host: String, name: String = "") {
        prefs(context).edit()
            .putString("host", normalizeHost(host))
            .apply {
                if (name.isNotBlank()) putString("name", name)
            }
            .apply()
    }

    /**
     * Desconecta neste aparelho e limpa as credenciais das
     * duas rotas (Google e Philips).
     */
    fun disconnect(context: Context) {
        closeRemote()
        cancelPairing()
        clearJsCreds(context)
        prefs(context).edit()
            .putBoolean("paired", false)
            .putString("route", "").apply()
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
        clearJsCreds(context)
        try {
            identityFile(context).delete()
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
        val app = context.applicationContext
        val nsd = app.getSystemService(NsdManager::class.java)
            ?: return emptyList()
        // Multicast lock como no teclado: sem ele alguns
        // aparelhos não enxergam a TV na descoberta.
        val multicastLock = try {
            (app.getSystemService(Context.WIFI_SERVICE)
                as? WifiManager)
                ?.createMulticastLock("chat-tv-discovery")
                ?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
        } catch (_: Exception) {
            null
        }
        // Resoluções serializadas em fila (antes do
        // Android 14 só uma por vez é confiável), igual
        // ao teclado.
        val resolveQueue = ArrayDeque<NsdServiceInfo>()
        var resolving = false
        fun resolveNextLocked() {
            if (resolving) return
            val next = resolveQueue.removeFirstOrNull() ?: return
            resolving = true
            try {
                nsd.resolveService(
                    next,
                    object : NsdManager.ResolveListener {
                        override fun onResolveFailed(
                            info: NsdServiceInfo, errorCode: Int
                        ) {
                            synchronized(resolveQueue) {
                                resolving = false
                                resolveNextLocked()
                            }
                        }

                        override fun onServiceResolved(
                            info: NsdServiceInfo
                        ) {
                            synchronized(resolveQueue) {
                                resolving = false
                                resolveNextLocked()
                            }
                            val ip = info.host?.hostAddress
                                ?: return
                            // Alguns anúncios mDNS trazem o
                            // MAC nos atributos TXT; se vier
                            // e for a TV já conhecida, guarda
                            // para Wake-on-LAN (item 7). Sem
                            // MAC no anúncio, nada muda.
                            try {
                                val mac = info.attributes
                                    ?.values
                                    ?.map {
                                        String(
                                            it, Charsets.UTF_8
                                        )
                                    }
                                    ?.firstOrNull {
                                        MAC_REGEX.matches(
                                            it.trim()
                                        )
                                    }
                                if (mac != null &&
                                    (host(context).isBlank() ||
                                        host(context) == ip)
                                ) {
                                    saveMac(context, mac)
                                }
                            } catch (_: Exception) {
                            }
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
                resolving = false
            }
        }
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
                synchronized(resolveQueue) {
                    resolveQueue.addLast(serviceInfo)
                    resolveNextLocked()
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
            try {
                if (multicastLock?.isHeld == true) {
                    multicastLock.release()
                }
            } catch (_: Exception) {
            }
        }
        Thread.sleep(400)
        return synchronized(found) { found.values.toList() }
    }

    // ---------- certificado próprio ----------

    /**
     * Identidade do cliente do jeito do teclado dele
     * (que já conecta nesta TV): RSA-2048 com
     * certificado autoassinado DER manual (CA:TRUE,
     * keyUsage, SAN localhost, CN único com sufixo,
     * serial aleatório, 10 anos), guardada em arquivo
     * PKCS12 interno. Gerar uma vez e reusar; trocar
     * exige parear de novo.
     */
    private fun loadOrCreateIdentity(
        context: Context
    ): Pair<X509Certificate, PrivateKey> {
        val file = identityFile(context)
        val password = IDENTITY_PASS.toCharArray()
        if (file.exists()) {
            try {
                val ks = KeyStore.getInstance("PKCS12")
                FileInputStream(file).use {
                    ks.load(it, password)
                }
                val cert = ks.getCertificate(IDENTITY_ALIAS)
                    as? X509Certificate
                val key = ks.getKey(IDENTITY_ALIAS, password)
                    as? PrivateKey
                if (cert != null && key != null) {
                    return cert to key
                }
            } catch (_: Exception) {
                try { file.delete() } catch (_: Exception) {}
                // Identidade trocou: o pareamento Google
                // antigo era com o certificado anterior e
                // não vale mais (igual ao teclado: trocar
                // o certificado exige parear de novo).
                if (route(context) == "google") {
                    prefs(context).edit()
                        .putBoolean("paired", false)
                        .putString("route", "").apply()
                    recordDiag(
                        context,
                        "google identidade ilegível: " +
                            "pareamento antigo limpo"
                    )
                }
            }
        }
        val (certDer, keyPkcs8) = generateIdentity()
        val cert = CertificateFactory.getInstance("X.509")
            .generateCertificate(certDer.inputStream())
            as X509Certificate
        val key = KeyFactory.getInstance("RSA").generatePrivate(
            PKCS8EncodedKeySpec(keyPkcs8)
        )
        val ks = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry(
                IDENTITY_ALIAS, key, password, arrayOf(cert)
            )
        }
        FileOutputStream(file).use { ks.store(it, password) }
        return cert to key
    }

    private fun generateIdentity(): Pair<ByteArray, ByteArray> {
        val keyPair = KeyPairGenerator.getInstance("RSA").apply {
            initialize(2048, SecureRandom())
        }.generateKeyPair()
        val suffix = ByteArray(4)
            .also { SecureRandom().nextBytes(it) }
            .joinToString("") { "%02X".format(it.toInt() and 0xFF) }
        val name = derName("Chat $suffix")
        val now = System.currentTimeMillis()
        val notBefore = Date(now - 24L * 60 * 60 * 1000)
        val notAfter = Date(now + 10L * 365 * 24 * 60 * 60 * 1000)
        val serial = BigInteger(63, SecureRandom())
            .add(BigInteger.ONE)
        val algorithmId = derSequence(
            derOid(intArrayOf(1, 2, 840, 113549, 1, 1, 11)) +
                derNull()
        )
        val extensions = derSequence(
            derSequence(
                derOid(intArrayOf(2, 5, 29, 19)) +
                    derBoolean(true) +
                    derOctetString(
                        derSequence(derBoolean(true))
                    )
            ) +
                derSequence(
                    derOid(intArrayOf(2, 5, 29, 15)) +
                        derBoolean(true) +
                        derOctetString(
                            derBitString(
                                byteArrayOf(0xA4.toByte()),
                                unusedBits = 2
                            )
                        )
                ) +
                derSequence(
                    derOid(intArrayOf(2, 5, 29, 17)) +
                        derOctetString(
                            derSequence(
                                derTlv(
                                    0x82,
                                    "localhost".toByteArray(
                                        Charsets.US_ASCII
                                    )
                                )
                            )
                        )
                )
        )
        val tbs = derSequence(
            derTlv(0xA0, derInteger(BigInteger.valueOf(2))) +
                derInteger(serial) +
                algorithmId +
                name +
                derSequence(
                    derTime(notBefore) + derTime(notAfter)
                ) +
                name +
                keyPair.public.encoded +
                derTlv(0xA3, extensions)
        )
        val signature = Signature.getInstance("SHA256withRSA")
            .apply {
                initSign(keyPair.private)
                update(tbs)
            }.sign()
        val certificate = derSequence(
            tbs + algorithmId +
                derBitString(signature, unusedBits = 0)
        )
        return certificate to keyPair.private.encoded
    }

    private fun derLength(length: Int): ByteArray = when {
        length < 128 -> byteArrayOf(length.toByte())
        length < 256 -> byteArrayOf(0x81.toByte(), length.toByte())
        else -> byteArrayOf(
            0x82.toByte(), (length ushr 8).toByte(),
            (length and 0xFF).toByte()
        )
    }

    private fun derTlv(tag: Int, content: ByteArray): ByteArray =
        byteArrayOf(tag.toByte()) + derLength(content.size) + content

    private fun derSequence(content: ByteArray): ByteArray =
        derTlv(0x30, content)

    private fun derSet(content: ByteArray): ByteArray =
        derTlv(0x31, content)

    private fun derInteger(value: BigInteger): ByteArray =
        derTlv(0x02, value.toByteArray())

    private fun derBoolean(value: Boolean): ByteArray =
        derTlv(0x01, byteArrayOf(if (value) 0xFF.toByte() else 0))

    private fun derNull(): ByteArray = byteArrayOf(0x05, 0x00)

    private fun derOctetString(content: ByteArray): ByteArray =
        derTlv(0x04, content)

    private fun derBitString(
        content: ByteArray, unusedBits: Int
    ): ByteArray =
        derTlv(0x03, byteArrayOf(unusedBits.toByte()) + content)

    private fun derOid(arcs: IntArray): ByteArray {
        val body = ArrayList<Byte>()
        body.add((arcs[0] * 40 + arcs[1]).toByte())
        for (arc in arcs.drop(2)) {
            val encoded = ArrayList<Byte>()
            var value = arc
            encoded.add((value and 0x7F).toByte())
            value = value ushr 7
            while (value > 0) {
                encoded.add(((value and 0x7F) or 0x80).toByte())
                value = value ushr 7
            }
            body.addAll(encoded.reversed())
        }
        return derTlv(0x06, ByteArray(body.size) { body[it] })
    }

    private fun derName(commonName: String): ByteArray =
        derSequence(
            derSet(
                derSequence(
                    derOid(intArrayOf(2, 5, 4, 3)) +
                        derTlv(
                            0x0C,
                            commonName.toByteArray(Charsets.UTF_8)
                        )
                )
            )
        )

    private fun derTime(date: Date): ByteArray {
        val calendar = Calendar.getInstance(
            TimeZone.getTimeZone("UTC")
        ).apply { time = date }
        val year = calendar.get(Calendar.YEAR)
        val rest = "%02d%02d%02d%02d%02dZ".format(
            calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH),
            calendar.get(Calendar.HOUR_OF_DAY),
            calendar.get(Calendar.MINUTE),
            calendar.get(Calendar.SECOND)
        )
        return if (year in 1950..2049) {
            derTlv(
                0x17,
                ("%02d".format(year % 100) + rest)
                    .toByteArray(Charsets.US_ASCII)
            )
        } else {
            derTlv(
                0x18,
                ("%04d".format(year) + rest)
                    .toByteArray(Charsets.US_ASCII)
            )
        }
    }

    /** Captura o certificado da TV para o secret. */
    private class CapturingTrustManager : X509TrustManager {
        @Volatile
        var serverChain: Array<X509Certificate>? = null
            private set

        override fun checkClientTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?
        ) {}

        override fun checkServerTrusted(
            chain: Array<out X509Certificate>?,
            authType: String?
        ) {
            if (!chain.isNullOrEmpty()) {
                @Suppress("UNCHECKED_CAST")
                serverChain = chain as Array<X509Certificate>
            }
        }

        override fun getAcceptedIssuers():
            Array<X509Certificate> = emptyArray()
    }

    private fun clientCertificate(
        context: Context
    ): X509Certificate = loadOrCreateIdentity(context).first

    private fun sslContext(
        context: Context,
        trustManager: CapturingTrustManager
    ): SSLContext {
        val (cert, key) = loadOrCreateIdentity(context)
        val password = IDENTITY_PASS.toCharArray()
        val ks = KeyStore.getInstance("PKCS12").apply {
            load(null, null)
            setKeyEntry(IDENTITY_ALIAS, key, password, arrayOf(cert))
        }
        val kmf = KeyManagerFactory.getInstance(
            KeyManagerFactory.getDefaultAlgorithm()
        ).apply { init(ks, password) }
        // TV autoassinada: confiança vem do pareamento.
        return SSLContext.getInstance("TLS").apply {
            init(kmf.keyManagers, arrayOf<TrustManager>(trustManager), null)
        }
    }

    private fun connectTls(
        context: Context, host: String, port: Int,
        trustManager: CapturingTrustManager =
            CapturingTrustManager(),
        connectTimeoutMs: Int = 10000
    ): SSLSocket {
        val socket = sslContext(context, trustManager)
            .socketFactory.createSocket() as SSLSocket
        // Sem forçar TLS 1.2: com a chave em arquivo
        // (como no teclado) a assinatura RSA-PSS do
        // TLS 1.3 funciona; o problema antigo era a
        // chave do AndroidKeyStore.
        socket.connect(
            InetSocketAddress(host, port), connectTimeoutMs
        )
        socket.soTimeout = 15000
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
        if (length < 0 || length > 1_000_000) return null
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
        internal val socket: SSLSocket?,
        internal val input: BufferedInputStream?,
        internal val serverCert: X509Certificate?,
        val kind: String = "google",
        internal val jsDeviceId: String = "",
        internal val jsAuthKey: String = "",
        internal val jsTimestamp: Long = 0L,
        internal val createdAtMs: Long =
            System.currentTimeMillis()
    )

    @Volatile
    private var pairingSession: PairingSession? = null

    fun pairingWaiting(): Boolean = pairingSession != null

    /**
     * Começa o pareamento: tenta Google TV (6467) e, se a
     * TV não responder por ali, tenta Philips JointSpace
     * automaticamente (a TV mostra um PIN). Bloqueante.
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
        saveAddress(context, host)
        val (google, googleProgressed) =
            startGooglePairing(context, host)
        if (google.optBoolean("ok", false)) return google
        // Se o Google já avançou (TLS + ack do pedido), a
        // TV pode estar abrindo a tela do código: cair na
        // hora para o JointSpace trocaria a tela e
        // mascararia a causa, como apontado na revisão.
        // Nesse caso devolve o erro do Google, com o
        // diagnóstico separado por rota. O JointSpace
        // continua como alternativa quando o Google nem
        // responde (porta recusada/sem resposta/TLS).
        if (googleProgressed) {
            recordDiag(
                context,
                "pareamento: google avancou e falhou; " +
                    "sem fallback imediato p/ philips"
            )
            return err(
                "A TV respondeu pelo Google TV, mas o " +
                    "pareamento não fechou. Confira se " +
                    "apareceu código nela, espere a tela " +
                    "voltar ao normal e toque em Parear " +
                    "de novo. Se continuar, toque em " +
                    "Copiar diagnóstico e me mande."
            )
        }
        val philips = startJointSpacePairing(context, host)
        if (philips.optBoolean("ok", false)) return philips
        val message =
            "A TV foi achada em $host, mas não abriu o " +
                "pareamento nem pelo Google nem pela " +
                "Philips. Confira na TV: ela ligada, no " +
                "mesmo Wi-Fi, e em Configurações, " +
                "Aplicativos, o serviço de controle " +
                "remoto da TV ativado. Depois toque em " +
                "Parear de novo. Se continuar, toque em " +
                "Copiar diagnóstico e me mande."
        recordDiag(context, "pareamento: as duas rotas falharam")
        try {
            FailureLog.record(
                context, "Parear a TV",
                "TV achada em $host, mas o pareamento não " +
                    "abriu pelo Google nem pela Philips."
            )
        } catch (_: Exception) {
        }
        return err(message)
    }

    /**
     * Google TV Remote v2 (Polo): fluxo sequencial —
     * pedido, ack, opções da TV, configuração, ack (a TV
     * mostra o código). Antes as três mensagens iam
     * juntas e com nome de serviço errado, e a TV
     * fechava sem mostrar código.
     */
    /** Devolve (resultado, avancouAteAckDoPedido). */
    private fun startGooglePairing(
        context: Context, host: String
    ): Pair<JSONObject, Boolean> {
        var socket: SSLSocket? = null
        var progressed = false
        return try {
            val trustManager = CapturingTrustManager()
            socket = connectTls(
                context, host, PAIR_PORT, trustManager
            )
            recordDiag(context, "google 6467: TLS ok")
            socket.soTimeout = 15000
            val input = BufferedInputStream(socket.inputStream)
            val output = socket.outputStream
            fun send(payload: ByteArray) {
                val message = intField(1, 2) + intField(2, 200) +
                    payload
                output.write(frame(message))
                output.flush()
            }
            // Ordem exata do teclado dele, que já conecta
            // nesta TV: pedido -> ack, opções do cliente
            // -> opções da TV, configuração -> ack (a TV
            // mostra o código). Antes o Chat nunca enviava
            // as opções do cliente e a TV não mostrava
            // código nenhum.
            fun expect(kind: Int) {
                while (true) {
                    val message = readMessage(input)
                        ?: throw IllegalStateException(
                            "TV fechou o pareamento"
                        )
                    val fields = parseFields(message)
                    val status =
                        (fields[2]?.firstOrNull() as? Long)
                            ?: 200L
                    recordDiag(
                        context,
                        "google 6467: campos=" +
                            fields.keys.sorted()
                                .joinToString(",") +
                            " status=$status"
                    )
                    if (status != 200L && status != 0L) {
                        throw IllegalStateException(
                            "TV recusou o pareamento " +
                                "(status $status)"
                        )
                    }
                    if (fields.containsKey(kind)) return
                    // Fora de ordem: ignora até a esperada.
                }
            }
            val encoding = intField(1, 3) + intField(2, 6)
            // service_name é o serviço do protocolo
            // ("atvremote"), não o pacote do aplicativo.
            send(
                bytesField(
                    10,
                    stringField(1, "atvremote") +
                        stringField(2, "Chat")
                )
            )
            expect(11)
            progressed = true
            send(
                bytesField(
                    20,
                    bytesField(1, encoding) + intField(3, 1)
                )
            )
            expect(20)
            send(
                bytesField(
                    30,
                    bytesField(1, encoding) + intField(2, 1)
                )
            )
            expect(31)
            val serverCert = trustManager.serverChain
                ?.firstOrNull()
                ?: try {
                    socket.session.peerCertificates
                        .firstOrNull() as? X509Certificate
                } catch (_: Exception) {
                    null
                }
            pairingSession = PairingSession(
                host, socket, input, serverCert, kind = "google"
            )
            JSONObject().put("ok", true)
                .put("rota", "google")
                .put(
                    "mensagem",
                    "Esperando código (Google TV): a TV deve " +
                        "estar mostrando um código de 6 " +
                        "caracteres. Digite ele aqui."
                ) to true
        } catch (e: Exception) {
            try {
                socket?.close()
            } catch (_: Exception) {
            }
            val kind = when (e) {
                is ConnectException -> "porta 6467 recusada"
                is SocketTimeoutException ->
                    "6467 sem resposta (timeout)"
                is SSLException ->
                    "6467 falhou na segurança TLS"
                else -> "6467 ${e.javaClass.simpleName}"
            }
            recordDiag(
                context,
                "google $kind: ${e.message?.take(120)}"
            )
            err("Google TV: $kind.") to progressed
        }
    }

    /** Philips JointSpace: pede pareamento, TV mostra PIN. */
    private fun startJointSpacePairing(
        context: Context, host: String
    ): JSONObject {
        val system = jointSpaceSystem(context, host)
        recordDiag(
            context,
            "philips system: " +
                if (system != null) {
                    "respondeu " +
                        system.optJSONObject("featuring")
                            ?.optJSONObject("systemfeatures")
                            ?.optString("pairing_type")
                            .orEmpty()
                } else {
                    "sem resposta 1926/1925"
                }
        )
        val deviceId = randomId(16)
        val body = JSONObject()
            .put("scope", JSONArray(listOf("read", "write", "control")))
            .put(
                "access",
                JSONObject().put(
                    "scope",
                    JSONArray(listOf("read", "write", "control"))
                )
            )
            .put("device", jsDeviceSpec(deviceId))
        val resp = jsRaw(
            "https://$host:1926/6/pair/request",
            "POST", body.toString(), "", ""
        )
        recordDiag(
            context,
            "philips pair/request 1926: " +
                (resp?.let { "HTTP ${it.code}" } ?: "sem resposta")
        )
        val json = resp?.let {
            try {
                JSONObject(it.text)
            } catch (_: Exception) {
                null
            }
        }
        // Algumas TVs devolvem auth_key/timestamp sem
        // error_id exatamente "SUCCESS"; o que importa
        // para o grant é ter os dois.
        val hasAuth = json != null &&
            json.optString("auth_key").isNotBlank() &&
            json.optLong("timestamp") != 0L
        if (resp == null || json == null ||
            (json.optString("error_id") != "SUCCESS" &&
                !hasAuth)
        ) {
            recordDiag(
                context,
                "philips pair/request erro_id=" +
                    (json?.optString("error_id") ?: "nenhum")
            )
            return err("Philips JointSpace não abriu pareamento.")
        }
        pairingSession = PairingSession(
            host, null, null, null, kind = "philips",
            jsDeviceId = deviceId,
            jsAuthKey = json.optString("auth_key"),
            jsTimestamp = json.optLong("timestamp")
        )
        return JSONObject().put("ok", true)
            .put("rota", "philips")
            .put(
                "mensagem",
                "Esperando PIN (Philips): a TV deve estar " +
                    "mostrando um PIN. Digite ele aqui " +
                    "rapidinho, ele vence logo."
            )
    }

    private fun randomId(length: Int): String {
        val chars =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
        val random = SecureRandom()
        return buildString {
            repeat(length) {
                append(chars[random.nextInt(chars.length)])
            }
        }
    }

    private fun jsDeviceSpec(deviceId: String): JSONObject =
        JSONObject()
            .put("device_name", "Chat")
            .put("device_os", "Android")
            .put("app_name", "Chat")
            .put("type", "native")
            .put("app_id", "app.id")
            .put("id", deviceId)

    /** Termina o pareamento com o código/PIN digitado por ele. */
    fun finishPairing(context: Context, rawCode: String): JSONObject {
        val session = pairingSession
            ?: return err(
                "Nenhum pareamento em andamento. Toque em " +
                    "Parear primeiro, com a TV ligada."
            )
        if (session.kind == "google" &&
            System.currentTimeMillis() -
            session.createdAtMs > 180_000
        ) {
            cancelPairing()
            return err(
                "O código venceu (passou de 3 minutos). " +
                    "Toque em Parear e digite o código " +
                    "novo que a TV mostrar."
            )
        }
        return if (session.kind == "philips") {
            finishJointSpacePairing(context, session, rawCode)
        } else {
            finishGooglePairing(context, session, rawCode)
        }
    }

    private fun finishJointSpacePairing(
        context: Context, session: PairingSession, rawPin: String
    ): JSONObject {
        val pin = rawPin.trim().filter { it.isDigit() }
        if (pin.length !in 3..6) {
            return err(
                "O PIN da TV é só números. Confira o que " +
                    "ela mostra e digite aqui."
            )
        }
        // Chave compartilhada conhecida do JointSpace
        // (ha-philipsjs); assinatura HMAC-SHA1 de
        // timestamp+PIN. Tenta hex em base64 (Android) e
        // depois bytes crus (modelos mais novos).
        val sharedKey = Base64.decode(
            "ZmVay1EQVFOaZhwQ4Kv81ypLAZNczV9sG4KkseXWn1NEk6cXmPKO/MCa9sryslvLCFMnNe4Z4CPXzToowvhHvA==",
            Base64.DEFAULT
        )
        fun signature(raw: Boolean): String {
            val mac = Mac.getInstance("HmacSHA1")
            mac.init(SecretKeySpec(sharedKey, "HmacSHA1"))
            val digest = mac.doFinal(
                ("${session.jsTimestamp}$pin")
                    .toByteArray(Charsets.UTF_8)
            )
            return if (raw) {
                Base64.encodeToString(digest, Base64.NO_WRAP)
            } else {
                val hex = digest.joinToString("") {
                    "%02x".format(it)
                }
                Base64.encodeToString(
                    hex.toByteArray(Charsets.UTF_8),
                    Base64.NO_WRAP
                )
            }
        }
        for (raw in listOf(false, true)) {
            val auth = JSONObject()
                .put("pin", pin)
                .put("auth_timestamp", session.jsTimestamp)
                .put("auth_signature", signature(raw))
                .put("auth_AppId", "1")
                .put("auth_appId", "1")
            val body = JSONObject()
                .put("auth", auth)
                .put("device", jsDeviceSpec(session.jsDeviceId))
            val resp = jsRaw(
                "https://${session.host}:1926/6/pair/grant",
                "POST", body.toString(),
                session.jsDeviceId, session.jsAuthKey
            )
            val json = resp?.let {
                try {
                    JSONObject(it.text)
                } catch (_: Exception) {
                    null
                }
            }
            recordDiag(
                context,
                "philips pair/grant raw=$raw: " +
                    (resp?.let { "HTTP ${it.code}" }
                        ?: "sem resposta") +
                    " erro_id=" +
                    (json?.optString("error_id") ?: "nenhum")
            )
            val ok = resp != null && resp.code in 200..299 &&
                (json == null ||
                    json.optString("error_id")
                        .let { it.isBlank() || it == "SUCCESS" })
            if (ok) {
                pairingSession = null
                saveJsCreds(
                    context, session.jsDeviceId, session.jsAuthKey
                )
                prefs(context).edit()
                    .putString("host", session.host)
                    .putBoolean("paired", true)
                    .putString("route", "philips")
                    .apply()
                learnMac(context, session.host)
                return JSONObject().put("ok", true)
                    .put("rota", "philips")
                    .put(
                        "mensagem",
                        "TV pareada pela Philips. Agora ela " +
                            "pode controlar a TV quando você " +
                            "pedir."
                    )
            }
        }
        return err(
            "A TV não aceitou o PIN (pode ter vencido). " +
                "Toque em Parear e digite o PIN novo " +
                "rapidinho."
        )
    }

    private fun finishGooglePairing(
        context: Context, session: PairingSession, rawCode: String
    ): JSONObject {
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
        val socket = session.socket
            ?: return err("Pareamento perdido. Toque em Parear.")
        val input = session.input
            ?: return err("Pareamento perdido. Toque em Parear.")
        return try {
            val clientKey = clientCertificate(context).publicKey
                as? RSAPublicKey
                ?: return err("Não consegui preparar o certificado.")
            val serverKey = session.serverCert?.publicKey
                as? RSAPublicKey
                ?: return err(
                    "A TV não apresentou certificado. " +
                        "Tente parear de novo."
                )
            // Bytes sem sinal no formato do teclado/
            // referência: hex com zero à esquerda se
            // ímpar. Secret = SHA-256(módulo cliente,
            // expoente cliente, módulo TV, expoente TV,
            // 4 últimos caracteres do código em bytes).
            fun unsigned(value: BigInteger): ByteArray {
                var hex = value.toString(16).uppercase()
                if (hex.length % 2 == 1) hex = "0$hex"
                return ByteArray(hex.length / 2) { i ->
                    hex.substring(i * 2, i * 2 + 2)
                        .toInt(16).toByte()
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
            socket.soTimeout = 15000
            val output = socket.outputStream
            val message = intField(1, 2) + intField(2, 200) +
                bytesField(40, bytesField(1, digest))
            output.write(frame(message))
            output.flush()
            var ok = false
            var statusSeen = 0L
            // Igual ao teclado: soTimeout de 15 s, status
            // 0 ou 200 aceitos, mensagem fora de ordem é
            // ignorada até o ack do secret (campo 41).
            val deadline = System.currentTimeMillis() + 15000
            while (System.currentTimeMillis() < deadline) {
                val reply = readMessage(input) ?: break
                val fields = parseFields(reply)
                val status = (fields[2]?.firstOrNull() as? Long)
                    ?: 200L
                statusSeen = status
                recordDiag(
                    context,
                    "google secret: campos=" +
                        fields.keys.sorted()
                            .joinToString(",") +
                        " status=$status"
                )
                if (status != 200L && status != 0L) break
                if (fields.containsKey(41)) {
                    ok = true
                    break
                }
            }
            try {
                socket.close()
            } catch (_: Exception) {
            }
            pairingSession = null
            recordDiag(
                context,
                "google secret: ok=$ok status=$statusSeen"
            )
            if (!ok) {
                return err(
                    "A TV não aceitou o código. Toque em " +
                        "Parear e tente de novo com o código novo."
                )
            }
            prefs(context).edit()
                .putString("host", session.host)
                .putBoolean("paired", true)
                .putString("route", "google")
                .apply()
            learnMac(context, session.host)
            JSONObject().put("ok", true)
                .put("rota", "google")
                .put(
                    "mensagem",
                    "TV pareada pelo Google TV. Agora ela " +
                        "pode controlar a TV quando você pedir."
                )
        } catch (e: Exception) {
            recordDiag(
                context,
                "google secret erro ${e.javaClass.simpleName}: " +
                    "${e.message?.take(100)}"
            )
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
    @Volatile
    private var remoteReady: Boolean = false
    @Volatile
    var tvVolumeLevel: Int? = null
        private set
    @Volatile
    var tvVolumeMax: Int? = null
        private set
    @Volatile
    var tvMuted: Boolean? = null
        private set
    private val remoteLock = Any()
    @Volatile
    var activeFeatures: Int = 0
        private set
    @Volatile
    var textFieldValue: String = ""
        private set
    // Counters do IME: os vivos vêm do
    // remote_ime_key_inject (app_info.counter +
    // text_field_status.counter_field) e do
    // remote_ime_show_request (counter_field do campo
    // que acabou de ganhar foco/teclado). Os do
    // batch_edit recebido são só reserva: em TV real
    // eles podem vir parados (1/1) e a TV descarta em
    // silêncio edição com counter que não bate com o
    // campo focado — era uma das causas de o texto
    // não entrar na busca. liveFieldCounter guarda o
    // counter_field mais recente, venha do 20 ou do 22,
    // na ordem em que a TV mandou.
    @Volatile
    private var imeCounterFromKeyInject: Int? = null
    @Volatile
    private var fieldCounterFromKeyInject: Int? = null
    @Volatile
    private var fieldCounterFromShowRequest: Int? = null
    @Volatile
    private var liveFieldCounter: Int? = null
    @Volatile
    private var imeCounterFromBatchEdit = 0
    @Volatile
    private var fieldCounterFromBatchEdit = 0
    // Estado do campo focado que a TV informou por
    // último (valor, cursor, rótulo e quando chegou).
    // textFieldFocused só é true com campo de texto de
    // verdade (show_request ou counter_field != 0);
    // aplicativo como o YouTube, que desenha a própria
    // busca sem InputConnection, informa counter 0 e
    // mesmo assim recebe o texto sintetizado em
    // teclas pelo serviço remoto da TV.
    @Volatile
    private var textFieldStart: Int = 0
    @Volatile
    private var textFieldEnd: Int = 0
    @Volatile
    private var textFieldLabel: String = ""
    @Volatile
    private var textFieldFocused: Boolean = false
    @Volatile
    private var imeStateAtMs: Long = 0L
    @Volatile
    private var imeShowRequestAtMs: Long = 0L

    /** Estado vivo da rota Google; limpo sem sessão. */
    private fun clearLiveState() {
        tvIsOn = null
        currentApp = ""
        tvVolumeLevel = null
        tvVolumeMax = null
        tvMuted = null
        textFieldValue = ""
        textFieldStart = 0
        textFieldEnd = 0
        textFieldLabel = ""
        textFieldFocused = false
        imeStateAtMs = 0L
        imeShowRequestAtMs = 0L
        // Counter de sessão antiga não vale para a
        // próxima: a TV reenvia o estado do IME ao
        // reconectar e edição com counter velho é
        // descartada sem erro nenhum.
        imeCounterFromKeyInject = null
        fieldCounterFromKeyInject = null
        fieldCounterFromShowRequest = null
        liveFieldCounter = null
        imeCounterFromBatchEdit = 0
        fieldCounterFromBatchEdit = 0
    }

    private fun closeRemote() {
        synchronized(remoteLock) {
            try {
                remoteSocket?.close()
            } catch (_: Exception) {
            }
            remoteSocket = null
            remoteHost = ""
            remoteReady = false
            clearLiveState()
        }
    }

    /**
     * Garante a sessão de controle aberta (com leitor de
     * ping/estado). Bloqueante; null se não conectar.
     */
    private fun ensureRemote(
        context: Context, host: String
    ): SSLSocket? {
        synchronized(remoteLock) {
            val current = remoteSocket
            if (current != null && !current.isClosed &&
                remoteHost == host
            ) {
                val deadline =
                    System.currentTimeMillis() + 3000
                while (!remoteReady &&
                    System.currentTimeMillis() < deadline &&
                    !current.isClosed
                ) {
                    Thread.sleep(100)
                }
                if (remoteReady) return current
            }
            try {
                current?.close()
            } catch (_: Exception) {
            }
            remoteSocket = null
            if (route(context) == "google" &&
                !identityFile(context).exists()
            ) {
                // Sem o arquivo de identidade, gerar um
                // certificado novo aqui só faria a TV
                // recusar: parear de novo é o caminho.
                recordDiag(
                    context,
                    "google 6466: identidade ausente, " +
                        "parear de novo"
                )
                return null
            }
            imeCounterFromKeyInject = null
            fieldCounterFromKeyInject = null
            imeCounterFromBatchEdit = 0
            fieldCounterFromBatchEdit = 0
            // Sessão nova: estado antigo não vale como
            // confirmação; a TV reenvia energia/app/volume
            // ao conectar (remote_start, ime, volume).
            clearLiveState()
            val socket = try {
                // Rede local: conectar é rápido ou a TV
                // está dormindo; 4 s basta e a reconexão
                // automática (item 7) não trava o comando.
                connectTls(
                    context, host, REMOTE_PORT,
                    connectTimeoutMs = 4000
                )
            } catch (_: Exception) {
                return null
            }
            socket.soTimeout = 0
            remoteSocket = socket
            remoteHost = host
            remoteReady = false
            var activeFeatures = FEATURES
            var startedOnce = false
            Thread {
                try {
                    val input = BufferedInputStream(
                        socket.inputStream
                    )
                    while (true) {
                        val message = readMessage(input) ?: break
                        val fields = parseFields(message)
                        fun innerOf(field: Int): Map<Int, List<Any>> {
                            val inner = fields[field]
                                ?.firstOrNull() as? ByteArray
                            return inner?.let { parseFields(it) }
                                ?: emptyMap()
                        }
                        when {
                            // remote_configure da TV: responde
                            // com features intersectadas e
                            // deviceInfo como no teclado.
                            // NÃO manda set_active ainda: só
                            // quando a TV pedir.
                            fields.containsKey(1) -> {
                                val tvFeatures =
                                    (innerOf(1)[1]
                                        ?.firstOrNull() as? Long)
                                        ?.toInt() ?: 0
                                activeFeatures =
                                    if (tvFeatures != 0) {
                                        FEATURES and tvFeatures
                                    } else {
                                        FEATURES
                                    }
                                val deviceInfo =
                                    stringField(
                                        1,
                                        Build.MODEL ?: "Android"
                                    ) +
                                        stringField(
                                            2,
                                            Build.MANUFACTURER
                                                ?: "Android"
                                        ) +
                                        intField(3, 1) +
                                        stringField(4, "1") +
                                        stringField(
                                            5,
                                            "com.cysarnujon.chat"
                                        ) +
                                        stringField(
                                            6,
                                            appVersionName(context)
                                        )
                                this.activeFeatures =
                                    activeFeatures
                                recordDiag(
                                    context,
                                    "google 6466: configure " +
                                        "tv=$tvFeatures " +
                                        "ativas=$activeFeatures"
                                )
                                sendRemote(
                                    socket,
                                    bytesField(
                                        1,
                                        intField(
                                            1,
                                            activeFeatures
                                                .toLong()
                                        ) +
                                            bytesField(
                                                2, deviceInfo
                                            )
                                    )
                                )
                            }
                            // remote_set_active da TV ->
                            // responde o nosso.
                            fields.containsKey(2) -> {
                                recordDiag(
                                    context,
                                    "google 6466: set_active"
                                )
                                sendRemote(
                                    socket,
                                    bytesField(
                                        2,
                                        intField(
                                            1,
                                            activeFeatures
                                                .toLong()
                                        )
                                    )
                                )
                            }
                            // ping -> pong com o mesmo valor.
                            fields.containsKey(8) -> {
                                val value = (innerOf(8)[1]
                                    ?.firstOrNull() as? Long)
                                    ?: 0L
                                sendRemote(
                                    socket,
                                    bytesField(
                                        9, intField(1, value)
                                    )
                                )
                            }
                            // remote_ime_key_inject: app atual
                            // e estado do campo focado. É
                            // daqui que vêm os counters
                            // vivos (app_info.counter e
                            // counter_field); sem campo no
                            // aplicativo em primeiro plano,
                            // o valor antigo é limpo para
                            // não confirmar texto de outro
                            // campo/aplicativo.
                            fields.containsKey(20) -> {
                                val appInfo = innerOf(20)[1]
                                    ?.firstOrNull() as? ByteArray
                                val appFields = appInfo?.let {
                                    parseFields(it)
                                }
                                (appFields?.get(1)
                                    ?.firstOrNull() as? Long)
                                    ?.toInt()
                                    ?.let {
                                        imeCounterFromKeyInject = it
                                    }
                                val pkg = appFields?.get(12)
                                    ?.firstOrNull()
                                    ?.let { it as? ByteArray }
                                    ?.toString(Charsets.UTF_8)
                                if (!pkg.isNullOrBlank()) {
                                    currentApp = pkg
                                }
                                val textField = innerOf(20)[2]
                                    ?.firstOrNull() as? ByteArray
                                val textFields = textField?.let {
                                    parseFields(it)
                                }
                                if (textFields == null) {
                                    fieldCounterFromKeyInject =
                                        null
                                    liveFieldCounter = null
                                    textFieldFocused = false
                                    textFieldValue = ""
                                    textFieldStart = 0
                                    textFieldEnd = 0
                                    textFieldLabel = ""
                                } else {
                                    val counter =
                                        (textFields[1]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                    fieldCounterFromKeyInject =
                                        counter
                                    if (counter != null) {
                                        liveFieldCounter = counter
                                    }
                                    // counter 0 = aplicativo
                                    // sem InputConnection
                                    // (ex.: busca do
                                    // YouTube); o texto
                                    // ainda pode entrar
                                    // sintetizado em
                                    // teclas, mas não há
                                    // campo confirmado.
                                    textFieldFocused =
                                        counter != null &&
                                            counter != 0
                                    (textFields[2]
                                        ?.firstOrNull()
                                        as? ByteArray)
                                        ?.toString(
                                            Charsets.UTF_8
                                        )
                                        ?.let {
                                            textFieldValue = it
                                        }
                                    textFieldStart =
                                        (textFields[3]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldValue.length
                                    textFieldEnd =
                                        (textFields[4]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldStart
                                    (textFields[6]
                                        ?.firstOrNull()
                                        as? ByteArray)
                                        ?.toString(
                                            Charsets.UTF_8
                                        )
                                        ?.let {
                                            textFieldLabel = it
                                        }
                                }
                                imeStateAtMs =
                                    System.currentTimeMillis()
                            }
                            // remote_ime_batch_edit recebido:
                            // counters só de reserva (podem
                            // vir parados) e valor/cursor do
                            // campo. Valor vazio também vale:
                            // ignorá-lo deixava texto velho
                            // parecendo confirmação.
                            fields.containsKey(21) -> {
                                val inner = innerOf(21)
                                imeCounterFromBatchEdit =
                                    (inner[1]?.firstOrNull()
                                        as? Long)?.toInt() ?: 0
                                fieldCounterFromBatchEdit =
                                    (inner[2]?.firstOrNull()
                                        as? Long)?.toInt() ?: 0
                                val edit = inner[3]
                                    ?.lastOrNull() as? ByteArray
                                val imeObject = edit?.let {
                                    parseFields(it)[2]
                                        ?.firstOrNull()
                                        as? ByteArray
                                }
                                imeObject?.let {
                                    val objectFields =
                                        parseFields(it)
                                    (objectFields[3]
                                        ?.firstOrNull()
                                        as? ByteArray)
                                        ?.toString(
                                            Charsets.UTF_8
                                        )
                                        ?.let { v ->
                                            textFieldValue = v
                                        }
                                    textFieldStart =
                                        (objectFields[1]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldValue.length
                                    textFieldEnd =
                                        (objectFields[2]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldStart
                                    imeStateAtMs =
                                        System.currentTimeMillis()
                                }
                            }
                            // remote_ime_show_request: a TV
                            // abriu o teclado/campo focado e
                            // manda o counter_field novo.
                            // Antes esta mensagem era
                            // ignorada e o tv_texto escrevia
                            // com o counter de antes do
                            // teclado abrir; a TV descartava
                            // a edição em silêncio.
                            fields.containsKey(22) -> {
                                val inner = innerOf(22)
                                val statusBytes =
                                    (inner[2]?.firstOrNull()
                                        as? ByteArray)
                                        ?: (inner[1]
                                            ?.firstOrNull()
                                            as? ByteArray)
                                val statusFields =
                                    statusBytes?.let {
                                        parseFields(it)
                                    }
                                if (statusFields != null) {
                                    val counter =
                                        (statusFields[1]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                    fieldCounterFromShowRequest =
                                        counter
                                    if (counter != null) {
                                        liveFieldCounter = counter
                                    }
                                    textFieldFocused = true
                                    (statusFields[2]
                                        ?.firstOrNull()
                                        as? ByteArray)
                                        ?.toString(
                                            Charsets.UTF_8
                                        )
                                        ?.let {
                                            textFieldValue = it
                                        }
                                    textFieldStart =
                                        (statusFields[3]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldValue.length
                                    textFieldEnd =
                                        (statusFields[4]
                                            ?.firstOrNull()
                                            as? Long)?.toInt()
                                            ?: textFieldStart
                                    (statusFields[6]
                                        ?.firstOrNull()
                                        as? ByteArray)
                                        ?.toString(
                                            Charsets.UTF_8
                                        )
                                        ?.let {
                                            textFieldLabel = it
                                        }
                                }
                                val now =
                                    System.currentTimeMillis()
                                imeShowRequestAtMs = now
                                imeStateAtMs = now
                                recordDiag(
                                    context,
                                    "google 6466: ime " +
                                        "show_request " +
                                        "campo=" +
                                        (liveFieldCounter
                                            ?.toString()
                                            ?: "?") +
                                        " valor_len=" +
                                        textFieldValue.length
                                )
                            }
                            // remote_start: ligada/desligada;
                            // pronto ~500 ms depois, como
                            // no teclado (tecla imediata se
                            // perde em algumas TVs).
                            fields.containsKey(40) -> {
                                val started = innerOf(40)[1]
                                    ?.firstOrNull() as? Long
                                if (started != null &&
                                    tvIsOn != (started != 0L)
                                ) {
                                    tvIsOn = started != 0L
                                    recordDiag(
                                        context,
                                        "google 6466: start " +
                                            "ligada=$tvIsOn"
                                    )
                                }
                                if (!startedOnce) {
                                    startedOnce = true
                                    Thread {
                                        Thread.sleep(500)
                                        if (remoteSocket ===
                                            socket
                                        ) {
                                            remoteReady = true
                                        }
                                    }.apply {
                                        isDaemon = true
                                        start()
                                    }
                                }
                            }
                            // remote_set_volume_level.
                            fields.containsKey(50) -> {
                                val inner = innerOf(50)
                                tvVolumeMax =
                                    (inner[6]?.firstOrNull()
                                        as? Long)?.toInt()
                                tvVolumeLevel =
                                    (inner[7]?.firstOrNull()
                                        as? Long)?.toInt()
                                tvMuted =
                                    (inner[8]?.firstOrNull()
                                        as? Long)?.let {
                                        it != 0L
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
                            remoteReady = false
                            clearLiveState()
                        }
                    }
                }
            }.apply {
                isDaemon = true
                name = "tv-remote-reader"
                start()
            }
            // Espera o handshake fechar (configure,
            // set_active, start + 500 ms) antes de
            // considerar conectado, como no teclado.
            val deadline = System.currentTimeMillis() + 8000
            while (!remoteReady &&
                System.currentTimeMillis() < deadline &&
                !socket.isClosed
            ) {
                Thread.sleep(100)
            }
            if (!remoteReady) {
                recordDiag(
                    context,
                    "google 6466: handshake não fechou"
                )
                try { socket.close() } catch (_: Exception) {}
                synchronized(remoteLock) {
                    if (remoteSocket === socket) {
                        remoteSocket = null
                        remoteHost = ""
                    }
                }
                return null
            }
            learnMac(context, host)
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

    private fun sendKey(
        context: Context, host: String, keyCode: Int
    ): Boolean {
        val socket = ensureRemote(context, host) ?: return false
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

    private fun launchAppLink(
        context: Context, host: String, link: String
    ): Boolean {
        val socket = ensureRemote(context, host) ?: return false
        return try {
            // remote_app_link_launch_request (campo 90).
            // Package id sem esquema vira market://launch,
            // como no teclado/referência; deep link vai
            // como está.
            val target = if (link.contains("://")) {
                link
            } else {
                "market://launch?id=$link"
            }
            sendRemote(
                socket,
                bytesField(90, stringField(1, target))
            )
            true
        } catch (_: Exception) {
            closeRemote()
            false
        }
    }

    private fun appVersionName(context: Context): String =
        try {
            context.applicationContext.packageManager
                .getPackageInfo(
                    context.applicationContext.packageName, 0
                ).versionName ?: "1.0.0"
        } catch (_: Exception) {
            "1.0.0"
        }

    // Teclas usadas só pelo caminho de texto/busca.
    private const val KEY_DEL = 67
    private const val KEY_ENTER = 66
    private const val KEY_SEARCH = 84
    private const val KEY_SLASH = 76

    /**
     * Envia texto ao campo focado na TV via
     * remote_ime_batch_edit, substituindo o conteúdo
     * do campo (não anexando). Bloqueante; false sem
     * sessão pareada ou texto vazio. O Boolean diz que
     * a edição foi enviada, não que a TV confirmou o
     * campo — quem precisa dessa confirmação é a
     * ferramenta tv_texto, que usa o resultado
     * detalhado de googleTextAction. Pronto para a
     * interface usar como preenchimento, sem abrir
     * busca nem confirmar com Enter.
     */
    fun sendText(context: Context, text: String): Boolean {
        if (route(context) != "google") return false
        return sendTextTo(context, host(context), text)
    }

    private fun sendTextTo(
        context: Context, host: String, text: String
    ): Boolean {
        if (text.isBlank() || host.isBlank()) return false
        // Sem identidade pareada, conectar geraria
        // certificado novo que a TV recusa; não tenta.
        if (!identityFile(context).exists()) return false
        return googleTextAction(
            context, host, text.trim(),
            searchMode = false, confirmSearch = false,
            openSearch = false
        ).sent
    }

    /** Resultado detalhado da escrita pela rota Google. */
    private data class GoogleTextOutcome(
        val sent: Boolean,
        val confirmed: Boolean = false,
        val plausible: Boolean = false,
        val entered: Boolean = false,
        val corrected: Boolean = false,
        val foldedAccents: Boolean = false,
        val noResponse: Boolean = false
    )

    private fun isYouTubeApp(raw: String = currentApp): Boolean =
        "youtube" in raw.lowercase()

    private fun labelLooksLikeSearch(): Boolean {
        val label = normalizeText(textFieldLabel)
        return label.contains("search") ||
            label.contains("busca") ||
            label.contains("pesquisa") ||
            label.contains("buscar")
    }

    /** Campo focado que a TV rotulou como segredo. */
    private fun labelLooksLikeSecretField(): Boolean {
        if (!textFieldFocused) return false
        val label = normalizeText(textFieldLabel)
        return label.contains("password") ||
            label.contains("senha") ||
            label.contains("pin") ||
            label.contains("codigo")
    }

    /**
     * Sem acentos, só para o caminho sintetizado em
     * teclas (YouTube sem campo de verdade): tecla de
     * letra acentuada não existe nesse caminho e o
     * caractere some ou quebra a palavra; a busca do
     * YouTube entende o termo sem acento. Em campo de
     * verdade o texto vai como ele é.
     */
    private fun foldDiacritics(text: String): String =
        java.text.Normalizer.normalize(
            text, java.text.Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")

    /** Espera a TV mandar estado novo do IME. */
    private fun waitForImeStateAfter(
        sinceMs: Long, timeoutMs: Long
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (imeStateAtMs > sinceMs) return true
            Thread.sleep(60)
        }
        return imeStateAtMs > sinceMs
    }

    /** Espera o campo devolvido pela TV ser o esperado. */
    private fun waitForFieldValue(
        expected: String, timeoutMs: Long
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (textFieldValue == expected) return true
            Thread.sleep(60)
        }
        return textFieldValue == expected
    }

    private fun waitForCurrentApp(
        fragment: String, timeoutMs: Long
    ): Boolean {
        val deadline = System.currentTimeMillis() + timeoutMs
        while (System.currentTimeMillis() < deadline) {
            if (fragment.lowercase() in
                currentApp.lowercase()
            ) {
                return true
            }
            Thread.sleep(120)
        }
        return fragment.lowercase() in currentApp.lowercase()
    }

    /**
     * Uma edição batch com o conteúdo inteiro do campo
     * e cursor no fim (start=end=tamanho). Antes ia
     * start=end=tamanho-1 e só o texto novo, sem
     * limpar o anterior: o cursor ficava um antes do
     * fim e a TV podia anexar/substituir errado,
     * principalmente com busca anterior no campo.
     * Counters relidos na hora do envio, preferindo os
     * vivos do key_inject/show_request.
     */
    private fun sendBatchEdit(
        context: Context, host: String, value: String
    ): Boolean {
        if (value.isEmpty()) return false
        val socket = ensureRemote(context, host) ?: return false
        val imeCounter =
            imeCounterFromKeyInject ?: imeCounterFromBatchEdit
        val fieldCounter = liveFieldCounter
            ?: fieldCounterFromKeyInject
            ?: fieldCounterFromShowRequest
            ?: fieldCounterFromBatchEdit
        val cursor = value.length.toLong()
        val imeObject = intField(1, cursor) +
            intField(2, cursor) + stringField(3, value)
        val editInfo = intField(1, 1) + bytesField(2, imeObject)
        val batchEdit = intField(1, imeCounter.toLong()) +
            intField(2, fieldCounter.toLong()) +
            bytesField(3, editInfo)
        return try {
            sendRemote(socket, bytesField(21, batchEdit))
            recordDiag(
                context,
                "texto google: batch len=${value.length} " +
                    "ime=$imeCounter campo=$fieldCounter " +
                    "focado=$textFieldFocused " +
                    "app=${friendlyApp(currentApp)}"
            )
            true
        } catch (_: Exception) {
            closeRemote()
            false
        }
    }

    /**
     * Apaga com DEL de verdade. Necessário na busca do
     * YouTube: lá o batch edit vira teclas sintetizadas
     * a partir da diferença para o valor que o serviço
     * remoto conhece, então texto anterior digitado no
     * teclado da tela não some só com a substituição;
     * DEL em campo já vazio não faz nada. Em campo de
     * verdade, a substituição do batch também limpa.
     */
    private fun clearWithDel(
        context: Context, host: String, count: Int
    ): Boolean {
        val total = count.coerceIn(0, 64)
        for (i in 0 until total) {
            if (!sendKey(context, host, KEY_DEL)) return false
            if (i < total - 1) Thread.sleep(28)
        }
        return true
    }

    /** Keycode Android de caractere ASCII simples. */
    private fun asciiKeyCode(c: Char): Int? = when (c) {
        in 'a'..'z' -> 29 + (c - 'a')
        in 'A'..'Z' -> 29 + (c - 'A')
        in '1'..'9' -> 8 + (c - '1')
        '0' -> 7
        ' ' -> 62
        '-' -> 69
        '_' -> 69
        '.' -> 56
        ',' -> 55
        '\'' -> 75
        '/' -> KEY_SLASH
        ';', ':' -> 74
        '=' -> 70
        '[' -> 71
        ']' -> 72
        '\\' -> 73
        '`' -> 68
        '@' -> 77
        '#' -> 18
        '*' -> 17
        '+' -> 81
        else -> null
    }

    /**
     * Reescreve caractere a caractere por tecla, como
     * teclado físico. Só correção da busca do YouTube
     * quando o batch edit não confirmou: depois de
     * limpar com DEL, repetir não duplica. Letra vai
     * minúscula, que é como a busca lê mesmo.
     */
    private fun typeWithKeyEvents(
        context: Context, host: String, text: String
    ): Boolean {
        var typed = 0
        for (c in foldDiacritics(text)) {
            val code = asciiKeyCode(c) ?: continue
            if (!sendKey(context, host, code)) return false
            typed++
            Thread.sleep(40)
        }
        return typed > 0
    }

    /**
     * Escrita pela rota Google com o caminho inteiro:
     * espera o estado do IME, abre/foca a busca quando
     * é busca (YouTube: tecla "/" que abre a busca do
     * aplicativo, sem cair na busca por voz do
     * KEYCODE_SEARCH; outro aplicativo: pesquisar),
     * limpa o texto anterior, manda o conteúdo inteiro
     * com counters vivos e cursor no fim, confere o
     * valor que a TV devolve e, se divergir ou não
     * confirmar, corrige uma vez reescrevendo sem
     * duplicar. Enter só quando confirmSearch e há
     * evidência de busca/campo — nunca OK, que no
     * teclado da TV digita a letra focada.
     */
    private fun googleTextAction(
        context: Context, host: String, text: String,
        searchMode: Boolean, confirmSearch: Boolean,
        openSearch: Boolean,
        autoSearchIfYouTube: Boolean = false,
        suppressConfirm: Boolean = false
    ): GoogleTextOutcome {
        if (!identityFile(context).exists()) {
            return GoogleTextOutcome(
                sent = false, noResponse = true
            )
        }
        if (ensureRemote(context, host) == null) {
            return GoogleTextOutcome(
                sent = false, noResponse = true
            )
        }
        // Sessão recém-aberta ou aplicativo recém-aberto:
        // o estado do IME (app, counters, campo) pode
        // chegar logo depois do handshake. Escrever
        // antes disso usa counter do campo anterior.
        if (imeStateAtMs == 0L || currentApp.isBlank()) {
            waitForImeStateAfter(0L, 900)
        }
        var youtube = isYouTubeApp()
        // O aplicativo atual pode só aparecer depois de
        // conectar: chamada direta com o YouTube aberto
        // continua sendo busca, mesmo que quem chamou
        // ainda não soubesse o aplicativo. Preenchimento
        // explícito não entra aqui (autoSearchIfYouTube
        // falso) e confirmar=false continua sem Enter.
        val autoSearch = autoSearchIfYouTube &&
            (youtube || labelLooksLikeSearch())
        val effectiveSearchMode = searchMode || autoSearch
        val effectiveConfirmSearch = !suppressConfirm &&
            (confirmSearch || autoSearch)
        val effectiveOpenSearch = openSearch || autoSearch
        var openedAttempt = false
        if (effectiveOpenSearch && !textFieldFocused) {
            val stateBeforeOpen = imeStateAtMs
            openedAttempt = if (youtube) {
                sendKey(context, host, KEY_SLASH)
            } else {
                sendKey(context, host, KEY_SEARCH)
            }
            if (openedAttempt) {
                // Campo de verdade avisa com show_request;
                // a busca do YouTube pode não avisar nada
                // (counter 0), então a espera é curta e
                // não vira trava: depois dela o teclado
                // já teve tempo de abrir.
                val shown = waitForImeStateAfter(
                    stateBeforeOpen,
                    if (youtube) 900 else 1100
                )
                Thread.sleep(if (shown) 200 else 350)
                youtube = isYouTubeApp()
            }
        }
        val folded = youtube && !textFieldFocused
        val sentText = if (folded) {
            foldDiacritics(text)
        } else {
            text
        }
        if (effectiveSearchMode) {
            val knownLength = textFieldValue.length
            val delCount = when {
                knownLength > 0 -> knownLength + 2
                youtube -> 32
                else -> 0
            }
            if (delCount > 0) {
                val stateBefore = imeStateAtMs
                clearWithDel(context, host, delCount)
                waitForImeStateAfter(stateBefore, 350)
                Thread.sleep(120)
            }
        }
        val stateBeforeSend = imeStateAtMs
        if (!sendBatchEdit(context, host, sentText)) {
            return GoogleTextOutcome(
                sent = false, noResponse = true,
                foldedAccents = folded && sentText != text
            )
        }
        var confirmed = waitForFieldValue(sentText, 1000)
        val diverged = !confirmed &&
            imeStateAtMs > stateBeforeSend &&
            textFieldValue.isNotEmpty() &&
            textFieldValue != sentText
        var plausible = confirmed || textFieldFocused ||
            youtube || openedAttempt || labelLooksLikeSearch()
        var corrected = false
        var correctionFailed = false
        if (!confirmed) {
            corrected = if (youtube && effectiveSearchMode) {
                // Reescrever por tecla depois de limpar:
                // se o batch entrou mas a TV não devolveu
                // o campo do YouTube, limpar e digitar de
                // novo deixa o mesmo texto, sem duplicar;
                // se entrou parcial/errado, corrige.
                val delCount = maxOf(
                    textFieldValue.length + 2, 32
                )
                clearWithDel(context, host, delCount)
                Thread.sleep(250)
                typeWithKeyEvents(context, host, sentText)
            } else if (diverged || textFieldFocused ||
                labelLooksLikeSearch()
            ) {
                if (effectiveSearchMode && textFieldValue.isNotEmpty()) {
                    val stateBefore = imeStateAtMs
                    clearWithDel(
                        context, host,
                        textFieldValue.length + 2
                    )
                    waitForImeStateAfter(stateBefore, 350)
                }
                sendBatchEdit(context, host, sentText)
            } else {
                // Sem campo focado e sem resposta: o
                // show_request pode chegar atrasado.
                // Espera, relê os counters e reenvia a
                // substituição uma vez; se mesmo assim
                // nada voltar, quem chama devolve erro
                // honesto em vez de fingir sucesso.
                waitForImeStateAfter(stateBeforeSend, 700)
                if (textFieldValue == sentText) {
                    true
                } else {
                    sendBatchEdit(context, host, sentText)
                }
            }
            if (corrected) {
                confirmed = waitForFieldValue(sentText, 900)
                plausible = plausible || confirmed ||
                    textFieldFocused ||
                    (youtube && effectiveSearchMode)
            } else {
                correctionFailed = true
            }
        }
        var entered = false
        if (!correctionFailed &&
            effectiveConfirmSearch && (confirmed ||
                textFieldFocused ||
                (youtube && effectiveSearchMode &&
                    (openedAttempt || corrected)))
        ) {
            Thread.sleep(250)
            entered = sendKey(context, host, KEY_ENTER)
            if (entered) Thread.sleep(500)
        }
        recordDiag(
            context,
            "texto google: confirmado=$confirmed " +
                "corrigido=$corrected enter=$entered " +
                "campo_len=${textFieldValue.length} " +
                "cursor=$textFieldStart/$textFieldEnd"
        )
        return GoogleTextOutcome(
            sent = true,
            confirmed = confirmed,
            plausible = plausible || confirmed,
            entered = entered,
            corrected = corrected,
            foldedAccents = folded && sentText != text
        )
    }

    // ---------- JointSpace Philips (1926/1925) ----------

    private data class JsResp(val code: Int, val text: String)

    private fun trustAllSocketFactory() =
        SSLContext.getInstance("TLS").apply {
            init(
                null,
                arrayOf<TrustManager>(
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
                ),
                null
            )
        }.socketFactory

    private fun md5(text: String): String =
        MessageDigest.getInstance("MD5")
            .digest(text.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }

    /**
     * Requisição JointSpace com Digest manual (a TV usa
     * certificado próprio em 1926; aceitar é o desenho do
     * protocolo, confiança vem do PIN de pareamento).
     */
    private fun jsRaw(
        urlText: String, method: String, body: String?,
        user: String, pass: String,
        fast: Boolean = false
    ): JsResp? {
        fun once(authHeader: String?): JsResp? {
            return try {
                val url = URL(urlText)
                val conn = url.openConnection()
                    as HttpURLConnection
                if (conn is HttpsURLConnection) {
                    conn.sslSocketFactory = trustAllSocketFactory()
                    conn.hostnameVerifier =
                        javax.net.ssl.HostnameVerifier { _, _ -> true }
                }
                // Leitura de estado (fast) não pode
                // travar o comando se a TV dormiu.
                conn.connectTimeout = if (fast) 1200 else 5000
                conn.readTimeout = if (fast) 1800 else 6000
                conn.requestMethod = method
                conn.setRequestProperty(
                    "Content-Type", "application/json"
                )
                if (authHeader != null) {
                    conn.setRequestProperty(
                        "Authorization", authHeader
                    )
                }
                if (body != null) {
                    val bytes = body.toByteArray(Charsets.UTF_8)
                    conn.doOutput = true
                    // Comprimento fixo: sem ele o
                    // HttpURLConnection pode mandar chunked,
                    // que servidor embutido de TV às vezes
                    // não aceita bem.
                    conn.setFixedLengthStreamingMode(bytes.size)
                    conn.outputStream.use { it.write(bytes) }
                }
                val code = conn.responseCode
                val stream = if (code in 200..299) {
                    conn.inputStream
                } else {
                    conn.errorStream
                }
                val text = stream?.bufferedReader()?.readText()
                    ?: ""
                val challenge =
                    conn.getHeaderField("WWW-Authenticate")
                conn.disconnect()
                if (code == 401 && user.isNotBlank() &&
                    authHeader == null && challenge != null
                ) {
                    val header = digestHeader(
                        challenge, method,
                        url.path + (url.query?.let { "?$it" } ?: ""),
                        user, pass
                    )
                    if (header != null) {
                        return once(header)
                    }
                }
                JsResp(code, text)
            } catch (_: Exception) {
                null
            }
        }
        return once(null)
    }

    private fun digestHeader(
        challenge: String, method: String, uri: String,
        user: String, pass: String
    ): String? {
        fun param(name: String): String? {
            val quoted = Regex(
                "$name\\s*=\\s*\"([^\"]*)\""
            ).find(challenge)?.groupValues?.get(1)
            if (quoted != null) return quoted
            return Regex("$name\\s*=\\s*([^,\\s]+)")
                .find(challenge)?.groupValues?.get(1)
        }
        val realm = param("realm") ?: return null
        val nonce = param("nonce") ?: return null
        val qop = param("qop")?.split(",")
            ?.map { it.trim() }?.firstOrNull { it == "auth" }
        val algorithm = param("algorithm") ?: "MD5"
        val opaque = param("opaque")
        val cnonce = randomId(16).lowercase()
        val nc = "00000001"
        var ha1 = md5("$user:$realm:$pass")
        if (algorithm.equals("MD5-sess", true)) {
            ha1 = md5("$ha1:$nonce:$cnonce")
        }
        val ha2 = md5("$method:$uri")
        val response = if (qop != null) {
            md5("$ha1:$nonce:$nc:$cnonce:$qop:$ha2")
        } else {
            md5("$ha1:$nonce:$ha2")
        }
        return buildString {
            append("Digest username=\"$user\", realm=\"$realm\", ")
            append("nonce=\"$nonce\", uri=\"$uri\", ")
            append("response=\"$response\", algorithm=$algorithm")
            if (qop != null) {
                append(", qop=$qop, nc=$nc, cnonce=\"$cnonce\"")
            }
            if (opaque != null) append(", opaque=\"$opaque\"")
        }
    }

    /**
     * Chama a API Philips: 1926 HTTPS com credencial; se a
     * rede recusar, tenta 1925 HTTP (modelos sem digest).
     */
    private fun jsCall(
        context: Context, host: String, method: String,
        path: String, body: JSONObject? = null,
        fast: Boolean = false
    ): JsResp? {
        val user = jsUser(context)
        val pass = jsPass(context)
        val secure = jsRaw(
            "https://$host:1926$path", method,
            body?.toString(), user, pass, fast
        )
        if (secure != null && secure.code != 404 &&
            !(user.isBlank() &&
                (secure.code == 401 || secure.code == 403))
        ) {
            return secure
        }
        val plain = jsRaw(
            "http://$host:1925$path", method,
            body?.toString(), "", "", fast
        )
        recordDiag(
            context,
            "philips $method $path: 1926=" +
                (secure?.code?.toString() ?: "sem resposta") +
                " 1925=" +
                (plain?.code?.toString() ?: "sem resposta")
        )
        return plain ?: secure
    }

    private fun jointSpaceSystem(
        context: Context, host: String,
        fast: Boolean = false
    ): JSONObject? {
        for (path in listOf("/6/system", "/system")) {
            val resp = jsCall(
                context, host, "GET", path, fast = fast
            )
            if (resp != null && resp.code in 200..299) {
                try {
                    val system = JSONObject(resp.text)
                    // Alguns modelos informam o MAC no
                    // system; guarda p/ Wake-on-LAN.
                    extractMac(system)?.let { mac ->
                        if (host(context).isBlank() ||
                            host(context) == host
                        ) {
                            saveMac(context, mac)
                        }
                    }
                    return system
                } catch (_: Exception) {
                }
            }
        }
        return null
    }

    private fun jointSpaceKey(
        context: Context, host: String, key: String
    ): Boolean {
        val resp = jsCall(
            context, host, "POST", "/6/input/key",
            JSONObject().put("key", key)
        )
        return resp != null && resp.code in 200..299
    }

    private fun jointSpacePower(
        context: Context, host: String,
        fast: Boolean = false
    ): String? {
        val resp = jsCall(
            context, host, "GET", "/6/powerstate", fast = fast
        )
        if (resp == null || resp.code !in 200..299) return null
        return try {
            JSONObject(resp.text).optString("powerstate")
                .ifBlank { null }
        } catch (_: Exception) {
            null
        }
    }

    private fun jointSpaceSetPower(
        context: Context, host: String, on: Boolean
    ): Boolean {
        val resp = jsCall(
            context, host, "POST", "/6/powerstate",
            JSONObject().put(
                "powerstate", if (on) "On" else "Standby"
            )
        )
        return resp != null && resp.code in 200..299
    }

    private fun jointSpaceVolume(
        context: Context, host: String,
        fast: Boolean = false
    ): JSONObject? {
        val resp = jsCall(
            context, host, "GET", "/6/audio/volume",
            fast = fast
        )
        if (resp == null || resp.code !in 200..299) return null
        return try {
            JSONObject(resp.text)
        } catch (_: Exception) {
            null
        }
    }

    /** Abre aplicativo pelo JointSpace (lista da própria TV). */
    private fun jointSpaceOpenApp(
        context: Context, host: String, app: String
    ): Boolean {
        val resp = jsCall(
            context, host, "GET", "/6/applications"
        ) ?: return false
        if (resp.code !in 200..299) return false
        val list = try {
            JSONObject(resp.text).optJSONArray("applications")
        } catch (_: Exception) {
            null
        } ?: return false
        val wanted = app.lowercase().replace(" ", "")
            .replace("+", "")
        for (i in 0 until list.length()) {
            val item = list.optJSONObject(i) ?: continue
            val label = item.optString("label").lowercase()
                .replace(" ", "")
            val pkg = item.optJSONObject("intent")
                ?.optJSONObject("component")
                ?.optString("packageName")?.lowercase()
                .orEmpty()
            if (label.contains(wanted) || wanted.contains(label) ||
                pkg.contains(wanted)
            ) {
                val intent = item.optJSONObject("intent")
                    ?: continue
                val launch = jsCall(
                    context, host, "POST",
                    "/6/activities/launch",
                    JSONObject().put("intent", intent)
                )
                recordDiag(
                    context,
                    "philips launch $app: " +
                        (launch?.code?.toString()
                            ?: "sem resposta")
                )
                return launch != null &&
                    launch.code in 200..299
            }
        }
        recordDiag(
            context,
            "philips launch $app: não achei na lista " +
                "(${list.length()} aplicativos)"
        )
        return false
    }

    /** Troca entrada HDMI pelo JointSpace. */
    private fun jointSpaceSource(
        context: Context, host: String, hdmi: String
    ): Boolean {
        val resp = jsCall(
            context, host, "POST", "/6/sources/current",
            JSONObject().put("id", hdmi)
        )
        recordDiag(
            context,
            "philips fonte $hdmi: " +
                (resp?.code?.toString() ?: "sem resposta")
        )
        return resp != null && resp.code in 200..299
    }

    /**
     * Aplicativo/atividade atual pelo JointSpace
     * (GET /6/activities/current). O formato varia por
     * modelo; lê defensivamente e devolve "" se a TV
     * não informar (nunca inventa).
     */
    private fun jointSpaceCurrentApp(
        context: Context, host: String
    ): String {
        val resp = jsCall(
            context, host, "GET", "/6/activities/current",
            fast = true
        )
        if (resp == null || resp.code !in 200..299) return ""
        return try {
            val json = JSONObject(resp.text)
            val component = json.optJSONObject("component")
            listOf(
                component?.optString("packageName").orEmpty(),
                json.optString("packageName"),
                component?.optString("className").orEmpty(),
                json.optString("label"),
                json.optString("name")
            ).firstOrNull { it.isNotBlank() } ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    /**
     * Entrada atual pelo JointSpace
     * (GET /6/sources/current, ex.: {"id":"hdmi1"}).
     * "" se o modelo não informar.
     */
    private fun jointSpaceCurrentSource(
        context: Context, host: String
    ): String {
        val resp = jsCall(
            context, host, "GET", "/6/sources/current",
            fast = true
        )
        if (resp == null || resp.code !in 200..299) return ""
        return try {
            val json = JSONObject(resp.text)
            json.optString("id").ifBlank {
                json.optString("name")
            }
        } catch (_: Exception) {
            ""
        }
    }

    /** Define o volume pelo JointSpace (escala da TV). */
    private fun jointSpaceSetVolume(
        context: Context, host: String, level: Int
    ): Boolean {
        val resp = jsCall(
            context, host, "POST", "/6/audio/volume",
            JSONObject()
                .put("muted", false)
                .put("current", level)
        )
        return resp != null && resp.code in 200..299
    }

    /**
     * Texto direto pelo JointSpace (item 8). Nem todo
     * modelo expõe entrada de texto: tenta os caminhos
     * conhecidos e só afirma sucesso com 2xx da TV.
     * null = sem resposta (conexão), senão a resposta.
     */
    private fun jointSpaceText(
        context: Context, host: String, text: String
    ): JsResp? {
        var last: JsResp? = null
        for (path in listOf("/6/input/text", "/6/input/keyboard")) {
            val resp = jsCall(
                context, host, "POST", path,
                JSONObject().put("text", text)
            )
            if (resp != null && resp.code in 200..299) {
                return resp
            }
            last = resp ?: last
            // Sem resposta é conexão, não caminho errado:
            // não insiste no segundo caminho.
            if (resp == null) break
        }
        return last
    }

    // ---------- estado, reconexão e Wake-on-LAN ----------
    // Itens 5-7 da lista: saber/confirmar o estado em
    // volta de cada comando, esperar a TV entre passos
    // e reconectar/acordar sozinha sem parear de novo.
    // O que cada rota realmente informa:
    // - Google: remote_start (ligada/desligada),
    //   remote_ime_key_inject (app atual e campo de
    //   texto) e remote_set_volume_level (volume/mudo),
    //   já parseados pelo leitor da sessão 6466. Não
    //   informa a entrada HDMI.
    // - Philips: GET /6/powerstate, /6/audio/volume,
    //   /6/activities/current e /6/sources/current.
    // Dado que a rota não der é omitido, nunca inventado.

    private val MAC_REGEX = Regex(
        "(?i)^([0-9a-f]{2}[:-]){5}[0-9a-f]{2}$"
    )

    private data class TvSnapshot(
        val reachable: Boolean,
        val routeUsed: String,
        val powerOn: Boolean? = null,
        val app: String = "",
        val volume: Int? = null,
        val volumeMax: Int? = null,
        val muted: Boolean? = null,
        val source: String = ""
    )

    private fun normalizeText(text: String): String =
        java.text.Normalizer.normalize(
            text.lowercase(), java.text.Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9]+"), " ").trim()

    private fun friendlyApp(raw: String): String {
        val value = raw.trim()
        if (value.isBlank()) return ""
        val lower = value.lowercase()
        return when {
            "youtube" in lower -> "YouTube"
            "netflix" in lower -> "Netflix"
            "primevideo" in lower || "amazonvideo" in lower ||
                "amazon" in lower -> "Prime Video"
            "disney" in lower -> "Disney+"
            "globoplay" in lower -> "Globoplay"
            "spotify" in lower -> "Spotify"
            "hbomax" in lower || ".max" in lower ||
                "wbd" in lower -> "Max"
            "launcher" in lower || "tvhome" in lower ->
                "tela inicial"
            "settings" in lower -> "Configurações da TV"
            "playtv" in lower || "droidtv" in lower ||
                "channels" in lower -> "TV ao vivo"
            "tvinput" in lower -> "entrada HDMI"
            else -> value.take(40)
        }
    }

    private fun friendlySource(raw: String): String {
        val clean = raw.trim().lowercase()
            .replace(" ", "").replace("_", "").replace("-", "")
        return when {
            clean.startsWith("hdmi") && clean.length > 4 ->
                "HDMI " + clean.drop(4)
            clean == "tv" || clean.contains("antena") ->
                "TV (antena)"
            clean.startsWith("usb") -> "USB"
            else -> raw.trim().take(30)
        }
    }

    /** Estado em frase curta; omite o que não se sabe. */
    private fun formatState(
        snap: TvSnapshot, before: TvSnapshot? = null
    ): String {
        val parts = mutableListOf<String>()
        snap.powerOn?.let { on ->
            var part = if (on) "ligada" else "desligada (standby)"
            val old = before?.powerOn
            if (old != null && old != on) {
                part += " (antes " +
                    (if (old) "ligada" else "desligada") + ")"
            }
            parts += part
        }
        val app = friendlyApp(snap.app)
        if (app.isNotBlank()) {
            var part = if (app == "tela inicial") {
                "na tela inicial"
            } else {
                "app $app"
            }
            val oldApp = friendlyApp(before?.app.orEmpty())
            if (oldApp.isNotBlank() && oldApp != app) {
                part += " (antes $oldApp)"
            }
            parts += part
        }
        snap.volume?.let { level ->
            var part = "volume $level"
            snap.volumeMax?.takeIf { it > 0 }?.let { max ->
                part += "/$max"
            }
            if (snap.muted == true) part += " (mudo)"
            val old = before?.volume
            if (old != null && old != level) {
                part += " (antes $old)"
            }
            parts += part
        }
        if (snap.source.isNotBlank()) {
            var part = "entrada " + friendlySource(snap.source)
            val old = before?.source.orEmpty()
            if (old.isNotBlank() &&
                friendlySource(old) != friendlySource(snap.source)
            ) {
                part += " (antes " + friendlySource(old) + ")"
            }
            parts += part
        }
        return if (parts.isEmpty()) {
            "sem detalhes de estado"
        } else {
            parts.joinToString(", ")
        }
    }

    private fun googleSnapshot(
        context: Context, host: String, settleMs: Long
    ): TvSnapshot {
        val ready = remoteSocket != null &&
            remoteReady && remoteHost == host
        if (!ready && ensureRemote(context, host) == null) {
            return TvSnapshot(false, "google")
        }
        // Dá tempo de remote_start/ime/volume chegarem
        // depois de conectar ou de um comando.
        if (settleMs > 0) Thread.sleep(settleMs)
        return TvSnapshot(
            reachable = true,
            routeUsed = "google",
            powerOn = tvIsOn,
            app = currentApp,
            volume = tvVolumeLevel,
            volumeMax = tvVolumeMax,
            muted = tvMuted
        )
    }

    private fun philipsSnapshot(
        context: Context, host: String
    ): TvSnapshot {
        val power = jointSpacePower(context, host, fast = true)
        if (power == null &&
            jointSpaceSystem(context, host, fast = true) == null
        ) {
            // Sem resposta: não chama os outros endpoints
            // para não travar o comando em timeouts.
            return TvSnapshot(false, "philips")
        }
        val volume = jointSpaceVolume(context, host, fast = true)
        learnMac(context, host)
        return TvSnapshot(
            reachable = true,
            routeUsed = "philips",
            powerOn = power?.let { it.equals("On", true) },
            app = jointSpaceCurrentApp(context, host),
            volume = volume?.takeIf { it.has("current") }
                ?.optInt("current"),
            volumeMax = volume?.takeIf { it.has("max") }
                ?.optInt("max"),
            muted = volume?.takeIf { it.has("muted") }
                ?.optBoolean("muted"),
            source = jointSpaceCurrentSource(context, host)
        )
    }

    private fun snapshot(
        context: Context, host: String,
        settleMs: Long = 250
    ): TvSnapshot =
        if (route(context) == "google") {
            googleSnapshot(context, host, settleMs)
        } else {
            // Philips pareada, ou sonda Philips aberta
            // sem pareamento (comportamento que já existia
            // nas teclas).
            philipsSnapshot(context, host)
        }

    private fun snapshotOrNull(
        context: Context, host: String,
        settleMs: Long = 250
    ): TvSnapshot? = try {
        if (host.isBlank() || !isLocalHost(host)) {
            null
        } else {
            snapshot(context, host, settleMs)
        }
    } catch (_: Exception) {
        null
    }

    /**
     * Resumo curto do estado da TV (contrato com a tela
     * "O que ela está fazendo"). Bloqueante: chamar fora
     * da thread principal. Nunca lança exceção e nunca
     * acorda a TV só para olhar o estado.
     */
    fun stateSummary(context: Context): String {
        return try {
            val host = host(context)
            when {
                host.isBlank() ->
                    "TV ainda não conectada. Conecte em " +
                        "Configurações, em TV, com ela " +
                        "ligada no mesmo Wi-Fi."
                !isLocalHost(host) ->
                    "O endereço guardado da TV não é da " +
                        "rede local. Confira em " +
                        "Configurações, em TV."
                !isPaired(context) ->
                    "TV ainda não pareada. Pareie em " +
                        "Configurações, em TV, com ela " +
                        "ligada no mesmo Wi-Fi."
                else -> {
                    val snap = snapshot(context, host)
                    if (!snap.reachable) {
                        "TV pareada via " +
                            routeLabel(context) +
                            ", mas não respondeu agora; " +
                            "pode estar em descanso ou " +
                            "fora do Wi-Fi."
                    } else {
                        summaryText(context, snap)
                    }
                }
            }
        } catch (_: Exception) {
            "Não consegui ver o estado da TV agora."
        }
    }

    private fun summaryText(
        context: Context, snap: TvSnapshot
    ): String {
        val name = tvName(context)
        return (if (name.isNotBlank()) {
            "TV $name: "
        } else {
            "TV: "
        }) + formatState(snap) + ", conectada via " +
            (if (snap.routeUsed == "google") {
                "Google TV."
            } else {
                "Philips (JointSpace)."
            })
    }

    // ----- MAC e Wake-on-LAN (item 7) -----

    private fun saveMac(context: Context, rawMac: String) {
        val mac = rawMac.trim().replace("-", ":").uppercase()
        if (!MAC_REGEX.matches(mac) ||
            mac == "00:00:00:00:00:00" ||
            mac == "FF:FF:FF:FF:FF:FF"
        ) {
            return
        }
        try {
            prefs(context).edit().putString("mac", mac).apply()
        } catch (_: Exception) {
        }
    }

    private fun savedMac(context: Context): String {
        val mac = prefs(context).getString("mac", "") ?: ""
        return if (MAC_REGEX.matches(mac)) mac else ""
    }

    private fun extractMac(json: JSONObject, depth: Int = 0): String? {
        if (depth > 3) return null
        val keys = json.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = json.opt(key)
            if (key.lowercase().contains("mac") &&
                value is String && MAC_REGEX.matches(value.trim())
            ) {
                return value.trim()
            }
            when (value) {
                is JSONObject ->
                    extractMac(value, depth + 1)?.let { return it }
                is JSONArray -> {
                    for (i in 0 until value.length()) {
                        value.optJSONObject(i)?.let { item ->
                            extractMac(item, depth + 1)
                                ?.let { return it }
                        }
                    }
                }
            }
        }
        return null
    }

    /**
     * Aprende o MAC da TV sem segredo nenhum: do que já
     * foi guardado (mDNS/system Philips) ou, best-effort,
     * da tabela ARP do sistema. Android novo pode não
     * deixar ler a tabela; aí fica sem MAC e a reconexão
     * é só reabrir o canal. Guarda nas prefs comuns
     * (MAC não é credencial) ao parear/conectar.
     */
    private fun learnMac(context: Context, host: String): String? {
        val saved = savedMac(context)
        val savedHost = host(context)
        if (saved.isNotBlank() &&
            (savedHost.isBlank() || savedHost == host)
        ) {
            return saved
        }
        return try {
            val arp = File("/proc/net/arp")
            if (!arp.canRead()) return null
            for (line in arp.readLines().drop(1)) {
                val cols = line.trim().split(Regex("\\s+"))
                if (cols.size >= 4 && cols[0] == host &&
                    MAC_REGEX.matches(cols[3])
                ) {
                    if (savedHost.isBlank() || savedHost == host) {
                        saveMac(context, cols[3])
                    }
                    return cols[3].uppercase()
                }
            }
            null
        } catch (_: Exception) {
            null
        }
    }

    /** Magic packet UDP 9; true se conseguiu enviar. */
    private fun sendWakeOnLan(
        context: Context, host: String
    ): Boolean {
        val mac = learnMac(context, host) ?: return false
        return try {
            val macBytes = mac.replace("-", ":").split(":")
                .map { it.toInt(16).toByte() }.toByteArray()
            if (macBytes.size != 6) return false
            val packet = ByteArray(6 + 16 * 6) { 0xFF.toByte() }
            for (i in 0 until 16) {
                macBytes.copyInto(packet, 6 + i * 6)
            }
            val destinations = mutableListOf("255.255.255.255")
            val parts = host.split(".")
            if (parts.size == 4 &&
                parts.all { it.toIntOrNull() != null }
            ) {
                destinations +=
                    "${parts[0]}.${parts[1]}.${parts[2]}.255"
                destinations += host
            }
            DatagramSocket().use { socket ->
                socket.broadcast = true
                repeat(2) { round ->
                    for (dest in destinations.distinct()) {
                        socket.send(
                            DatagramPacket(
                                packet, packet.size,
                                InetAddress.getByName(dest), 9
                            )
                        )
                    }
                    if (round == 0) Thread.sleep(120)
                }
            }
            recordDiag(context, "wol: magic packet enviado")
            true
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Reconecta sozinha com a identidade já pareada, sem
     * parear de novo e sem pedir código: Wake-on-LAN se
     * houver MAC (TV dormindo), espera curta e reabre o
     * canal da rota. True se a TV voltou a responder.
     */
    private fun wakeAndReconnect(
        context: Context, host: String
    ): Boolean {
        val woke = sendWakeOnLan(context, host)
        recordDiag(
            context,
            "reconectar rota=${route(context)} " +
                "wol=${if (woke) "sim" else "sem MAC"}"
        )
        Thread.sleep(if (woke) 2500 else 500)
        return if (route(context) == "google") {
            closeRemote()
            ensureRemote(context, host) != null
        } else {
            jointSpacePower(context, host, fast = true) != null ||
                jointSpaceSystem(context, host, fast = true) != null
        }
    }

    private fun currentAppNow(
        context: Context, host: String
    ): String =
        if (route(context) == "google") {
            currentApp
        } else {
            jointSpaceCurrentApp(context, host)
        }

    private fun powerNow(
        context: Context, host: String
    ): Boolean? =
        if (route(context) == "google") {
            tvIsOn
        } else {
            jointSpacePower(context, host, fast = true)
                ?.let { it.equals("On", true) }
        }

    /**
     * Ritmo depois de um comando que a TV aceitou
     * (item 6): abrir aplicativo espera conferindo o
     * app atual (até ~3,5 s), ligar/desligar confere a
     * energia (até ~2,5 s), entrada espera a troca e
     * tecla/volume/texto esperam curto. Não afirma
     * sucesso sozinho: quem confirma é o estado lido
     * depois, na resposta.
     */
    private fun settleAfterCommand(
        context: Context, host: String, name: String,
        args: JSONObject, result: JSONObject,
        beforeApp: String
    ) {
        if (!result.optBoolean("ok", false)) return
        when (name) {
            "tv_abrir_aplicativo" -> {
                if (!result.optBoolean("_abriu_direto", false)) {
                    Thread.sleep(600)
                    return
                }
                val wanted = normalizeText(
                    args.optString("aplicativo")
                )
                val deadline =
                    System.currentTimeMillis() + 3500
                while (System.currentTimeMillis() < deadline) {
                    Thread.sleep(450)
                    val now = currentAppNow(context, host)
                    val friendly = normalizeText(friendlyApp(now))
                    val matched = wanted.isNotBlank() &&
                        friendly.isNotBlank() &&
                        (friendly.contains(wanted) ||
                            wanted.contains(friendly))
                    val changed = now.isNotBlank() &&
                        now != beforeApp &&
                        friendly != "tela inicial"
                    if (matched || changed) break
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
                if (wantOn == null) {
                    Thread.sleep(900)
                } else {
                    val deadline =
                        System.currentTimeMillis() + 2500
                    while (System.currentTimeMillis() < deadline) {
                        if (powerNow(context, host) == wantOn) {
                            break
                        }
                        Thread.sleep(400)
                    }
                }
            }
            "tv_entrada" -> Thread.sleep(1000)
            "tv_texto" -> Thread.sleep(300)
            else -> Thread.sleep(320)
        }
    }

    /**
     * Executa um comando que muda algo e, se ele falhar
     * por conexão sem ter enviado nada confirmado
     * (marcador interno _retentavel), reconecta/acorda
     * e repete uma vez (item 7). Falha parcial nunca é
     * repetida inteira, para não duplicar teclas.
     */
    private fun runMutating(
        context: Context, host: String, name: String,
        args: JSONObject, wakeOnRetry: Boolean
    ): Pair<JSONObject, Boolean> {
        val first = executeRaw(context, host, name, args)
        if (first.optBoolean("ok", false) ||
            !first.optBoolean("_retentavel", false)
        ) {
            return first to false
        }
        if (wakeOnRetry) {
            wakeAndReconnect(context, host)
        } else {
            // Já acordou antes da primeira tentativa:
            // só reabre o canal e repete.
            closeRemote()
            Thread.sleep(400)
        }
        return executeRaw(context, host, name, args) to true
    }

    /** Acrescenta o estado depois (item 5) à resposta. */
    private fun appendState(
        result: JSONObject, before: TvSnapshot?,
        after: TvSnapshot?, retried: Boolean
    ): JSONObject {
        val okResult = result.optBoolean("ok", false)
        val key = if (okResult) "mensagem" else "erro"
        var text = result.optString(key)
        if (retried) {
            text += " Reconectei e repeti uma vez."
        }
        when {
            after != null && after.reachable -> {
                text += " Estado agora: " +
                    formatState(after, before) + "."
                result.put("estado", formatState(after, before))
            }
            okResult -> text +=
                " Não consegui confirmar o estado " +
                "depois (a TV não respondeu)."
        }
        result.put(key, text.trim())
        result.remove("_retentavel")
        result.remove("_abriu_direto")
        return result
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
        "pesquisar" to 84, "buscar" to 84,
        "configuracoes" to 176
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
        "enter" to "Confirm",
        "pesquisar" to "Find", "buscar" to "Find",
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
     * confirmou. Comando que muda algo lê o estado
     * antes, acorda/reconecta se a TV não responder,
     * executa (repetindo uma vez se falhar por conexão
     * sem envio confirmado), espera no ritmo certo e
     * inclui o estado depois na resposta (itens 5-7).
     */
    fun execute(
        context: Context, name: String, args: JSONObject
    ): JSONObject {
        // TV desativada (v3.23.30): não executa nada;
        // pareamento salvo continua guardado.
        return JSONObject().put("ok", false)
            .put(
                "erro",
                "TV está desativada no aplicativo, a " +
                    "pedido dele; registro em Avisos."
            )
            .put("comando_desligado", true)
    }

    private fun executeDesativado(
        context: Context, name: String, args: JSONObject
    ): JSONObject {
        val host = normalizeHost(
            args.optString("endereco").ifBlank { host(context) }
        )
        return try {
            when (name) {
                "tv_status" -> status(context, host)
                "tv_sequencia" ->
                    sequenceAction(context, host, args)
                in toolNames -> {
                    notReady(context, host)?.let { return it }
                    var before = snapshotOrNull(context, host)
                    var woke = false
                    if (before != null && !before.reachable &&
                        name == "tv_ligar_desligar" &&
                        args.optString("acao")
                            .lowercase() == "desligar"
                    ) {
                        // Não acorda a TV só para desligar:
                        // sem resposta, ela provavelmente
                        // já está em descanso.
                        return err(
                            "A TV não respondeu; pode já " +
                                "estar desligada ou em " +
                                "descanso. Não acordei ela " +
                                "só para desligar."
                        )
                    }
                    if (before != null && !before.reachable) {
                        // TV dormindo/sem canal: acorda e
                        // reconecta antes do comando, sem
                        // parear de novo (item 7).
                        wakeAndReconnect(context, host)
                        woke = true
                        before = snapshotOrNull(context, host)
                    }
                    val (result, retried) = runMutating(
                        context, host, name, args,
                        wakeOnRetry = !woke
                    )
                    settleAfterCommand(
                        context, host, name, args, result,
                        before?.app.orEmpty()
                    )
                    val after = if (
                        result.optBoolean("ok", false) ||
                        before?.reachable == true
                    ) {
                        snapshotOrNull(context, host, 60)
                    } else {
                        before
                    }
                    appendState(result, before, after, retried)
                }
                else -> err(
                    "Ferramenta de TV desconhecida: $name"
                )
            }
        } catch (e: Exception) {
            recordDiag(
                context,
                "ferramenta $name erro " +
                    e.javaClass.simpleName
            )
            err(
                "Não consegui falar com a TV agora. " +
                    "Confira se ela está ligada e no " +
                    "mesmo Wi-Fi e tente de novo."
            )
        }
    }

    /**
     * Despacho cru de um comando tv_* que muda algo,
     * sem estado antes/depois nem repetição: quem chama
     * (execute ou a sequência) cuida disso. Falha por
     * conexão sem envio confirmado leva o marcador
     * interno _retentavel.
     */
    private fun executeRaw(
        context: Context, host: String, name: String,
        args: JSONObject
    ): JSONObject {
        return when (name) {
            "tv_tecla" -> {
                val key = args.optString("tecla").trim()
                    .lowercase().replace(" ", "_")
                val repeat = args.optInt("vezes", 1)
                    .coerceIn(1, 20)
                keyAction(context, host, key, repeat)
            }
            "tv_volume" -> volumeAction(context, host, args)
            "tv_ligar_desligar" -> {
                val wantOn = when (
                    args.optString("acao").lowercase()
                ) {
                    "ligar" -> true
                    "desligar" -> false
                    else -> null
                }
                if (wantOn != null &&
                    route(context) == "philips"
                ) {
                    val state = jointSpacePower(context, host)
                    val isOn = state?.equals("On", true)
                    if (isOn == wantOn) {
                        ok(
                            if (wantOn) {
                                "A TV já está ligada."
                            } else {
                                "A TV já está desligada."
                            }
                        )
                    } else if (jointSpaceSetPower(
                            context, host, wantOn
                        ) ||
                        keyAction(
                            context, host, "ligar_desligar", 1
                        ).optBoolean("ok", false)
                    ) {
                        ok(
                            if (wantOn) {
                                "Pedi para a TV ligar."
                            } else {
                                "Pedi para a TV desligar."
                            }
                        )
                    } else {
                        err(
                            "A TV não aceitou ligar/desligar. " +
                                "Se ela estiver em descanso " +
                                "profundo, pode não acordar " +
                                "pela rede."
                        ).put("_retentavel", true)
                    }
                } else if (wantOn != null && tvIsOn == wantOn) {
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
                if (input.isBlank()) {
                    err(
                        "Faltou a entrada da TV " +
                            "(hdmi1 a hdmi4 ou entradas)."
                    )
                } else {
                    val key = when {
                        input.contains("hdmi1") -> "hdmi1"
                        input.contains("hdmi2") -> "hdmi2"
                        input.contains("hdmi3") -> "hdmi3"
                        input.contains("hdmi4") -> "hdmi4"
                        else -> "entrada"
                    }
                    keyAction(context, host, key, 1)
                }
            }
            "tv_texto" -> textAction(context, host, args)
            "tv_sequencia" -> sequenceAction(context, host, args)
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

    /**
     * tv_status: mesmo resumo enriquecido de
     * stateSummary (item 5), com sonda diagnóstica
     * quando a TV não responde ou falta parear. Não
     * acorda a TV só para olhar.
     */
    private fun status(context: Context, host: String): JSONObject {
        notReady(context, host)?.let { return it }
        val paired = isPaired(context)
        val route = route(context)
        var philipsSystem: JSONObject? = null
        var philipsProbed = false
        if (paired) {
            val snap = snapshotOrNull(context, host)
            if (snap != null && snap.reachable) {
                recordDiag(
                    context,
                    "status ${snap.routeUsed}: respondeu"
                )
                return ok(summaryText(context, snap))
                    .put("pareada", true)
                    .put("rota", snap.routeUsed)
                    .put("estado", formatState(snap))
            }
            if (route == "philips") {
                return err(
                    "A TV pareada pela Philips não " +
                        "respondeu em $host. Confira se " +
                        "ela está ligada e no mesmo Wi-Fi."
                )
            }
            recordDiag(context, "google 6466: não conectou")
            // Pareada pelo Google mas sem canal: a Philips
            // responder ajuda o diagnóstico, sem trocar a
            // rota nem pedir pareamento de novo.
            philipsSystem =
                jointSpaceSystem(context, host, fast = true)
            philipsProbed = true
            if (philipsSystem != null) {
                return err(
                    "A TV pareada pelo Google TV não " +
                        "respondeu pelo controle agora, " +
                        "mas respondeu pela Philips em " +
                        "$host. Confira se ela está " +
                        "ligada e no mesmo Wi-Fi e tente " +
                        "de novo; não precisa parear de novo."
                )
            }
        }
        // Sem pareamento: sonda as portas para o diagnóstico.
        val googlePort = try {
            Socket().use {
                it.connect(InetSocketAddress(host, PAIR_PORT), 3000)
            }
            "aberta"
        } catch (e: ConnectException) {
            "recusada"
        } catch (_: SocketTimeoutException) {
            "sem resposta"
        } catch (e: Exception) {
            e.javaClass.simpleName
        }
        recordDiag(context, "google 6467 porta: $googlePort")
        val system = if (philipsProbed) {
            philipsSystem
        } else {
            jointSpaceSystem(context, host, fast = true)
        }
        if (system != null) {
            val model = system.optString("model")
                .ifBlank { system.optString("name") }
            val snap = snapshotOrNull(context, host)
            return ok(
                "A TV respondeu pela Philips em $host" +
                    (if (model.isNotBlank()) " ($model)" else "") +
                    (if (snap != null && snap.reachable) {
                        ": " + formatState(snap)
                    } else {
                        ""
                    }) +
                    ", mas ainda falta parear em " +
                    "Configurações, em TV."
            ).put("pareada", false).put("rota", "philips")
        }
        return err(
            "A TV não respondeu em $host (Google: porta " +
                "$googlePort; Philips: sem resposta). " +
                "Confira se ela está ligada e no mesmo " +
                "Wi-Fi do celular" +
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
        val jsKey = jointSpaceKeys[key]
        if (code == null && jsKey == null &&
            !key.startsWith("hdmi")
        ) {
            return err(
                "Tecla \"$key\" não conhecida. Use cima, " +
                    "baixo, esquerda, direita, ok, voltar, " +
                    "home, volume_mais, volume_menos, mudo, " +
                    "ligar_desligar, entrada, hdmi1 a hdmi4."
            )
        }
        val route = route(context)
        // Ritmo entre repetições (item 6) e, se a TV
        // parar no meio já tendo recebido parte,
        // reconecta e continua as restantes uma vez,
        // sem perder nem duplicar as já enviadas
        // (itens 6-7). Se nada foi enviado, quem repete
        // o comando inteiro é o execute/sequência.
        fun sendRepeated(
            total: Int, sendOnce: () -> Boolean
        ): Int {
            val intervalMs = if (
                key == "volume_mais" || key == "volume_menos"
            ) {
                180L
            } else {
                300L
            }
            var sent = 0
            var retriedMid = false
            while (sent < total) {
                if (sendOnce()) {
                    sent++
                    if (sent < total) Thread.sleep(intervalMs)
                } else if (sent > 0 && !retriedMid) {
                    retriedMid = true
                    wakeAndReconnect(context, host)
                } else {
                    break
                }
            }
            return sent
        }
        fun viaPhilips(): Int {
            if (key.startsWith("hdmi")) {
                return if (jointSpaceSource(context, host, key)) {
                    repeat
                } else {
                    0
                }
            }
            if (jsKey == null) return 0
            return sendRepeated(repeat) {
                jointSpaceKey(context, host, jsKey)
            }
        }
        fun viaGoogle(): Int {
            if (code == null) return 0
            return sendRepeated(repeat) {
                sendKey(context, host, code)
            }
        }
        val order = if (route == "philips") {
            listOf("philips" to ::viaPhilips, "google" to ::viaGoogle)
        } else {
            listOf("google" to ::viaGoogle, "philips" to ::viaPhilips)
        }
        for ((name, send) in order) {
            // Rota Google só se pareada por ela; Philips
            // tenta também sem pareamento (1925 aberto).
            if (name == "google" && route != "google") continue
            val sent = send()
            if (sent in 1 until repeat) {
                // Enviou parte: tentar a outra rota
                // duplicaria teclas na TV. Para aqui e
                // conta o que aconteceu.
                recordDiag(
                    context,
                    "tecla $key: parcial $sent/$repeat " +
                        "via $name, sem duplicar"
                )
                return err(
                    "Mandei $sent de $repeat " +
                        "${key.replace("_", " ")} e a TV " +
                        "parou de responder no meio. " +
                        "Confira a conexão e tente de novo."
                )
            }
            if (sent == repeat) {
                if (key == "ligar_desligar") Thread.sleep(600)
                return ok(
                    "Mandei ${key.replace("_", " ")} para a TV" +
                        (if (repeat > 1) " ($repeat vezes)" else "") +
                        " pela rota " +
                        (if (name == "philips") {
                            "Philips."
                        } else {
                            "Google TV."
                        })
                )
            }
        }
        recordDiag(context, "tecla $key: nenhuma rota aceitou")
        return err(
            "A TV não aceitou o comando. Confira se ela " +
                "está ligada, no mesmo Wi-Fi" +
                (if (!isPaired(context)) {
                    " e pareada em Configurações, em TV."
                } else {
                    "."
                })
        ).put("_retentavel", true)
    }

    private fun openApp(
        context: Context, host: String, app: String
    ): JSONObject {
        notReady(context, host)?.let { return it }
        val route = route(context)
        if (route == "philips" &&
            jointSpaceOpenApp(context, host, app)
        ) {
            // A espera conferindo o app atual é do
            // settleAfterCommand (item 6).
            return ok("Pedi para a TV abrir $app pela Philips.")
                .put("_abriu_direto", true)
        }
        val normalized = app.lowercase()
            .replace(" ", "").replace("+", "")
        val link = appLinks.entries.firstOrNull {
            normalized.contains(it.key)
        }?.value ?: if (app.startsWith("http")) {
            app
        } else {
            null
        }
        if (route == "google" && link != null &&
            launchAppLink(context, host, link)
        ) {
            return ok("Pedi para a TV abrir $app pelo Google TV.")
                .put("_abriu_direto", true)
        }
        if (route != "philips" &&
            jointSpaceOpenApp(context, host, app)
        ) {
            return ok("Pedi para a TV abrir $app pela Philips.")
                .put("_abriu_direto", true)
        }
        val home = keyAction(context, host, "home", 1)
        return if (home.optBoolean("ok", false)) {
            ok(
                "Não achei caminho direto para abrir $app " +
                    "nesta TV; deixei ela na tela inicial " +
                    "para escolher com as setinhas."
            )
        } else {
            home
        }
    }

    // ---------- volume, texto e sequência ----------
    // Itens 8-9 da lista, mais o "definir" de volume
    // que a definição da ferramenta já prometia.

    private fun volumeAction(
        context: Context, host: String, args: JSONObject
    ): JSONObject {
        val acao = args.optString("acao").trim().lowercase()
        if (acao == "mudo" || args.has("mudo")) {
            return keyAction(context, host, "mudo", 1)
        }
        if (acao == "definir" || args.has("nivel")) {
            val nivel = args.optInt("nivel", -1)
            if (nivel !in 0..100) {
                return err(
                    "O nível de volume é de 0 a 100."
                )
            }
            return defineVolume(context, host, nivel)
        }
        val passos = args.optInt("passos", 0)
        val delta = when {
            passos != 0 -> passos
            acao in setOf("subir", "aumentar", "mais") -> 1
            acao in setOf(
                "descer", "diminuir", "menos", "abaixar"
            ) -> -1
            else -> 0
        }
        return when {
            delta > 0 -> keyAction(
                context, host, "volume_mais",
                delta.coerceAtMost(20)
            )
            delta < 0 -> keyAction(
                context, host, "volume_menos",
                (-delta).coerceAtMost(20)
            )
            else -> err(
                "Faltou a ação de volume " +
                    "(subir, descer, mudo ou definir)."
            )
        }
    }

    /**
     * Volume em nível 0-100: Philips define direto na
     * escala dela; Google anda com teclas a partir do
     * nível/máximo que a TV informou. Sem saber o
     * volume atual, não inventa: pede subir/descer.
     */
    private fun defineVolume(
        context: Context, host: String, nivel: Int
    ): JSONObject {
        if (route(context) != "google") {
            val volume = jointSpaceVolume(context, host)
            if (volume == null) {
                return err(
                    "A TV não respondeu para definir o volume."
                ).put("_retentavel", true)
            }
            val current = volume.takeIf { it.has("current") }
                ?.optInt("current")
            val max = volume.takeIf { it.has("max") }
                ?.optInt("max")?.takeIf { it > 0 }
            if (current != null && max != null) {
                val target = Math.round(nivel * max / 100f)
                if (jointSpaceSetVolume(context, host, target)) {
                    return ok(
                        "Pedi volume $nivel% na TV pela Philips."
                    )
                }
                return volumeKeys(context, host, target - current)
            }
            return err(
                "A TV não informou o volume atual para " +
                    "definir o nível; use subir/descer."
            )
        }
        val snap = snapshotOrNull(context, host)
        if (snap == null || !snap.reachable) {
            return err(
                "A TV não respondeu para definir o volume."
            ).put("_retentavel", true)
        }
        val current = snap.volume
        val max = snap.volumeMax?.takeIf { it > 0 }
        if (current == null || max == null) {
            return err(
                "A TV não informou o volume atual para " +
                    "definir o nível; use subir/descer."
            )
        }
        val target = Math.round(nivel * max / 100f)
        return volumeKeys(context, host, target - current)
    }

    private fun volumeKeys(
        context: Context, host: String, delta: Int
    ): JSONObject {
        if (delta == 0) {
            return ok("O volume já está nesse nível.")
        }
        val result = keyAction(
            context, host,
            if (delta > 0) "volume_mais" else "volume_menos",
            Math.abs(delta).coerceAtMost(60)
        )
        return if (result.optBoolean("ok", false)) {
            ok("Ajustei o volume da TV para o nível pedido.")
        } else {
            result
        }
    }

    /**
     * Texto que parece senha/código/PIN nunca é
     * digitado pelo assistente: curto só de dígitos,
     * código curto de pareamento ou pedido explícito.
     */
    private fun looksLikeSecret(text: String): Boolean {
        val trimmed = text.trim()
        val digitsOnly = trimmed.replace(Regex("[\\s-]"), "")
        if (digitsOnly.length in 3..10 &&
            digitsOnly.all { it.isDigit() }
        ) {
            return true
        }
        if (Regex("(?i)^[0-9a-f]{6}$").matches(trimmed) &&
            trimmed.any { it.isDigit() } &&
            trimmed.any { it.isLetter() }
        ) {
            return true
        }
        val norm = normalizeText(trimmed)
        val firstWord = norm.substringBefore(" ")
        if (firstWord in setOf(
                "senha", "password", "pin", "codigo", "otp", "cvv"
            )
        ) {
            return true
        }
        return listOf(
            "minha senha", "meu pin", "codigo de pareamento",
            "codigo da tv", "pin da tv", "senha do wifi",
            "senha da tv"
        ).any { norm.contains(it) }
    }

    /** Booleano opcional dos argumentos da ferramenta. */
    private fun boolArg(
        args: JSONObject, vararg names: String
    ): Boolean? {
        for (name in names) {
            if (!args.has(name) || args.isNull(name)) continue
            return when (val value = args.opt(name)) {
                is Boolean -> value
                is Number -> value.toInt() != 0
                is String -> when (value.trim().lowercase()) {
                    "true", "sim", "1", "yes" -> true
                    "false", "nao", "não", "0", "no" -> false
                    else -> null
                }
                else -> null
            }
        }
        return null
    }

    /**
     * tv_texto (item 8, corrigido na lista 2): digita
     * direto no campo/busca da TV substituindo o texto
     * anterior. Pedido de busca explícito
     * (buscar/confirmar, acao=buscar ou passo "buscar"
     * da sequência) abre/foca a busca, digita, confere
     * e confirma com Enter. Chamada direta com o
     * YouTube aberto também é busca. "texto" da
     * sequência e apenas_preencher só preenchem, sem
     * Enter, como antes. Philips mantém a tentativa
     * JointSpace existente como rota/reserva, sem
     * fingir confirmação que ela não devolve; a outra
     * rota só entra se a primeira nem enviou, para não
     * duplicar texto que já pode ter entrado.
     */
    private fun textAction(
        context: Context, host: String, args: JSONObject
    ): JSONObject {
        val rawText = listOf(
            "texto", "text", "busca", "pesquisa", "termo"
        ).firstNotNullOfOrNull { field ->
            args.optString(field).takeIf { it.isNotBlank() }
        }.orEmpty()
        val text = rawText.trim()
            .replace(Regex("\\s+"), " ")
        if (text.isBlank()) {
            return err("Faltou o texto para digitar na TV.")
        }
        if (looksLikeSecret(text)) {
            return err(
                "Não digito senha, código ou PIN na TV. " +
                    "Esse código você digita na TV; para " +
                    "busca, me diga o texto da busca."
            )
        }
        if (text.length > 200) {
            return err(
                "Texto longo demais para digitar na TV " +
                    "(máximo de 200 caracteres)."
            )
        }
        if (labelLooksLikeSecretField()) {
            return err(
                "O campo aberto na TV parece ser de " +
                    "senha, código ou PIN; não digito " +
                    "nele. Abra a busca e me peça de novo."
            )
        }
        val fillOnly = boolArg(
            args, "apenas_preencher", "somente_preencher",
            "preencher"
        ) == true
        val action = normalizeText(args.optString("acao"))
        val explicitSearch = !fillOnly && (
            boolArg(
                args, "buscar", "pesquisar",
                "executar_busca", "confirmar"
            ) == true ||
                action in setOf(
                    "buscar", "pesquisar", "busca", "pesquisa"
                )
            )
        val explicitNoConfirm = fillOnly ||
            boolArg(args, "confirmar") == false
        val wantedApp = args.optString("aplicativo")
            .ifBlank { args.optString("app") }.trim()
        // Aplicativo pedido junto com a busca: abre e
        // espera ele ser o aplicativo atual antes de
        // escrever, em vez de digitar na tela anterior.
        if (wantedApp.isNotBlank()) {
            val wantedNorm = normalizeText(wantedApp)
                .replace(" ", "")
            val alreadyThere = wantedNorm.isNotBlank() &&
                (wantedNorm in normalizeText(currentApp)
                    .replace(" ", "") ||
                    friendlyApp(currentApp).lowercase()
                        .replace(" ", "") == wantedNorm)
            if (!alreadyThere) {
                openApp(context, host, wantedApp)
                if (route(context) == "google") {
                    waitForCurrentApp(
                        if ("youtube" in wantedNorm) {
                            "youtube"
                        } else {
                            wantedNorm
                        },
                        3500
                    )
                } else {
                    Thread.sleep(1200)
                }
            }
        }
        val youtubeNow = isYouTubeApp() ||
            "youtube" in normalizeText(wantedApp)
        val searchMode = explicitSearch || youtubeNow ||
            labelLooksLikeSearch()
        val confirmSearch = !explicitNoConfirm &&
            (explicitSearch || youtubeNow ||
                labelLooksLikeSearch())
        val openSearch = !fillOnly &&
            (explicitSearch || youtubeNow)
        var noResponse = false
        fun viaGoogle(): JSONObject? {
            if (!identityFile(context).exists()) {
                noResponse = true
                return null
            }
            val outcome = googleTextAction(
                context, host, text,
                searchMode = searchMode,
                confirmSearch = confirmSearch,
                openSearch = openSearch,
                autoSearchIfYouTube = !fillOnly,
                suppressConfirm = explicitNoConfirm
            )
            if (!outcome.sent) {
                if (outcome.noResponse) noResponse = true
                return null
            }
            if (!outcome.plausible) {
                // Enviou, mas não havia campo focado nem
                // a TV devolveu valor nenhum: não afirma
                // sucesso, não aperta Enter no escuro e
                // não tenta a outra rota por cima.
                return err(
                    "Enviei o texto, mas a TV não mostrou " +
                        "campo de busca aberto para eu " +
                        "confirmar. Abra a busca nela e " +
                        "me peça de novo."
                )
            }
            val foldedNote = if (outcome.foldedAccents) {
                " Digitei sem acentos, porque a busca " +
                    "do YouTube recebe o texto como " +
                    "teclas e perde letra acentuada."
            } else {
                ""
            }
            return ok(
                when {
                    outcome.confirmed && outcome.entered ->
                        "Digitei o texto na TV, conferi " +
                            "no campo dela e confirmei a " +
                            "busca com Enter."
                    outcome.confirmed ->
                        "Digitei o texto na TV e conferi " +
                            "no campo dela."
                    outcome.entered ->
                        "Digitei o texto na busca da TV " +
                            "e confirmei com Enter; a TV " +
                            "não devolve o campo do " +
                            "YouTube para eu conferir " +
                            "letra a letra."
                    confirmSearch ->
                        "Digitei o texto na TV pelo " +
                            "Google TV, mas não consegui " +
                            "confirmar a busca com Enter; " +
                            "confira a tela dela."
                    else ->
                        "Digitei o texto na TV pelo " +
                            "Google TV; a TV não devolveu " +
                            "o campo para eu conferir."
                } + foldedNote
            )
        }
        fun viaPhilips(): JSONObject? {
            val resp = jointSpaceText(context, host, text)
            if (resp == null) noResponse = true
            if (resp == null || resp.code !in 200..299) {
                return null
            }
            return ok(
                if (confirmSearch) {
                    "Digitei o texto na TV pela Philips. " +
                        "Essa rota não devolve o campo " +
                        "nem confirma a busca sozinha; " +
                        "confira se ela executou."
                } else {
                    "Digitei o texto na TV pela Philips; " +
                        "essa rota não devolve o campo " +
                        "para eu conferir."
                }
            )
        }
        val order = if (route(context) == "google") {
            listOf("google" to ::viaGoogle, "philips" to ::viaPhilips)
        } else {
            listOf("philips" to ::viaPhilips, "google" to ::viaGoogle)
        }
        for ((name, send) in order) {
            if (name == "google" &&
                route(context) != "google" &&
                !identityFile(context).exists()
            ) {
                continue
            }
            val result = send()
            if (result != null) return result
        }
        recordDiag(context, "texto: nenhuma rota aceitou")
        val failure = err(
            "Não consegui digitar o texto na TV. " +
                "Confira se ela está ligada, no mesmo " +
                "Wi-Fi e com a busca aberta, e tente " +
                "de novo."
        )
        if (noResponse) failure.put("_retentavel", true)
        return failure
    }

    private data class TvStep(
        val description: String,
        val tool: String,
        val args: JSONObject,
        val waitSeconds: Int = 0
    )

    /**
     * tv_sequencia (item 9): sequência pronta numa
     * chamada só. Passos em texto separados por ";" ou
     * lista; valida tudo antes de executar, executa em
     * ordem com as esperas do item 6, confere o estado
     * entre passos críticos, para no primeiro erro
     * dizendo em qual passo parou e o estado final.
     * Máximo de 12 passos e 30 s de espera somada.
     */
    private fun sequenceAction(
        context: Context, host: String, args: JSONObject
    ): JSONObject {
        notReady(context, host)?.let { return it }
        val rawSteps = mutableListOf<String>()
        when (val passos = args.opt("passos")) {
            is JSONArray -> {
                for (i in 0 until passos.length()) {
                    val item = passos.opt(i)
                    when (item) {
                        is JSONObject -> {
                            val ferramenta =
                                item.optString("ferramenta")
                            val acao = when (ferramenta) {
                                "tv_tecla" -> "tecla"
                                "tv_abrir_aplicativo" -> "abrir"
                                "tv_entrada" -> "entrada"
                                "tv_texto" -> "texto"
                                "tv_volume" -> "volume"
                                "tv_ligar_desligar" ->
                                    item.optString("acao")
                                else -> item.optString("acao")
                                    .ifBlank { ferramenta }
                            }
                            val rest = listOf(
                                "texto", "aplicativo", "entrada",
                                "tecla", "valor", "nivel",
                                "segundos", "passos"
                            ).firstNotNullOfOrNull { field ->
                                item.opt(field)?.toString()
                                    ?.takeIf { it.isNotBlank() }
                            }.orEmpty()
                            rawSteps += "$acao $rest".trim()
                        }
                        else -> rawSteps += item?.toString().orEmpty()
                    }
                }
            }
            is String -> rawSteps += passos.split(";", "\n")
            else -> rawSteps += args.optString("sequencia")
                .ifBlank { args.optString("texto") }
                .split(";", "\n")
        }
        val texts = rawSteps.map { it.trim() }
            .filter { it.isNotBlank() }
        if (texts.isEmpty()) {
            return err(
                "Faltaram os passos da sequência. Exemplo: " +
                    "\"ligar; abrir YouTube; esperar 2; " +
                    "buscar desenho\"."
            )
        }
        if (texts.size > 12) {
            return err(
                "Sequência longa demais (${texts.size} " +
                    "passos; máximo de 12). Nada foi " +
                    "executado; divida em duas."
            )
        }
        val steps = mutableListOf<TvStep>()
        for ((index, text) in texts.withIndex()) {
            val step = parseStep(text)
                ?: return err(
                    // Não ecoa o passo bruto: pode conter
                    // texto/código que não vai na resposta.
                    "Não entendi o passo ${index + 1}. " +
                        "Use: ligar, desligar, " +
                        "abrir <aplicativo>, esperar " +
                        "<segundos>, tecla <nome>, volume " +
                        "<valor ou +/->, entrada <nome>, " +
                        "texto <texto>, play, pause, ok, " +
                        "voltar, home. Nada foi executado."
                )
            steps += step
        }
        val totalWait = steps.sumOf { it.waitSeconds }
        if (totalWait > 30) {
            return err(
                "Espera somada longa demais (${totalWait}s; " +
                    "máximo de 30s). Nada foi executado."
            )
        }
        var before = snapshotOrNull(context, host)
        var woke = false
        val firstIsPowerOff = steps.firstOrNull()?.let {
            it.tool == "tv_ligar_desligar" &&
                it.args.optString("acao").lowercase() ==
                "desligar"
        } == true
        if (before != null && !before.reachable &&
            !firstIsPowerOff
        ) {
            wakeAndReconnect(context, host)
            woke = true
            before = snapshotOrNull(context, host)
        }
        var lastApp = before?.app.orEmpty()
        val done = mutableListOf<String>()
        val deadline = System.currentTimeMillis() + 120_000
        for ((index, step) in steps.withIndex()) {
            if (System.currentTimeMillis() > deadline) {
                return sequenceFailure(
                    context, host, index, steps.size, step,
                    "passou do tempo máximo da sequência"
                )
            }
            if (step.tool.isBlank()) {
                Thread.sleep(step.waitSeconds * 1000L)
                done += step.description
                continue
            }
            val stepIsPowerOff =
                step.tool == "tv_ligar_desligar" &&
                    step.args.optString("acao")
                        .lowercase() == "desligar"
            val (result, retried) = runMutating(
                context, host, step.tool, step.args,
                wakeOnRetry = !woke && !stepIsPowerOff
            )
            if (retried) woke = true
            settleAfterCommand(
                context, host, step.tool, step.args, result,
                lastApp
            )
            if (!result.optBoolean("ok", false)) {
                return sequenceFailure(
                    context, host, index, steps.size, step,
                    result.optString("erro")
                        .ifBlank { "a TV não aceitou" }
                )
            }
            done += step.description
            if (step.tool in setOf(
                    "tv_abrir_aplicativo", "tv_ligar_desligar",
                    "tv_entrada"
                )
            ) {
                // Conferência entre passos críticos.
                val snap = snapshotOrNull(context, host, 60)
                if (snap != null && snap.reachable) {
                    lastApp = snap.app
                }
            }
            if (index < steps.lastIndex) Thread.sleep(300)
        }
        val finalSnap = snapshotOrNull(context, host, 60)
        val finalState = if (
            finalSnap != null && finalSnap.reachable
        ) {
            " Estado final: " +
                formatState(finalSnap, before) + "."
        } else {
            " Não consegui confirmar o estado final " +
                "(a TV não respondeu)."
        }
        return ok(
            "Sequência feita (${steps.size} passos): " +
                done.joinToString("; ") + "." + finalState
        )
    }

    private fun sequenceFailure(
        context: Context, host: String, index: Int,
        total: Int, step: TvStep, reason: String
    ): JSONObject {
        val snap = snapshotOrNull(context, host, 60)
        val state = if (snap != null && snap.reachable) {
            " Estado final: " + formatState(snap) + "."
        } else {
            " A TV não respondeu para confirmar o " +
                "estado final."
        }
        return err(
            "Parei no passo ${index + 1} de $total " +
                "(${step.description}): $reason$state"
        ).put("passo", index + 1)
    }

    /** Um passo da sequência; null se não entender. */
    private fun parseStep(raw: String): TvStep? {
        val original = raw.trim()
        val norm = normalizeText(original)
        if (norm.isBlank()) return null
        val words = norm.split(" ")
        val first = words.first()
        val restNorm = words.drop(1).joinToString(" ")
        val restOriginal = original
            .substringAfter(" ", "").trim()
            .trim('"', '\'')
        fun power(acao: String, label: String) = TvStep(
            label, "tv_ligar_desligar",
            JSONObject().put("acao", acao)
        )
        fun keyStep(key: String, repeat: Int = 1) = TvStep(
            "tecla ${key.replace("_", " ")}" +
                if (repeat > 1) " ($repeat vezes)" else "",
            "tv_tecla",
            JSONObject().put("tecla", key).put("vezes", repeat)
        )
        when {
            norm in setOf(
                "ligar", "ligar tv", "ligar a tv"
            ) -> return power("ligar", "ligar a TV")
            norm in setOf(
                "desligar", "desligar tv", "desligar a tv"
            ) -> return power("desligar", "desligar a TV")
            norm in setOf(
                "alternar", "ligar desligar", "power"
            ) -> return power("alternar", "ligar/desligar a TV")
            first in setOf("esperar", "aguardar", "espera") -> {
                val seconds = words.drop(1)
                    .firstNotNullOfOrNull { it.toIntOrNull() }
                    ?: return null
                if (seconds !in 0..10) return null
                return TvStep(
                    "esperar ${seconds}s", "", JSONObject(),
                    waitSeconds = seconds
                )
            }
            first == "abrir" -> {
                var app = restOriginal
                for (prefix in listOf(
                        "aplicativo ", "app ", "o ", "a "
                    )
                ) {
                    if (normalizeText(app).startsWith(prefix)) {
                        app = app.substring(prefix.length).trim()
                        break
                    }
                }
                if (app.isBlank()) return null
                return TvStep(
                    "abrir $app", "tv_abrir_aplicativo",
                    JSONObject().put("aplicativo", app)
                )
            }
            first == "tecla" -> {
                val joined = listOfNotNull(
                    words.getOrNull(1), words.getOrNull(2)
                ).joinToString("_")
                val key = keyAlias(joined)
                    ?: keyAlias(words.getOrNull(1) ?: "")
                    ?: return null
                val repeat = Regex("(\\d+)\\s*(vezes|x)")
                    .find(norm)?.groupValues?.get(1)?.toIntOrNull()
                    ?: Regex("x\\s*(\\d+)").find(norm)
                        ?.groupValues?.get(1)?.toIntOrNull()
                    ?: 1
                if (repeat !in 1..20) return null
                return keyStep(key, repeat)
            }
            first == "volume" || norm == "mudo" -> {
                return parseVolumeStep(
                    if (norm == "mudo") {
                        "mudo"
                    } else {
                        original.substringAfter(" ", "")
                            .trim().lowercase()
                    }
                )
            }
            first == "entrada" || first.startsWith("hdmi") -> {
                val input = if (first.startsWith("hdmi")) {
                    first
                } else {
                    restNorm.replace(" ", "")
                }
                if (input.isBlank()) return null
                return TvStep(
                    "entrada $input", "tv_entrada",
                    JSONObject().put("entrada", input)
                )
            }
            first in setOf(
                "texto", "digitar", "escrever", "buscar",
                "pesquisar"
            ) && restOriginal.isNotBlank() -> {
                if (looksLikeSecret(restOriginal)) return null
                val isSearchStep = first == "buscar" ||
                    first == "pesquisar"
                return TvStep(
                    if (isSearchStep) {
                        "buscar na TV"
                    } else {
                        "digitar o texto na TV"
                    },
                    "tv_texto",
                    // "buscar" abre a busca, digita e
                    // confirma com Enter; "texto" só
                    // preenche, como a sequência já era.
                    JSONObject().put("texto", restOriginal)
                        .put("buscar", isSearchStep)
                        .put(
                            "apenas_preencher", !isSearchStep
                        )
                )
            }
            else -> {
                val key = keyAlias(norm.replace(" ", "_"))
                    ?: keyAlias(first)
                    ?: return null
                // Tecla direta só se o passo inteiro é a
                // tecla (ex.: "play", "canal mais").
                if (norm.replace(" ", "_") != key &&
                    norm !in setOf(
                        "play pause", "canal mais",
                        "canal menos"
                    )
                ) {
                    return null
                }
                return keyStep(key)
            }
        }
    }

    private fun keyAlias(word: String): String? {
        val key = when (word) {
            "inicio", "home" -> "home"
            "confirmar", "ok", "enter" -> "ok"
            "playpause", "play_pause" -> "play_pause"
            "canal_mais", "canal_menos" -> word
            else -> word
        }
        return key.takeIf {
            it in keyCodes || it in jointSpaceKeys ||
                it.startsWith("hdmi")
        }
    }

    private fun parseVolumeStep(rest: String): TvStep? {
        val clean = rest.trim().lowercase()
            .replace(" ", "").replace("%", "")
        fun step(
            description: String, args: JSONObject
        ) = TvStep(description, "tv_volume", args)
        return when {
            clean == "mudo" -> step(
                "volume mudo",
                JSONObject().put("acao", "mudo")
            )
            clean in setOf("subir", "aumentar", "mais", "+") ->
                step(
                    "volume +1",
                    JSONObject().put("acao", "subir")
                        .put("passos", 1)
                )
            clean in setOf(
                "descer", "diminuir", "menos", "abaixar", "-"
            ) -> step(
                "volume -1",
                JSONObject().put("acao", "descer")
                    .put("passos", -1)
            )
            clean.startsWith("subir") ||
                clean.startsWith("aumentar") ||
                clean.startsWith("+") -> {
                val amount = clean.filter { it.isDigit() }
                    .toIntOrNull() ?: return null
                val capped = amount.coerceIn(1, 20)
                step(
                    "volume +$capped",
                    JSONObject().put("acao", "subir")
                        .put("passos", capped)
                )
            }
            clean.startsWith("descer") ||
                clean.startsWith("diminuir") ||
                clean.startsWith("-") -> {
                val amount = clean.filter { it.isDigit() }
                    .toIntOrNull() ?: return null
                val capped = amount.coerceIn(1, 20)
                step(
                    "volume -$capped",
                    JSONObject().put("acao", "descer")
                        .put("passos", -capped)
                )
            }
            clean.toIntOrNull() != null -> {
                val nivel = clean.toInt()
                if (nivel !in 0..100) return null
                step(
                    "volume $nivel",
                    JSONObject().put("acao", "definir")
                        .put("nivel", nivel)
                )
            }
            else -> null
        }
    }

}
