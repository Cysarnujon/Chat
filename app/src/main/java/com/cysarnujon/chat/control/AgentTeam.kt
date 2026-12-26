package com.cysarnujon.chat.control

import android.content.Context
import com.cysarnujon.chat.LearningDiary
import com.cysarnujon.chat.data.AgentType
import com.cysarnujon.chat.data.ChatMessage
import com.cysarnujon.chat.data.Provider
import com.cysarnujon.chat.data.AGENTS
import com.cysarnujon.chat.data.PROVIDERS
import com.cysarnujon.chat.data.Store
import com.cysarnujon.chat.net.ChatApi
import java.text.Normalizer
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Equipe de agentes (Lista 3, itens 5 e 6 — ideias do OpenBot):
 *
 * - Item 5: a assistente principal chama o agente certo para cada parte
 *   da tarefa com a ferramenta `chamar_agente`. Aqui roda uma subchamada
 *   ao modelo (provedor/modelo que o usuário já escolheu, ou o próximo
 *   pronto se der limite 429 e a troca automática estiver ligada) com o
 *   systemPrompt daquele agente + Cérebro/aprendizados, e o resultado
 *   volta para a principal continuar. O subagente NÃO tem ferramentas:
 *   não controla celular/notebook/TV e não chama outro agente — quem
 *   executa e confirma ação sensível continua sendo a principal.
 *   Limite de [MAX_CALLS] chamadas por janela de [WINDOW_MS] para não
 *   estourar a cota dos provedores gratuitos nem entrar em loop.
 * - Item 6: agentes criados pelo usuário (falando ou escrevendo) ficam
 *   guardados localmente em SharedPreferences próprio ("user_agents"),
 *   sem nenhuma chave/segredo, e aparecem junto dos embutidos e dos das
 *   notas. Criar exige a proposta conferida e o "Sim" do usuário; nome
 *   igual ao de um agente existente nunca sobrescreve sem confirmação
 *   explícita de substituir.
 *
 * A seleção atual (provedor, modelo, agentes disponíveis, Cérebro) é
 * registrada pelo MainActivity em [selectionProvider], porque as
 * ferramentas do PhoneControl não conhecem o estado da tela.
 */
object AgentTeam {

    /** Teto de subchamadas por tarefa (janela curta), anti-loop/cota. */
    const val MAX_CALLS = 4
    private const val WINDOW_MS = 180_000L
    private const val RESULT_CAP = 6_000
    private const val NAME_CAP = 40
    private const val DESC_CAP = 140
    private const val PROMPT_CAP = 4_000
    private const val MAX_USER_AGENTS = 40

    data class Selection(
        val provider: Provider,
        val model: String,
        val agents: List<AgentType>,
        val brainText: String,
        val memoryText: String,
        val temperature: Float,
        val autoFallback: Boolean,
        /** Próximos provedores prontos (troca automática 429). */
        val fallbackCandidates: List<Pair<Provider, String>> = emptyList()
    )

    /** Registrado pelo MainActivity; lido na hora da ferramenta. */
    @Volatile
    var selectionProvider: (() -> Selection?)? = null

    /** Avisa a tela para reler os agentes criados (seletor atualizado). */
    @Volatile
    var onAgentsChanged: (() -> Unit)? = null

    // ---------- agentes criados pelo usuário (item 6) ----------

    private fun prefs(context: Context) =
        context.applicationContext
            .getSharedPreferences("user_agents", Context.MODE_PRIVATE)

