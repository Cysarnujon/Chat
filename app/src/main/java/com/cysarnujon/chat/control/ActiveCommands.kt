package com.cysarnujon.chat.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Comandos ativos com chavinha de liga/desliga (v3.0 — pedido do
 * usuário em 2026-12-24: "uma aba só para isso", separada da aba
 * Comandos). As chavinhas são REAIS: desligar aqui desativa a
 * capacidade no aplicativo inteiro (detectores de modo, ferramentas
 * oferecidas ao modelo nas chamadas ao vivo e comum, catálogo
 * falado e instruções), e o estado persiste entre aberturas.
 *
 * Onde depende de permissão do Android (acessibilidade, exibir
 * sobre outros aplicativos, notificações), a chavinha guarda a
 * intenção dele e a tela mostra o estado real da permissão: ligar
 * sem permissão leva à tela de permissão, nunca finge que ligou;
 * desligar aqui impede o uso mesmo com a permissão concedida.
 * O "Ei, Chat" sempre ouvindo guarda o estado no próprio serviço
 * (WakeWordService), que é a fonte da verdade dele.
 */
object CommandToggles {

    private const val PREFS = "chat_command_toggles"

    data class Toggle(
        val id: String,
        val label: String,
        val description: String,
        val group: String,
        val defaultOn: Boolean = true,
        /** Permissão do Android da qual depende, se houver. */
        val permission: String = ""
    )

