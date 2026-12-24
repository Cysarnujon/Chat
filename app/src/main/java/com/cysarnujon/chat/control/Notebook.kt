package com.cysarnujon.chat.control

import android.content.Context
import android.content.SharedPreferences
import android.os.Build
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Conexão com o notebook dele (v3.8 — pedido dele em
 * 2026-12-24: o aplicativo Chat conectar no notebook para
 * ela mexer lá, com o notebook aceitando a conexão).
 *
 * No notebook roda o programinha companheiro (PowerShell,
 * pasta notebook/ do repositório / chat-notebook.zip na
 * Release): ele mostra um código de 6 dígitos, o usuário
 * digita o endereço e o código aqui, e o notebook mostra
 * um pedido de aceite na primeira vez. Depois do aceite,
 * fica um token guardado criptografado neste aparelho
 * (igual às chaves de API) e só o hash dele no notebook.
 * Ele pode desconectar aqui ou revogar de vez.
 *
 * Só rede local (Wi-Fi de casa): o companheiro recusa
 * quem não estiver na rede local e exige o token em tudo.
 * Senha/código nunca entra em log nem na conversa.
 */
object Notebook {

    private const val PREFS = "chat_notebook"
    const val DEFAULT_PORT = 8765

    /** Tela do notebook capturada: caminho do PNG salvo. */
    @Volatile
    var onScreenCaptured: ((String) -> Unit)? = null

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private fun securePrefs(context: Context): SharedPreferences {
        val appContext = context.applicationContext
        val masterKey = MasterKey.Builder(appContext)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        return EncryptedSharedPreferences.create(
            appContext,
            "chat_secure_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    }

    /**
     * Normaliza o endereço digitado (v3.9): aceita com
     * http:// ou https://, com a porta junto e com caminho
     * no fim (ex.: http://192.168.0.127:8765), devolvendo
     * só o endereço e a porta. Sem porta no texto, usa a
     * porta do campo.
     */
    fun normalizeAddress(
        raw: String,
        fallbackPort: Int = DEFAULT_PORT
    ): Pair<String, Int> {
        var text = raw.trim().replace(" ", "")
        text = text.removePrefix("http://")
            .removePrefix("https://")
            .removePrefix("HTTP://")
            .removePrefix("HTTPS://")
        text = text.substringBefore("/").substringBefore("?")
        var port = fallbackPort
        val colon = text.lastIndexOf(":")
        if (colon > 0) {
            val maybePort = text.substring(colon + 1)
                .toIntOrNull()
            if (maybePort != null && maybePort in 1..65535) {
                port = maybePort
                text = text.substring(0, colon)
            }
        }
        return text.trim() to port
    }

    fun host(context: Context): String =
        normalizeAddress(
            prefs(context).getString("host", "").orEmpty(),
            prefs(context).getInt("port", DEFAULT_PORT)
        ).first

    fun port(context: Context): Int =
        prefs(context).getInt("port", DEFAULT_PORT)

    fun computerName(context: Context): String =
        prefs(context).getString("computer", "").orEmpty()

    private fun token(context: Context): String =
        try {
            securePrefs(context)
                .getString("notebook_token", "").orEmpty()
        } catch (_: Exception) {
            ""
        }

    /** Pareado = tem endereço e token guardados. */
    fun isPaired(context: Context): Boolean =
        host(context).isNotBlank() && token(context).isNotBlank()

    fun saveAddress(context: Context, host: String, port: Int) {
        val (cleanHost, cleanPort) = normalizeAddress(host, port)
        prefs(context).edit()
            .putString("host", cleanHost)
            .putInt("port", cleanPort)
            .apply()
    }

    /** Desconecta aqui: apaga o token deste aparelho. */
    fun disconnect(context: Context) {
        try {
            securePrefs(context).edit()
                .remove("notebook_token").apply()
        } catch (_: Exception) {
        }
        prefs(context).edit().remove("computer").apply()
    }

    private fun client(timeoutSec: Long): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(timeoutSec, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .build()

    private fun baseUrl(context: Context): String =
        "http://${host(context).trim()}:${port(context)}"

    /**
     * Pedido JSON ao companheiro. Bloqueante: chamar fora da
     * thread principal. Erro de rede vira {ok:false, erro}
     * curto e humano, nunca exceção para a tela/modelo.
     */
    fun request(
        context: Context,
        path: String,
        body: JSONObject? = null,
        timeoutSec: Long = 30,
        withToken: Boolean = true
    ): JSONObject {
        if (host(context).isBlank()) {
            return JSONObject().put("ok", false).put(
                "erro",
                "Nenhum endereço de notebook foi colocado ainda " +
                    "em Configurações, em Notebook."
            )
        }
        return try {
            val builder = Request.Builder()
                .url(baseUrl(context) + path)
                .header("Content-Type", "application/json")
            if (withToken && token(context).isNotBlank()) {
                builder.header(
                    "Authorization", "Bearer ${token(context)}"
                )
            }
            if (body != null) {
                builder.post(
                    body.toString()
                        .toRequestBody("application/json".toMediaType())
                )
            } else {
                builder.get()
            }
            client(timeoutSec).newCall(builder.build()).execute()
                .use { response ->
                    val text = response.body?.string().orEmpty()
                    val json = try {
                        if (text.isBlank()) JSONObject()
                        else JSONObject(text)
                    } catch (_: Exception) {
                        JSONObject()
                    }
                    if (!json.has("ok")) {
                        json.put("ok", response.isSuccessful)
                    }
                    if (!response.isSuccessful &&
                        json.optString("erro").isBlank()
                    ) {
                        json.put(
                            "erro",
                            when (response.code) {
                                401 -> "O notebook não reconheceu " +
                                    "este aparelho. Pareie de novo " +
                                    "em Configurações, em Notebook."
                                403 -> "O notebook recusou: só aceita " +
                                    "conexão da rede local (mesmo " +
                                    "Wi-Fi)."
                                else -> "O notebook respondeu erro " +
                                    "${response.code}."
                            }
                        )
                    }
                    json
                }
        } catch (e: Exception) {
            JSONObject().put("ok", false).put(
                "erro",
                "Não consegui falar com o notebook em " +
                    "${host(context)}:${port(context)}. Confira se " +
                    "o programinha está aberto lá, se o celular " +
                    "está no mesmo Wi-Fi e se o endereço está " +
                    "certo. (${e.message ?: "erro de rede"})"
            )
        }
    }

    /**
     * Pareamento (primeira conexão): manda o código de 6
     * dígitos mostrado na janela do notebook e espera ele
     * aceitar lá (até ~70 s). Se aceitar, guarda o token
     * criptografado. Bloqueante.
     */
    fun pair(
        context: Context,
        host: String,
        port: Int,
        code: String
    ): JSONObject {
        saveAddress(context, host, port)
        val body = JSONObject()
            .put("codigo", code.trim())
            .put(
                "aparelho",
                (Build.MANUFACTURER + " " + Build.MODEL).trim()
            )
        val result = request(
            context, "/parear", body,
            timeoutSec = 75, withToken = false
        )
        val newToken = result.optString("token")
        if (result.optBoolean("ok", false) && newToken.isNotBlank()) {
            try {
                securePrefs(context).edit()
                    .putString("notebook_token", newToken).apply()
            } catch (_: Exception) {
                return JSONObject().put("ok", false).put(
                    "erro",
                    "O notebook aceitou, mas não consegui guardar " +
                        "a conexão neste aparelho. Tente de novo."
                )
            }
            prefs(context).edit()
                .putString(
                    "computer",
                    result.optString("computador")
                )
                .apply()
            // Token nunca volta para a tela/conversa.
            result.remove("token")
        }
        return result
    }

    /** Estado da conexão (com token, se pareado). Bloqueante. */
    fun status(context: Context): JSONObject =
        request(context, "/status", null, timeoutSec = 10)

    /** Revoga no notebook e apaga o token daqui. Bloqueante. */
    fun revoke(context: Context): JSONObject {
        val result = if (isPaired(context)) {
            request(
                context, "/revogar", JSONObject(), timeoutSec = 10
            )
        } else {
            JSONObject().put("ok", true)
        }
        disconnect(context)
        return result
    }

    /**
     * PNG atual da tela do notebook (v3.9, tela da
     * bolinha). Bloqueante, timeout curto; null se não
     * der (quem chama mostra a última captura).
     */
    fun fetchScreenPng(context: Context): ByteArray? {
        if (!isPaired(context)) return null
        return try {
            val request = Request.Builder()
                .url(baseUrl(context) + "/tela")
                .header("Authorization", "Bearer ${token(context)}")
                .get()
                .build()
            client(8).newCall(request).execute().use { response ->
                val bytes = response.body?.bytes()
                if (response.isSuccessful && bytes != null &&
                    bytes.isNotEmpty()
                ) bytes else null
            }
        } catch (_: Exception) {
            null
        }
    }

    /** Captura a tela do notebook (PNG) e salva no aparelho. */
    private fun captureScreen(context: Context): JSONObject {
        if (!isPaired(context)) return notPairedResult()
        return try {
            val bytes = fetchScreenPng(context)
            if (bytes == null) {
                JSONObject().put("ok", false).put(
                    "erro",
                    "O notebook não mandou a captura da tela."
                )
            } else {
                    val dir = File(
                        context.applicationContext.filesDir,
                        "notebook"
                    )
                    dir.mkdirs()
                    val file = File(dir, "tela-notebook.png")
                    file.writeBytes(bytes)
                    try {
                        onScreenCaptured?.invoke(file.absolutePath)
                    } catch (_: Exception) {
                    }
                    JSONObject().put("ok", true).put(
                        "mensagem",
                        "Capturei a tela do notebook e coloquei a " +
                            "imagem na conversa para ele ver. " +
                            "Descreva só o que ele pedir; você " +
                            "não enxerga essa imagem diretamente."
                    )
            }
        } catch (e: Exception) {
            JSONObject().put("ok", false).put(
                "erro",
                "Não consegui capturar a tela do notebook. " +
                    "(${e.message ?: "erro de rede"})"
            )
        }
    }

    fun notPairedResult(): JSONObject = JSONObject()
        .put("ok", false)
        .put(
            "mensagem",
            "O notebook ainda não está conectado neste " +
                "aplicativo. Explique curto: abrir o programinha " +
                "chat-notebook no notebook, depois aqui em " +
                "Configurações, em Notebook, colocar o endereço " +
                "e o código de 6 dígitos que aparece lá e " +
                "aceitar no notebook. Não invente que mexeu lá."
        )
        .put("notebook_nao_conectado", true)

    /**
     * Instrução para a IA (conversa e chamada): honesta
     * sobre ter ou não o acesso ao notebook agora.
     */
    fun instruction(context: Context?): String {
        if (context == null) return ""
        if (!CommandToggles.isOn(context, "notebook")) {
            return "\nNOTEBOOK: a chavinha Notebook está " +
                "desligada em Configurações, em Comandos " +
                "ativos. Se ele pedir para mexer no notebook/" +
                "computador, diga curto que está desligado e " +
                "onde ligar; não tente outro caminho."
        }
        if (!isPaired(context)) {
            return "\nNOTEBOOK: você ainda NÃO tem acesso ao " +
                "notebook dele (não foi conectado neste " +
                "aplicativo). Se ele pedir para mexer no " +
                "notebook/computador, diga curto que falta " +
                "conectar em Configurações, em Notebook (abrir " +
                "o programinha chat-notebook lá, colocar " +
                "endereço e código aqui e aceitar no notebook). " +
                "Nunca diga que mexeu lá sem conectar."
        }
        val name = computerName(context).ifBlank { "notebook" }
        return "\nNOTEBOOK (acesso real): você TEM acesso, " +
            "pelo aplicativo, ao notebook dele ($name), que " +
            "já aceitou a conexão. Ferramentas: " +
            "notebook_status (ver se está respondendo), " +
            "notebook_executar (comando no terminal " +
            "PowerShell/cmd: instalar programa, organizar, " +
            "abrir programa), notebook_listar e " +
            "notebook_ler (arquivos/pastas), " +
            "notebook_escrever (criar/editar arquivo de " +
            "texto), notebook_mouse (mover/clicar; x/y de 0 " +
            "a 1000 da tela), notebook_teclas (digitar texto " +
            "ou tecla) e notebook_tela (captura da tela do " +
            "notebook entra na conversa). Use quando ele " +
            "pedir qualquer coisa no notebook/computador, " +
            "sem dizer que não tem acesso. Confira o " +
            "resultado que a ferramenta devolve antes de " +
            "dizer que fez. Antes de apagar, formatar, " +
            "desligar/reiniciar o notebook ou desinstalar " +
            "programa, PERGUNTE e só execute depois do sim " +
            "dele (confirmado=true). NUNCA digite senha ou " +
            "código no notebook. Se a ferramenta disser que " +
            "não conseguiu falar com o notebook, conte isso " +
            "curto (programinha fechado ou outro Wi-Fi), " +
            "sem inventar resultado."
    }

    /**
     * Executa uma ferramenta do notebook pedida pela IA.
     * Bloqueante (rede): chamar fora da thread principal.
     * A confirmação de ação destrutiva é feita antes, pelo
     * PhoneControl (mesmo mecanismo Sim/Não).
     */
    fun executeTool(
        context: Context,
        name: String,
        args: JSONObject
    ): JSONObject {
        if (!isPaired(context)) return notPairedResult()
        val result: JSONObject = when (name) {
            "notebook_status" -> status(context)
            "notebook_executar" -> {
                val command = args.optString("comando").trim()
                if (command.isBlank()) {
                    JSONObject().put("ok", false)
                        .put("erro", "Faltou o comando.")
                } else {
                    request(
                        context, "/executar",
                        JSONObject()
                            .put("comando", command)
                            .put(
                                "tipo",
                                args.optString("tipo")
                                    .ifBlank { "powershell" }
                            )
                            .put(
                                "timeoutSeg",
                                args.optInt("timeout_segundos", 60)
                                    .coerceIn(5, 300)
                            ),
                        timeoutSec = args
                            .optInt("timeout_segundos", 60)
                            .coerceIn(5, 300) + 15L
                    )
                }
            }
            "notebook_listar" -> request(
                context, "/arquivos/listar",
                JSONObject().put(
                    "caminho", args.optString("caminho")
                )
            )
            "notebook_ler" -> request(
                context, "/arquivos/ler",
                JSONObject().put(
                    "caminho", args.optString("caminho")
                )
            )
            "notebook_escrever" -> request(
                context, "/arquivos/escrever",
                JSONObject()
                    .put("caminho", args.optString("caminho"))
                    .put("conteudo", args.optString("conteudo"))
                    .put(
                        "acrescentar",
                        args.optBoolean("acrescentar", false)
                    )
            )
            "notebook_mouse" -> request(
                context, "/mouse",
                JSONObject()
                    .put(
                        "acao",
                        args.optString("acao").ifBlank { "mover" }
                    )
                    .put("x", args.optInt("x", 500).coerceIn(0, 1000))
                    .put("y", args.optInt("y", 500).coerceIn(0, 1000))
                    .put("rolagem", args.optInt("rolagem", 0))
            )
            "notebook_teclas" -> request(
                context, "/teclas",
                JSONObject()
                    .put("texto", args.optString("texto"))
                    .put("teclas", args.optString("teclas"))
            )
            "notebook_tela" -> return captureScreen(context)
            else -> JSONObject().put("ok", false)
                .put("erro", "Ferramenta do notebook desconhecida: $name")
        }
        // Normaliza para o formato das outras ferramentas.
        if (!result.has("mensagem")) {
            val erro = result.optString("erro")
            result.put(
                "mensagem",
                if (erro.isNotBlank()) erro
                else if (result.optBoolean("ok", false)) {
                    "Feito no notebook. Confira o resultado " +
                        "devolvido antes de afirmar."
                } else {
                    "Não consegui fazer isso no notebook."
                }
            )
        }
        return result
    }

    /** Nomes das ferramentas do notebook. */
    val toolNames = setOf(
        "notebook_status", "notebook_executar",
        "notebook_listar", "notebook_ler",
        "notebook_escrever", "notebook_mouse",
        "notebook_teclas", "notebook_tela"
    )

    /**
     * O comando/ação é destrutivo a ponto de exigir o sim
     * dele antes (apagar, formatar, desligar, desinstalar)?
     */
    fun isDestructive(name: String, args: JSONObject): Boolean {
        val text = when (name) {
            "notebook_executar" -> args.optString("comando")
            "notebook_escrever" -> args.optString("caminho")
            else -> ""
        }.lowercase()
        if (text.isBlank()) return false
        return Regex(
            "(remove-item|\\brm\\s+-rf|\\bdel\\s|\\berase\\s|" +
                "rmdir|rd\\s+/s|format\\s|format-volume|" +
                "clear-disk|shutdown|restart-computer|" +
                "stop-computer|uninstall|desinstalar|" +
                "winget\\s+uninstall|choco\\s+uninstall|" +
                "stop-process\\s+-force|taskkill\\s+/f|" +
                "reg\\s+delete|bcdedit|diskpart)"
        ).containsMatchIn(text)
    }
}
