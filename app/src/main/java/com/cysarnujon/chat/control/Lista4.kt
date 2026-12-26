package com.cysarnujon.chat.control

import android.content.Context
import android.content.SharedPreferences
import com.cysarnujon.chat.LearningDiary
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Lista 4 (iniciativa e organização): armazenamento local dos itens
 * novos — tarefas em segundo plano, conversa da equipe, repasses entre
 * agentes, projetos, arquivos editáveis com versões, permissões por
 * ferramenta, tópicos, plano numerado, resumo de conversa longa e
 * preferências de modelo/pesquisa.
 *
 * Tudo fica num SharedPreferences próprio ("lista4"), em JSON, sem
 * nenhuma chave/segredo. Quem usa (MainActivity, PhoneControl,
 * AgentTeam) só chama esta API; nenhuma tela é obrigada a conhecer o
 * formato guardado.
 *
 * Regras de segurança:
 * - texto que pareça senha/código/PIN/chave (mesma heurística do
 *   [LearningDiary.looksLikeSecret]) NÃO é guardado em tarefa,
 *   mensagem da equipe, repasse, projeto, arquivo, tópico, plano nem
 *   resumo compactado — a função retorna null/false ou ignora;
 * - toda leitura de JSON é defensiva (runCatching + opt*): dado
 *   corrompido vira lista vazia/valor padrão, nunca quebra o app;
 * - tetos de quantidade e de tamanho em tudo, para o armazenamento
 *   não crescer sem limite.
 */
object Lista4 {

    // ---------- tipos ----------

    /**
     * Tarefa em segundo plano. [status]: "pendente", "fazendo",
     * "pronta" ou "erro". [doneAt] 0 enquanto não terminou.
     */
    data class BgTask(
        val id: String,
        val title: String,
        val detail: String,
        val status: String,
        val createdAt: Long,
        val doneAt: Long,
        val result: String
    )

    /**
     * Mensagem da tela "Equipe". [thread] é "grupo" (conversa de
     * todos) ou o id do agente (conversa individual). [author] é
     * "Você" ou o nome do agente.
     */
    data class TeamMsg(
        val id: String,
        val thread: String,
        val author: String,
        val text: String,
        val createdAt: Long
    )

    /**
     * Repasse de trabalho para um agente (quem fez o quê). [working]
     * true enquanto ele ainda está trabalhando naquele pedido.
     */
    data class Handoff(
        val id: String,
        val agentName: String,
        val request: String,
        val result: String,
        val createdAt: Long,
        val working: Boolean
    )

    /** Projeto por assunto: instruções + memória próprias. */
    data class Project(
        val id: String,
        val name: String,
        val instructions: String,
        val memory: String,
        val createdAt: Long
    )

    /**
     * Arquivo editável com versões: [versions] são os conteúdos, do
     * mais antigo ao mais novo; a última é a atual.
     */
    data class DocFile(
        val id: String,
        val title: String,
        val versions: List<String>,
        val updatedAt: Long
    ) {
        /** Conteúdo atual (última versão), ou "" se não houver. */
        val currentContent: String get() = versions.lastOrNull().orEmpty()
    }

    /**
     * Nó de tópico organizado em segundo plano. [path] é a hierarquia
     * separada por "/", ex.: "Casa/TV". [messageRefs] são referências
     * curtas às mensagens, ex.: "26/12 — pediu para ligar a TV".
     */
    data class TopicNode(
        val path: String,
        val summary: String,
        val messageRefs: List<String>,
        val updatedAt: Long
    )

    /** Passo do plano numerado (item: plano + refazer daqui). */
    data class PlanStep(
        val text: String,
        val done: Boolean
    )

    /** Status possíveis de [BgTask]. */
    val BG_STATUSES = listOf("pendente", "fazendo", "pronta", "erro")

    /** Valores possíveis de permissão por ferramenta. */
    val TOOL_PERMISSION_VALUES = listOf("livre", "perguntar", "bloqueado")

    /** Focos de pesquisa possíveis ("" = sem foco). */
    val RESEARCH_FOCUSES = listOf("", "videos", "precos", "noticias", "simples")

    /**
     * Ferramentas sensíveis conhecidas (nomes reais do PhoneControl):
     * por padrão pedem confirmação ("perguntar"). "modo_aviao" não é
     * ferramenta própria — é argumento da ferramenta "atalho" —, por
     * isso "atalho" entra aqui; "apagar_conversa" é destino de
     * "navegar_app", não ferramenta, então não entra.
     */
    private val SENSITIVE_TOOLS = setOf(
        "fechar_aplicativo",
        "limpar_notificacoes",
        "responder_notificacao",
        "dispensar_notificacao",
        "mandar_email_trevor",
        "bloquear_tela",
        "atualizar_aplicativo",
        "atalho",
        "notebook_executar",
        "notebook_escrever"
    )

    // ---------- tetos ----------

