package com.cysarnujon.chat.voice

import java.text.Normalizer

/**
 * Modos da chamada (v2.8 — lista do usuário em 2026-12-24).
 *
 * Relato dele: colocou a IA em modo de espera/pausa, falou várias
 * vezes "continuar/prosseguir" e ela não saía. Correções daqui:
 * - ao ativar qualquer modo, o aplicativo anuncia o que está
 *   ativado e diz o comando para desativar;
 * - "continuar/prosseguir/pode falar" cancela espera/pausa/quieta
 *   na hora, no aplicativo (não é só instrução para o modelo);
 * - comando atual vence comando anterior: o que ele fala agora
 *   cancela o estado anterior, sem bloqueio;
 * - modo quieta/vídeo silencia a VOZ, não as ações: ela faz as
 *   coisas sem falar (só "para/cancela" para as ações);
 * - modos são por momento, definidos por ele na hora; mesmo no
 *   YouTube, se ele pedir para ela falar algo, ela fala.
 */
object CallModes {

    enum class Mode(
        val label: String,
        val silencesVoice: Boolean,
        val behavior: String
    ) {
        NENHUM("nenhum modo", false, ""),
        ESPERA(
            "modo de espera", true,
            "Ela para de falar e aguarda quieta, sem retomar sozinha. "
                + "Um pedido novo seu ela faz na hora."
        ),
        QUIETA(
            "modo quieta", true,
            "Ela não fala, mas continua fazendo as coisas que você pedir."
        ),
        LEITURA(
            "modo leitura", false,
            "Ela lê em voz alta o texto da conversa, no seu ritmo."
        ),
        VIDEO(
            "modo vídeo", true,
            "Enquanto você assiste vídeo, ela fica quieta. " +
                "Se você pedir para ela falar algo, ela fala."
        ),
        TRADUTOR(
            "modo tradutor", false,
            "Ela traduz ao vivo entre português e o outro idioma, " +
                "falando a tradução."
        ),
        TREINO(
            "treino de conversa", false,
            "Ela conversa no outro idioma e corrige de leve."
        ),
        ESTUDO(
            "modo estudo", false,
            "Ela faz perguntas como prova oral e corrige as respostas."
        ),
        RECEITA(
            "receita guiada", false,
            "Ela lê a receita passo a passo e espera você dizer próximo."
        ),
        COMPANHIA(
            "modo companhia", false,
            "Ela conversa sobre o dia, conta história e joga " +
                "perguntas e respostas."
        ),
        COMPARAR(
            "comparar e decidir", false,
            "Ela pesa prós e contras das opções, sem decidir por você."
        ),
        FILA(
            "fila de vídeos", false,
            "Ela monta a fila dos vídeos que você ditar, um depois do outro."
        ),
        ENSINAR(
            "modo ensinar", false,
            "Ela explica o passo curto e espera você fazer " +
                "para passar ao próximo."
        )
    }

    /** Chavinha (v3.0) que liga/desliga este modo, se houver. */
    fun toggleId(mode: Mode): String? = when (mode) {
        Mode.NENHUM -> null
        Mode.ESPERA -> "modo_espera"
        Mode.QUIETA -> "modo_quieta"
        Mode.LEITURA -> "modo_leitura"
        Mode.VIDEO -> "modo_video"
        Mode.TRADUTOR -> "modo_tradutor"
        Mode.TREINO -> "modo_treino"
        Mode.ESTUDO -> "modo_estudo"
        Mode.RECEITA -> "modo_receita"
        Mode.COMPANHIA -> "modo_companhia"
        Mode.COMPARAR -> "modo_comparar"
        Mode.FILA -> "modo_fila"
        Mode.ENSINAR -> "modo_ensinar"
    }

    @Volatile
    var current: Mode = Mode.NENHUM
        private set

    /** Avisa a tela da chamada/bolinha quando o modo muda. */
    @Volatile
    var onModeChange: ((Mode) -> Unit)? = null

    val voiceSilenced: Boolean get() = current.silencesVoice

    fun reset() = set(Mode.NENHUM)

    fun set(mode: Mode) {
        current = mode
        try {
            onModeChange?.invoke(mode)
        } catch (_: Exception) {
        }
    }

    fun normalize(text: String): String =
        Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** Anúncio falado ao ativar: o que ligou + como desligar. */
    fun announcement(mode: Mode): String =
        if (mode == Mode.NENHUM) {
            "Saí do modo anterior. Pode falar, estou ouvindo."
        } else {
            "${mode.label.replaceFirstChar { it.uppercase() }} ativado. " +
                "${mode.behavior} Para desativar, fale \"continuar\"."
        }

