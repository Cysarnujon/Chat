package com.cysarnujon.chat

import android.content.Context
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lightbulb
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.control.AgentTeam
import com.cysarnujon.chat.ui.AgentAvatarView
import com.cysarnujon.chat.data.Skill
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import org.json.JSONArray
import org.json.JSONObject

/**
 * Cérebro (v1.9): Memória, Instruções, Habilidades, Tom, Personalidade,
 * Sobre você, Regras, Formato, Idioma e Aprendizados — tudo que a IA
 * sabe e como ela age, num lugar só. Sem aba "Comportamento" (usuário
 * cancelou). Tudo que estiver preenchido/ativo entra na instrução de
 * sistema.
 */
val BRAIN_TABS = listOf(
    "Memória", "Instruções", "Habilidades", "Tom", "Personalidade",
    "Sobre você", "Regras", "Formato", "Idioma", "Aprendizados",
    "Agentes", "Iniciativa", "Prompts prontos"
)

/**
 * Diário de aprendizado (Lista 2, item 1): o que a assistente aprende
 * nas conversas/chamadas — correções, preferências, erros a não repetir,
 * combinados e fatos — guardado localmente num SharedPreferences
 * próprio ("learning_diary"), sem nenhuma chave/segredo.
 *
 * Uso pelo coordenador (MainActivity/chamada):
 * - antes da conversa/chamada, incluir [promptText] na instrução de
 *   sistema (vem vazio se não houver nada, então pode concatenar direto);
 * - quando aprender algo, chamar [add] (ex.: kind "correção" quando o
 *   usuário corrigir, "erro" quando ela errar) e avisar brevemente;
 * - no fim da chamada, chamar [cleanup] para deduplicar/aplicar o teto.
 *
 * A aba "Aprendizados" do Cérebro usa esta mesma API para o usuário ver,
 * adicionar, editar e apagar aprendizados.
 */
object LearningDiary {

    /**
     * Um aprendizado guardado. [kind] é texto livre; ver [KINDS].
     * [retiredAt] é quando ele foi aposentado (0 = ativo): aposentado
     * sai de [list] e de [promptText], mas continua guardado e pode
     * voltar com [restore] — memória que aposenta fato velho em vez
     * de apagar, para dar para desfazer.
     */
    data class Entry(
        val id: String,
        val dateMillis: Long,
        val text: String,
        val kind: String,
        val retiredAt: Long = 0L
    )

    /** Tipos sugeridos (strings livres também são aceitas). */
    val KINDS = listOf("correção", "preferência", "erro", "combinado", "fato")

    /** Teto de entradas; ao passar, as mais antigas saem. */
    const val MAX_ENTRIES = 80

    /** Teto de caracteres por aprendizado (o excedente é cortado). */
    const val MAX_TEXT_CHARS = 240

    private const val PREFS_NAME = "learning_diary"
    private const val KEY_ENTRIES = "entries_json_v1"
    private const val MAX_PROMPT_CHARS = 4000
    private const val MAX_KIND_CHARS = 24

    /** Aprendizados ativos, mais recentes primeiro (sem aposentados). */
    @Synchronized
    fun list(context: Context): List<Entry> =
        prune(load(context)).filter { it.retiredAt <= 0L }

    /** Aprendizados aposentados, aposentados mais recentemente primeiro. */
    @Synchronized
    fun retiredList(context: Context): List<Entry> =
        prune(load(context)).filter { it.retiredAt > 0L }
            .sortedByDescending { it.retiredAt }

    /**
     * Aposenta um aprendizado: ele sai de [list]/[promptText], mas
     * continua guardado (dá para desfazer com [restore]).
     * false se o id não existir ou já estiver aposentado.
     */
    @Synchronized
    fun retire(context: Context, id: String): Boolean {
        val entries = load(context).toMutableList()
        val index = entries.indexOfFirst { it.id == id }
        if (index < 0 || entries[index].retiredAt > 0L) return false
        entries[index] = entries[index]
            .copy(retiredAt = System.currentTimeMillis())
        save(context, prune(entries))
        return true
    }

    /**
     * Traz de volta um aprendizado aposentado (desfazer).
     * false se o id não existir ou ele já estiver ativo.
     */
    @Synchronized
    fun restore(context: Context, id: String): Boolean {
        val entries = load(context).toMutableList()
        val index = entries.indexOfFirst { it.id == id }
        if (index < 0 || entries[index].retiredAt <= 0L) return false
        entries[index] = entries[index].copy(retiredAt = 0L)
        save(context, prune(entries))
        return true
    }

