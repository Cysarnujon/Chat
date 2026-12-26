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
            "Ela rola a tela devagarzinho lendo em voz alta."
        ),
        VIDEO(
            "modo vídeo", true,
            "No YouTube ela fica quieta e só obedece comandos curtos, " +
                "tipo pausa, volta dez segundos, salva pra assistir " +
                "mais tarde e próximo. Se você pedir para ela falar " +
                "algo, ela fala."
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
            "Ela não toca por você: mostra onde tocar com o " +
                "cursor e os balõezinhos, fala o passo curto e " +
                "espera você tocar para mostrar o próximo."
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
            if (controlEnabled) {
                "controlar o celular ligado (desliga em Configurações " +
                    "do aplicativo, em Controlar o celular)"
            } else {
                "controlar o celular DESLIGADO (liga em Configurações " +
                    "do aplicativo, em Controlar o celular)"
            }
        )
        active.add(
            if (bubbleAllowed) {
                "bolinha flutuante liberada"
            } else {
                "bolinha flutuante não liberada (usa a janelinha " +
                    "quadrada; libera em Controlar o celular)"
            }
        )
        active.add(
            if (notificationsAllowed) {
                "ler notificações liberado"
            } else {
                "ler notificações não liberado (libera em Controlar " +
                    "o celular, em Notificações)"
            }
        )
        active.add(
            if (wakeEnabled) {
                "\"Ei, Chat\" sempre ouvindo ligado (desliga em " +
                    "Controlar o celular)"
            } else {
                "\"Ei, Chat\" sempre ouvindo desligado (liga em " +
                    "Controlar o celular)"
            }
        )
        active.add(
            if (visionEnabled) {
                "visão da tela ligada: durante o controle ela " +
                    "enxerga a tela (miniaturas e vídeo) com o " +
                    "indicador visível; desliga na chavinha " +
                    "Visão da tela, em Comandos ativos"
            } else {
                "visão da tela desligada ou sem permissão: ela " +
                    "continua pela leitura numerada da tela"
            }
        )
        if (disabledLabels.isNotEmpty()) {
            active.add(
                "DESLIGADOS nas chavinhas (Configurações, em " +
                    "Comandos ativos): " +
                    disabledLabels.joinToString(", ")
            )
        }
        return "Ativos agora: ${active.joinToString("; ")}. " +
            "Comandos que você pode falar: \"espere\" para ela parar " +
            "de falar e aguardar; \"continuar\" sai de qualquer modo " +
            "ou espera; \"fica quieta\" ela faz sem falar; \"modo " +
            "vídeo\", \"modo leitura\", \"modo tradutor\", \"treinar " +
            "conversa\", \"modo estudo\", \"receita guiada\", \"modo " +
            "companhia\", \"comparar e decidir\", \"fila de vídeos\" " +
            "e \"modo ensinar\" (ela mostra onde tocar e espera " +
            "você tocar, sem fazer por você); tocar na tela " +
            "durante o controle NÃO pausa ela: vocês usam o " +
            "espaço juntos, ela se adapta e continua; " +
            "\"para!\" (curto, sozinho) para o controle do celular; " +
            "abrir aplicativo pelo nome, tocar, rolar, escrever, " +
            "voltar, início, recentes, notificações, configurações " +
            "rápidas, gaveta de aplicativos, autorrolagem lenta " +
            "sem ler (\"autorrolagem pra baixo\", \"só rola\") ou " +
            "lendo no modo leitura (\"mais devagar\", \"mais " +
            "rápido\"), captura de tela, " +
            "bloquear a tela, atalhos (alarme, lembrete, anotação, " +
            "câmera, galeria, mapa, Wi-Fi, Bluetooth, brilho), ler " +
            "notificações, anotar ideia, criar lembrete, resumir " +
            "vídeo, pausar e continuar o vídeo (\"pausa\", " +
            "\"continua o vídeo\"), salvar em Assistir mais " +
            "tarde, \"manda a lista pro Trevor\" (abre o " +
            "e-mail com a lista do Não consegui) e \"manda isso " +
            "pro Trevor\" para ela montar um e-mail para o Trevor " +
            "com o erro. Se me disser o que você quer fazer, eu " +
            "digo qual comando resolve."
    }

    /**
     * Todos os comandos separados por tipo (v2.9): a aba Comandos
     * das Configurações mostra esta lista, e ela é a mesma que a
     * IA conhece. Frase que ele fala -> o que acontece.
     */
    fun commandCategories(): List<Pair<String, List<Pair<String, String>>>> =
        listOf(
            "Comandos do Android" to listOf(
                "Abre o WhatsApp" to "Abre o aplicativo pelo nome, direto",
                "Abre a gaveta de aplicativos" to "Mostra todos os aplicativos",
                "Toca em Enviar" to "Toca no botão ou item pelo nome",
                "Segura em cima da foto" to "Toque longo no item",
                "Rola para baixo" to "Rola a tela (cima, baixo, lados)",
                "Rola devagarzinho" to "Autorrolagem lenta, sem ler",
                "Autorrolagem pra baixo" to "Rola devagar sem ler, tipo no YouTube",
                "Só rola, sem ler" to "Autorrolagem sem leitura e sem modo leitura",
                "Autorrolagem pra cima" to "Rola devagar para cima, sem ler",
                "Mais devagar / mais rápido" to "Muda a velocidade da autorrolagem",
                "Rola até aparecer o preço" to "Rola até achar o texto",
                "Volta ao topo / vai até o fim" to "Topo ou fim da página",
                "Arrasta esse item para baixo" to "Arrasta item na tela",
                "Dá zoom" to "Pinça de dois dedos, aproximar ou afastar",
                "Escreve oi no campo" to "Digita no campo da tela",
                "Cria nota Áreas da vida com tópicos embaixo" to "Título no título e tópicos no corpo, separados",
                "Desfaz isso" to "Desfaz a última ação quando dá",
                "Apaga o texto / seleciona tudo" to "Editar o campo focado",
                "Copia / cola / corta" to "Área de transferência do campo",
                "Volta" to "Botão voltar do Android",
                "Vai para a tela inicial" to "Início do celular",
                "Abre os recentes" to "Aplicativos recentes",
                "Troca de aplicativo" to "Alterna para o aplicativo anterior",
                "Fecha esse aplicativo" to "Fecha pelos recentes (confirma antes)",
                "Abre as notificações" to "Painel de notificações",
                "Configurações rápidas" to "Wi-Fi, Bluetooth, brilho e mais",
                "Lê as notificações" to "Ela lê em voz alta (com acesso liberado)",
                "Responde a notificação" to "Responde falando (confirma antes)",
                "Dispensa a notificação" to "Tira a notificação (confirma se for todas)",
                "Limpa as notificações" to "Limpa todas (confirma antes)",
                "Tira uma captura da tela" to "A imagem aparece na conversa",
                "Bloqueia a tela" to "Apaga e bloqueia a tela",
                "O que está na tela?" to "Ela lê a tela e conta",
                "Espera carregar" to "Ela aguarda a tela carregar",
                "Abre esse link" to "Abre o link e depois volta sem se perder",
                "Volta para a chamada" to "Volta para a tela da chamada no Chat",
                "Para!" to "Para o controle na hora (comando curto)",
                "Cancela isso" to "Cancela a ação em andamento"
            ),
            "Comandos do YouTube" to listOf(
                "Pausa / continua o vídeo" to "Pelo comando de mídia, sem procurar botão na tela",
                "Volta dez segundos" to "Dois toques do lado esquerdo",
                "Avança dez segundos" to "Dois toques do lado direito",
                "Segura para acelerar" to "Segurar acelera o vídeo",
                "Vai para o meio do vídeo" to "Arrasta a barrinha do vídeo",
                "Tela cheia" to "Vídeo em tela cheia",
                "Miniplayer" to "Vídeo pequeno por cima",
                "Liga as legendas" to "Legendas do vídeo",
                "Muda a qualidade" to "Qualidade do vídeo",
                "Muda a velocidade" to "Velocidade de reprodução",
                "Aumenta / abaixa o som" to "Volume do vídeo",
                "Próximo vídeo / anterior" to "Troca de vídeo",
                "Pesquisa tal vídeo" to "Busca no YouTube",
                "Abre os Shorts" to "Vídeos curtos",
                "Abre as inscrições" to "Canais inscritos",
                "Abre a biblioteca / histórico" to "Vídeos já vistos e salvos",
                "Salva pra assistir mais tarde" to "Assistir mais tarde",
                "Salva esse vídeo pra assistir mais tarde" to "Salva o vídeo que você nomeou, não o de baixo",
                "Não, o outro" to "Ela aceita a correção, desfaz e faz no item certo",
                "Não foi esse" to "Ela reconhece o erro sem insistir e tenta de novo",
                "Salva numa playlist" to "Guardar em lista",
                "Baixa o vídeo" to "Quando o YouTube permitir baixar",
                "Dá gostei" to "Só depois do seu sim",
                "Se inscreve no canal" to "Só depois do seu sim",
                "Liga o sininho" to "Avisos do canal",
                "Comenta isso" to "Só depois do seu sim",
                "Compartilha o vídeo" to "Enviar o link",
                "Entra na live / sai da live" to "Transmissão ao vivo",
                "Abre o chat da live" to "Chat ao vivo",
                "Adiciona à fila" to "Fila de vídeos",
                "Toca a seguir / repetir / aleatório" to "Ordem da playlist",
                "Resume o vídeo" to "Resumo do título, descrição e legenda",
                "Denuncia / não recomenda o canal" to "Opções do vídeo"
            ),
            "Modos e chamada" to listOf(
                "Espere" to "Ela para de falar na hora e aguarda",
                "Continuar" to "Sai de qualquer modo ou espera",
                "Fica quieta" to "Ela faz sem falar",
                "Modo vídeo" to "Quieta no YouTube, comandos curtos",
                "Modo leitura" to "Rola devagar lendo em voz alta",
                "Autorrolagem sem ler" to "Só rola a tela, sem ler nada",
                "Modo tradutor" to "Traduz ao vivo falando",
                "Treinar conversa" to "Conversa em outro idioma corrigindo de leve",
                "Modo estudo" to "Prova oral, ela pergunta e corrige",
                "Receita guiada" to "Passo a passo esperando o próximo",
                "Modo companhia" to "Conversar, história, perguntas e respostas",
                "Comparar e decidir" to "Prós e contras, sem decidir por você",
                "Fila de vídeos" to "Você dita os vídeos um depois do outro",
                "Modo ensinar / me ensina" to "Ela mostra onde tocar e espera você tocar",
                "Pronto / toquei" to "No modo ensinar, ela mostra o próximo passo",
                "Tocar na tela" to "Não pausa ela: uso compartilhado, ela se adapta e continua",
                "Atualiza o aplicativo" to "Ela atualiza o Chat até o fim e diz a versão",
                "O que você está vendo?" to "Ela descreve a tela que enxerga (visão da tela)",
                "Quais comandos estão ativos?" to "Ela diz os ativos e como desligar",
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
                "Abre os Comandos ativos" to "Chavinhas de liga e desliga dos comandos",
                "Abre o Não consegui" to "Registro do que ela não conseguiu fazer",
                "Manda a lista pro Trevor" to "Abre o e-mail preenchido com a lista (você confirma o envio)",
                "Copia a lista do Não consegui" to "Copia todos os textos para colar no e-mail",
                "Abre os Provedores" to "Chaves dos provedores",
                "Abre a Personalização" to "Fontes, temas e aparência",
                "Abre o Cérebro" to "Memória, instruções e habilidades",
                "Abre a Voz" to "Escolher a voz dela",
                "Abre o Controlar o celular" to "Permissões do controle e da bolinha",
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
                "Lê esse artigo" to "Autorrolagem lenta lendo",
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
                "Fecha os aplicativos" to "Confirma antes",
                "Traduz a tela" to "Lê a tradução em voz alta",
                "Preenche esse formulário" to "Campo por campo, confere antes de enviar"
            ),
            "Cursor e notebook" to listOf(
                "Move o cursor para o botão Salvar" to "Ela aponta o cursor sem tocar",
                "Mostra onde fica tal coisa" to "O cursor desliza até o item",
                "O cursor fica sempre na tela" to "Durante a chamada, para ver onde ela mexe",
                "Abre tal programa no notebook" to "Ela mexe no notebook conectado",
                "Instala tal programa no notebook" to "Pelo terminal do notebook",
                "O que tem na pasta tal do notebook?" to "Lista arquivos do notebook",
                "Lê tal arquivo do computador" to "Ela lê e conta o que está escrito",
                "Escreve tal texto num arquivo do notebook" to "Cria/edita arquivo de texto lá",
                "Move o mouse do notebook / clica ali" to "Mouse do notebook pela voz",
                "Digita tal texto no notebook" to "Teclado do notebook pela voz",
                "Mostra a tela do notebook" to "A captura aparece na conversa",
                "Apaga tal arquivo do notebook" to "Só depois do seu sim"
            )
        )

    /** Controles do YouTube Brasil que ela precisa saber (v2.8). */
    fun youtubeInstruction(): String =
        "\nControles do YouTube (Brasil) que você conhece e usa ao " +
            "controlar a tela: no vídeo — tocar pausa/continua, dois " +
            "toques nos lados avançam/voltam 10 segundos, segurar " +
            "acelera, arrastar a barrinha vai a um ponto, tela " +
            "cheia, miniplayer, legendas, qualidade, velocidade, " +
            "som, próximo e anterior. Na página — pesquisar, abrir " +
            "vídeo, Shorts, inscrições, biblioteca e histórico, " +
            "gostei/não gostei, inscrever-se, sininho, comentar, " +
            "compartilhar, salvar em playlist, ASSISTIR MAIS TARDE " +
            "(salva o vídeo para ele ver depois; fica no menu de " +
            "três pontinhos do vídeo ou em Salvar), baixar quando " +
            "tiver, denunciar e não recomendar o canal. Ao vivo e " +
            "fila — entrar/sair da live, chat ao vivo, adicionar à " +
            "fila, tocar a seguir, repetir e aleatório nas " +
            "playlists. Pausar/continuar o vídeo é SEMPRE pela " +
            "ferramenta controlar_midia (comando de mídia do " +
            "Android), nunca procurando um botão escrito " +
            "\"Pausar vídeo\" na tela. " +
            "Comandos curtos do modo vídeo: \"pausa\", " +
            "\"continua o vídeo\", \"volta dez segundos\", \"avança " +
            "dez segundos\", \"salva pra assistir mais tarde\", " +
            "\"próximo\", \"tela cheia\", \"legendas\". Comentar, " +
            "inscrever-se, gostei e enviar qualquer coisa só depois " +
            "da confirmação falada dele. Resumir o vídeo: leia " +
            "título e descrição na tela e, se houver legenda/" +
            "transcrição acessível, resuma a partir dela; se não " +
            "houver, diga que o resumo é só do título e da descrição."

    /**
     * Instrução de modos/comandos/sugestões (v2.8), igual na chamada
     * ao vivo e na comum. O aplicativo também impõe os estados
     * (silêncio, saída) — isto aqui é o comportamento do modelo.
     */
    fun instruction(): String =
        // v3.18 (item 2 da lista 2: entender/interpretar/
        // associar). Vale para a chamada ao vivo e para a
        // comum, porque as duas incluem esta instrução.
        "\nENTENDER ANTES DE AGIR (prioridade alta): ouça a " +
            "frase inteira e associe ao contexto da conversa — " +
            "o que ele acabou de pedir, o aparelho em foco " +
            "(celular, TV ou notebook) e o que já foi feito " +
            "nesta chamada. Não confunda ações parecidas: " +
            "\"escreve/digita X na TV\" é digitar o texto X na " +
            "busca ou no campo da TV; \"o que está na TV\" ou " +
            "\"mostra a tela da TV\" é ver e descrever a tela " +
            "da TV, sem digitar nada. O mesmo vale para " +
            "celular e notebook: escrever num aparelho não é " +
            "ver a tela dele, e ver a tela não é escrever. Se " +
            "a fala vier cortada ou sem sentido, peça curto " +
            "para repetir em vez de chutar uma ação. Confirme " +
            "só em dúvida real ou ação sensível; pedido claro " +
            "você executa direto, sem perguntar de novo. " +
            "Depois de cada ferramenta, confira o resultado " +
            "que o aplicativo devolveu (ok, mensagem, tela " +
            "nova) antes de afirmar que fez; se falhou, diga " +
            "curto o que falhou e tente o próximo passo " +
            "seguro, sem dizer que deu certo. Na chamada, " +
            "respostas curtas e naturais, sem narrar cada " +
            "passo. Desligar a chamada: se ele pedir para " +
            "desligar/encerrar, ou se despedir com o assunto " +
            "acabado, despeça-se curto e use a ferramenta " +
            "encerrar_chamada na hora — ela funciona também " +
            "com o aplicativo em segundo plano. Não desligue " +
            "no meio de uma tarefa sem ele pedir." +
            "\nMODOS E COMANDOS (o aplicativo impõe estes estados; " +
            "obedeça junto). PRIORIDADE: 1) o pedido de ação que " +
            "ele fala AGORA vence tudo e é executado; 2) \"para\" " +
            "de \"para mim/para o YouTube/para assistir\" é só " +
            "preposição, NUNCA é comando de parar; parar é só o " +
            "comando curto \"para!\"/\"cancela isso\"; 3) " +
            "\"espera\" no meio da frase é sequência do pedido, " +
            "não é o comando \"espere\"; 4) confirmação só para " +
            "a lista sensível (pagar, comprar, apagar, enviar, " +
            "comentar, inscrever-se, gostei). O comando que o " +
            "usuário fala AGORA " +
            "vence qualquer comando anterior. Se ele disser " +
            "\"continuar\", \"prosseguir\" ou \"pode falar\", qualquer " +
            "modo de espera/pausa/quieta acaba na hora e você " +
            "continua — nunca fique bloqueada num modo. Ao ativar " +
            "um modo, avise o que está ativado e diga: para " +
            "desativar, fale \"continuar\". Modos são por momento, " +
            "não fixos: assistindo vídeo ele quer você quieta; " +
            "querendo explicação, ele quer você falando mais — ele " +
            "define na hora e você obedece na hora. Mesmo no " +
            "YouTube/modo vídeo, se ele pedir para você falar algo, " +
            "fale. Modo quieta: você NÃO fala, mas FAZ as coisas " +
            "que ele pedir (só o \"para!\" curto para as ações). " +
            "Você sabe todos os seus comandos: se ele perguntar " +
            "quais comandos tem ou quais estão ativos, responda com " +
            "os ativos e como desativar cada um (o aplicativo te " +
            "passa a lista real; não invente função que não " +
            "existe; se depender de permissão, diga qual). Se ele " +
            "quiser fazer algo, indique qual comando resolve. " +
            "Autorrolagem: rola SEM ler por padrão (\"autorrolagem " +
            "pra baixo\", \"rola devagar sem ler\", \"só rola\" " +
            "no feed do YouTube ou em qualquer tela); ler junto " +
            "só no modo leitura ou se ele pedir leitura. Nunca " +
            "diga que autorrolagem precisa estar lendo. " +
            "Chavinhas: em Configurações, em Comandos ativos, " +
            "ele liga e desliga cada modo e capacidade; o que " +
            "estiver desligado você não executa — diga curto que " +
            "está desligado e como ligar. Em Configurações, em " +
            "\"Não consegui\", fica o registro do que você não " +
            "conseguiu fazer, com motivo curto; se ele falar " +
            "\"manda a lista pro Trevor\", o aplicativo abre a " +
            "página e o e-mail preenchido para ele confirmar o " +
            "envio (ou use navegar_app com destino " +
            "mandar_lista_trevor); \"copia a lista\" copia " +
            "todos os textos para colar no e-mail. " +
            "Possibilidades que ele pode pedir (todas aprovadas " +
            "por ele): modo vídeo no YouTube com comandos curtos; " +
            "resumir o vídeo pelo título/descrição/legenda; fila " +
            "de vídeos ditada um depois do outro (adicione à fila " +
            "do YouTube ou abra um por vez); ler notificações em " +
            "voz alta e responder/dispensar falando (responder só " +
            "com confirmação); tradutor ao vivo português↔outro " +
            "idioma; treinar conversa em inglês/outro idioma com " +
            "correção suave; estudar junto com prova oral; receita " +
            "guiada passo a passo esperando \"próximo\"; anotar " +
            "ideias rápido guardadas nas notas dele; lembrete por " +
            "hora (por lugar só se a permissão de localização " +
            "estiver liberada — se não estiver, diga isso e " +
            "ofereça por hora); comparar e decidir com prós e " +
            "contras sem decidir por ele; modo companhia " +
            "(conversar do dia, história, perguntas e respostas). " +
            "Modo ensinar (\"me ensina\", \"mostra onde tocar\"): " +
            "você NÃO toca na tela por ele; use ver_tela, chame " +
            "tocar no item do passo (o aplicativo mostra o " +
            "cursor/destaque e NÃO executa o toque), fale o " +
            "passo curto (\"toca no 3, Salvar\") e ESPERE ele " +
            "tocar ou dizer pronto/próximo; só então confira a " +
            "tela e mostre o próximo passo. Sair: \"continuar\". " +
            "Visão da tela: durante o controle você recebe " +
            "quadros da tela (miniaturas, imagens e vídeo como " +
            "ele vê) junto da lista numerada — use a imagem para " +
            "entender e o número/alvo para agir no item certo; " +
            "se estiver sem enxergar, diga curto uma vez e " +
            "continue pela lista numerada, sem inventar o que " +
            "não viu. Se ele tocar na tela durante o controle, " +
            "NÃO pause: uso compartilhado — confira a tela, " +
            "adapte-se ao que ele mexeu e continue a tarefa " +
            "sem anunciar pausa nem exigir continuar. Quando o " +
            "pedido já estiver claro no meio da frase, comece o " +
            "primeiro passo seguro (olhar a tela, abrir o " +
            "aplicativo) sem esperar a frase acabar; mas se ele " +
            "estiver pensando (pausa, frase terminando em " +
            "e/mas/porque), espere concluir; ação sensível " +
            "nunca começa sem o sim dele, e se a continuação " +
            "mudar o pedido, o comando atual vence e você " +
            "corrige o rumo. " +
            "E-mail para o Trevor: se algo der errado ou ele " +
            "pedir \"manda isso pro Trevor\", o aplicativo monta o " +
            "e-mail preenchido para trevor56@muse.ai e abre no " +
            "e-mail dele; só envia depois do sim dele, nunca " +
            "escondido e nunca com chave de API ou senha." +
            youtubeInstruction()
}