    val toggles: List<Toggle> = listOf(
        // Modos da chamada (um por modo).
        Toggle(
            "modo_espera", "Modo de espera",
            "\"Espere\": ela para de falar e aguarda quieta",
            "Modos da chamada"
        ),
        Toggle(
            "modo_quieta", "Modo quieta",
            "\"Fica quieta\": ela faz sem falar",
            "Modos da chamada"
        ),
        Toggle(
            "modo_leitura", "Modo leitura",
            "Rola a tela devagar lendo em voz alta",
            "Modos da chamada"
        ),
        Toggle(
            "modo_video", "Modo vídeo",
            "Quieta no YouTube, só comandos curtos",
            "Modos da chamada"
        ),
        Toggle(
            "modo_tradutor", "Modo tradutor",
            "Traduz ao vivo falando",
            "Modos da chamada"
        ),
        Toggle(
            "modo_treino", "Treino de conversa",
            "Conversa em outro idioma corrigindo de leve",
            "Modos da chamada"
        ),
        Toggle(
            "modo_estudo", "Modo estudo",
            "Prova oral: ela pergunta e corrige",
            "Modos da chamada"
        ),
        Toggle(
            "modo_receita", "Receita guiada",
            "Passo a passo esperando o \"próximo\"",
            "Modos da chamada"
        ),
        Toggle(
            "modo_companhia", "Modo companhia",
            "Conversar, história, perguntas e respostas",
            "Modos da chamada"
        ),
        Toggle(
            "modo_comparar", "Comparar e decidir",
            "Prós e contras, sem decidir por você",
            "Modos da chamada"
        ),
        Toggle(
            "modo_fila", "Fila de vídeos",
            "Você dita os vídeos um depois do outro",
            "Modos da chamada"
        ),
        Toggle(
            "modo_ensinar", "Modo ensinar",
            "\"Me ensina\": ela mostra onde tocar e espera você",
            "Modos da chamada"
        ),
        // Capacidades.
        Toggle(
            "controlar_celular", "Controlar o celular",
            "Abrir aplicativo, tocar, rolar e escrever na tela",
            "Capacidades", permission = "acessibilidade"
        ),
        Toggle(
            "visao_tela", "Visão da tela",
            "Ela enxerga a tela (miniaturas e vídeo) durante o controle",
            "Capacidades", permission = "acessibilidade"
        ),
        Toggle(
            "autorrolagem", "Autorrolagem",
            "Rolar devagar sozinha, lendo ou sem ler",
            "Capacidades", permission = "acessibilidade"
        ),
        Toggle(
            "notificacoes", "Ler notificações",
            "Ler, responder e dispensar notificações falando",
            "Capacidades", permission = "notificacoes"
        ),
        Toggle(
            "navegar_app", "Controlar o aplicativo Chat",
            "Barra lateral, Configurações, trocar modelo e agente",
            "Capacidades"
        ),
        Toggle(
            "busca_internet_chamada", "Busca na internet na chamada",
            "Pesquisar falando, com os links na tela",
            "Capacidades"
        ),
        Toggle(
            "atalhos", "Atalhos prontos",
            "Alarme, câmera, galeria, mapa, Wi-Fi, brilho e mais",
            "Capacidades"
        ),
        Toggle(
            "lembretes_ideias", "Lembretes e ideias",
            "\"Me lembra...\" e \"anota uma ideia\" falando",
            "Capacidades"
        ),
        Toggle(
            "email_trevor", "E-mail para o Trevor",
            "\"Manda isso pro Trevor\" monta o e-mail do erro",
            "Capacidades"
        ),
        Toggle(
            "bolinha", "Bolinha flutuante da chamada",
            "Bolinha com o ícone do Chat fora do aplicativo",
            "Capacidades", permission = "sobreposicao"
        ),
        Toggle(
            "cursor_sempre", "Cursor dela sempre visível",
            "Cursor na tela durante a chamada/controle, " +
                "para ver onde ela está mexendo",
            "Capacidades", permission = "sobreposicao"
        ),
        Toggle(
            "numeros_tela", "Números na tela",
            "Balõezinhos numerados sobre os itens da tela " +
                "para você ver. Desligado, ela continua " +
                "tocando normalmente, só você não vê",
            "Capacidades", defaultOn = false,
            permission = "sobreposicao"
        ),
        Toggle(
            "direcional_flutuante", "Direcional flutuante",
            "Bolinha tipo direcional de jogo na chamada " +
                "para você mover a mãozinha dela e tocar " +
                "onde ela está",
            "Capacidades", permission = "sobreposicao"
        ),
        Toggle(
            "confirmar_pesquisa", "Confirmar antes de pesquisar",
            "Pedir Sim/Não na tela antes de qualquer " +
                "pesquisa na internet (a regra escrita no " +
                "Cérebro também vale)",
            "Capacidades", defaultOn = false
        ),
        Toggle(
            "tv", "TV",
            "Ela controla sua TV Philips/Google TV na " +
                "rede local (ligar, volume, setinhas, " +
                "aplicativos, digitar na busca e " +
                "sequências prontas)",
            "Capacidades"
        ),
        Toggle(
            "notebook", "Notebook",
            "Ela mexe no seu notebook conectado " +
                "(terminal, arquivos, mouse e tela)",
            "Capacidades"
        ),
        Toggle(
            "ei_chat", "\"Ei, Chat\" sempre ouvindo",
            "Chamar ela por voz fora do aplicativo (tela ligada)",
            "Capacidades", defaultOn = false
        ),
        Toggle(
            "iniciativa", "Iniciativa dela",
            "Ela começa sozinha o que ficou combinado " +
                "e avisa quando terminar",
            "Iniciativa"
        ),
        Toggle(
            "segundo_plano", "Tarefas em segundo plano",
            "Ela faz tarefa longa sem travar a conversa " +
                "e avisa quando terminar",
            "Iniciativa"
        ),
        Toggle(
            "resumo_dia", "Resumo do dia",
            "Resumo do que foi combinado, do pendente " +
                "e do que já avançou",
            "Iniciativa"
        ),
        Toggle(
            "topicos_auto", "Organizar tópicos",
            "Organizar as conversas por assunto " +
                "automaticamente",
            "Iniciativa"
        )
    )

    fun toggle(id: String): Toggle? = toggles.firstOrNull { it.id == id }

    /**
     * Desativados a pedido dele (v3.23.30): Comandos ativos,
     * Permissões, Controlar celular, Notebook e TV pararam de
     * valer de verdade, não só saíram da tela. As chavinhas não
     * bloqueiam mais nada: vale o padrão de cada capacidade, e
     * o que era opt-in (confirmar pesquisa, "Ei, Chat") não liga
     * sozinho. Controlar celular, visão da tela, autorrolagem,
     * cursor, números, direcional, TV e Notebook ficam sempre
     * desligados. O registro dos 5 está em Avisos. Preferência
     * guardada não é apagada, só não vale mais.
     */
    private val deactivatedIds = setOf(
        "controlar_celular", "visao_tela", "autorrolagem",
        "cursor_sempre", "numeros_tela", "direcional_flutuante",
        "tv", "notebook"
    )