    /**
     * Guarda um aprendizado novo.
     *
     * Limpa espaços/quebras de linha, corta em [MAX_TEXT_CHARS] e
     * normaliza [kind] (minúsculas; vazio vira "fato"). Retorna null —
     * sem guardar nada — se o texto ficar vazio ou parecer senha,
     * código/PIN, token ou chave (segredo nunca entra no diário).
     *
     * Se já existir um aprendizado com o mesmo texto normalizado (sem
     * diferença de maiúsculas/pontuação), não duplica: atualiza a data
     * para agora e o [kind] da entrada existente e retorna essa entrada
     * (reativando, se ela estava aposentada).
     * Ao passar de [MAX_ENTRIES], as mais antigas são removidas.
     *
     * Correção que substitui fato velho: se o [kind] for "correção",
     * entradas antigas ativas de kind "fato"/"preferência" que
     * compartilhem 3 ou mais palavras significativas (mais de 4
     * letras) com o texto novo são aposentadas (ver [retireSuperseded]).
     * É conservador de propósito e dá para desfazer na aba
     * "Aprendizados" com Restaurar.
     */
    @Synchronized
    fun add(context: Context, text: String, kind: String = "fato"): Entry? {
        val cleaned = cleanText(text) ?: return null
        val cleanKind = cleanKind(kind)
        val now = System.currentTimeMillis()
        val entries = load(context).toMutableList()
        val key = normalizedKey(cleaned)
        val existingIndex = entries.indexOfFirst { normalizedKey(it.text) == key }
        val result: Entry
        if (existingIndex >= 0) {
            // Mesmo texto de novo: reativa se estava aposentado.
            result = entries[existingIndex].copy(
                dateMillis = now, text = cleaned, kind = cleanKind,
                retiredAt = 0L
            )
            entries[existingIndex] = result
        } else {
            result = Entry(
                id = UUID.randomUUID().toString(),
                dateMillis = now,
                text = cleaned,
                kind = cleanKind
            )
            entries.add(result)
        }
        retireSuperseded(entries, result, now)
        save(context, prune(entries))
        return result
    }

    /**
     * Troca o texto de um aprendizado, com as mesmas validações de [add]
     * (a data original é mantida). Retorna false se o id não existir, se
     * o texto for inválido/segredo ou se ele duplicar outro aprendizado.
     */
    @Synchronized
    fun update(context: Context, id: String, text: String): Boolean =
        updateInternal(context, id, text, null)

    /** Igual a [update], trocando também o [kind]. */
    @Synchronized
    fun update(context: Context, id: String, text: String, kind: String): Boolean =
        updateInternal(context, id, text, kind)

    /** Apaga um aprendizado. Retorna false se o id não existir. */
    @Synchronized
    fun delete(context: Context, id: String): Boolean {
        val entries = load(context).toMutableList()
        val removed = entries.removeAll { it.id == id }
        if (removed) save(context, prune(entries))
        return removed
    }

    /**
     * Texto pronto para a instrução de sistema: cabeçalho curto pedindo
     * para conferir os aprendizados antes de agir e só perguntar em
     * dúvida real, seguido da lista datada (dd/MM), mais recentes
     * primeiro, com no máximo ~[MAX_PROMPT_CHARS] caracteres no total.
     * Retorna "" se não houver nenhum aprendizado.
     */
    @Synchronized
    fun promptText(context: Context): String {
        val entries = list(context)
        if (entries.isEmpty()) return ""
        val header = "Aprendizados de conversas anteriores (diário de " +
            "aprendizado): confira estes itens antes de agir e aplique o " +
            "que for relevante. Só pergunte em caso de dúvida real e não " +
            "mencione esta lista sem necessidade."
        val sb = StringBuilder(header)
        for (entry in entries) {
            val line = "\n- [" + formatLearningDate(entry.dateMillis, "dd/MM") +
                " · " + entry.kind + "] " + entry.text
            if (sb.length + line.length > MAX_PROMPT_CHARS) break
            sb.append(line)
        }
        return if (sb.length > header.length) sb.toString() else ""
    }

    /**
     * Limpeza para o fim da chamada: remove vazios, textos que pareçam
     * segredo e duplicados (fica o mais recente) e aplica o teto de
     * [MAX_ENTRIES]. Retorna quantas entradas foram removidas.
     */
    @Synchronized
    fun cleanup(context: Context): Int {
        val raw = load(context)
        val cleaned = prune(raw)
        save(context, cleaned)
        return (raw.size - cleaned.size).coerceAtLeast(0)
    }

    // ---------- armazenamento ----------

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private fun load(context: Context): List<Entry> {
        val raw = prefs(context).getString(KEY_ENTRIES, null) ?: return emptyList()
        val result = mutableListOf<Entry>()
        try {
            val array = JSONArray(raw)
            for (i in 0 until array.length()) {
                val obj = array.optJSONObject(i) ?: continue
                val id = obj.optString("id").trim()
                val text = obj.optString("text")
                if (id.isBlank() || text.isBlank()) continue
                result.add(
                    Entry(
                        id = id,
                        dateMillis = obj.optLong("dateMillis", 0L),
                        text = text,
                        kind = obj.optString("kind"),
                        // JSON antigo não tem o campo: 0 = ativo.
                        retiredAt = obj.optLong("retiredAt", 0L)
                    )
                )
            }
        } catch (e: Exception) {
            return emptyList()
        }
        return result
    }

    private fun save(context: Context, entries: List<Entry>) {
        val array = JSONArray()
        for (entry in entries) {
            array.put(
                JSONObject()
                    .put("id", entry.id)
                    .put("dateMillis", entry.dateMillis)
                    .put("text", entry.text)
                    .put("kind", entry.kind)
                    .put("retiredAt", entry.retiredAt)
            )
        }
        prefs(context).edit().putString(KEY_ENTRIES, array.toString()).apply()
    }