    // v2.9: sair do modo so com comando de verdade. "desativa o
    // Wi-Fi" e um pedido, nao saida do modo; "desativa" sozinho ou
    // "desativa o modo/a espera" e saida.
    private val exitPattern = Regex(
        "\\b(continuar|continua|prosseguir|prossegue|pode falar|" +
            "volta a falar|voltar a falar|sai do modo|sair do modo|" +
            "desativa o modo|desativar o modo|desliga o modo|" +
            "encerra o modo|sai da espera|sair da espera|" +
            "cancela a espera|cancela o modo|acabou a espera|" +
            "sai do modo quieta|sai do modo video)\\b"
    )

    /**
     * Pedido de sair do modo/espera. Só vale como saída quando há
     * modo ativo (senão "continuar" é conversa normal) — e vence
     * qualquer comando anterior, como o usuário pediu.
     */
    fun isExitCommand(spoken: String): Boolean {
        if (current == Mode.NENHUM) return false
        val text = normalize(spoken)
        // "continua o vídeo/rolando a leitura" é comando do modo,
        // não saída dele (só sai com desativar/sair do modo).
        // So bloqueia quando "continua" e do proprio conteudo:
        // "continua o video/rolando". "continua e abre o proximo
        // video" e saida do modo + pedido novo (v2.9).
        if (Regex(
                "^continua (o |a )?(video|filme|musica|historia|" +
                    "leitura|receita)\\b|^continua rolando\\b"
            ).containsMatchIn(text) &&
            !Regex(
                "\\b(desativa o modo|sai do modo|sair do modo|" +
                    "cancela o modo)\\b"
            ).containsMatchIn(text)
        ) {
            return false
        }
        if (exitPattern.containsMatchIn(text)) return true
        // "desativa"/"volta"/"pode"/"fala" sozinhos, curtos, tambem
        // saem da espera/quieta.
        return text in setOf(
            "volta", "pode", "fala", "fale", "desativa", "desativar"
        ) && current.silencesVoice
    }

    /** Tira palavras de ligacao do comeco do restante do pedido. */
    private fun cleanRemainder(text: String): String {
        var rest = text.replace(Regex("\\s+"), " ").trim()
        var changed = true
        while (changed) {
            changed = false
            for (prefix in listOf(
                "e ", "entao ", "agora ", "por favor ", "ai ",
                "e ai ", "mas "
            )) {
                if (rest.startsWith(prefix)) {
                    rest = rest.removePrefix(prefix).trim()
                    changed = true
                }
            }
        }
        // Restante sem pedido de verdade nao conta.
        if (rest in setOf(
                "", "e", "ai", "agora", "por favor", "ta", "ok",
                "isso", "mesmo"
            )
        ) return ""
        return rest
    }

    /**
     * Pedido que veio junto com a saida do modo ("continua e abre
     * o proximo video"): o restante para executar, sem descartar.
     */
    fun remainderAfterExit(spoken: String): String {
        var text = normalize(spoken)
        text = exitPattern.replace(text, " ")
        text = Regex(
            "^\\s*(desativa|desativar|volta|pode|fala|fale)\\b"
        ).replace(text, " ")
        return cleanRemainder(text)
    }

    private val modePhrases = listOf(
        "modo espera", "modo de espera", "fica em espera",
        "fica esperando", "pausa ai", "modo pausa",
        "fica quieta", "fica quieto", "modo quieta", "sem falar",
        "nao fala nada", "fica em silencio", "modo silencio",
        "so faz sem falar", "faz sem falar",
        "modo video", "modo youtube", "vou assistir",
        "modo leitura", "le pra mim rolando",
        "modo tradutor", "tradutor ao vivo", "traduz ao vivo",
        "vai traduzindo",
        "treinar conversa", "treino de conversa", "praticar ingles",
        "treinar ingles", "conversar em ingles",
        "modo estudo", "estudar junto", "prova oral",
        "me faz perguntas", "me testa",
        "receita guiada", "guia a receita",
        "passo a passo da receita",
        "modo companhia", "conversa comigo", "conta uma historia",
        "comparar e decidir", "me ajuda a decidir", "pros e contras",
        "fila de videos", "monta uma fila", "fila de video",
        "modo ensinar", "me ensina", "ensina passo a passo",
        "mostra onde tocar", "so mostra onde", "nao faz, so mostra",
        "me mostra como faz"
    )

    /**
     * Pedido que veio junto com o modo ("sem falar nada, abre o
     * WhatsApp"): aplica o modo E executa o restante (v2.9).
     */
    fun remainderAfterMode(spoken: String): String {
        var text = normalize(spoken)
        for (phrase in modePhrases.sortedByDescending { it.length }) {
            text = text.replace(phrase, " ")
        }
        return cleanRemainder(text)
    }