    fun isOn(context: Context, id: String): Boolean {
        if (id in deactivatedIds) return false
        val def = toggle(id) ?: return true
        return def.defaultOn
    }

    fun setOn(context: Context, id: String, on: Boolean) {
        // Comandos ativos desativado (v3.23.30): nada a guardar.
    }

    /** Sem lista de desligados: as chavinhas pararam de valer. */
    fun disabledIds(context: Context): List<String> = emptyList()

    fun disabledLabels(context: Context): List<String> = emptyList()

    /** Backup: chavinhas desativadas não entram nem voltam. */
    fun exportJson(context: Context): JSONObject = JSONObject()

    fun importJson(context: Context, json: JSONObject?) {
        // Comandos ativos desativado (v3.23.30): restaurar não
        // volta a valer chavinha nenhuma.
    }

    /**
     * Ferramenta -> chavinha que a governa (null = sempre
     * disponível, ex.: pedir_permissao e voltar_chamada).
     */
    fun toolToggle(toolName: String): String? = when (toolName) {
        "ver_tela", "abrir_aplicativo", "abrir_gaveta", "tocar",
        "tocar_longo", "deslizar", "escrever", "escrever_nota",
        "desfazer", "acao_global",
        "esperar", "rolar_ate_texto", "topo_fim", "arrastar",
        "pinca", "texto_campo", "trocar_aplicativo",
        "fechar_aplicativo", "limpar_notificacoes",
        "captura_tela", "bloquear_tela", "abrir_link" ->
            "controlar_celular"
        "autorrolagem" -> "autorrolagem"
        "controlar_midia" -> "controlar_celular"
        "ler_notificacoes", "responder_notificacao",
        "dispensar_notificacao" -> "notificacoes"
        "mover_cursor" -> "cursor_sempre"
        "notebook_status", "notebook_executar",
        "notebook_listar", "notebook_ler",
        "notebook_escrever", "notebook_mouse",
        "notebook_teclas", "notebook_tela" -> "notebook"
        "tv_status", "tv_tecla", "tv_volume",
        "tv_ligar_desligar", "tv_abrir_aplicativo",
        "tv_entrada", "tv_texto", "tv_sequencia" -> "tv"
        "navegar_app" -> "navegar_app"
        "atalho" -> "atalhos"
        "criar_lembrete", "anotar_ideia" -> "lembretes_ideias"
        "mandar_email_trevor" -> "email_trevor"
        // Lista 4 (v3.20): grupo Iniciativa. As demais
        // ferramentas novas (propor habilidade, plano,
        // buscar conversas, foco) ficam
        // sem chavinha: a permissão por ferramenta (item 11)
        // é quem governa cada uma.
        "registrar_iniciativa" -> "iniciativa"
        "tarefa_segundo_plano" -> "segundo_plano"
        "resumo_do_dia" -> "resumo_dia"
        "organizar_topicos" -> "topicos_auto"
        "pesquisa_profunda", "pesquisar_internet" ->
            "busca_internet_chamada"
        else -> null
    }

    /**
     * Ferramentas desativadas (v3.23.30): controle do celular
     * inteiro, cursor, autorrolagem, Notebook, TV, e as duas
     * ferramentas dos itens desativados (comandos_ativos e
     * pedir_permissao). Não são oferecidas nem executadas.
     * Notificações, atalhos, navegar no Chat, lembretes, e-mail,
     * pesquisa, iniciativa e GitHub continuam.
     */
    private val deactivatedTools = setOf(
        "ver_tela", "abrir_aplicativo", "abrir_gaveta", "tocar",
        "tocar_longo", "deslizar", "escrever", "escrever_nota",
        "desfazer", "acao_global", "esperar", "rolar_ate_texto",
        "topo_fim", "arrastar", "pinca", "texto_campo",
        "trocar_aplicativo", "fechar_aplicativo",
        "limpar_notificacoes", "captura_tela", "bloquear_tela",
        "abrir_link", "controlar_midia", "autorrolagem",
        "mover_cursor", "comandos_ativos", "pedir_permissao"
    )

