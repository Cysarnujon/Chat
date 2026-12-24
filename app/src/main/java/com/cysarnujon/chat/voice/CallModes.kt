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
            "Ela para de falar e aguarda quieta, sem retomar sozinha."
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
        )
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

    private val exitPattern = Regex(
        "\\b(continuar|continua|prosseguir|prossegue|pode falar|" +
            "volta a falar|voltar a falar|sai do modo|sair do modo|" +
            "desativa|desativar|desliga o modo|encerra o modo|" +
            "sai da espera|sair da espera|cancela a espera|" +
            "cancela o modo|acabou a espera)\\b"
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
        if (Regex(
                "\\b(video|filme|musica|rolando|leitura|receita|" +
                    "historia)\\b"
            ).containsMatchIn(text) &&
            !Regex("\\b(desativa|desativar|sai do modo|sair do modo)\\b")
                .containsMatchIn(text)
        ) {
            return false
        }
        if (exitPattern.containsMatchIn(text)) return true
        // "volta" sozinho, curto, também sai da espera/quieta.
        return text in setOf("volta", "pode", "fala", "fale") &&
            current.silencesVoice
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
        wakeEnabled: Boolean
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
        return "Ativos agora: ${active.joinToString("; ")}. " +
            "Comandos que você pode falar: \"espere\" para ela parar " +
            "de falar e aguardar; \"continuar\" sai de qualquer modo " +
            "ou espera; \"fica quieta\" ela faz sem falar; \"modo " +
            "vídeo\", \"modo leitura\", \"modo tradutor\", \"treinar " +
            "conversa\", \"modo estudo\", \"receita guiada\", \"modo " +
            "companhia\", \"comparar e decidir\" e \"fila de vídeos\"; " +
            "\"para\" ou \"cancela\" para o controle do celular; " +
            "abrir aplicativo pelo nome, tocar, rolar, escrever, " +
            "voltar, início, recentes, notificações, configurações " +
            "rápidas, gaveta de aplicativos, autorrolagem lenta " +
            "(\"mais devagar\", \"mais rápido\"), captura de tela, " +
            "bloquear a tela, atalhos (alarme, lembrete, anotação, " +
            "câmera, galeria, mapa, Wi-Fi, Bluetooth, brilho), ler " +
            "notificações, anotar ideia, criar lembrete, resumir " +
            "vídeo, salvar em Assistir mais tarde e \"manda isso " +
            "pro Trevor\" para ela montar um e-mail para o Trevor " +
            "com o erro. Se me disser o que você quer fazer, eu " +
            "digo qual comando resolve."
    }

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
            "playlists. Comandos curtos do modo vídeo: \"pausa\", " +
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
        "\nMODOS E COMANDOS (o aplicativo impõe estes estados; " +
            "obedeça junto): o comando que o usuário fala AGORA " +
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
            "que ele pedir (só \"para/cancela\" para as ações). " +
            "Você sabe todos os seus comandos: se ele perguntar " +
            "quais comandos tem ou quais estão ativos, responda com " +
            "os ativos e como desativar cada um (o aplicativo te " +
            "passa a lista real; não invente função que não " +
            "existe; se depender de permissão, diga qual). Se ele " +
            "quiser fazer algo, indique qual comando resolve. " +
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
            "E-mail para o Trevor: se algo der errado ou ele " +
            "pedir \"manda isso pro Trevor\", o aplicativo monta o " +
            "e-mail preenchido para trevor56@muse.ai e abre no " +
            "e-mail dele; só envia depois do sim dele, nunca " +
            "escondido e nunca com chave de API ou senha." +
            youtubeInstruction()
}