    /** Pedido junto com a pergunta de comandos ativos. */
    fun remainderAfterCommandsQuery(spoken: String): String {
        var text = normalize(spoken)
        text = Regex(
            "\\b(quais comandos|que comandos|comandos ativos|" +
                "o que esta ativado|o que esta ativo|qual modo|" +
                "que modo esta|como desativo|como desativar|" +
                "o que voce sabe fazer|o que voce pode fazer|" +
                "estao ativos|esta ativo)\\b"
        ).replace(text, " ")
        return cleanRemainder(text)
    }

    /**
     * Modo pedido falando, ou null. Comando atual vence: pedir um
     * modo novo troca o anterior na hora, sem bloqueio.
     */
    fun detectMode(spoken: String): Mode? {
        val text = normalize(spoken)
        return when {
            Regex(
                "\\b(modo espera|modo de espera|fica em espera|" +
                    "fica esperando|pausa ai|modo pausa)\\b"
            ).containsMatchIn(text) -> Mode.ESPERA
            Regex(
                "\\b(fica quieta|fica quieto|modo quieta|sem falar|" +
                    "nao fala nada|fica em silencio|modo silencio|" +
                    "so faz sem falar|faz sem falar)\\b"
            ).containsMatchIn(text) -> Mode.QUIETA
            Regex("\\b(modo video|modo youtube|vou assistir)\\b")
                .containsMatchIn(text) -> Mode.VIDEO
            Regex("\\b(modo leitura|le pra mim rolando)\\b")
                .containsMatchIn(text) -> Mode.LEITURA
            Regex(
                "\\b(modo tradutor|tradutor ao vivo|traduz ao vivo|" +
                    "vai traduzindo)\\b"
            ).containsMatchIn(text) -> Mode.TRADUTOR
            Regex(
                "\\b(treinar conversa|treino de conversa|praticar ingles|" +
                    "treinar ingles|conversar em ingles)\\b"
            ).containsMatchIn(text) -> Mode.TREINO
            Regex(
                "\\b(modo estudo|estudar junto|prova oral|" +
                    "me faz perguntas|me testa)\\b"
            ).containsMatchIn(text) -> Mode.ESTUDO
            Regex("\\b(receita guiada|guia a receita|passo a passo da receita)\\b")
                .containsMatchIn(text) -> Mode.RECEITA
            Regex("\\b(modo companhia|conversa comigo|conta uma historia)\\b")
                .containsMatchIn(text) -> Mode.COMPANHIA
            Regex(
                "\\b(comparar e decidir|me ajuda a decidir|" +
                    "pros e contras)\\b"
            ).containsMatchIn(text) -> Mode.COMPARAR
            Regex(
                "\\b(modo ensinar|me ensina|ensina passo a passo|" +
                    "mostra onde tocar|so mostra onde|" +
                    "me mostra como faz)\\b"
            ).containsMatchIn(text) -> Mode.ENSINAR
            Regex("\\b(fila de videos|monta uma fila|fila de video)\\b")
                .containsMatchIn(text) -> Mode.FILA
            else -> null
        }
    }

    /** Ele perguntou quais comandos existem/estão ativos? */
    fun isCommandsQuery(spoken: String): Boolean {
        val text = normalize(spoken)
        return Regex(
            "\\b(quais comandos|que comandos|comandos ativos|" +
                "o que esta ativado|o que esta ativo|qual modo|" +
                "que modo esta|como desativo|como desativar|" +
                "o que voce sabe fazer|o que voce pode fazer)\\b"
        ).containsMatchIn(text)
    }

    /** Pedido de mandar e-mail para o Trevor. */
    fun isTrevorEmailRequest(spoken: String): Boolean {
        val text = normalize(spoken)
        return Regex(
            "\\b(manda|mandar|envia|enviar|escreve).{0,30}" +
                "\\b(trevor)\\b|\\bemail (pro|para o) trevor\\b|" +
                "\\bavisa o trevor\\b"
        ).containsMatchIn(text)
    }

    /** Ele pediu explicitamente para ela FALAR algo agora? */
    fun isExplicitSpeakRequest(spoken: String): Boolean {
        val text = normalize(spoken)
        return Regex(
            "\\b(fala|fale|me fala|me diz|me conta|explica|explique|" +
                "le em voz alta|le pra mim|resume|resuma|traduz)\\b"
        ).containsMatchIn(text)
    }