    fun isDeactivatedTool(toolName: String): Boolean =
        toolName in deactivatedTools ||
            toolName.startsWith("notebook_") ||
            toolName.startsWith("tv_")

    /** A ferramenta pode ser oferecida/executada agora? */
    fun toolAllowed(context: Context, toolName: String): Boolean =
        !isDeactivatedTool(toolName)

    /** Item desativado que bloqueia a ferramenta, se houver. */
    fun blockingToggle(context: Context, toolName: String): Toggle? {
        if (!isDeactivatedTool(toolName)) return null
        return when {
            toolName == "comandos_ativos" -> Toggle(
                "comandos_ativos", "Comandos ativos", "", ""
            )
            toolName == "pedir_permissao" -> Toggle(
                "permissoes", "Permissões", "", ""
            )
            toolName.startsWith("notebook_") -> toggle("notebook")
            toolName.startsWith("tv_") -> toggle("tv")
            else -> toggle("controlar_celular")
        }
    }

    /** Frase curta para ela dizer quando pedem algo desativado. */
    fun disabledSpeech(toggle: Toggle): String =
        "${toggle.label} está desativado no aplicativo. " +
            "O registro disso está em Avisos."
}

/**
 * Registro do que ela não conseguiu fazer (v3.0 — pedido do
 * usuário: "uma parte onde registra as coisas que ela não
 * conseguiu fazer que eu pedi"). Fica só no aparelho, em
 * Configurações → "Não consegui", até ele mandar a lista para o
 * Trevor pelo botão (e-mail preenchido, ele confirma o envio).
 * Nunca guarda senha, chave nem código: o texto passa por uma
 * limpeza defensiva antes de gravar.
 */
object FailureLog {

    private const val PREFS = "chat_failure_log"
    private const val KEY = "items_json"
    private const val MAX_ITEMS = 100

    data class Item(
        val id: Long,
        val at: Long,
        val request: String,
        val reason: String,
        val detailed: Boolean = false
    )

    /** Tira padrões sensíveis e corta o tamanho. */
    fun sanitize(text: String): String = text
        .replace(
            Regex(
                "(?i)(api[_ -]?key|chave|senha|password|token|" +
                    "codigo|pin|cvv|otp)\\s*[:=]?\\s*\\S+"
            ),
            "$1: (removido)"
        )
        .replace(Regex("\\b[A-Za-z0-9_\\-]{24,}\\b"), "(removido)")
        .replace(Regex("\\b\\d{6,}\\b"), "(removido)")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(300)

    /** Limpeza igual, mas preservando a causa real da chamada. */
    fun sanitizeDetailed(text: String): String = text
        .replace(
            Regex(
                "(?i)(api[_ -]?key|chave|senha|password|token|" +
                    "codigo|pin|cvv|otp)\\s*[:=]?\\s*\\S+"
            ),
            "$1: (removido)"
        )
        .replace(Regex("\\b[A-Za-z0-9_\\-]{32,}\\b"), "(removido)")
        .replace(Regex("\\s+"), " ")
        .trim()
        .take(600)