    // ---------- validação/normalização ----------

    /**
     * Limpa, valida e ordena (mais recentes primeiro), aplicando o
     * teto. Ativos e aposentados têm teto próprio de [MAX_ENTRIES]
     * cada: aposentado não expulsa ativo do diário nem some na
     * limpeza — ele fica guardado para poder ser restaurado.
     */
    private fun prune(entries: List<Entry>): List<Entry> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<Entry>()
        var active = 0
        var retired = 0
        for (entry in entries.sortedByDescending { it.dateMillis }) {
            if (entry.id.isBlank()) continue
            val cleaned = cleanText(entry.text) ?: continue
            if (!seen.add(normalizedKey(cleaned))) continue
            if (entry.retiredAt > 0L) {
                if (retired >= MAX_ENTRIES) continue
                retired++
            } else {
                if (active >= MAX_ENTRIES) continue
                active++
            }
            result.add(entry.copy(text = cleaned, kind = cleanKind(entry.kind)))
        }
        return result
    }

    /** Palavras significativas: mais de 4 letras, sem pontuação. */
    private fun significantWords(text: String): Set<String> =
        normalizedKey(text).split(" ")
            .filter { it.length > 4 }
            .toSet()

    /**
     * Aposentadoria automática conservadora: só quando entra uma
     * "correção" nova, e só aposenta entrada antiga ATIVA de kind
     * "fato" ou "preferência" que compartilhe 3 ou mais palavras
     * significativas com a correção — ou seja, fato velho sobre o
     * mesmo assunto que a correção provavelmente substitui. Nunca
     * aposenta correção/erro/combinado, nunca apaga de verdade:
     * [restore] desfaz. Aposentar na mão continua sendo [retire].
     */
    private fun retireSuperseded(
        entries: MutableList<Entry>,
        fresh: Entry,
        now: Long
    ) {
        if (fresh.kind != "correção") return
        val freshWords = significantWords(fresh.text)
        if (freshWords.size < 3) return
        for (i in entries.indices) {
            val old = entries[i]
            if (old.id == fresh.id || old.retiredAt > 0L) continue
            if (old.kind != "fato" && old.kind != "preferência") continue
            val shared = significantWords(old.text)
                .count { it in freshWords }
            if (shared >= 3) {
                entries[i] = old.copy(retiredAt = now)
            }
        }
    }

    private fun updateInternal(
        context: Context,
        id: String,
        text: String,
        kind: String?
    ): Boolean {
        val cleaned = cleanText(text) ?: return false
        val entries = load(context).toMutableList()
        val index = entries.indexOfFirst { it.id == id }
        if (index < 0) return false
        val key = normalizedKey(cleaned)
        if (entries.any { it.id != id && normalizedKey(it.text) == key }) return false
        entries[index] = entries[index].copy(
            text = cleaned,
            kind = if (kind == null) entries[index].kind else cleanKind(kind)
        )
        save(context, prune(entries))
        return true
    }

    /** Texto limpo e cortado, ou null se vazio ou parecido com segredo. */
    private fun cleanText(raw: String): String? {
        val collapsed = raw.replace(Regex("\\s+"), " ").trim()
        if (collapsed.isEmpty() || looksLikeSecret(collapsed)) return null
        val cut = collapsed.take(MAX_TEXT_CHARS).trim()
        return if (cut.isEmpty()) null else cut
    }

    private fun cleanKind(raw: String): String {
        val cleaned = raw.replace(Regex("\\s+"), " ").trim()
            .lowercase(Locale.ROOT).take(MAX_KIND_CHARS).trim()
        return if (cleaned.isEmpty()) "fato" else cleaned
    }

    /** Chave de deduplicação: minúsculas, sem pontuação, espaços únicos. */
    private fun normalizedKey(text: String): String = text
        .lowercase(Locale.ROOT)
        .replace(Regex("[^\\p{L}\\p{N}\\s]"), " ")
        .replace(Regex("\\s+"), " ")
        .trim()

    /**
     * Heurística para nunca guardar segredo: "senha é ...", "código:
     * 1234", "pin 1234", token/chave de API, "Bearer ...", bloco de
     * chave privada, número de cartão, PIN/código solto só de dígitos e
     * token longo misturando letras e números. É uma rede de segurança,
     * não uma garantia — quem chama também não deve mandar segredo.
     */
    internal fun looksLikeSecret(text: String): Boolean {
        val lower = text.lowercase(Locale.ROOT)
        if (lower.contains("-----begin") || lower.contains("bearer ")) return true
        val keywordValue = Regex(
            """\b(senha|password|passwd|pin|código|codigo|otp|token|segredo|""" +
                """secret|api[ _-]?key|chave( de api| de acesso)?)\b\s*(é|eh|:|=)\s*\S+"""
        )
        if (keywordValue.containsMatchIn(lower)) return true
        val keywordNumber = Regex(
            """\b(senha|password|pin|código|codigo|otp|token)\b\D{0,12}\d{3,}"""
        )
        if (keywordNumber.containsMatchIn(lower)) return true
        val knownKey = Regex(
            """\b(sk-[A-Za-z0-9_-]{8,}|ghp_[A-Za-z0-9]{8,}|""" +
                """github_pat_[A-Za-z0-9_]{8,}|AKIA[A-Z0-9]{12,})\b"""
        )
        if (knownKey.containsMatchIn(text)) return true
        if (Regex("""\b\d{4}[\s-]\d{4}[\s-]\d{4}[\s-]\d{4}\b""")
                .containsMatchIn(text)
        ) return true
        val longToken = Regex("""\b[A-Za-z0-9_-]{24,}\b""").findAll(text).any {
            it.value.any { c -> c.isDigit() } && it.value.any { c -> c.isLetter() }
        }
        if (longToken) return true
        if (text.matches(Regex("""\d{4,8}"""))) return true
        return false
    }
}