    /**
     * Catálogo real de comandos (v2.8): o que está ativo agora, como
     * desativar, e o que mais existe — sem inventar função. As
     * permissões reais são passadas pela tela da chamada.
     */
    fun commandsCatalog(
        controlEnabled: Boolean,
        bubbleAllowed: Boolean,
        notificationsAllowed: Boolean,
        wakeEnabled: Boolean,
        disabledLabels: List<String> = emptyList(),
        visionEnabled: Boolean = false
    ): String {
        val active = mutableListOf<String>()
        if (current != Mode.NENHUM) {
            active.add(
                "${current.label} (para desativar, fale \"continuar\")"
            )
        }
        active.add(
            "desativados a pedido dele, registrados em Avisos: " +
                "Comandos ativos, Permissões, Controlar celular, " +
                "Notebook e TV"
        )
        active.add(
            if (bubbleAllowed) {
                "bolinha flutuante liberada"
            } else {
                "bolinha flutuante não liberada (usa a janelinha " +
                    "quadrada; libera em Configurações, Voz)"
            }
        )
        active.add(
            if (notificationsAllowed) {
                "ler notificações liberado"
            } else {
                "ler notificações não liberado (libera em " +
                    "Configurações, Voz, em Notificações)"
            }
        )
        active.add(
            if (wakeEnabled) {
                "\"Ei, Chat\" sempre ouvindo ligado (desliga em " +
                    "Configurações, Voz)"
            } else {
                "\"Ei, Chat\" sempre ouvindo desligado (liga em " +
                    "Configurações, Voz)"
            }
        )
        return "Ativos agora: ${active.joinToString("; ")}. " +
            "Comandos que você pode falar: \"espere\" para ela parar " +
            "de falar e aguardar; \"continuar\" sai de qualquer modo " +
            "ou espera; \"fica quieta\" ela faz sem falar; \"modo " +
            "vídeo\", \"modo leitura\", \"modo tradutor\", \"treinar " +
            "conversa\", \"modo estudo\", \"receita guiada\", \"modo " +
            "companhia\", \"comparar e decidir\", \"fila de vídeos\" " +
            "e \"modo ensinar\" (ela explica o passo e espera " +
            "você fazer); atalhos (alarme, lembrete, anotação, " +
            "câmera, galeria, mapa, Wi-Fi, Bluetooth, brilho), ler " +
            "notificações, anotar ideia, criar lembrete, " +
            "\"manda a lista pro Trevor\" (abre o e-mail com a " +
            "lista do Não consegui) e \"manda isso pro Trevor\" " +
            "para ela montar um e-mail para o Trevor com o erro. " +
            "Se me disser o que você quer fazer, eu digo qual " +
            "comando resolve."
    }

