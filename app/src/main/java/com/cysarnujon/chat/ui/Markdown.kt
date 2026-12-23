package com.cysarnujon.chat.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.sp

/** Markdown básico para as respostas: negrito, itálico, código, títulos e listas. */
fun markdownToAnnotated(text: String, codeBackground: Color): AnnotatedString {
    return buildAnnotatedString {
        val parts = text.split("```")
        parts.forEachIndexed { index, part ->
            if (index % 2 == 1) {
                // Bloco de código (primeira linha pode ser a linguagem)
                val nl = part.indexOf('\n')
                val code = if (nl >= 0 && part.substring(0, nl).trim()
                        .matches(Regex("[a-zA-Z0-9_+-]{1,20}"))
                ) part.substring(nl + 1) else part
                withStyle(
                    SpanStyle(
                        fontFamily = FontFamily.Monospace,
                        fontSize = 13.sp,
                        background = codeBackground
                    )
                ) {
                    append("\n" + code.trim('\n') + "\n")
                }
            } else {
                appendInlineBlock(part, codeBackground)
            }
        }
    }
}

private fun AnnotatedString.Builder.appendInlineBlock(text: String, codeBackground: Color) {
    val lines = text.split("\n")
    lines.forEachIndexed { i, rawLine ->
        if (i > 0) append("\n")
        var line = rawLine
        val heading = Regex("^(#{1,3})\\s+(.*)$").find(line)
        val bullet = Regex("^\\s*[-*]\\s+(.*)$").find(line)
        val numbered = Regex("^\\s*(\\d+)[.)]\\s+(.*)$").find(line)
        when {
            heading != null -> {
                line = heading.groupValues[2]
                withStyle(SpanStyle(fontWeight = FontWeight.Bold, fontSize = 17.sp)) {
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
    val pattern = Regex("(`[^`]+`|\\*\\*[^*]+\\*\\*|\\*[^*\\n]+\\*)")
    while (rest.isNotEmpty()) {
        val match = pattern.find(rest)
        if (match == null) {
            append(rest)
            break
        }
        if (match.range.first > 0) append(rest.substring(0, match.range.first))
        val token = match.value
        when {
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
