package com.cysarnujon.chat.voice

import java.text.Normalizer

/**
 * Anti-eco / anti-autorresposta (v3.15 — relato dele: "na
 * hora da chamada ele está se autorrespondendo").
 *
 * A voz dela sai no alto-falante e o microfone ouve de
 * volta; sem trava, essa fala entra como se fosse ele e
 * ela responde a si mesma em laço. As travas de verdade
 * são de áudio (modo de comunicação + cancelador de eco +
 * microfone atenuado enquanto ela fala, em GeminiVoice) e
 * esta é a trava de texto: o que o reconhecedor ouviu e é
 * igual/parecido com o que ELA acabou de falar é eco, não
 * é ele — não vira turno, não dispara comando, não entra
 * na conversa como fala dele.
 *
 * Cuidado para não engolir ele: comando curto dele
 * ("espere", "para", "sim", "não", "continuar") nunca é
 * tratado como eco, e fala dele diferente do que ela
 * disse passa normal.
 */
object EchoGuard {

    private val shortCommands = setOf(
        "espere", "espera", "perai", "para", "pare",
        "cancela", "cancelar", "sim", "nao", "continuar",
        "continua", "pronto", "ok", "ta", "aham"
    )

    fun normalize(text: String): String {
        val noAccent = Normalizer.normalize(
            text.lowercase(), Normalizer.Form.NFD
        ).replace(Regex("\\p{Mn}+"), "")
        return noAccent
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun words(text: String): List<String> =
        normalize(text).split(" ").filter { it.isNotBlank() }

    /**
     * O ouvido é eco do que ela falou? Verdadeiro quando
     * quase todas as palavras ouvidas estão na fala dela
     * (o eco costuma voltar cortado/distorcido, então não
     * exige igualdade) e a fala ouvida não é um comando
     * curto dele.
     */
    fun isEcho(heard: String, sheSaid: String): Boolean {
        val heardNorm = normalize(heard)
        if (heardNorm.isBlank() || sheSaid.isBlank()) {
            return false
        }
        if (heardNorm in shortCommands) return false
        val heardWords = words(heard)
        if (heardWords.size < 3) return false
        val saidNorm = normalize(sheSaid)
        if (saidNorm.isBlank()) return false
        if (saidNorm.contains(heardNorm)) return true
        if (heardNorm.contains(saidNorm) &&
            saidNorm.length >= 12
        ) {
            return true
        }
        val saidWords = words(sheSaid).toSet()
        if (saidWords.isEmpty()) return false
        val matched = heardWords.count { it in saidWords }
        // Eco volta com a maioria das palavras dela; fala
        // dele sobre outro assunto não bate assim.
        return matched >= 3 &&
            matched.toFloat() / heardWords.size >= 0.75f
    }
}