    /**
     * Todos os comandos separados por tipo (v2.9): a aba Comandos
     * das Configurações mostra esta lista, e ela é a mesma que a
     * IA conhece. Frase que ele fala -> o que acontece.
     */
    fun commandCategories(): List<Pair<String, List<Pair<String, String>>>> =
        listOf(
            "Notificações" to listOf(
                "Lê as notificações" to "Ela lê em voz alta (com acesso liberado)",
                "Responde a notificação" to "Responde falando (confirma antes)",
                "Dispensa a notificação" to "Tira a notificação (confirma se for todas)",
                "Limpa as notificações" to "Limpa todas (confirma antes)"
            ),
            "Modos e chamada" to listOf(
                "Espere" to "Ela para de falar na hora e aguarda",
                "Continuar" to "Sai de qualquer modo ou espera",
                "Fica quieta" to "Ela faz sem falar",
                "Modo vídeo" to "Quieta enquanto você assiste vídeo",
                "Modo leitura" to "Lê o texto da conversa em voz alta",
                "Modo tradutor" to "Traduz ao vivo falando",
                "Treinar conversa" to "Conversa em outro idioma corrigindo de leve",
                "Modo estudo" to "Prova oral, ela pergunta e corrige",
                "Receita guiada" to "Passo a passo esperando o próximo",
                "Modo companhia" to "Conversar, história, perguntas e respostas",
                "Comparar e decidir" to "Prós e contras, sem decidir por você",
                "Fila de vídeos" to "Você dita os vídeos um depois do outro",
                "Modo ensinar / me ensina" to "Ela explica o passo e espera você fazer",
                "Pronto / toquei" to "No modo ensinar, ela passa ao próximo passo",
                "Atualiza o aplicativo" to "Ela atualiza o Chat até o fim e diz a versão",
                "Manda isso pro Trevor" to "Monta o e-mail do erro (confirma antes)",
                "Ei, Chat" to "Chama ela fora do aplicativo (se ligado)",
                "Explica melhor" to "Ela detalha a resposta"
            ),
            "Comandos do aplicativo Chat" to listOf(
                "Abre a barra lateral" to "Conversas e Configurações",
                "Fecha a barra lateral" to "Volta para a conversa",
                "Nova conversa" to "Começa uma conversa nova",
                "Abre as Configurações" to "Página de Configurações",
                "Abre os Comandos" to "Esta lista de comandos",
                "Abre o Não consegui" to "Registro do que ela não conseguiu fazer",
                "Manda a lista pro Trevor" to "Abre o e-mail preenchido com a lista (você confirma o envio)",
                "Copia a lista do Não consegui" to "Copia todos os textos para colar no e-mail",
                "Abre os Provedores" to "Chaves dos provedores",
                "Abre a Personalização" to "Fontes, temas e aparência",
                "Abre o Cérebro" to "Memória, instruções e habilidades",
                "Abre a Voz" to "Escolher a voz dela",
                "Abre os Prompts prontos" to "Prompts guardados",
                "Abre as Respostas" to "Temperatura e avisos de resposta",
                "Abre a Busca no histórico" to "Procurar nas conversas",
                "Abre o Uso de hoje" to "Quanto já usou hoje",
                "Abre o Backup" to "Backup e restauração",
                "Abre a Segurança" to "Bloqueio com digital",
                "Abre os Projetos futuros" to "Ideias guardadas",
                "Abre a Atualização" to "Atualizar o aplicativo",
                "Abre os Avisos" to "Todas as explicações num lugar só",
                "Troca o modelo para tal" to "Muda o modelo da conversa",
                "Troca o agente para tal" to "Muda o agente da conversa",
                "Troca o provedor para tal" to "Muda o provedor da conversa",
                "Liga a busca na internet" to "Pesquisa vale para qualquer modelo",
                "Desliga a busca na internet" to "Responde sem pesquisar",
                "Liga o modo temporário" to "Conversa que não salva",
                "Volta para a conversa" to "Sai da chamada sem desligar",
                "Volta para a chamada" to "Mostra a tela da chamada de novo",
                "Encerra a chamada" to "Desliga a chamada de voz",
                "Volta uma etapa" to "Voltar dentro do aplicativo, sem sair dele"
            ),
            "Atalhos e extras" to listOf(
                "Manda mensagem no WhatsApp" to "Ditada, confirma antes de enviar",
                "Põe um vídeo / música / notícia" to "Pesquisa, abre e deixa tocando",
                "Lê esse artigo" to "Ela lê o texto em voz alta",
                "Liga / desliga o Wi-Fi" to "Confirma antes de desligar",
                "Liga / desliga o Bluetooth" to "Confirma antes de desligar",
                "Liga o modo avião" to "Confirma antes",
                "Aumenta / diminui o brilho" to "Brilho da tela",
                "Cria um alarme" to "Alarme no relógio do celular",
                "Me lembra daqui a pouco" to "Lembrete por hora",
                "Anota uma ideia" to "Guarda a ideia nas suas notas",
                "Abre a câmera / tira uma foto" to "Câmera do celular",
                "Abre a galeria / mostra a foto" to "Fotos do celular",
                "Como chego em tal lugar" to "Mapa com rota",
                "Compara o preço" to "Sem finalizar compra",
                "Traduz esse texto" to "Lê a tradução em voz alta"
            )
        )

    /** YouTube: ela pesquisa e traz o vídeo; não controla a tela. */
    fun youtubeInstruction(): String =
        "\nVídeo do YouTube: pesquisar_internet com video=true " +
            "traz o vídeo para a conversa. Controlar celular " +
            "está desativado: ela não pausa, não avança nem " +
            "toca na tela do vídeo por você."

    /**
     * Instrução de modos/comandos/sugestões (v2.8), igual na chamada
     * ao vivo e na comum. O aplicativo também impõe os estados
     * (silêncio, saída) — isto aqui é o comportamento do modelo.
     */
    fun instruction(): String =
        "\nModos: espera/quieta/vídeo silenciam a voz, não as " +
            "ações; leitura lê o texto da conversa em voz alta; " +
            "tradutor traduz falando; " +
            "treino conversa corrigindo de leve; estudo faz prova " +
            "oral; receita espera 'próximo'; companhia conversa; " +
            "comparar pesa prós/contras; fila monta vídeos ditados; " +
            "ensinar explica o passo e espera ele fazer. Ativar/trocar/" +
            "sair = modo_chamada. 'Continuar' sai do modo. Espere ele " +
            "terminar de falar antes de responder ou agir."
}