    private const val PREFS_NAME = "lista4"
    private const val MAX_BG_TASKS = 60
    private const val MAX_TEAM_MSGS_PER_THREAD = 200
    private const val MAX_HANDOFFS = 80
    private const val MAX_PROJECTS = 30
    private const val MAX_DOCS = 40
    private const val MAX_DOC_VERSIONS = 20
    private const val MAX_TOPICS = 200
    private const val MAX_TOPIC_REFS = 30
    private const val MAX_PENDING_TOPIC_MSGS = 300
    private const val MAX_PLAN_STEPS = 30
    private const val MAX_COMPACT_SUMMARIES = 40

    private const val TITLE_CAP = 140
    private const val DETAIL_CAP = 2_000
    private const val RESULT_CAP = 4_000
    private const val MSG_CAP = 4_000
    private const val NAME_CAP = 80
    private const val PROJECT_TEXT_CAP = 4_000
    private const val DOC_TITLE_CAP = 120
    private const val DOC_CONTENT_CAP = 20_000
    private const val TOPIC_PATH_CAP = 120
    private const val TOPIC_SUMMARY_CAP = 600
    private const val TOPIC_REF_CAP = 160
    private const val PENDING_MSG_CAP = 500
    private const val PLAN_STEP_CAP = 240
    private const val COMPACT_CAP = 4_000
    private const val PROJECT_CONTEXT_CAP = 6_000

    // ---------- base ----------

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** Lê um JSONArray guardado; qualquer problema vira array vazio. */
    private fun loadArray(context: Context, key: String): JSONArray =
        runCatching {
            JSONArray(prefs(context).getString(key, "[]") ?: "[]")
        }.getOrElse { JSONArray() }

    private fun saveArray(context: Context, key: String, array: JSONArray) {
        runCatching {
            prefs(context).edit().putString(key, array.toString()).apply()
        }
    }

    private fun loadObject(context: Context, key: String): JSONObject =
        runCatching {
            JSONObject(prefs(context).getString(key, "{}") ?: "{}")
        }.getOrElse { JSONObject() }

    private fun saveObject(context: Context, key: String, obj: JSONObject) {
        runCatching {
            prefs(context).edit().putString(key, obj.toString()).apply()
        }
    }

    /** true se o texto parece segredo e não deve ser guardado. */
    private fun secret(text: String): Boolean =
        text.isNotBlank() && LearningDiary.looksLikeSecret(text)

    private fun cleanLine(text: String, cap: Int): String =
        text.replace(Regex("\\s+"), " ").trim().take(cap).trim()

    private fun newId(): String = UUID.randomUUID().toString()

    // ---------- tarefas em segundo plano + iniciativa ----------