    /**
     * Motivo curto e humano (v3.1 — captura do usuário: a lista
     * mostrava texto técnico de exceção/intent e instrução interna
     * para o modelo, tipo "Veja os itens abaixo, diga ao
     * usuário..."). Mapeia as falhas reais para uma frase curta em
     * linguagem normal. Vale na gravação E na leitura, então os
     * itens antigos dele também ficam legíveis na tela, no
     * e-mail e na cópia.
     */
    fun humanReason(raw: String): String {
        val text = sanitize(raw)
        if (text.isBlank()) return "Não conseguiu fazer esse pedido."
        val lower = text.lowercase()
        // Comando desligado nas chavinhas: mantém o nome dele.
        Regex("^(.{2,60}?) está desligado").find(text)?.let {
            return "${it.groupValues[1].trim()} está desligado " +
                "nas chavinhas."
        }
        if ("desligado" in lower && "comandos ativos" in lower) {
            return "Comando desligado nas chavinhas."
        }
        if ("set_alarm" in lower || "permission denial" in lower ||
            "atalho alarme" in lower || "relógio recusou" in lower ||
            "relogio recusou" in lower
        ) {
            return "O relógio recusou criar o alarme."
        }
        if ("pausar vídeo" in lower || "pausar video" in lower ||
            "como pausar" in lower
        ) {
            return "Não achei como pausar o vídeo."
        }
        if ("continuar o vídeo" in lower ||
            "continuar o video" in lower ||
            "vídeo para continuar" in lower ||
            "video para continuar" in lower
        ) {
            return "Não achei vídeo para continuar."
        }
        if ("não há vídeo tocando" in lower ||
            "nao ha video tocando" in lower ||
            "nenhum vídeo tocando" in lower
        ) {
            return "Não havia vídeo tocando."
        }
        if ("controle do celular ainda não está ligado" in lower ||
            "sem permissão para controlar" in lower ||
            "sem permissao para controlar" in lower ||
            "precisa ligar em configurações" in lower &&
            "controlar o celular" in lower
        ) {
            return "Sem permissão para controlar a tela."
        }
        if ("notificações ainda não está liberada" in lower ||
            "notificacoes ainda nao esta liberada" in lower ||
            "leitura de notificações não liberada" in lower ||
            "acesso a notificações" in lower
        ) {
            return "Sem permissão para ler as notificações."
        }
        if ("pesquisa na internet falhou" in lower ||
            "não consegui pesquisar" in lower
        ) {
            return "A pesquisa na internet falhou."
        }
        if ("conectar na voz ao vivo" in lower ||
            "conectar na chamada ao vivo" in lower
        ) {
            return "Não consegui conectar na chamada ao vivo."
        }
        if ("limite de" in lower && "passos" in lower) {
            return "Parei no limite de passos da tarefa."
        }
        if ("agiu no item errado" in lower ||
            "ele corrigiu" in lower
        ) {
            return "Agiu no item errado e ele corrigiu."
        }
        if ("há " in lower && "itens" in lower &&
            "não chute" in lower
        ) {
            return "Havia vários itens iguais e ela não soube qual."
        }
                if ("lista está vazia" in lower ||
            "lista esta vazia" in lower
        ) {
            return "A lista do Não consegui estava vazia."
        }
        // "Não achei X na tela. <instrução interna>" -> só a 1ª parte.
        Regex(
            "(?i)não achei (?:o |a )?\"?([^\".]{2,60}?)\"? na tela"
        ).find(text)?.let {
            val what = it.groupValues[1].trim()
            return "Não achei \"$what\" na tela."
        }
        Regex(
            "(?i)não achei aplicativo chamado \"([^\"]{1,40})\""
        ).find(text)?.let {
            return "Não achei o aplicativo \"${it.groupValues[1]}\" " +
                "neste celular."
        }
        // Genérico: corta instrução interna e lixo técnico, fica
        // com a primeira frase curta.
        var clean = text
        for (marker in listOf(
            "Veja os itens", "Diga ao usuário", "diga ao usuário",
            "Explique ao usuário", "Explique falando", "Explique:",
            "Ofereça", "Pergunte", "Conte ao usuário",
            "Conte falando", "sem tocar aleatório",
            "não insista", "NÃO execute", "Não execute mais",
            "Mensagem do aplicativo"
        )) {
            val idx = clean.indexOf(marker)
            if (idx > 0) clean = clean.substring(0, idx)
        }
        clean = clean
            .replace(Regex("(?i)intent\\s*\\{[^}]*\\}"), "")
            .replace(Regex("(?i)processrecord\\{[^}]*\\}"), "")
            .replace(
                Regex("\\b[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*){2,}\\b"),
                ""
            )
            .replace(Regex("(?i)\\b(pid|uid)\\s*=\\s*\\d+"), "")
            .replace(
                Regex(
                    "(?i)\\b(permission denial|securityexception|" +
                        "activitynotfoundexception|exception|erro:)\\b"
                ),
                ""
            )
            .replace(Regex("\\s+"), " ")
            .trim(' ', '.', ':', '-', '(', ')')
        // Primeira frase, curta.
        val firstSentence = clean
            .split(Regex("(?<=[.!?])\\s+"))
            .firstOrNull().orEmpty().trim()
        val short = firstSentence.ifBlank { clean }.take(120).trim()
        if (short.length < 8 ||
            short.count { it.isLetter() } < short.length / 2
        ) {
            return "Não conseguiu fazer esse pedido."
        }
        return if (short.endsWith(".") || short.endsWith("!") ||
            short.endsWith("?")
        ) {
            short
        } else {
            "$short."
        }
    }

