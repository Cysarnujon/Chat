package com.cysarnujon.chat.control

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Progresso da tarefa em andamento (v3.23.38): guarda no aparelho o
 * último pedido, o histórico do loop nativo (chamadas e resultados de
 * ferramenta), a branch e o PR em andamento. Se o aplicativo fechar ou
 * a internet cair, ao reabrir ele oferece continuar de onde parou.
 * Nada de token/chave aqui.
 */
object TaskResume {
    private const val PREFS = "tarefa_em_andamento"
    private const val KEY = "snapshot"
    private const val MAX_AGE_MS = 7L * 24 * 60 * 60 * 1000

    data class Snapshot(
        val convId: String = "",
        val userRequest: String = "",
        val providerId: String = "",
        val model: String = "",
        val wireTail: String = "[]",
        val steps: Int = 0,
        val fixPending: Boolean = false,
        val branch: String = "",
        val prNumber: Int = 0,
        val status: String = "rodando",
        val note: String = "",
        val updatedAt: Long = System.currentTimeMillis()
    ) {
        fun wireTailList(): List<JSONObject> {
            val out = mutableListOf<JSONObject>()
            try {
                val arr = JSONArray(wireTail)
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let { out.add(it) }
                }
            } catch (_: Exception) {
            }
            return out
        }

        fun resumable(now: Long = System.currentTimeMillis()): Boolean =
            status != "concluida" && (now - updatedAt) in 0..MAX_AGE_MS &&
                (userRequest.isNotBlank() || wireTailList().isNotEmpty())
    }

    fun save(context: Context, snapshot: Snapshot) {
        try {
            val obj = JSONObject()
                .put("convId", snapshot.convId)
                .put("userRequest", snapshot.userRequest)
                .put("providerId", snapshot.providerId)
                .put("model", snapshot.model)
                .put("wireTail", snapshot.wireTail)
                .put("steps", snapshot.steps)
                .put("fixPending", snapshot.fixPending)
                .put("branch", snapshot.branch)
                .put("prNumber", snapshot.prNumber)
                .put("status", snapshot.status)
                .put("note", snapshot.note.take(600))
                .put("updatedAt", snapshot.updatedAt)
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().putString(KEY, obj.toString()).apply()
        } catch (_: Exception) {
        }
    }

    fun load(context: Context): Snapshot? {
        try {
            val raw = context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .getString(KEY, null) ?: return null
            val o = JSONObject(raw)
            return Snapshot(
                convId = o.optString("convId"),
                userRequest = o.optString("userRequest"),
                providerId = o.optString("providerId"),
                model = o.optString("model"),
                wireTail = o.optString("wireTail", "[]"),
                steps = o.optInt("steps", 0),
                fixPending = o.optBoolean("fixPending", false),
                branch = o.optString("branch"),
                prNumber = o.optInt("prNumber", 0),
                status = o.optString("status", "rodando"),
                note = o.optString("note"),
                updatedAt = o.optLong("updatedAt", 0L)
            )
        } catch (_: Exception) {
            return null
        }
    }

    fun clear(context: Context) {
        try {
            context.applicationContext
                .getSharedPreferences(PREFS, Context.MODE_PRIVATE)
                .edit().remove(KEY).apply()
        } catch (_: Exception) {
        }
    }

    /**
     * Histórico limpo para continuar: tira chamadas de ferramenta
     * penduradas no fim (assistant tool_calls sem todos os resultados),
     * que o provedor recusaria na rodada seguinte.
     */
    fun sanitizedWireTail(list: List<JSONObject>): List<JSONObject> {
        val out = list.toMutableList()
        while (out.isNotEmpty()) {
            val last = out.last()
            if (last.optString("role") == "tool") {
                var i = out.size - 1
                while (i >= 0 && out[i].optString("role") == "tool") i--
                if (i < 0) {
                    out.clear()
                    break
                }
                val assistant = out[i]
                val calls = assistant.optJSONArray("tool_calls")
                if (assistant.optString("role") != "assistant" || calls == null) {
                    while (out.size > i) out.removeAt(out.size - 1)
                    continue
                }
                val resultCount = out.size - 1 - i
                if (resultCount >= calls.length()) break
                while (out.size > i) out.removeAt(out.size - 1)
                continue
            }
            if (last.optString("role") == "assistant" &&
                last.optJSONArray("tool_calls") != null
            ) {
                out.removeAt(out.size - 1)
                continue
            }
            break
        }
        return out
    }

    /**
     * Versão compacta para guardar: corta resultados de ferramenta
     * muito grandes e fica só com o final do histórico que cabe no
     * espaço, sempre começando num ponto inteiro (nunca no meio de
     * resultados de ferramenta).
     */
    fun trimForStorage(
        list: List<JSONObject>,
        maxChars: Int = 250_000
    ): List<JSONObject> {
        val copy = list.map { obj ->
            val content = obj.optString("content")
            if (obj.optString("role") == "tool" &&
                content.length > 20_000
            ) {
                try {
                    JSONObject(obj.toString()).put(
                        "content",
                        content.take(20_000) +
                            "\n…(resultado cortado ao guardar)"
                    )
                } catch (_: Exception) {
                    obj
                }
            } else {
                obj
            }
        }
        var total = 0
        var start = copy.size
        for (i in copy.indices.reversed()) {
            val len = copy[i].toString().length
            if (start < copy.size && total + len > maxChars) break
            total += len
            start = i
        }
        while (start < copy.size &&
            copy[start].optString("role") == "tool"
        ) {
            start++
        }
        return if (start >= copy.size) emptyList()
        else copy.subList(start, copy.size)
    }
}