    /** Tarefas em segundo plano, mais recentes primeiro. */
    @Synchronized
    fun bgTasks(context: Context): List<BgTask> {
        val arr = loadArray(context, "bg_tasks")
        val out = mutableListOf<BgTask>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val title = o.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            out.add(
                BgTask(
                    id = id,
                    title = title,
                    detail = o.optString("detail"),
                    status = o.optString("status", "pendente")
                        .takeIf { it in BG_STATUSES } ?: "pendente",
                    createdAt = o.optLong("createdAt", 0L),
                    doneAt = o.optLong("doneAt", 0L),
                    result = o.optString("result")
                )
            )
        }
        return out.sortedByDescending { it.createdAt }
    }

    private fun saveBgTasks(context: Context, tasks: List<BgTask>) {
        val arr = JSONArray()
        tasks.take(MAX_BG_TASKS).forEach { t ->
            arr.put(
                JSONObject()
                    .put("id", t.id)
                    .put("title", t.title)
                    .put("detail", t.detail)
                    .put("status", t.status)
                    .put("createdAt", t.createdAt)
                    .put("doneAt", t.doneAt)
                    .put("result", t.result)
            )
        }
        saveArray(context, "bg_tasks", arr)
    }

    /**
     * Cria uma tarefa "pendente". Retorna null se o título ficar vazio
     * ou se título/detalhe parecerem segredo.
     */
    @Synchronized
    fun addBgTask(context: Context, title: String, detail: String): BgTask? {
        val cleanTitle = cleanLine(title, TITLE_CAP)
        val cleanDetail = detail.trim().take(DETAIL_CAP)
        if (cleanTitle.isBlank() || secret(cleanTitle) ||
            secret(cleanDetail)
        ) {
            return null
        }
        val task = BgTask(
            id = newId(),
            title = cleanTitle,
            detail = cleanDetail,
            status = "pendente",
            createdAt = System.currentTimeMillis(),
            doneAt = 0L,
            result = ""
        )
        saveBgTasks(context, listOf(task) + bgTasks(context))
        return task
    }

    /**
     * Atualiza status (e resultado, se vier) de uma tarefa. Ao virar
     * "pronta"/"erro", marca [BgTask.doneAt]; voltando para
     * "pendente"/"fazendo", limpa. Resultado que pareça segredo é
     * ignorado (mantém o anterior). false se o id não existir ou o
     * status for inválido.
     */
    @Synchronized
    fun updateBgTask(
        context: Context,
        id: String,
        status: String,
        result: String = ""
    ): Boolean {
        val cleanStatus = status.trim().lowercase(Locale.ROOT)
        if (cleanStatus !in BG_STATUSES) return false
        val tasks = bgTasks(context).toMutableList()
        val idx = tasks.indexOfFirst { it.id == id }
        if (idx < 0) return false
        val cleanResult = result.trim().take(RESULT_CAP)
        tasks[idx] = tasks[idx].copy(
            status = cleanStatus,
            result = if (cleanResult.isBlank() || secret(cleanResult)) {
                tasks[idx].result
            } else {
                cleanResult
            },
            doneAt = if (cleanStatus == "pronta" || cleanStatus == "erro") {
                System.currentTimeMillis()
            } else {
                0L
            }
        )
        saveBgTasks(context, tasks)
        return true
    }

    @Synchronized
    fun deleteBgTask(context: Context, id: String): Boolean {
        val tasks = bgTasks(context).toMutableList()
        val removed = tasks.removeAll { it.id == id }
        if (removed) saveBgTasks(context, tasks)
        return removed
    }

    /** Iniciativa ligada? (ela notar e começar sozinha) Padrão: sim. */
    fun initiativeEnabled(context: Context): Boolean =
        prefs(context).getBoolean("initiative_enabled", true)

    fun setInitiativeEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("initiative_enabled", enabled)
            .apply()
    }

    /** Resumo diário ligado? Padrão: sim. */
    fun dailySummaryEnabled(context: Context): Boolean =
        prefs(context).getBoolean("daily_summary_enabled", true)

    fun setDailySummaryEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit()
            .putBoolean("daily_summary_enabled", enabled).apply()
    }

    /** Hora do resumo diário (0–23). Padrão: 8. */
    fun dailySummaryHour(context: Context): Int =
        prefs(context).getInt("daily_summary_hour", 8).coerceIn(0, 23)

    fun setDailySummaryHour(context: Context, hour: Int) {
        prefs(context).edit()
            .putInt("daily_summary_hour", hour.coerceIn(0, 23)).apply()
    }

    /** Último dia (ex.: "2026-12-26") em que o resumo diário saiu. */
    fun lastDailySummaryDay(context: Context): String =
        prefs(context).getString("last_daily_summary_day", "") ?: ""

    fun setLastDailySummaryDay(context: Context, day: String) {
        prefs(context).edit()
            .putString("last_daily_summary_day", day.trim().take(20))
            .apply()
    }

    // ---------- equipe: mensagens e repasses ----------

    /** Mensagens de uma conversa da equipe, mais antigas primeiro. */
    @Synchronized
    fun teamMessages(context: Context, thread: String): List<TeamMsg> {
        val wanted = thread.trim().ifBlank { "grupo" }
        val arr = loadArray(context, "team_messages")
        val out = mutableListOf<TeamMsg>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            if (o.optString("thread") != wanted) continue
            val id = o.optString("id")
            val text = o.optString("text")
            if (id.isBlank() || text.isBlank()) continue
            out.add(
                TeamMsg(
                    id = id,
                    thread = wanted,
                    author = o.optString("author").ifBlank { "Você" },
                    text = text,
                    createdAt = o.optLong("createdAt", 0L)
                )
            )
        }
        return out.sortedBy { it.createdAt }
            .takeLast(MAX_TEAM_MSGS_PER_THREAD)
    }

    private fun allTeamMessages(context: Context): MutableList<TeamMsg> {
        val arr = loadArray(context, "team_messages")
        val out = mutableListOf<TeamMsg>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val text = o.optString("text")
            val thread = o.optString("thread")
            if (id.isBlank() || text.isBlank() || thread.isBlank()) {
                continue
            }
            out.add(
                TeamMsg(
                    id = id,
                    thread = thread,
                    author = o.optString("author").ifBlank { "Você" },
                    text = text,
                    createdAt = o.optLong("createdAt", 0L)
                )
            )
        }
        return out
    }

    private fun saveTeamMessages(context: Context, msgs: List<TeamMsg>) {
        // Teto por conversa, mantendo as mais recentes de cada uma.
        val kept = msgs.groupBy { it.thread }.values.flatMap { thread ->
            thread.sortedBy { it.createdAt }
                .takeLast(MAX_TEAM_MSGS_PER_THREAD)
        }.sortedBy { it.createdAt }
        val arr = JSONArray()
        kept.forEach { m ->
            arr.put(
                JSONObject()
                    .put("id", m.id)
                    .put("thread", m.thread)
                    .put("author", m.author)
                    .put("text", m.text)
                    .put("createdAt", m.createdAt)
            )
        }
        saveArray(context, "team_messages", arr)
    }

    /**
     * Guarda uma mensagem da equipe. Retorna null se o texto ficar
     * vazio ou parecer segredo.
     */
    @Synchronized
    fun addTeamMessage(
        context: Context,
        thread: String,
        author: String,
        text: String
    ): TeamMsg? {
        val cleanText = text.trim().take(MSG_CAP)
        if (cleanText.isBlank() || secret(cleanText)) return null
        val msg = TeamMsg(
            id = newId(),
            thread = thread.trim().ifBlank { "grupo" }.take(NAME_CAP),
            author = cleanLine(author, NAME_CAP).ifBlank { "Você" },
            text = cleanText,
            createdAt = System.currentTimeMillis()
        )
        val all = allTeamMessages(context)
        all.add(msg)
        saveTeamMessages(context, all)
        return msg
    }

    /** Repasses para agentes, mais recentes primeiro. */
    @Synchronized
    fun handoffs(context: Context): List<Handoff> {
        val arr = loadArray(context, "handoffs")
        val out = mutableListOf<Handoff>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val agent = o.optString("agentName")
            if (id.isBlank() || agent.isBlank()) continue
            out.add(
                Handoff(
                    id = id,
                    agentName = agent,
                    request = o.optString("request"),
                    result = o.optString("result"),
                    createdAt = o.optLong("createdAt", 0L),
                    working = o.optBoolean("working", false)
                )
            )
        }
        return out.sortedByDescending { it.createdAt }
    }

    private fun saveHandoffs(context: Context, items: List<Handoff>) {
        val arr = JSONArray()
        items.take(MAX_HANDOFFS).forEach { h ->
            arr.put(
                JSONObject()
                    .put("id", h.id)
                    .put("agentName", h.agentName)
                    .put("request", h.request)
                    .put("result", h.result)
                    .put("createdAt", h.createdAt)
                    .put("working", h.working)
            )
        }
        saveArray(context, "handoffs", arr)
    }

    /**
     * Registra um repasse. Pedido/resultado que pareçam segredo são
     * trocados por um aviso curto (o registro de quem trabalhou fica,
     * o segredo não). Retorna null só se faltar o nome do agente.
     */
    @Synchronized
    fun addHandoff(
        context: Context,
        agentName: String,
        request: String,
        result: String,
        working: Boolean = false
    ): Handoff? {
        val name = cleanLine(agentName, NAME_CAP)
        if (name.isBlank()) return null
        val cleanRequest = request.trim().take(DETAIL_CAP)
        val cleanResult = result.trim().take(RESULT_CAP)
        val handoff = Handoff(
            id = newId(),
            agentName = name,
            request = if (secret(cleanRequest)) {
                "(pedido não guardado: parecia segredo)"
            } else {
                cleanRequest
            },
            result = if (secret(cleanResult)) {
                "(resultado não guardado: parecia segredo)"
            } else {
                cleanResult
            },
            createdAt = System.currentTimeMillis(),
            working = working
        )
        saveHandoffs(context, listOf(handoff) + handoffs(context))
        return handoff
    }

    /** Agentes trabalhando agora (registro "quem está trabalhando"). */
    fun workingAgents(context: Context): Set<String> =
        runCatching {
            prefs(context).getStringSet("working_agents", emptySet())
                ?.toSet() ?: emptySet()
        }.getOrElse { emptySet() }

    /** Marca/desmarca um agente como trabalhando agora. */
    @Synchronized
    fun setWorking(context: Context, agentName: String, working: Boolean) {
        val name = cleanLine(agentName, NAME_CAP)
        if (name.isBlank()) return
        val current = workingAgents(context).toMutableSet()
        if (working) current.add(name) else current.remove(name)
        runCatching {
            prefs(context).edit()
                .putStringSet("working_agents", current).apply()
        }
    }

    // ---------- projetos por assunto ----------

    /** Projetos, mais recentes primeiro. */
    @Synchronized
    fun projects(context: Context): List<Project> {
        val arr = loadArray(context, "projects")
        val out = mutableListOf<Project>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val name = o.optString("name")
            if (id.isBlank() || name.isBlank()) continue
            out.add(
                Project(
                    id = id,
                    name = name,
                    instructions = o.optString("instructions"),
                    memory = o.optString("memory"),
                    createdAt = o.optLong("createdAt", 0L)
                )
            )
        }
        return out.sortedByDescending { it.createdAt }
    }

    private fun saveProjects(context: Context, items: List<Project>) {
        val arr = JSONArray()
        items.take(MAX_PROJECTS).forEach { p ->
            arr.put(
                JSONObject()
                    .put("id", p.id)
                    .put("name", p.name)
                    .put("instructions", p.instructions)
                    .put("memory", p.memory)
                    .put("createdAt", p.createdAt)
            )
        }
        saveArray(context, "projects", arr)
    }

    /**
     * Cria um projeto (sem [id]) ou edita o de [id] existente,
     * mantendo a data de criação. Retorna null se o nome ficar vazio,
     * se algum campo parecer segredo, se o [id] não existir ou se o
     * teto de projetos já tiver sido atingido.
     */
    @Synchronized
    fun saveProject(
        context: Context,
        name: String,
        instructions: String,
        memory: String,
        id: String = ""
    ): Project? {
        val cleanName = cleanLine(name, NAME_CAP)
        val cleanInstructions = instructions.trim().take(PROJECT_TEXT_CAP)
        val cleanMemory = memory.trim().take(PROJECT_TEXT_CAP)
        if (cleanName.isBlank() || secret(cleanName) ||
            secret(cleanInstructions) || secret(cleanMemory)
        ) {
            return null
        }
        val items = projects(context).toMutableList()
        val idx = if (id.isBlank()) -1
        else items.indexOfFirst { it.id == id }
        if (id.isNotBlank() && idx < 0) return null
        val project = Project(
            id = if (idx >= 0) items[idx].id else newId(),
            name = cleanName,
            instructions = cleanInstructions,
            memory = cleanMemory,
            createdAt = if (idx >= 0) items[idx].createdAt
            else System.currentTimeMillis()
        )
        if (idx >= 0) {
            items[idx] = project
        } else {
            if (items.size >= MAX_PROJECTS) return null
            items.add(0, project)
        }
        saveProjects(context, items)
        return project
    }

    @Synchronized
    fun deleteProject(context: Context, id: String): Boolean {
        val items = projects(context).toMutableList()
        val removed = items.removeAll { it.id == id }
        if (removed) {
            saveProjects(context, items)
            if (activeProjectId(context) == id) {
                setActiveProjectId(context, "")
            }
        }
        return removed
    }

    /** Id do projeto ativo, ou "" se nenhum. */
    fun activeProjectId(context: Context): String =
        prefs(context).getString("active_project_id", "") ?: ""

    fun setActiveProjectId(context: Context, id: String) {
        prefs(context).edit()
            .putString("active_project_id", id.trim().take(80)).apply()
    }

    /**
     * Texto do projeto ativo para a instrução de sistema (nome,
     * instruções e memória). "" se nenhum projeto estiver ativo.
     */
    @Synchronized
    fun projectContext(context: Context): String {
        val activeId = activeProjectId(context)
        if (activeId.isBlank()) return ""
        val project = projects(context).firstOrNull { it.id == activeId }
            ?: return ""
        val sb = StringBuilder()
        sb.append("PROJETO ATIVO: ").append(project.name).append(".")
        if (project.instructions.isNotBlank()) {
            sb.append("\nInstruções do projeto: ")
                .append(project.instructions)
        }
        if (project.memory.isNotBlank()) {
            sb.append("\nMemória do projeto: ").append(project.memory)
        }
        return sb.toString().take(PROJECT_CONTEXT_CAP)
    }

    // ---------- arquivos editáveis com versões ----------

    /** Arquivos, atualizados mais recentemente primeiro. */
    @Synchronized
    fun docs(context: Context): List<DocFile> {
        val arr = loadArray(context, "docs")
        val out = mutableListOf<DocFile>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val id = o.optString("id")
            val title = o.optString("title")
            if (id.isBlank() || title.isBlank()) continue
            val versionsArr = o.optJSONArray("versions")
            val versions = mutableListOf<String>()
            if (versionsArr != null) {
                for (j in 0 until versionsArr.length()) {
                    versions.add(versionsArr.optString(j))
                }
            }
            out.add(
                DocFile(
                    id = id,
                    title = title,
                    versions = versions.takeLast(MAX_DOC_VERSIONS),
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            )
        }
        return out.sortedByDescending { it.updatedAt }
    }

    private fun saveDocs(context: Context, items: List<DocFile>) {
        val arr = JSONArray()
        items.take(MAX_DOCS).forEach { d ->
            val versions = JSONArray()
            d.versions.takeLast(MAX_DOC_VERSIONS)
                .forEach { versions.put(it) }
            arr.put(
                JSONObject()
                    .put("id", d.id)
                    .put("title", d.title)
                    .put("versions", versions)
                    .put("updatedAt", d.updatedAt)
            )
        }
        saveArray(context, "docs", arr)
    }

    /**
     * Cria um arquivo (sem [id]) ou salva no de [id] existente. Se o
     * conteúdo mudou em relação à última versão, entra como versão
     * nova (teto de [MAX_DOC_VERSIONS], as mais antigas saem); se não
     * mudou, só o título/data atualizam. Retorna null se o título
     * ficar vazio, se título/conteúdo parecerem segredo, se o [id]
     * não existir ou se o teto de arquivos já tiver sido atingido.
     */
    @Synchronized
    fun saveDoc(
        context: Context,
        title: String,
        content: String,
        id: String = ""
    ): DocFile? {
        val cleanTitle = cleanLine(title, DOC_TITLE_CAP)
        val cleanContent = content.take(DOC_CONTENT_CAP)
        if (cleanTitle.isBlank() || secret(cleanTitle) ||
            secret(cleanContent)
        ) {
            return null
        }
        val items = docs(context).toMutableList()
        val idx = if (id.isBlank()) -1
        else items.indexOfFirst { it.id == id }
        if (id.isNotBlank() && idx < 0) return null
        val now = System.currentTimeMillis()
        val doc = if (idx >= 0) {
            val old = items[idx]
            val versions = if (old.currentContent == cleanContent) {
                old.versions
            } else {
                (old.versions + cleanContent).takeLast(MAX_DOC_VERSIONS)
            }
            old.copy(
                title = cleanTitle,
                versions = versions,
                updatedAt = now
            )
        } else {
            if (items.size >= MAX_DOCS) return null
            DocFile(
                id = newId(),
                title = cleanTitle,
                versions = listOf(cleanContent),
                updatedAt = now
            )
        }
        if (idx >= 0) items[idx] = doc else items.add(0, doc)
        saveDocs(context, items)
        return doc
    }

    @Synchronized
    fun deleteDoc(context: Context, id: String): Boolean {
        val items = docs(context).toMutableList()
        val removed = items.removeAll { it.id == id }
        if (removed) saveDocs(context, items)
        return removed
    }

    // ---------- permissões por ferramenta ----------

    /**
     * Permissão de uma ferramenta: "livre", "perguntar" ou
     * "bloqueado". Sem escolha guardada, o padrão é "perguntar" para
     * as sensíveis conhecidas e "livre" para as demais.
     */
    @Synchronized
    fun toolPermission(context: Context, tool: String): String {
        val name = tool.trim()
        if (name.isBlank()) return "perguntar"
        val stored = loadObject(context, "tool_permissions")
            .optString(name)
        // Lista 7: desligar falando é direto. Um "perguntar"
        // guardado da época em que encerrar_chamada era
        // sensível não volta a pedir confirmação; um
        // "bloqueado" explícito dele continua valendo.
        if (name == "encerrar_chamada" && stored == "perguntar") {
            return "livre"
        }
        if (stored in TOOL_PERMISSION_VALUES) return stored
        return if (name in SENSITIVE_TOOLS) "perguntar" else "livre"
    }

    /** Guarda a permissão de uma ferramenta (valor inválido ignora). */
    @Synchronized
    fun setToolPermission(context: Context, tool: String, value: String) {
        val name = tool.trim().take(NAME_CAP)
        val cleanValue = value.trim().lowercase(Locale.ROOT)
        if (name.isBlank() || cleanValue !in TOOL_PERMISSION_VALUES) {
            return
        }
        val obj = loadObject(context, "tool_permissions")
        runCatching { obj.put(name, cleanValue) }
        saveObject(context, "tool_permissions", obj)
    }

    /**
     * Permissões efetivas: padrão das sensíveis conhecidas mais tudo
     * que o usuário já escolheu (a escolha dele vence o padrão).
     */
    @Synchronized
    fun toolPermissions(context: Context): Map<String, String> {
        val out = mutableMapOf<String, String>()
        SENSITIVE_TOOLS.forEach { out[it] = "perguntar" }
        val obj = loadObject(context, "tool_permissions")
        val keys = obj.keys()
        while (keys.hasNext()) {
            val key = keys.next()
            val value = obj.optString(key)
            if (key.isNotBlank() && value in TOOL_PERMISSION_VALUES) {
                out[key] = if (key == "encerrar_chamada" &&
                    value == "perguntar"
                ) "livre" else value
            }
        }
        return out
    }

    // ---------- tópicos ----------

    /** Tópicos organizados, por caminho (hierarquia). */
    @Synchronized
    fun topics(context: Context): List<TopicNode> {
        val arr = loadArray(context, "topics")
        val out = mutableListOf<TopicNode>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val path = o.optString("path")
            if (path.isBlank()) continue
            val refsArr = o.optJSONArray("messageRefs")
            val refs = mutableListOf<String>()
            if (refsArr != null) {
                for (j in 0 until refsArr.length()) {
                    val ref = refsArr.optString(j)
                    if (ref.isNotBlank()) refs.add(ref)
                }
            }
            out.add(
                TopicNode(
                    path = path,
                    summary = o.optString("summary"),
                    messageRefs = refs.takeLast(MAX_TOPIC_REFS),
                    updatedAt = o.optLong("updatedAt", 0L)
                )
            )
        }
        return out.sortedBy { it.path.lowercase(Locale.ROOT) }
    }

    private fun saveTopics(context: Context, items: List<TopicNode>) {
        val arr = JSONArray()
        items.take(MAX_TOPICS).forEach { t ->
            val refs = JSONArray()
            t.messageRefs.takeLast(MAX_TOPIC_REFS).forEach { refs.put(it) }
            arr.put(
                JSONObject()
                    .put("path", t.path)
                    .put("summary", t.summary)
                    .put("messageRefs", refs)
                    .put("updatedAt", t.updatedAt)
            )
        }
        saveArray(context, "topics", arr)
    }

    /**
     * Cria ou atualiza o tópico de [path] (ex.: "Casa/TV"). As
     * referências novas entram no fim, sem duplicar, com teto.
     * Retorna null se o caminho ficar vazio ou se resumo/referências
     * parecerem segredo.
     */
    @Synchronized
    fun saveTopic(
        context: Context,
        path: String,
        summary: String,
        refs: List<String>
    ): TopicNode? {
        val cleanPath = path.split("/")
            .map { cleanLine(it, 40) }
            .filter { it.isNotEmpty() }
            .joinToString("/")
            .take(TOPIC_PATH_CAP)
        val cleanSummary = summary.trim().take(TOPIC_SUMMARY_CAP)
        val cleanRefs = refs.map { cleanLine(it, TOPIC_REF_CAP) }
            .filter { it.isNotEmpty() }
        if (cleanPath.isBlank() || secret(cleanPath) ||
            secret(cleanSummary) || cleanRefs.any { secret(it) }
        ) {
            return null
        }
        val items = topics(context).toMutableList()
        val idx = items.indexOfFirst {
            it.path.equals(cleanPath, ignoreCase = true)
        }
        val mergedRefs = if (idx >= 0) {
            (items[idx].messageRefs + cleanRefs).distinct()
                .takeLast(MAX_TOPIC_REFS)
        } else {
            cleanRefs.distinct().takeLast(MAX_TOPIC_REFS)
        }
        val node = TopicNode(
            path = if (idx >= 0) items[idx].path else cleanPath,
            summary = cleanSummary.ifBlank {
                if (idx >= 0) items[idx].summary else ""
            },
            messageRefs = mergedRefs,
            updatedAt = System.currentTimeMillis()
        )
        if (idx >= 0) {
            items[idx] = node
        } else {
            if (items.size >= MAX_TOPICS) return null
            items.add(node)
        }
        saveTopics(context, items)
        return node
    }

    @Synchronized
    fun deleteTopic(context: Context, path: String): Boolean {
        val items = topics(context).toMutableList()
        val removed = items.removeAll {
            it.path.equals(path.trim(), ignoreCase = true)
        }
        if (removed) saveTopics(context, items)
        return removed
    }

    /** Mensagens esperando o organizador de tópicos, em ordem. */
    @Synchronized
    fun pendingTopicMessages(context: Context): List<String> {
        val arr = loadArray(context, "pending_topic_messages")
        val out = mutableListOf<String>()
        for (i in 0 until arr.length()) {
            val text = arr.optString(i)
            if (text.isNotBlank()) out.add(text)
        }
        return out.takeLast(MAX_PENDING_TOPIC_MSGS)
    }

    /**
     * Enfileira uma mensagem para o organizador de tópicos. Ignora
     * vazia, muito curta (menos de 12 caracteres), repetida da última
     * ou que pareça segredo. Teto: as mais antigas saem.
     */
    @Synchronized
    fun queueTopicMessage(context: Context, text: String) {
        val clean = cleanLine(text, PENDING_MSG_CAP)
        if (clean.length < 12 || secret(clean)) return
        val pending = pendingTopicMessages(context).toMutableList()
        if (pending.lastOrNull() == clean) return
        pending.add(clean)
        val arr = JSONArray()
        pending.takeLast(MAX_PENDING_TOPIC_MSGS).forEach { arr.put(it) }
        saveArray(context, "pending_topic_messages", arr)
    }

    @Synchronized
    fun clearPendingTopicMessages(context: Context) {
        saveArray(context, "pending_topic_messages", JSONArray())
    }

    /** Quantas mensagens já foram organizadas em tópicos. */
    fun topicsOrganizedCount(context: Context): Int =
        prefs(context).getInt("topics_organized_count", 0)
            .coerceAtLeast(0)

    /** Soma ao contador de mensagens organizadas em tópicos. */
    @Synchronized
    fun addTopicsOrganized(context: Context, count: Int = 1) {
        if (count <= 0) return
        prefs(context).edit()
            .putInt(
                "topics_organized_count",
                topicsOrganizedCount(context) + count
            )
            .apply()
    }

    /**
     * Estado do organizador de tópicos (v3.22.1): um só, guardado,
     * para "já organizou?" responder com o estado real sem lançar
     * trabalho novo. [status]: "parado", "rodando", "pronto" ou
     * "erro". [attempts] = falhas seguidas; [nextRetryAt] = quando
     * pode tentar de novo (cooldown, para não redisparar a cada
     * mensagem nem disputar o provedor com a chamada).
     */
    data class TopicsOrganizerState(
        val status: String = "parado",
        val startedAt: Long = 0L,
        val finishedAt: Long = 0L,
        val message: String = "",
        val attempts: Int = 0,
        val nextRetryAt: Long = 0L
    )

    @Synchronized
    fun topicsOrganizerState(context: Context): TopicsOrganizerState {
        val p = prefs(context)
        return TopicsOrganizerState(
            status = p.getString("topics_org_status", "parado")
                ?: "parado",
            startedAt = p.getLong("topics_org_started", 0L),
            finishedAt = p.getLong("topics_org_finished", 0L),
            message = p.getString("topics_org_message", "") ?: "",
            attempts = p.getInt("topics_org_attempts", 0)
                .coerceAtLeast(0),
            nextRetryAt = p.getLong("topics_org_next_retry", 0L)
        )
    }

    @Synchronized
    fun saveTopicsOrganizerState(
        context: Context,
        state: TopicsOrganizerState
    ) {
        prefs(context).edit()
            .putString("topics_org_status", state.status)
            .putLong("topics_org_started", state.startedAt)
            .putLong("topics_org_finished", state.finishedAt)
            .putString(
                "topics_org_message", state.message.take(600)
            )
            .putInt("topics_org_attempts", state.attempts)
            .putLong("topics_org_next_retry", state.nextRetryAt)
            .apply()
    }

    /**
     * Tira da fila só as mensagens do lote organizado (uma
     * ocorrência de cada), sem apagar o que entrou depois.
     */
    @Synchronized
    fun removePendingTopicMessages(
        context: Context,
        batch: List<String>
    ) {
        val pending = pendingTopicMessages(context).toMutableList()
        batch.forEach { pending.remove(it) }
        val arr = JSONArray()
        pending.takeLast(MAX_PENDING_TOPIC_MSGS)
            .forEach { arr.put(it) }
        saveArray(context, "pending_topic_messages", arr)
    }

    // ---------- plano numerado ----------

    /** Plano atual, na ordem dos passos. */
    @Synchronized
    fun plan(context: Context): List<PlanStep> {
        val arr = loadArray(context, "plan")
        val out = mutableListOf<PlanStep>()
        for (i in 0 until arr.length()) {
            val o = arr.optJSONObject(i) ?: continue
            val text = o.optString("text")
            if (text.isBlank()) continue
            out.add(PlanStep(text, o.optBoolean("done", false)))
        }
        return out.take(MAX_PLAN_STEPS)
    }

    private fun savePlanSteps(context: Context, steps: List<PlanStep>) {
        val arr = JSONArray()
        steps.take(MAX_PLAN_STEPS).forEach { s ->
            arr.put(
                JSONObject().put("text", s.text).put("done", s.done)
            )
        }
        saveArray(context, "plan", arr)
    }

    /**
     * Troca o plano pelos passos dados (todos "não feitos"). Passos
     * vazios ou que pareçam segredo são descartados.
     */
    @Synchronized
    fun savePlan(context: Context, steps: List<String>) {
        val clean = steps.map { cleanLine(it, PLAN_STEP_CAP) }
            .filter { it.isNotEmpty() && !secret(it) }
            .take(MAX_PLAN_STEPS)
            .map { PlanStep(it, false) }
        savePlanSteps(context, clean)
    }

    /** Marca/desmarca um passo pelo índice (0-based). */
    @Synchronized
    fun togglePlanStep(context: Context, index: Int): Boolean {
        val steps = plan(context).toMutableList()
        if (index !in steps.indices) return false
        steps[index] = steps[index].copy(done = !steps[index].done)
        savePlanSteps(context, steps)
        return true
    }

    @Synchronized
    fun clearPlan(context: Context) {
        saveArray(context, "plan", JSONArray())
    }

    // ---------- conversa longa, modelo e pesquisa ----------

    /** Resumo compactado de uma conversa ("" se não houver). */
    @Synchronized
    fun compactSummary(context: Context, convId: String): String {
        if (convId.isBlank()) return ""
        return loadObject(context, "compact_summaries")
            .optString(convId.trim())
    }

    /**
     * Guarda o resumo compactado de uma conversa (texto vazio apaga).
     * Resumo que pareça segredo é ignorado. Teto de conversas com
     * resumo: ao passar, os mais antigos saem.
     */
    @Synchronized
    fun setCompactSummary(context: Context, convId: String, text: String) {
        val id = convId.trim().take(80)
        if (id.isBlank()) return
        val clean = text.trim().take(COMPACT_CAP)
        if (secret(clean)) return
        val obj = loadObject(context, "compact_summaries")
        runCatching {
            if (clean.isBlank()) {
                obj.remove(id)
            } else {
                // Remove e reinsere para este virar o mais recente.
                obj.remove(id)
                obj.put(id, clean)
                while (obj.length() > MAX_COMPACT_SUMMARIES) {
                    val oldest = obj.keys().next()
                    obj.remove(oldest)
                }
            }
        }
        saveObject(context, "compact_summaries", obj)
    }

    /** "Pensar mais" ligado? Padrão: desligado. */
    fun thinkMore(context: Context): Boolean =
        prefs(context).getBoolean("think_more", false)

    fun setThinkMore(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("think_more", enabled).apply()
    }

    /** Modelo certo por tarefa (roteamento) ligado? Padrão: sim. */
    fun modelRouting(context: Context): Boolean =
        prefs(context).getBoolean("model_routing", true)

    fun setModelRouting(context: Context, enabled: Boolean) {
        prefs(context).edit().putBoolean("model_routing", enabled)
            .apply()
    }

    /** Foco de pesquisa: "", "videos", "precos", "noticias", "simples". */
    fun researchFocus(context: Context): String =
        prefs(context).getString("research_focus", "")
            ?.takeIf { it in RESEARCH_FOCUSES } ?: ""

    fun setResearchFocus(context: Context, focus: String) {
        val clean = focus.trim().lowercase(Locale.ROOT)
        if (clean !in RESEARCH_FOCUSES) return
        prefs(context).edit().putString("research_focus", clean).apply()
    }

    /**
     * Próximos passos tocáveis, por heurística local (sem modelo):
     * 3 sugestões curtas conforme o conteúdo da resposta.
     */
    fun nextStepsFor(text: String): List<String> {
        val lower = text.lowercase(Locale.ROOT)
        val researchHints = listOf(
            "fonte", "fontes", "pesquisa", "pesquisei", "resultado",
            "resultados", "preço", "preco", "notícia", "noticia",
            "vídeo", "video", "youtube", "site", "link"
        )
        val planHints = listOf(
            "passo 1", "primeiro passo", "plano", "etapa", "etapas"
        )
        val codeHints = listOf(
            "código", "codigo", "função", "funcao", "erro no app",
            "compilar", "kotlin"
        )
        return when {
            researchHints.any { it in lower } -> listOf(
                "Explica mais simples",
                "Compara opções",
                "Só vídeos"
            )
            planHints.any { it in lower } -> listOf(
                "Começa o passo 1",
                "Resume o plano",
                "Explica mais simples"
            )
            codeHints.any { it in lower } -> listOf(
                "Explica o código",
                "Corrige isso",
                "Resume isso"
            )
            else -> listOf(
                "Continua",
                "Resume isso",
                "Explica mais simples"
            )
        }
    }
}
