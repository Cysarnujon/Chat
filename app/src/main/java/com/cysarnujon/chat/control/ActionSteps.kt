package com.cysarnujon.chat.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Passos do que ela está fazendo (v3.14), com origem.
 *
 * Relato dele: as partes "executou uma ação" embaixo da
 * mensagem dela não apareciam na tela "O que ela está
 * fazendo", e não dava para saber COMO ela viu a informação
 * (ex.: ele pede para ler uma nota do Obsidian, ela lê e
 * responde, mas nada aparece na tela do que ela está
 * fazendo).
 *
 * Agora toda ação executada vira um passo estruturado, em
 * tempo real: o que ela está fazendo, de onde veio a
 * informação (origem) e o trecho/evidência para ele tocar e
 * conferir. Lado certo, confirmado por ele: acesso pelo
 * telefone (Obsidian, celular, internet pelo aparelho) fica
 * na parte Celular; só o que ela faz no notebook fica na
 * parte Notebook.
 *
 * Os últimos passos ficam guardados no aparelho (sem senha/
 * chave/código — padrões removidos) para a tela mostrar
 * também ações de antes de abrir a tela ou do texto.
 */
object ActionSteps {

    enum class Side { CELULAR, NOTEBOOK }

    enum class Status { FAZENDO, FEITO, NAO_CONSEGUI, CONFIRMACAO }

    data class Step(
        val id: Long,
        val side: Side,
        val title: String,
        val origin: String,
        val detail: String,
        val status: Status,
        val atMs: Long
    )

    private const val PREFS = "action_steps"
    private const val KEY = "steps_json"
    private const val MAX = 240

    private val lock = Any()
    private var nextId = 1L
    private val steps = mutableListOf<Step>()
    private var loaded = false

    /** Avisa a tela a cada passo novo/atualizado. */
    @Volatile
    var onStep: ((Step) -> Unit)? = null

    /** Limpa segredo de um detalhe antes de guardar/mostrar. */
    fun sanitizeDetail(text: String): String = sanitize(text)

    private fun sanitize(text: String): String = text
        .replace(
            Regex(
                "(?i)(senha|password|token|api[_ -]?key|" +
                    "código|codigo|pin|cvv)\\s*[:=]?\\s*\\S+"
            ),
            "$1 •••"
        )
        .trim()

    private fun loadLocked(context: Context?) {
        if (loaded || context == null) return
        loaded = true
        try {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY, "") ?: ""
            if (raw.isBlank()) return
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val o = array.getJSONObject(i)
                steps.add(
                    Step(
                        id = o.optLong("id"),
                        side = if (o.optString("side") == "NOTEBOOK") {
                            Side.NOTEBOOK
                        } else {
                            Side.CELULAR
                        },
                        title = o.optString("title"),
                        origin = o.optString("origin"),
                        detail = o.optString("detail"),
                        status = try {
                            Status.valueOf(o.optString("status"))
                        } catch (_: Exception) {
                            Status.FEITO
                        },
                        atMs = o.optLong("at")
                    )
                )
            }
            while (steps.size > MAX) steps.removeAt(0)
            nextId = (steps.maxOfOrNull { it.id } ?: 0L) + 1L
        } catch (_: Exception) {
            steps.clear()
        }
    }

    private fun saveLocked(context: Context?) {
        if (context == null) return
        try {
            val array = JSONArray()
            for (step in steps) {
                array.put(
                    JSONObject()
                        .put("id", step.id)
                        .put("side", step.side.name)
                        .put("title", step.title)
                        .put("origin", step.origin)
                        .put("detail", step.detail)
                        .put("status", step.status.name)
                        .put("at", step.atMs)
                )
            }
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, array.toString()).apply()
        } catch (_: Exception) {
        }
    }

    /** Passos guardados, do mais antigo ao mais novo. */
    fun snapshot(context: Context?): List<Step> =
        synchronized(lock) {
            loadLocked(context)
            steps.toList()
        }

    /**
     * Começa um passo (status FAZENDO) e devolve o id para
     * fechar com [finish]. Passo igual ao anterior, ainda
     * recente (ex.: ver_tela em laço), reaproveita o mesmo
     * passo em vez de encher a lista.
     */
    fun start(
        context: Context?,
        side: Side,
        title: String,
        origin: String = ""
    ): Long {
        val cleanTitle = sanitize(title).take(160)
        val now = System.currentTimeMillis()
        val step: Step
        synchronized(lock) {
            loadLocked(context)
            val last = steps.lastOrNull()
            if (last != null && last.side == side &&
                last.title == cleanTitle &&
                last.status == Status.FAZENDO &&
                now - last.atMs < 15_000L
            ) {
                step = last.copy(
                    status = Status.FAZENDO, atMs = now,
                    origin = sanitize(origin).take(200)
                        .ifBlank { last.origin }
                )
                steps[steps.lastIndex] = step
            } else {
                step = Step(
                    id = nextId++,
                    side = side,
                    title = cleanTitle,
                    origin = sanitize(origin).take(200),
                    detail = "",
                    status = Status.FAZENDO,
                    atMs = now
                )
                steps.add(step)
                while (steps.size > MAX) steps.removeAt(0)
            }
            saveLocked(context)
        }
        try {
            onStep?.invoke(step)
        } catch (_: Exception) {
        }
        return step.id
    }

    /** Fecha um passo com resultado, origem e evidência. */
    fun finish(
        context: Context?,
        id: Long,
        status: Status,
        origin: String = "",
        detail: String = "",
        title: String = ""
    ) {
        var step: Step? = null
        synchronized(lock) {
            loadLocked(context)
            val index = steps.indexOfFirst { it.id == id }
            if (index >= 0) {
                val old = steps[index]
                step = old.copy(
                    title = sanitize(title).take(160)
                        .ifBlank { old.title },
                    origin = sanitize(origin).take(200)
                        .ifBlank { old.origin }
                        .ifBlank {
                            "Sem registro de origem " +
                                "desta ação."
                        },
                    detail = sanitize(detail).take(1500),
                    status = status,
                    atMs = System.currentTimeMillis()
                )
                steps[index] = step!!
                saveLocked(context)
            }
        }
        step?.let {
            try {
                onStep?.invoke(it)
            } catch (_: Exception) {
            }
        }
    }

    /** Passo já concluído de uma vez (pesquisa, avisos). */
    fun record(
        context: Context?,
        side: Side,
        title: String,
        origin: String,
        detail: String = "",
        status: Status = Status.FEITO
    ) {
        val id = start(context, side, title, origin)
        finish(context, id, status, origin, detail)
    }
}