/** Data curta do diário (ex.: "dd/MM" no prompt, "dd/MM/yyyy" na aba). */
private fun formatLearningDate(millis: Long, pattern: String): String =
    if (millis <= 0L) "sem data"
    else SimpleDateFormat(pattern, Locale.forLanguageTag("pt-BR"))
        .format(Date(millis))

private val TOM_OPTIONS = listOf(
    "Formal" to "Formal e educado",
    "Descontraído" to "Descontraído e leve, como uma conversa entre amigos",
    "Direto" to "Direto ao ponto, sem enrolação",
    "Engraçado" to "Engraçado, com humor leve quando couber",
    "Carinhoso" to "Carinhoso e acolhedor",
    "Sério" to "Sério e profissional"
)

private val PERSONALIDADE_OPTIONS = listOf(
    "Amigável" to "Amigável e prestativo",
    "Professor paciente" to "Um professor paciente que explica com calma e exemplos",
    "Parceiro de ideias" to "Um parceiro de ideias que sugere caminhos e pergunta de volta",
    "Especialista direto" to "Um especialista direto e confiante no assunto",
    "Criativo" to "Criativo, que propõe ideias diferentes do óbvio",
    "Calmo" to "Calmo e tranquilo, sem pressa"
)

private val FORMATO_OPTIONS = listOf(
    "Respostas curtas" to "Respostas curtas e objetivas",
    "Respostas detalhadas" to "Respostas detalhadas, explicando o porquê das coisas",
    "Em tópicos" to "Organize as respostas em tópicos/listas quando ajudar",
    "Passo a passo" to "Explique passo a passo, numerando as etapas",
    "Com emojis" to "Use emojis com moderação para deixar a conversa leve",
    "Sem emojis" to "Não use emojis"
)

private val IDIOMA_OPTIONS = listOf(
    "Português brasileiro" to "Responda sempre em português brasileiro",
    "Mesmo idioma da pergunta" to "Responda no mesmo idioma em que o usuário escrever",
    "Inglês" to "Responda sempre em inglês",
    "Espanhol" to "Responda sempre em espanhol"
)

/** Monta o texto do Cérebro que vai na instrução de sistema. */
fun composeBrainText(
    instrucoes: String,
    tom: String,
    personalidade: String,
    sobreVoce: String,
    regras: String,
    formato: String,
    idioma: String,
    activeSkills: List<Skill>
): String {
    val parts = mutableListOf<String>()
    if (instrucoes.isNotBlank()) {
        parts.add("Instruções gerais do usuário (siga sempre):\n" + instrucoes.trim())
    }
    if (personalidade.isNotBlank()) {
        parts.add("Personalidade que o usuário escolheu para você: " + personalidade.trim())
    }
    if (tom.isNotBlank()) {
        parts.add("Tom das respostas: " + tom.trim())
    }
    if (sobreVoce.isNotBlank()) {
        parts.add("Sobre o usuário:\n" + sobreVoce.trim())
    }
    if (regras.isNotBlank()) {
        parts.add("Regras que o usuário definiu (nunca desobedeça):\n" + regras.trim())
    }
    if (formato.isNotBlank()) {
        parts.add("Formato das respostas: " + formato.trim())
    }
    if (idioma.isNotBlank()) {
        parts.add("Idioma: " + idioma.trim())
    }
    if (activeSkills.isNotEmpty()) {
        val sb = StringBuilder(
            "Habilidades ativas (o usuário ensinou você a fazer estas coisas; " +
                "siga o passo a passo de cada uma quando o pedido tiver a ver com ela):"
        )
        for (skill in activeSkills) {
            sb.append("\n\n### Habilidade: ").append(skill.name).append("\n")
                .append(skill.content.trim().take(4000))
        }
        parts.add(sb.toString())
    }
    return parts.joinToString("\n\n")
}

