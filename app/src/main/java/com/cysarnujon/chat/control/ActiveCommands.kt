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
        // Capacidades.
        Toggle(
            "controlar_celular", "Controlar o celular",
            "Abrir aplicativo, tocar, rolar e escrever na tela",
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
            "ei_chat", "\"Ei, Chat\" sempre ouvindo",
            "Chamar ela por voz fora do aplicativo (tela ligada)",
            "Capacidades", defaultOn = false
        )
    )

    fun toggle(id: String): Toggle? = toggles.firstOrNull { it.id == id }

    fun isOn(context: Context, id: String): Boolean {
        val def = toggle(id) ?: return true
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getBoolean(id, def.defaultOn)
    }

    fun setOn(context: Context, id: String, on: Boolean) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().putBoolean(id, on).apply()
    }

    /** Ids desligados agora (para instruções e catálogo falado). */
    fun disabledIds(context: Context): List<String> =
        toggles.filter { !isOn(context, it.id) }.map { it.id }

    fun disabledLabels(context: Context): List<String> =
        toggles.filter { !isOn(context, it.id) }.map { it.label }

    /** Estado para o backup (só o que difere do padrão). */
    fun exportJson(context: Context): JSONObject {
        val out = JSONObject()
        for (t in toggles) {
            val on = isOn(context, t.id)
            if (on != t.defaultOn) out.put(t.id, on)
        }
        return out
    }

    fun importJson(context: Context, json: JSONObject?) {
        if (json == null) return
        val editor = context
            .getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
        for (t in toggles) {
            if (json.has(t.id)) {
                editor.putBoolean(t.id, json.optBoolean(t.id, t.defaultOn))
            }
        }
        editor.apply()
    }

    /**
     * Ferramenta -> chavinha que a governa (null = sempre
     * disponível, ex.: pedir_permissao e voltar_chamada).
     */
    fun toolToggle(toolName: String): String? = when (toolName) {
        "ver_tela", "abrir_aplicativo", "abrir_gaveta", "tocar",
        "tocar_longo", "deslizar", "escrever", "acao_global",
        "esperar", "rolar_ate_texto", "topo_fim", "arrastar",
        "pinca", "texto_campo", "trocar_aplicativo",
        "fechar_aplicativo", "limpar_notificacoes",
        "captura_tela", "bloquear_tela", "abrir_link" ->
            "controlar_celular"
        "autorrolagem" -> "autorrolagem"
        "ler_notificacoes", "responder_notificacao",
        "dispensar_notificacao" -> "notificacoes"
        "navegar_app" -> "navegar_app"
        "atalho" -> "atalhos"
        "criar_lembrete", "anotar_ideia" -> "lembretes_ideias"
        "mandar_email_trevor" -> "email_trevor"
        else -> null
    }

    /**
     * A ferramenta pode ser oferecida/executada agora? Autorrolagem
     * também depende do controle do celular ligado na chavinha.
     */
    fun toolAllowed(context: Context, toolName: String): Boolean {
        val id = toolToggle(toolName) ?: return true
        if (!isOn(context, id)) return false
        if (toolName == "autorrolagem" &&
            !isOn(context, "controlar_celular")
        ) return false
        return true
    }

    /** Chavinha desligada que bloqueia a ferramenta, se houver. */
    fun blockingToggle(context: Context, toolName: String): Toggle? {
        val id = toolToggle(toolName) ?: return null
        if (!isOn(context, id)) return toggle(id)
        if (toolName == "autorrolagem" &&
            !isOn(context, "controlar_celular")
        ) return toggle("controlar_celular")
        return null
    }

    /** Frase curta para ela dizer quando pedem algo desligado. */
    fun disabledSpeech(toggle: Toggle): String =
        "${toggle.label} está desligado. Para ligar, abra " +
            "Configurações, em Comandos ativos, e ligue a chavinha."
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
        val reason: String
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
                    reason = o.optString("reason")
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
        val cleanReason = sanitize(reason)
            .ifBlank { "Não conseguiu fazer." }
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

    fun delete(context: Context, id: Long) {
        save(context, items(context).filter { it.id != id })
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit().remove(KEY).apply()
    }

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
