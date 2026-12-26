package com.cysarnujon.chat.control

import android.content.Context
import android.net.Uri
import com.cysarnujon.chat.data.AgentType
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lista 6 (v3.21): avatar de cada agente e grupos de agentes.
 *
 * - Avatar: cada agente nasce com um avatar pronto da galeria do
 *   Espaço dos Três Muses (assets/avatars). Ele pode trocar por
 *   outro pronto, por imagem da galeria do celular (copiada para
 *   dentro do app) ou gerando pelo Pollinations (grátis, sem
 *   chave; uma imagem por vez, ~45s entre elas, logozinha no
 *   canto). A escolha fica em SharedPreferences próprio, por id
 *   do agente, então vale para embutido, de nota e criado.
 * - Grupos: vários grupos criados por ele (nome + agentes), cada
 *   um com conversa própria (thread "grupo:<id>" nas mensagens
 *   da equipe do Lista4). O grupo geral antigo ("grupo") continua.
 */
object Lista6 {

    /** Avatar pronto da galeria do Espaço dos Três Muses. */
    data class ReadyAvatar(val id: String, val name: String) {
        // .b64: o push pelo GitHub é texto; a imagem vai
        // em base64 e é decodificada na tela.
        val assetPath: String get() = "avatars/$id.webp.b64"
    }

    val READY_AVATARS: List<ReadyAvatar> = listOf(
        ReadyAvatar("pikachu", "Pikachu"),
        ReadyAvatar("agumon", "Agumon"),
        ReadyAvatar("greymon", "Greymon"),
        ReadyAvatar("metalgreymon", "MetalGreymon"),
        ReadyAvatar("wargreymon", "WarGreymon"),
        ReadyAvatar("botamon", "Botamon"),
        ReadyAvatar("koromon", "Koromon"),
        ReadyAvatar("omegamon", "Omegamon"),
        ReadyAvatar("suezo", "Suezo"),
        ReadyAvatar("jibak", "Jibak"),
        ReadyAvatar("inuyasha", "Inuyasha"),
        ReadyAvatar("appa", "Appa"),
        ReadyAvatar("raposinha", "Raposinha"),
        ReadyAvatar("dragao", "Dragão sombrio")
    )

    /** Avatar pronto com que cada agente embutido nasce. */
    private val DEFAULT_AVATAR: Map<String, String> = mapOf(
        "conversa" to "pikachu",
        "codigo" to "agumon",
        "escrita" to "koromon",
        "analise" to "greymon",
        "estudos" to "botamon",
        "celular" to "wargreymon",
        "tv" to "appa",
        "notebook" to "metalgreymon",
        "pesquisa" to "suezo",
        "memoria" to "omegamon",
        "topicos" to "jibak",
        "chamada" to "inuyasha",
        "arquivos" to "raposinha",
        "rotina" to "dragao"
    )

    private fun prefs(context: Context) =
        context.applicationContext
            .getSharedPreferences("lista6", Context.MODE_PRIVATE)

    /**
     * Escolha de avatar do agente, codificada:
     * "pronto:<id>", "arquivo:<caminho interno>" ou "" (padrão).
     */
    fun avatarChoice(context: Context, agentId: String): String =
        prefs(context).getString("avatar:$agentId", "") ?: ""

    fun setAvatarChoice(
        context: Context,
        agentId: String,
        choice: String
    ) {
        prefs(context).edit()
            .putString("avatar:$agentId", choice.trim()).apply()
    }

    /** Avatar pronto efetivo (escolha ou padrão de nascença). */
    fun readyAvatarFor(
        context: Context,
        agent: AgentType
    ): ReadyAvatar? {
        val choice = avatarChoice(context, agent.id)
        if (choice.startsWith("pronto:")) {
            val id = choice.removePrefix("pronto:")
            READY_AVATARS.firstOrNull { it.id == id }
                ?.let { return it }
        }
        if (choice.isNotBlank()) return null
        val defaultId = DEFAULT_AVATAR[agent.id]
            ?: READY_AVATARS[
                (agent.id.hashCode() and Int.MAX_VALUE) %
                    READY_AVATARS.size
            ].id
        return READY_AVATARS.firstOrNull { it.id == defaultId }
    }