@Composable
fun BrainSection(
    memoryText: String,
    onMemoryChange: (String) -> Unit,
    instrucoes: String,
    onInstrucoesChange: (String) -> Unit,
    tom: String,
    onTomChange: (String) -> Unit,
    personalidade: String,
    onPersonalidadeChange: (String) -> Unit,
    sobreVoce: String,
    onSobreVoceChange: (String) -> Unit,
    regras: String,
    onRegrasChange: (String) -> Unit,
    formato: String,
    onFormatoChange: (String) -> Unit,
    idioma: String,
    onIdiomaChange: (String) -> Unit,
    skills: List<Skill>,
    activeSkillIds: Set<String>,
    onToggleSkill: (String, Boolean) -> Unit,
    onCreateSkill: (String, String) -> Unit,
    onDeleteSkill: (Skill) -> Unit,
    folderLinked: Boolean,
    onRefreshSkills: () -> Unit,
    onAgentsChanged: () -> Unit = {},
    iniciativaSection: @Composable () -> Unit = {},
    promptsSection: @Composable () -> Unit = {},
    initialTab: String = "Memória"
) {
    var tab by remember(initialTab) { mutableStateOf(initialTab) }
    LaunchedEffect(Unit) { onRefreshSkills() }

    Column(Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            BRAIN_TABS.forEach { name ->
                val selected = tab == name
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .background(
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant
                        )
                        .border(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outline,
                            RoundedCornerShape(999.dp)
                        )
                        .clickable { tab = name }
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                ) {
                    Text(
                        name,
                        color = if (selected) MaterialTheme.colorScheme.onPrimary
                        else MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontWeight = FontWeight.SemiBold, fontSize = 14.sp
                        ),
                        maxLines = 1
                    )
                    if (name == "Habilidades" && activeSkillIds.isNotEmpty()) {
                        Spacer(Modifier.width(6.dp))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(19.dp)
                                .clip(CircleShape)
                                .background(
                                    if (selected) MaterialTheme.colorScheme.onPrimary
                                    else MaterialTheme.colorScheme.primary
                                )
                        ) {
                            Text(
                                "${activeSkillIds.size}",
                                color = if (selected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onPrimary,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Bold, fontSize = 11.sp
                                )
                            )
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(16.dp))

        when (tab) {
            "Memória" -> BrainTextTab(
                description = "O que a IA deve sempre lembrar de você (nome, " +
                    "preferências, combinados...). Vai junto de toda conversa, " +
                    "em qualquer provedor. Salva sozinho enquanto você escreve.",
                placeholder = "Ex.: Meu nome é... Eu gosto de respostas curtas...",
                value = memoryText,
                onValueChange = onMemoryChange
            )
            "Instruções" -> BrainTextTab(
                description = "Instrução geral que a IA segue sempre, em toda " +
                    "conversa. Salva sozinho enquanto você escreve.",
                placeholder = "Ex.: Sempre que eu pedir um resumo, faça em tópicos curtos...",
                value = instrucoes,
                onValueChange = onInstrucoesChange
            )
            "Habilidades" -> SkillsTab(
                skills = skills,
                activeSkillIds = activeSkillIds,
                onToggleSkill = onToggleSkill,
                onCreateSkill = onCreateSkill,
                onDeleteSkill = onDeleteSkill,
                folderLinked = folderLinked,
                onRefreshSkills = onRefreshSkills
            )
            "Tom" -> BrainOptionsTab(
                description = "O jeito de falar da IA. Toque numa opção ou escreva o seu.",
                options = TOM_OPTIONS,
                value = tom,
                onValueChange = onTomChange,
                customPlaceholder = "Ou escreva outro tom..."
            )
            "Personalidade" -> BrainOptionsTab(
                description = "Quem a IA é: nome, jeito, personagem. Toque numa " +
                    "opção ou descreva a sua.",
                options = PERSONALIDADE_OPTIONS,
                value = personalidade,
                onValueChange = onPersonalidadeChange,
                customPlaceholder = "Ex.: Você se chama Luna e é uma astrônoma animada..."
            )
            "Sobre você" -> BrainTextTab(
                description = "Quem você é: nome, o que faz, seus gostos. A IA " +
                    "usa isso para te conhecer e responder do seu jeito.",
                placeholder = "Ex.: Tenho 30 anos, trabalho com... Gosto de...",
                value = sobreVoce,
                onValueChange = onSobreVoceChange
            )
            "Regras" -> BrainTextTab(
                description = "O que a IA nunca deve fazer. Ela segue essas " +
                    "regras em toda conversa.",
                placeholder = "Ex.: Nunca responda em inglês. Nunca invente preços...",
                value = regras,
                onValueChange = onRegrasChange
            )
            "Formato" -> BrainOptionsTab(
                description = "Como as respostas são organizadas. Toque numa " +
                    "opção ou escreva o seu formato.",
                options = FORMATO_OPTIONS,
                value = formato,
                onValueChange = onFormatoChange,
                customPlaceholder = "Ou escreva outro formato..."
            )
            "Aprendizados" -> AprendizadosTab()
            "Agentes" -> AgentesTab(onAgentsChanged)
            // v3.23.21: Iniciativa e Prompts prontos entraram nesta
            // mesma barra do Cérebro (pedido do usuário), saindo da
            // tela principal de Configurações.
            "Iniciativa" -> iniciativaSection()
            "Prompts prontos" -> promptsSection()
            else -> BrainOptionsTab(
                description = "Idioma das respostas. Toque numa opção ou escreva outro.",
                options = IDIOMA_OPTIONS,
                value = idioma,
                onValueChange = onIdiomaChange,
                customPlaceholder = "Ex.: Responda em francês..."
            )
        }
    }
}

