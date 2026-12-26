package com.cysarnujon.chat.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.ParagraphStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.data.TextHighlight

/** Cores de marca-texto: chave salva -> fundo. Texto marcado fica escuro, legível nos dois temas. */
val HIGHLIGHT_COLORS: List<Pair<String, Color>> = listOf(
    "amarelo" to Color(0xFFFFD54F),
    "verde" to Color(0xFF81C784),
    "rosa" to Color(0xFFF48FB1),
    "azul" to Color(0xFF64B5F6),
    "laranja" to Color(0xFFFFB74D),
    "roxo" to Color(0xFFBA68C8)
)

fun highlightColor(key: String): Color =
    HIGHLIGHT_COLORS.firstOrNull { it.first == key }?.second ?: HIGHLIGHT_COLORS[0].second

/**
 * Aplica os fundos de marca-texto sobre o texto já renderizado.
 * Cada marcação é localizada buscando o texto (na ocorrência guardada);
 * se não encontrar, a marcação é ignorada na exibição, sem quebrar nada.
 */
fun applyHighlights(base: AnnotatedString, highlights: List<TextHighlight>): AnnotatedString {
    if (highlights.isEmpty()) return base
    return buildAnnotatedString {
        append(base)
        for (h in highlights) {
            if (h.text.isEmpty()) continue
            var from = 0
            var start = -1
            var seen = 0
            while (true) {
                val idx = base.text.indexOf(h.text, from)
                if (idx < 0) break
                if (seen == h.occurrence) { start = idx; break }
                seen++
                from = idx + 1
            }
            if (start < 0) {
                // Ocorrência não existe mais: cai para a primeira, se houver.
                start = base.text.indexOf(h.text)
                if (start < 0) continue
            }
            addStyle(
                SpanStyle(background = highlightColor(h.color), color = Color(0xFF1A1A1A)),
                start,
                start + h.text.length
            )
        }
    }
}

/** Markdown básico para as respostas: negrito, itálico, código, títulos e listas. */
// Regex fixas (fluidez, v3.23.7): antes eram criadas de novo a cada
// linha de cada balão remontado na rolagem.
private val CODE_LANG_REGEX = Regex("[a-zA-Z0-9_+-]{1,20}")
private val HEADING_REGEX = Regex("^(#{1,3})\\s+(.*)$")
private val BULLET_REGEX = Regex("^\\s*[-*]\\s+(.*)$")
private val NUMBERED_REGEX = Regex("^\\s*(\\d+)[.)]\\s+(.*)$")
private val INLINE_REGEX = Regex(
    "(\\[[^\\]]+\\]\\(https?://[^)\\s]+\\)|https?://[^\\s<>\\]]+|`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*\\n]+\\*)"
)

fun markdownToAnnotated(text: String, codeBackground: Color): AnnotatedString {
    return buildAnnotatedString {
        val parts = text.split("```")
        parts.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                // Bloco de código (primeira linha pode ser a linguagem)
                val nl = part.indexOf('\n')
                val code = if (nl >= 0 && part.substring(0, nl).trim()
                        .matches(CODE_LANG_REGEX)
                ) part.substring(nl + 1) else part
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = codeBackground
                    )
                ) {
                    // Sem linha em branco em volta do código (v2.3, balão
                    // compacto): só quebra de linha simples.
                    append(code.trim('\n'))
                }
            } else {
                appendInlineBlock(part, codeBackground)
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineBlock(text: String, codeBackground: Color) {
    // Balão compacto (v2.3): linhas em branco repetidas (parágrafos e
    // listas com respiro exagerado) viram uma separação só, e branco no
    // começo/fim some. A altura da linha em si cai no balão.
    val rawLines = text.split("\n")
    val lines = mutableListOf<String>()
    for (raw in rawLines) {
        if (raw.isBlank() && (lines.isEmpty() || lines.last().isBlank())) continue
        lines.add(raw)
    }
    while (lines.isNotEmpty() && lines.last().isBlank()) {
        lines.removeAt(lines.size - 1)
    }
    lines.forEachIndexed { i, rawLine ->
        if (i > 0) append("\n")
        if (rawLine.isBlank()) {
            // Separação de parágrafo bem baixinha (7sp em vez de uma
            // linha inteira): é o respiro grande da captura do usuário.
            withStyle(ParagraphStyle(lineHeight = 7.sp)) { append("\u200B") }
            return@forEachIndexed
        }
        var line = rawLine
        val heading = HEADING_REGEX.find(line)
        val bullet = BULLET_REGEX.find(line)
        val numbered = NUMBERED_REGEX.find(line)
        when {
            heading != null -> {
                line = heading.groupValues[2]
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 16.5.sp)) {
                    appendInline(line, codeBackground)
                }
            }
            bullet != null -> {
                append("•  ")
                appendInline(bullet.groupValues[1], codeBackground)
            }
            numbered != null -> {
                append(numbered.groupValues[1] + ".  ")
                appendInline(numbered.groupValues[2], codeBackground)
            }
            else -> appendInline(line, codeBackground)
        }
    }
}

private fun AnnotatedString.Builder.appendInline(text: String, codeBackground: Color) {
    var rest = text
    val pattern = INLINE_REGEX
    while (rest.isNotEmpty()) {
        val match = pattern.find(rest)
        if (match == null) {
            append(rest)
            break
        }
        if (match.range.first > 0) append(rest.substring(0, match.range.first))
        val token = match.value
        when {
            token.startsWith("[") -> {
                // Link markdown [texto](url): mostra o texto, tocável.
                val close = token.indexOf("](")
                val label = token.substring(1, close)
                val url = token.substring(close + 2, token.length - 1)
                appendLink(label, url)
            }
            token.startsWith("http") -> {
                // URL solta: tocável, sem engolir pontuação do fim da frase.
                var url = token
                var suffix = ""
                while (url.isNotEmpty() && url.last() in ".,;:!?") {
                    suffix = url.last() + suffix
                    url = url.dropLast(1)
                }
                if (url.endsWith(")") && !url.contains("(")) {
                    suffix = ")" + suffix
                    url = url.dropLast(1)
                }
                appendLink(url, url)
                if (suffix.isNotEmpty()) append(suffix)
            }
            token.startsWith("`") -> withStyle(
                SpanStyle(fontFamily = FontFamily.Monospace, background = codeBackground, fontSize = 13.5.sp)
            ) { append(token.trim('`')) }
            token.startsWith("**") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                append(token.removeSurrounding("**"))
            }
            else -> withStyle(SpanStyle(fontStyle = FontStyle.Italic)) {
                append(token.removeSurrounding("*"))
            }
        }
        rest = rest.substring(match.range.last + 1)
    }
}

private fun AnnotatedString.Builder.appendLink(label: String, url: String) {
    withLink(
        LinkAnnotation.Url(
            url,
            TextLinkStyles(
                style = SpanStyle(textDecoration = TextDecoration.Underline)
            )
        )
    ) { append(label) }
}