    /** Arquivo interno do avatar escolhido/gerado, se houver. */
    fun avatarFile(context: Context, agentId: String): File? {
        val choice = avatarChoice(context, agentId)
        if (!choice.startsWith("arquivo:")) return null
        val file = File(choice.removePrefix("arquivo:"))
        return if (file.exists() && file.length() > 0) file
        else null
    }

    private fun avatarDir(context: Context): File =
        File(context.applicationContext.filesDir, "agent_avatars")
            .apply { mkdirs() }

    private fun safeAgentFileName(agentId: String): String =
        agentId.replace(Regex("[^A-Za-z0-9_-]"), "_").take(60)

    /**
     * Copia a imagem da galeria do celular para dentro do app e
     * guarda como avatar do agente. Retorna erro curto ou null.
     */
    fun saveAvatarFromUri(
        context: Context,
        agentId: String,
        uri: Uri
    ): String? {
        return try {
            val bytes = context.contentResolver
                .openInputStream(uri)?.use { it.readBytes() }
                ?: return "Não consegui ler essa imagem."
            if (bytes.isEmpty() || bytes.size > 12_000_000) {
                return "Essa imagem não serve como avatar."
            }
            val file = File(
                avatarDir(context),
                safeAgentFileName(agentId) + ".img"
            )
            file.writeBytes(bytes)
            setAvatarChoice(context, agentId, "arquivo:" + file.path)
            null
        } catch (_: Exception) {
            "Não consegui usar essa imagem como avatar."
        }
    }

    // ---------- gerar avatar pelo Pollinations ----------

    private const val POLLINATIONS_WAIT_MS = 45_000L

    /** Milissegundos até poder gerar outra imagem (0 = pode). */
    fun pollinationsWaitMs(context: Context): Long {
        val last = prefs(context)
            .getLong("pollinations_last_ms", 0L)
        val left = POLLINATIONS_WAIT_MS -
            (System.currentTimeMillis() - last)
        return if (left > 0) left else 0L
    }

    data class GenerateOutcome(val ok: Boolean, val message: String)

    /**
     * Gera o avatar do agente pelo Pollinations (grátis, sem
     * chave) e guarda dentro do app. Bloqueante; chamar fora da
     * thread principal. Uma imagem por vez, ~45s entre elas; a
     * imagem vem com uma logozinha pequena no canto.
     */
    fun generateAvatar(
        context: Context,
        agent: AgentType,
        descricao: String
    ): GenerateOutcome {
        val desc = descricao.trim().take(300)
            .ifBlank { "avatar do agente ${agent.name}" }
        val wait = pollinationsWaitMs(context)
        if (wait > 0) {
            val seconds = (wait + 999) / 1000
            return GenerateOutcome(
                false,
                "O gerador grátis pede ~45s entre imagens. " +
                    "Espera uns ${seconds}s e pede de novo."
            )
        }
        val prompt = "cute avatar portrait, centered, " +
            "simple background: $desc"
        val encoded = URLEncoder.encode(prompt, "UTF-8")
            .replace("+", "%20")
        val seed = (System.currentTimeMillis() % 1_000_000).toInt()
        val url = "https://image.pollinations.ai/prompt/" +
            "$encoded?width=512&height=512&seed=$seed"
        return try {
            val conn = URL(url).openConnection()
                as HttpURLConnection
            conn.connectTimeout = 20_000
            conn.readTimeout = 90_000
            conn.setRequestProperty("User-Agent", "ChatAndroid")
            val code = conn.responseCode
            if (code == 402 || code == 429) {
                prefs(context).edit().putLong(
                    "pollinations_last_ms",
                    System.currentTimeMillis()
                ).apply()
                return GenerateOutcome(
                    false,
                    "O gerador grátis está no limite agora " +
                        "(~45s entre imagens). Tenta de novo " +
                        "daqui a pouco."
                )
            }
            if (code !in 200..299) {
                return GenerateOutcome(
                    false,
                    "O gerador não respondeu agora (erro $code)."
                )
            }
            val bytes = conn.inputStream.use { it.readBytes() }
            if (bytes.size < 1_000) {
                return GenerateOutcome(
                    false,
                    "O gerador não devolveu uma imagem agora."
                )
            }
            prefs(context).edit().putLong(
                "pollinations_last_ms", System.currentTimeMillis()
            ).apply()
            val file = File(
                avatarDir(context),
                safeAgentFileName(agent.id) + ".img"
            )
            file.writeBytes(bytes)
            setAvatarChoice(
                context, agent.id, "arquivo:" + file.path
            )
            GenerateOutcome(
                true,
                "Avatar do agente ${agent.name} gerado e " +
                    "colocado. Veio com a logozinha do gerador " +
                    "no canto."
            )
        } catch (_: Exception) {
            GenerateOutcome(
                false,
                "Não consegui gerar o avatar agora. " +
                    "Confere a internet e tenta de novo."
            )
        }
    }