    /** Agentes criados pelo usuário, na ordem em que foram salvos. */
    fun userAgents(context: Context): List<AgentType> {
        val raw = prefs(context).getString("agents", "[]") ?: "[]"
        val out = mutableListOf<AgentType>()
        runCatching {
            val arr = JSONArray(raw)
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val name = o.optString("name").trim()
                val prompt = o.optString("systemPrompt").trim()
                if (id.isBlank() || name.isBlank() || prompt.isBlank()) {
                    continue
                }
                out.add(
                    AgentType(
                        id = id,
                        name = name,
                        description = o.optString("description").trim()
                            .ifBlank { "Agente criado por você" },
                        systemPrompt = prompt
                    )
                )
            }
        }
        return out
    }

    private fun saveUserAgents(context: Context, agents: List<AgentType>) {
        val arr = JSONArray()
        agents.forEach { agent ->
            arr.put(
                JSONObject()
                    .put("id", agent.id)
                    .put("name", agent.name)
                    .put("description", agent.description)
                    .put("systemPrompt", agent.systemPrompt)
            )
        }
        prefs(context).edit().putString("agents", arr.toString()).apply()
        onAgentsChanged?.invoke()
    }

    /** Resultado de salvar/editar: agente salvo ou erro curto. */
    data class SaveResult(val agent: AgentType?, val error: String?)

    /**
     * Salva um agente novo ou substitui um criado com o mesmo nome
     * (só quando [substituir] é true, após o "Sim" do usuário).
     * Nunca guarda texto que pareça senha/código/PIN/chave.
     */
    fun saveUserAgent(
        context: Context,
        nome: String,
        descricao: String,
        instrucoes: String,
        substituir: Boolean
    ): SaveResult {
        val name = nome.trim().replace(Regex("\\s+"), " ").take(NAME_CAP)
        val desc = descricao.trim().replace(Regex("\\s+"), " ")
            .take(DESC_CAP)
            .ifBlank { "Agente criado por você" }
        val prompt = instrucoes.trim().take(PROMPT_CAP)
        if (name.isBlank() || prompt.isBlank()) {
            return SaveResult(null, "Faltou nome ou instruções do agente.")
        }
        if (looksLikeSecret(name) || looksLikeSecret(desc) ||
            looksLikeSecret(prompt)
        ) {
            return SaveResult(
                null,
                "Não salvei: as instruções parecem conter senha, " +
                    "código ou chave. Agente não guarda segredo."
            )
        }
        val current = userAgents(context).toMutableList()
        val sameIdx = current.indexOfFirst {
            normalize(it.name) == normalize(name)
        }
        if (sameIdx >= 0 && !substituir) {
            return SaveResult(
                null,
                "Já existe um agente seu chamado \"$name\"."
            )
        }
        val agent = AgentType(
            id = if (sameIdx >= 0) current[sameIdx].id
            else "meu:" + UUID.randomUUID().toString(),
            name = name,
            description = desc,
            systemPrompt = prompt
        )
        if (sameIdx >= 0) {
            current[sameIdx] = agent
        } else {
            if (current.size >= MAX_USER_AGENTS) {
                return SaveResult(
                    null,
                    "Você já tem $MAX_USER_AGENTS agentes criados; " +
                        "apague um na aba Agentes do Cérebro."
                )
            }
            current.add(agent)
        }
        saveUserAgents(context, current)
        return SaveResult(agent, null)
    }

    /** Edita um agente criado (aba Agentes do Cérebro). */
    fun updateUserAgent(
        context: Context,
        id: String,
        nome: String,
        descricao: String,
        instrucoes: String
    ): SaveResult {
        val current = userAgents(context).toMutableList()
        val idx = current.indexOfFirst { it.id == id }
        if (idx < 0) return SaveResult(null, "Agente não encontrado.")
        val name = nome.trim().replace(Regex("\\s+"), " ").take(NAME_CAP)
        val desc = descricao.trim().replace(Regex("\\s+"), " ")
            .take(DESC_CAP)
            .ifBlank { "Agente criado por você" }
        val prompt = instrucoes.trim().take(PROMPT_CAP)
        if (name.isBlank() || prompt.isBlank()) {
            return SaveResult(null, "Faltou nome ou instruções do agente.")
        }
        if (looksLikeSecret(name) || looksLikeSecret(desc) ||
            looksLikeSecret(prompt)
        ) {
            return SaveResult(
                null,
                "Não salvei: parece conter senha, código ou chave."
            )
        }
        val clash = current.withIndex().any { (i, other) ->
            i != idx && normalize(other.name) == normalize(name)
        }
        if (clash) {
            return SaveResult(
                null, "Já existe outro agente seu chamado \"$name\"."
            )
        }
        val agent = AgentType(id, name, desc, prompt)
        current[idx] = agent
        saveUserAgents(context, current)
        return SaveResult(agent, null)
    }

    fun deleteUserAgent(context: Context, id: String): Boolean {
        val current = userAgents(context).toMutableList()
        val removed = current.removeAll { it.id == id }
        if (removed) saveUserAgents(context, current)
        return removed
    }

    private fun normalize(text: String): String {
        val noAccent = Normalizer.normalize(text, Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return noAccent.lowercase().trim().replace(Regex("\\s+"), " ")
    }

    /** Mesma rede de segurança do diário de aprendizados. */
    private fun looksLikeSecret(text: String): Boolean =
        LearningDiary.looksLikeSecret(text)

    // ---------- equipe trabalhando (item 5) ----------

    private val callTimes = ArrayDeque<Long>()

    @Synchronized
    private fun registerCall(): Boolean {
        val now = System.currentTimeMillis()
        while (callTimes.isNotEmpty() &&
            now - callTimes.first() > WINDOW_MS
        ) {
            callTimes.removeFirst()
        }
        if (callTimes.size >= MAX_CALLS) return false
        callTimes.addLast(now)
        return true
    }

    /** Agentes que a principal pode chamar agora (embutidos+notas+meus). */
    fun availableAgents(context: Context?): List<AgentType> {
        val fromSelection = runCatching { selectionProvider?.invoke() }
            .getOrNull()?.agents
        if (!fromSelection.isNullOrEmpty()) return fromSelection
        return if (context != null) AGENTS + userAgents(context)
        else AGENTS
    }

    fun findAgent(context: Context, wanted: String): AgentType? {
        val agents = availableAgents(context)
        val target = normalize(wanted)
        if (target.isBlank()) return null
        return agents.firstOrNull { normalize(it.name) == target }
            ?: agents.firstOrNull { normalize(it.id) == target }
            ?: agents.firstOrNull {
                normalize(it.name).startsWith(target) ||
                    target.startsWith(normalize(it.name))
            }
    }

    /** Instrução da equipe para a assistente principal (todas as vias). */
    fun instruction(context: Context?): String {
        val names = availableAgents(context).joinToString(", ") {
            "${it.name} (${it.description})"
        }
        return "EQUIPE DE AGENTES: você pode chamar um agente " +
            "especialista para uma parte da tarefa com a ferramenta " +
            "chamar_agente {agente, tarefa}, sem o usuário trocar de " +
            "agente na mão. Agentes disponíveis: $names. Use quando uma " +
            "parte pede outra especialidade (ex.: revisar um código, " +
            "escrever um texto, analisar dados, montar um plano de " +
            "estudos) ou quando o usuário pedir para chamar um agente. " +
            "A tarefa passada ao agente deve ser completa e se bastar " +
            "(ele não vê a conversa nem tem ferramentas: não controla " +
            "celular, notebook ou TV, não pesquisa na internet e não " +
            "chama outro agente). O resultado volta para você: confira, " +
            "junte com o resto e responda ao usuário contando em uma " +
            "frase qual agente chamou e o que ele trouxe. No máximo " +
            "$MAX_CALLS chamadas por tarefa; para conversa simples, " +
            "responda você mesma, sem chamar agente. Ação sensível " +
            "(pagar, apagar, enviar, comentar, assinar, curtir) " +
            "continua precisando da confirmação do usuário e é você " +
            "quem executa — nunca passe isso para o agente.\n" +
            "CRIAR AGENTE FALANDO: se o usuário pedir para criar um " +
            "agente novo descrevendo o que ele faz, monte nome curto, " +
            "descrição de uma linha e instruções claras (papel, jeito " +
            "de responder, limites) e chame criar_agente {nome, " +
            "descricao, instrucoes}. O aplicativo mostra a proposta e " +
            "só salva depois que o usuário confirmar; conte a proposta " +
            "para ele conferir. Nunca coloque senha, código, PIN ou " +
            "chave nas instruções. Se já existir agente com esse nome, " +
            "o aplicativo pergunta antes de substituir."
    }

    data class CallOutcome(
        val ok: Boolean,
        val message: String,
        val agentName: String = "",
        val via: String = ""
    )

    /**
     * Roda a subchamada ao agente (bloqueante; chamar fora da thread
     * principal). Erro volta curto e honesto, sem inventar resultado.
     */
    fun callAgent(
        context: Context,
        wantedAgent: String,
        tarefa: String
    ): CallOutcome {
        val task = tarefa.trim().take(4_000)
        if (task.isBlank()) {
            return CallOutcome(false, "Faltou a tarefa para o agente.")
        }
        val agent = findAgent(context, wantedAgent)
            ?: return CallOutcome(
                false,
                "Não achei o agente \"$wantedAgent\". Disponíveis: " +
                    availableAgents(context)
                        .joinToString(", ") { it.name } + "."
            )
        if (!registerCall()) {
            return CallOutcome(
                false,
                "Limite de $MAX_CALLS chamadas de agente nesta tarefa " +
                    "atingido, para não estourar a cota. Continue você " +
                    "mesma com o que já tem.",
                agentName = agent.name
            )
        }
        val history = listOf(
            ChatMessage(
                role = "user",
                text = "Tarefa passada pela assistente principal " +
                    "para você, agente ${agent.name}:\n\n$task\n\n" +
                    "Responda só com o resultado da tarefa, completo " +
                    "e direto, para a principal juntar e entregar ao " +
                    "usuário. Você não tem ferramentas nem internet: " +
                    "se faltar informação, diga o que falta em vez " +
                    "de inventar."
            )
        )
        return runWithCandidates(context, agent, history, task)
    }

    /**
     * Conversa direta com um agente (tela "Equipe"): igual a
     * [callAgent], mas com o histórico real da conversa com ele
     * (últimas 20 mensagens, só "user"/"assistant" com texto). Mesmo
     * limite de chamadas e mesmo loop de candidatos/troca 429.
     * Bloqueante; chamar fora da thread principal.
     */
    fun chatWithAgent(
        context: Context,
        wantedAgent: String,
        history: List<ChatMessage>
    ): CallOutcome {
        val cleanHistory = history
            .filter {
                (it.role == "user" || it.role == "assistant") &&
                    it.text.isNotBlank()
            }
            .takeLast(20)
            .map { it.copy(text = it.text.trim().take(4_000)) }
        if (cleanHistory.isEmpty()) {
            return CallOutcome(false, "Faltou a mensagem para o agente.")
        }
        val agent = findAgent(context, wantedAgent)
            ?: return CallOutcome(
                false,
                "Não achei o agente \"$wantedAgent\". Disponíveis: " +
                    availableAgents(context)
                        .joinToString(", ") { it.name } + "."
            )
        if (!registerCall()) {
            return CallOutcome(
                false,
                "Limite de $MAX_CALLS chamadas de agente nesta tarefa " +
                    "atingido, para não estourar a cota. Continue você " +
                    "mesma com o que já tem.",
                agentName = agent.name
            )
        }
        val request = cleanHistory.lastOrNull { it.role == "user" }
            ?.text.orEmpty()
        return runWithCandidates(context, agent, cleanHistory, request)
    }

    /**
     * Loop comum de [callAgent] e [chatWithAgent]: monta os
     * candidatos (provedor/modelo atual + próximos prontos se a troca
     * automática estiver ligada), tenta cada um e só passa para o
     * próximo em limite de uso (429). Registra na Lista4 quem está
     * trabalhando e o repasse (pedido + resumo do resultado).
     */
    private fun runWithCandidates(
        context: Context,
        agent: AgentType,
        history: List<ChatMessage>,
        requestForHandoff: String
    ): CallOutcome {
        runCatching { Lista4.setWorking(context, agent.name, true) }
        try {
            val outcome = tryCandidates(context, agent, history)
            runCatching {
                Lista4.addHandoff(
                    context = context,
                    agentName = agent.name,
                    request = requestForHandoff.take(500),
                    result = outcome.message.take(1_000),
                    working = false
                )
            }
            return outcome
        } finally {
            runCatching { Lista4.setWorking(context, agent.name, false) }
        }
    }

    private fun tryCandidates(
        context: Context,
        agent: AgentType,
        history: List<ChatMessage>
    ): CallOutcome {
        val selection = runCatching { selectionProvider?.invoke() }
            .getOrNull()
        val store = Store(context.applicationContext)
        val candidates = mutableListOf<Pair<Provider, String>>()
        if (selection != null && selection.model.isNotBlank()) {
            candidates.add(selection.provider to selection.model)
            if (selection.autoFallback) {
                candidates.addAll(selection.fallbackCandidates)
            }
        }
        if (candidates.isEmpty()) {
            PROVIDERS.firstOrNull { provider ->
                provider.isReady(
                    store.getKey(provider.id), store.getExtra(provider.id)
                )
            }?.let { provider ->
                val model = provider.models.firstOrNull().orEmpty()
                if (model.isNotBlank()) candidates.add(provider to model)
            }
        }
        if (candidates.isEmpty()) {
            return CallOutcome(
                false,
                "Nenhum provedor pronto para chamar o agente " +
                    "${agent.name} agora.",
                agentName = agent.name
            )
        }
        var lastError = ""
        for ((provider, model) in candidates) {
            try {
                val text = ChatApi.completeChat(
                    provider = provider,
                    apiKey = store.getKey(provider.id).orEmpty(),
                    accountId = store.getExtra(provider.id),
                    model = model,
                    agent = agent,
                    history = history,
                    temperature = selection?.temperature ?: 0.7f,
                    memoryText = selection?.memoryText ?: "",
                    brainText = selection?.brainText ?: ""
                ).trim()
                if (text.isBlank()) {
                    lastError = "O agente ${agent.name} não respondeu."
                    continue
                }
                return CallOutcome(
                    ok = true,
                    message = text.take(RESULT_CAP),
                    agentName = agent.name,
                    via = "${provider.name} · $model"
                )
            } catch (e: ChatApi.ChatHttpException) {
                lastError = e.message ?: "Erro no provedor."
                // Só tenta o próximo provedor em limite de uso (429),
                // igual à troca automática da conversa principal.
                if (e.code != 429) break
            } catch (e: Exception) {
                lastError = e.message ?: "Erro ao chamar o agente."
                break
            }
        }
        return CallOutcome(
            false,
            "Não consegui chamar o agente ${agent.name} agora: " +
                lastError,
            agentName = agent.name
        )
    }
}