@Composable
private fun BrainTextTab(
    description: String,
    placeholder: String,
    value: String,
    onValueChange: (String) -> Unit
) {
    Text(
        description,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(placeholder) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 150.dp),
        shape = RoundedCornerShape(14.dp)
    )
    if (value.isNotBlank()) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = { onValueChange("") },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) { Text("Apagar") }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BrainOptionsTab(
    description: String,
    options: List<Pair<String, String>>,
    value: String,
    onValueChange: (String) -> Unit,
    customPlaceholder: String
) {
    Text(
        description,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(14.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // "Nenhum" limpa a escolha.
        BrainChip(label = "Nenhum", selected = value.isBlank()) { onValueChange("") }
        options.forEach { (label, optionValue) ->
            BrainChip(label = label, selected = value == optionValue) {
                onValueChange(optionValue)
            }
        }
    }
    Spacer(Modifier.height(16.dp))
    val isCustom = value.isNotBlank() && options.none { it.second == value }
    OutlinedTextField(
        value = if (isCustom) value else "",
        onValueChange = { onValueChange(it) },
        placeholder = { Text(customPlaceholder) },
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = RoundedCornerShape(14.dp)
    )
    if (value.isNotBlank() && !isCustom) {
        Spacer(Modifier.height(10.dp))
        Text(
            "Escolhido: $value",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

@Composable
private fun BrainChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(999.dp))
            .background(
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.surfaceVariant
            )
            .border(
                if (selected) 1.5.dp else 1.dp,
                if (selected) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.outline,
                RoundedCornerShape(999.dp)
            )
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 9.dp)
    ) {
        if (selected) {
            Icon(
                Icons.Filled.Check,
                contentDescription = null,
                modifier = Modifier.size(16.dp),
                tint = MaterialTheme.colorScheme.onPrimary
            )
            Spacer(Modifier.width(5.dp))
        }
        Text(
            label,
            color = if (selected) MaterialTheme.colorScheme.onPrimary
            else MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium.copy(
                fontWeight = FontWeight.SemiBold, fontSize = 14.sp
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun SkillsTab(
    skills: List<Skill>,
    activeSkillIds: Set<String>,
    onToggleSkill: (String, Boolean) -> Unit,
    onCreateSkill: (String, String) -> Unit,
    onDeleteSkill: (Skill) -> Unit,
    folderLinked: Boolean,
    onRefreshSkills: () -> Unit
) {
    val context = LocalContext.current
    var showEditor by remember { mutableStateOf(false) }
    Text(
        "Habilidades ensinam a IA a fazer coisas novas, do seu jeito. " +
            "Ligue as que você quer ativas — pode ligar várias de uma vez." +
            if (folderLinked) {
                " Notas .md na subpasta \"Habilidades\" da sua pasta também " +
                    "viram habilidades aqui (o nome do arquivo é o nome e o " +
                    "conteúdo é o passo a passo)."
            } else {
                " Você também pode criar habilidades como notas .md numa " +
                    "subpasta \"Habilidades\" ao ligar uma pasta em " +
                    "Configurações → Salvar conversas numa pasta."
            },
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(12.dp))
    if (skills.isEmpty()) {
        Text(
            "Nenhuma habilidade ainda. Crie a primeira aqui embaixo.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
        Spacer(Modifier.height(12.dp))
    }
    skills.forEach { skill ->
        val active = skill.id in activeSkillIds
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            Icon(
                Icons.Filled.Lightbulb,
                contentDescription = null,
                modifier = Modifier.size(22.dp),
                tint = if (active) MaterialTheme.colorScheme.primary
                else MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    skill.name,
                    style = MaterialTheme.typography.bodyLarge.copy(
                        fontWeight = FontWeight.SemiBold
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    (if (skill.fromNote) "Nota da pasta · " else "Criada no app · ") +
                        skill.content.replace("\n", " "),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            if (!skill.fromNote) {
                IconButton(onClick = { onDeleteSkill(skill) }) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Apagar habilidade",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Switch(
                checked = active,
                onCheckedChange = { on -> onToggleSkill(skill.id, on) }
            )
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }
    Spacer(Modifier.height(14.dp))
    Button(
        onClick = { showEditor = true },
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Nova habilidade")
    }
    if (folderLinked) {
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = {
                onRefreshSkills()
                Toast.makeText(
                    context, "Relendo as notas da pasta Habilidades...",
                    Toast.LENGTH_SHORT
                ).show()
            },
            modifier = Modifier.fillMaxWidth().height(46.dp)
        ) {
            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text("Reler notas da pasta")
        }
    }
    if (showEditor) {
        var name by remember { mutableStateOf("") }
        var content by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showEditor = false },
            title = { Text("Nova habilidade") },
            text = {
                Column {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it },
                        label = { Text("Nome da habilidade") },
                        placeholder = { Text("Ex.: Resumir vídeo do YouTube") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = content,
                        onValueChange = { content = it },
                        label = { Text("Como fazer (passo a passo)") },
                        placeholder = {
                            Text(
                                "Ex.: Quando eu mandar um link de vídeo, resuma " +
                                    "em 5 tópicos e diga os pontos principais..."
                            )
                        },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp),
                        shape = RoundedCornerShape(13.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onCreateSkill(name.trim(), content.trim())
                        showEditor = false
                    },
                    enabled = name.isNotBlank() && content.isNotBlank()
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { showEditor = false }) { Text("Cancelar") }
            }
        )
    }
}

/**
 * Aba "Aprendizados": diário do que ela aprendeu nas conversas.
 * Autossuficiente (LocalContext + [LearningDiary]), sem parâmetros novos
 * em [BrainSection]. Dá para adicionar, editar e apagar cada item.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AprendizadosTab() {
    val context = LocalContext.current
    var entries by remember { mutableStateOf(LearningDiary.list(context)) }
    var retiredEntries by remember {
        mutableStateOf(LearningDiary.retiredList(context))
    }
    var newText by remember { mutableStateOf("") }
    var newKind by remember { mutableStateOf("fato") }
    var editing by remember { mutableStateOf<LearningDiary.Entry?>(null) }
    var editText by remember { mutableStateOf("") }
    var editKind by remember { mutableStateOf("fato") }

    fun refresh() {
        entries = LearningDiary.list(context)
        retiredEntries = LearningDiary.retiredList(context)
    }

    Text(
        "O que ela aprendeu nas conversas anteriores. Você pode " +
            "adicionar, corrigir ou apagar.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = newText,
        onValueChange = { newText = it },
        label = { Text("Novo aprendizado") },
        placeholder = { Text("Ex.: Prefere respostas curtas na chamada") },
        modifier = Modifier.fillMaxWidth().heightIn(min = 64.dp),
        shape = RoundedCornerShape(14.dp)
    )
    Spacer(Modifier.height(10.dp))
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        LearningDiary.KINDS.forEach { kind ->
            BrainChip(
                label = kind.replaceFirstChar { it.uppercaseChar() },
                selected = newKind == kind
            ) { newKind = kind }
        }
    }
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            val saved = LearningDiary.add(context, newText, newKind)
            if (saved == null) {
                Toast.makeText(
                    context,
                    "Não salvou: confira se não é senha ou código.",
                    Toast.LENGTH_SHORT
                ).show()
            } else {
                newText = ""
                refresh()
            }
        },
        enabled = newText.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Adicionar aprendizado")
    }
    Spacer(Modifier.height(16.dp))
    if (entries.isEmpty()) {
        Text(
            "Nenhum aprendizado ainda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
    entries.forEach { entry ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            Column(Modifier.weight(1f)) {
                Text(
                    entry.text,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    formatLearningDate(entry.dateMillis, "dd/MM/yyyy") +
                        " · " + entry.kind,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                TextButton(
                    onClick = {
                        if (LearningDiary.retire(context, entry.id)) {
                            refresh()
                        }
                    }
                ) { Text("Aposentar") }
            }
            IconButton(
                onClick = {
                    editing = entry
                    editText = entry.text
                    editKind = entry.kind
                }
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Editar aprendizado",
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = {
                    if (LearningDiary.delete(context, entry.id)) refresh()
                }
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Apagar aprendizado",
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }

    if (retiredEntries.isNotEmpty()) {
        Spacer(Modifier.height(20.dp))
        Text(
            "Aposentados (não entram mais nas conversas; " +
                "dá para restaurar)",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(6.dp))
        retiredEntries.forEach { entry ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth()
                    .padding(horizontal = 2.dp, vertical = 9.dp)
            ) {
                Column(Modifier.weight(1f)) {
                    Text(
                        entry.text,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                    Text(
                        formatLearningDate(
                            entry.dateMillis, "dd/MM/yyyy"
                        ) + " · " + entry.kind + " · aposentado em " +
                            formatLearningDate(
                                entry.retiredAt, "dd/MM/yyyy"
                            ),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme
                            .onSurfaceVariant
                    )
                }
                TextButton(
                    onClick = {
                        if (LearningDiary.restore(context, entry.id)) {
                            refresh()
                        }
                    }
                ) { Text("Restaurar") }
                IconButton(
                    onClick = {
                        if (LearningDiary.delete(context, entry.id)) {
                            refresh()
                        }
                    }
                ) {
                    Icon(
                        Icons.Filled.Delete,
                        contentDescription = "Apagar aposentado",
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            HorizontalDivider(
                color = MaterialTheme.colorScheme.outline
                    .copy(alpha = 0.35f)
            )
        }
    }

    val current = editing
    if (current != null) {
        AlertDialog(
            onDismissRequest = { editing = null },
            title = { Text("Editar aprendizado") },
            text = {
                Column {
                    OutlinedTextField(
                        value = editText,
                        onValueChange = { editText = it },
                        label = { Text("Aprendizado") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
                        shape = RoundedCornerShape(13.dp)
                    )
                    Spacer(Modifier.height(10.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LearningDiary.KINDS.forEach { kind ->
                            BrainChip(
                                label = kind.replaceFirstChar { it.uppercaseChar() },
                                selected = editKind == kind
                            ) { editKind = kind }
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val ok = LearningDiary.update(
                            context, current.id, editText, editKind
                        )
                        if (ok) {
                            editing = null
                            refresh()
                        } else {
                            Toast.makeText(
                                context,
                                "Não salvou: confira se não é senha/código " +
                                    "ou um aprendizado repetido.",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    },
                    enabled = editText.isNotBlank()
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { editing = null }) { Text("Cancelar") }
            }
        )
    }
}

/**
 * Aba "Agentes" (Lista 3, item 6): agentes criados pelo usuário —
 * falando na chamada, escrevendo na conversa ou aqui na mão. Dá para
 * criar, editar e apagar; os embutidos e os das notas continuam como
 * estavam, no seletor de agente. [onAgentsChanged] avisa a tela para
 * reler a lista do seletor.
 */
@Composable
private fun AgentesTab(onAgentsChanged: () -> Unit) {
    val context = LocalContext.current
    var agents by remember { mutableStateOf(AgentTeam.userAgents(context)) }
    var newName by remember { mutableStateOf("") }
    var newDesc by remember { mutableStateOf("") }
    var newPrompt by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editDesc by remember { mutableStateOf("") }
    var editPrompt by remember { mutableStateOf("") }

    fun refresh() {
        agents = AgentTeam.userAgents(context)
        onAgentsChanged()
    }

    Text(
        "Agentes criados por você. Peça na conversa ou na chamada: " +
            "\"cria um agente que...\" — ela propõe nome e instruções " +
            "e só salva com o seu Sim. Aqui você cria na mão, edita e " +
            "apaga. Ela também chama esses agentes sozinha quando a " +
            "tarefa pede (equipe de agentes).",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodyMedium
    )
    Spacer(Modifier.height(14.dp))
    OutlinedTextField(
        value = newName,
        onValueChange = { newName = it },
        label = { Text("Nome do agente novo") },
        placeholder = { Text("Ex.: Revisor de textos") },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = newDesc,
        onValueChange = { newDesc = it },
        label = { Text("O que ele faz (uma linha)") },
        placeholder = { Text("Ex.: Revisa e corrige textos") },
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        singleLine = true
    )
    Spacer(Modifier.height(10.dp))
    OutlinedTextField(
        value = newPrompt,
        onValueChange = { newPrompt = it },
        label = { Text("Instruções do agente") },
        placeholder = {
            Text("Ex.: Você revisa textos em português, corrige " +
                "ortografia e devolve a versão corrigida com o que mudou.")
        },
        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp),
        shape = RoundedCornerShape(14.dp)
    )
    Spacer(Modifier.height(12.dp))
    Button(
        onClick = {
            val result = AgentTeam.saveUserAgent(
                context, newName, newDesc, newPrompt,
                substituir = false
            )
            if (result.agent == null) {
                Toast.makeText(
                    context,
                    result.error ?: "Não salvou o agente.",
                    Toast.LENGTH_LONG
                ).show()
            } else {
                newName = ""
                newDesc = ""
                newPrompt = ""
                refresh()
            }
        },
        enabled = newName.isNotBlank() && newPrompt.isNotBlank(),
        modifier = Modifier.fillMaxWidth().height(46.dp)
    ) {
        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(8.dp))
        Text("Criar agente")
    }
    Spacer(Modifier.height(16.dp))
    if (agents.isEmpty()) {
        Text(
            "Nenhum agente criado ainda.",
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            style = MaterialTheme.typography.bodyMedium
        )
    }
    agents.forEach { agent ->
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 2.dp, vertical = 9.dp)
        ) {
            AgentAvatarView(agent, 40)
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    agent.name,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    agent.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(
                onClick = {
                    editingId = agent.id
                    editName = agent.name
                    editDesc = agent.description
                    editPrompt = agent.systemPrompt
                }
            ) {
                Icon(
                    Icons.Filled.Edit,
                    contentDescription = "Editar agente",
                    modifier = Modifier.size(19.dp)
                )
            }
            IconButton(
                onClick = {
                    if (AgentTeam.deleteUserAgent(context, agent.id)) {
                        refresh()
                    }
                }
            ) {
                Icon(
                    Icons.Filled.Delete,
                    contentDescription = "Apagar agente",
                    modifier = Modifier.size(19.dp)
                )
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.35f))
    }

    val currentId = editingId
    if (currentId != null) {
        AlertDialog(
            onDismissRequest = { editingId = null },
            title = { Text("Editar agente") },
            text = {
                Column {
                    OutlinedTextField(
                        value = editName,
                        onValueChange = { editName = it },
                        label = { Text("Nome") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("O que ele faz") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(13.dp),
                        singleLine = true
                    )
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = editPrompt,
                        onValueChange = { editPrompt = it },
                        label = { Text("Instruções") },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 100.dp),
                        shape = RoundedCornerShape(13.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val result = AgentTeam.updateUserAgent(
                            context, currentId, editName, editDesc,
                            editPrompt
                        )
                        if (result.agent != null) {
                            editingId = null
                            refresh()
                        } else {
                            Toast.makeText(
                                context,
                                result.error ?: "Não salvou o agente.",
                                Toast.LENGTH_LONG
                            ).show()
                        }
                    },
                    enabled = editName.isNotBlank() &&
                        editPrompt.isNotBlank()
                ) { Text("Salvar") }
            },
            dismissButton = {
                TextButton(onClick = { editingId = null }) {
                    Text("Cancelar")
                }
            }
        )
    }
}