    // ---------- grupos de agentes ----------

    data class AgentGroup(
        val id: String,
        val name: String,
        val agentIds: List<String>,
        val createdAt: Long
    ) {
        /** Thread das mensagens deste grupo no Lista4. */
        val thread: String get() = "grupo:$id"
    }

    private const val MAX_GROUPS = 30
    private const val GROUP_NAME_CAP = 40

    /** Grupos criados por ele, mais antigos primeiro. */
    fun groups(context: Context): List<AgentGroup> {
        val raw = prefs(context).getString("groups", "[]") ?: "[]"
        val out = mutableListOf<AgentGroup>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = o.optString("name").trim()
                if (id.isBlank() || name.isBlank()) continue
                val ids = mutableListOf<String>()
                val idArr = o.optJSONArray("agentIds")
                if (idArr != null) {
                    for (j in 0 until idArr.length()) {
                        val agentId = idArr.optString(j).trim()
                        if (agentId.isNotBlank() &&
                            agentId !in ids
                        ) {
                            ids.add(agentId)
                        }
                    }
                }
                out.add(
                    AgentGroup(
                        id = id,
                        name = name,
                        agentIds = ids,
                        createdAt = o.optLong("createdAt", 0L)
                    )
                )
            }
        }
        return out.sortedBy { it.createdAt }
    }

    private fun saveGroups(
        context: Context,
        groups: List<AgentGroup>
    ) {
        val arr = JSONArray()
        groups.forEach { group ->
            val ids = JSONArray()
            group.agentIds.forEach { ids.put(it) }
            arr.put(
                JSONObject()
                    .put("id", group.id)
                    .put("name", group.name)
                    .put("agentIds", ids)
                    .put("createdAt", group.createdAt)
            )
        }
        prefs(context).edit()
            .putString("groups", arr.toString()).apply()
    }

    data class GroupResult(
        val group: AgentGroup?,
        val error: String?
    )

    /** Cria ou edita um grupo (id vazio = novo). */
    fun saveGroup(
        context: Context,
        id: String,
        nome: String,
        agentIds: List<String>
    ): GroupResult {
        val name = nome.trim().replace(Regex("\\s+"), " ")
            .take(GROUP_NAME_CAP)
        if (name.isBlank()) {
            return GroupResult(null, "Faltou o nome do grupo.")
        }
        val members = agentIds.map { it.trim() }
            .filter { it.isNotBlank() }.distinct()
        if (members.isEmpty()) {
            return GroupResult(
                null, "Coloca pelo menos um agente no grupo."
            )
        }
        val current = groups(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        val clash = current.withIndex().any { (i, other) ->
            i != idx &&
                other.name.equals(name, ignoreCase = true)
        }
        if (clash) {
            return GroupResult(
                null, "Já existe um grupo chamado \"$name\"."
            )
        }
        val group = if (idx >= 0) {
            current[idx].copy(name = name, agentIds = members)
        } else {
            if (current.size >= MAX_GROUPS) {
                return GroupResult(
                    null,
                    "Você já tem $MAX_GROUPS grupos; " +
                        "apague um antes."
                )
            }
            AgentGroup(
                id = UUID.randomUUID().toString(),
                name = name,
                agentIds = members,
                createdAt = System.currentTimeMillis()
            )
        }
        if (idx >= 0) current[idx] = group else current.add(group)
        saveGroups(context, current)
        return GroupResult(group, null)
    }

    fun deleteGroup(context: Context, id: String): Boolean {
        val current = groups(context).toMutableList()
        val removed = current.removeAll { it.id == id }
        if (removed) saveGroups(context, current)
        return removed
    }
}