    fun items(context: Context): List<Item> {
        val raw = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            (0 until array.length()).mapNotNull { i ->
                val o = array.optJSONObject(i) ?: return@mapNotNull null
                Item(
                    id = o.optLong("id"),
                    at = o.optLong("at"),
                    request = o.optString("request"),
                    detailed = o.optBoolean("detailed", false),
                    // Item detalhado (lista 7) mantém código,
                    // modelo e causa; os demais seguem curtos.
                    reason = if (o.optBoolean("detailed", false)) {
                        sanitizeDetailed(o.optString("reason"))
                    } else {
                        humanReason(o.optString("reason"))
                    }
                )
            }.sortedByDescending { it.at }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun save(context: Context, items: List<Item>) {
        val array = JSONArray()
        for (item in items.take(MAX_ITEMS)) {
            array.put(
                JSONObject()
                    .put("id", item.id)
                    .put("at", item.at)
                    .put("request", item.request)
                    .put("reason", item.reason)
                    .put("detailed", item.detailed)
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putString(KEY, array.toString()).apply()
    }

    /**
     * Registra uma falha de verdade. Pedido vazio vira descrição
     * genérica; repetição igual em menos de 2 minutos não duplica.
     */
    fun record(context: Context, request: String, reason: String) {
        val cleanRequest = sanitize(request)
            .ifBlank { "(pedido na chamada)" }
        val cleanReason = humanReason(reason)
        val now = System.currentTimeMillis()
        val current = items(context)
        val duplicate = current.any {
            it.request == cleanRequest && it.reason == cleanReason &&
                now - it.at < 120_000L
        }
        if (duplicate) return
        val item = Item(
            id = now, at = now,
            request = cleanRequest, reason = cleanReason
        )
        save(context, listOf(item) + current)
    }

    /** Registra erro de chamada com a causa real, sem resumir. */
    fun recordDetailed(context: Context, request: String, reason: String) {
        val cleanRequest = sanitize(request)
            .ifBlank { "(pedido na chamada)" }
        val cleanReason = sanitizeDetailed(reason)
            .ifBlank { "Não conseguiu fazer esse pedido." }
        val now = System.currentTimeMillis()
        val current = items(context)
        val duplicate = current.any {
            it.request == cleanRequest && it.reason == cleanReason &&
                now - it.at < 120_000L
        }
        if (duplicate) return
        val item = Item(
            id = now, at = now,
            request = cleanRequest, reason = cleanReason,
            detailed = true
        )
        save(context, listOf(item) + current)
    }

    fun delete(context: Context, id: Long) {
        save(context, items(context).filter { it.id != id })
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

    /**
     * Texto completo da lista para copiar e colar (v3.1 — pedido
     * dele: botão que copia todos os textos para colar no corpo
     * do e-mail). Mesmo texto curto do e-mail.
     */
    fun copyText(context: Context, appVersion: String): String =
        emailBody(context, appVersion)

    /** Texto da lista para o e-mail ao Trevor. */
    fun emailBody(context: Context, appVersion: String): String {
        val list = items(context)
        val format = java.text.SimpleDateFormat(
            "dd/MM/yyyy HH:mm", java.util.Locale("pt", "BR")
        )
        return buildString {
            appendLine("Oi, Trevor! Lista do que ela não conseguiu fazer,")
            appendLine("mandada de dentro do aplicativo Chat.")
            appendLine()
            appendLine("Versão do aplicativo: $appVersion")
            appendLine("Itens: ${list.size}")
            appendLine()
            for ((index, item) in list.withIndex()) {
                appendLine(
                    "${index + 1}. [${format.format(java.util.Date(item.at))}] " +
                        "Pedi: ${item.request}"
                )
                appendLine("   Não conseguiu: ${item.reason}")
            }
            appendLine()
            appendLine(
                "(Sem chave de API nem senha neste e-mail. " +
                    "Ele conferiu antes de enviar.)"
            )
        }
    }
}
