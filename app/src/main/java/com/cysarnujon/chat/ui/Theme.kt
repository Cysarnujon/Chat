package com.cysarnujon.chat.ui

import android.app.Activity
import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Canvas as GraphicsCanvas
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.CanvasDrawScope
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameMillis
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font as GoogleFontEntry
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat
import com.cysarnujon.chat.R
import com.cysarnujon.chat.data.FONTS
import kotlin.math.sin
import kotlin.random.Random

// ---- Temas do aplicativo ----
// v3.11: além dos temas de antes (preto, branco, azul, verde
// e roxo escuros, que continuam iguais), entraram 12 temas
// novos pedidos pelo usuário: Terminal, Antigo (inspirado no
// chat antigo da Cohere, sem nome/logo dela), Papel, Neon,
// Preto e ouro, Oceano, Floresta, Pôr do sol, Game retrô,
// Biblioteca, Espaço e Vidro. Cada tema muda o aplicativo
// inteiro: cores, fonte (só fontes do sistema, nada baixado),
// fundo com degradê/decoração discreta, cantos e a barra do
// Android acompanhando.

enum class ThemeDecoration {
    NONE, SCANLINES, RULED, STARS, BUBBLES, PIXELS, BLOBS, DOTS,
    // v3.12
    MATRIX, FILM, SAKURA, DUNES, FROST, BEANS, RAIN, HALFTONE,
    VAPOR, LEAVES,
    // v3.13
    FISH, LAVA, CANDY, ROPE, MAP, CIRCUIT, SPARKLES, HIERO,
    SPRAY, AUTUMN
}

/** Estilo do tema atual para quem precisa saber (ex.: balões). */
data class ChatThemeStyle(
    val themeId: String = "preto",
    /** Raio dos cantos dos balões no estilo padrão. */
    val bubbleCornerDp: Int = 22,
    val lightBars: Boolean = false,
    /** v3.13: formato do balão do tema (hq, folha, quadrado...). */
    val bubbleShape: String = "padrao",
    /** v3.13: cor do cursor dela combinando com o tema. */
    val cursorColor: Color = Color(0xFF2DD4BF),
    /** v3.14: forma do cursor do tema (folha, quadrado...). */
    val cursorStyle: String = "padrao",
    /** v3.13: cor/forma dos ícones internos do tema. */
    val iconColor: Color = Color.White,
    val iconCornerDp: Int = 12
)

/** Formato de balão de cada tema (v3.13), todos os temas. */
/**
 * Forma do cursor de cada tema (v3.15): ele testou e viu
 * só uma mãozinha verde em todos — agora cada tema tem
 * cor própria (primary do tema) E detalhe próprio, no
 * cursor sobreposto e nas prévias.
 */
fun cursorStyleFor(themeId: String): String = when (themeId) {
    "quadrinhos", "grafite", "game_retro" -> "hq"
    "terminal", "matrix", "robo" -> "quadrado"
    "natureza_viva", "floresta", "outono", "japao" -> "folha"
    "oceano", "aquario", "chuva", "gelo" -> "gota"
    "candy", "fada", "vidro" -> "pilula"
    "cinema", "anos_80", "neon" -> "chanfro"
    "pirata", "cowboy", "biblioteca", "egito", "cafe" ->
        "pergaminho"
    "espaco", "preto_ouro" -> "estrela"
    "deserto", "por_do_sol" -> "sol"
    "vulcao" -> "chama"
    "papel", "antigo" -> "pergaminho"
    "azul", "roxo", "verde", "preto", "branco" -> "anel"
    else -> "anel"
}

fun bubbleShapeFor(themeId: String): String = when (themeId) {
    "quadrinhos", "grafite" -> "hq"
    "terminal", "matrix", "game_retro", "robo" -> "quadrado"
    "natureza_viva", "floresta", "outono", "japao" -> "folha"
    "oceano", "aquario", "chuva", "gelo" -> "gota"
    "candy", "fada", "vidro" -> "pilula"
    "cinema", "anos_80", "neon" -> "chanfro"
    "pirata", "cowboy", "biblioteca", "egito", "cafe" -> "pergaminho"
    else -> "padrao"
}

/** Tema criado pelo usuário ou de uma foto (v3.13). */
data class CustomThemeSpec(
    val id: String,
    val label: String,
    val backgroundHex: String,
    val primaryHex: String,
    val surfaceHex: String,
    val accentHex: String,
    val font: String = "padrao",
    val decoration: String = "pontos"
)

fun decorationByName(name: String): ThemeDecoration = when (name) {
    "estrelas" -> ThemeDecoration.STARS
    "bolhas" -> ThemeDecoration.BUBBLES
    "folhas" -> ThemeDecoration.LEAVES
    "chuva" -> ThemeDecoration.RAIN
    "brilhos" -> ThemeDecoration.SPARKLES
    "peixes" -> ThemeDecoration.FISH
    "nenhuma" -> ThemeDecoration.NONE
    else -> ThemeDecoration.DOTS
}

fun customThemeDef(spec: CustomThemeSpec): ChatThemeDef {
    val bg = parseAccent(spec.backgroundHex) ?: Color.Black
    val primary = parseAccent(spec.primaryHex) ?: Color.White
    val surface = parseAccent(spec.surfaceHex) ?: bg
    val accent = parseAccent(spec.accentHex) ?: primary
    val lightTheme = (0.299 * bg.red + 0.587 * bg.green +
        0.114 * bg.blue) > 0.55
    val onBg = if (lightTheme) Color(0xFF17171A) else Color(0xFFF5F5F7)
    val onSurface = if ((0.299 * surface.red + 0.587 * surface.green +
            0.114 * surface.blue) > 0.55
    ) Color(0xFF17171A) else Color(0xFFF5F5F7)
    val variant = surface.copy(
        red = (surface.red + if (lightTheme) -0.06f else 0.06f)
            .coerceIn(0f, 1f),
        green = (surface.green + if (lightTheme) -0.06f else 0.06f)
            .coerceIn(0f, 1f),
        blue = (surface.blue + if (lightTheme) -0.06f else 0.06f)
            .coerceIn(0f, 1f)
    )
    val font = when (spec.font) {
        "mono" -> FontFamily.Monospace
        "serifada" -> FontFamily.Serif
        "mao" -> FontFamily.Cursive
        else -> null
    }
    val scheme = if (lightTheme) light(
        primary = primary, onPrimary = onColorFor(primary),
        background = bg, onBackground = onBg,
        surface = surface, onSurface = onSurface,
        surfaceVariant = variant,
        onSurfaceVariant = onSurface.copy(alpha = 0.75f),
        outline = accent.copy(alpha = 0.6f),
        secondary = accent, onSecondary = onColorFor(accent),
        tertiary = accent, onTertiary = onColorFor(accent)
    ) else dark(
        primary = primary, onPrimary = onColorFor(primary),
        background = bg, onBackground = onBg,
        surface = surface, onSurface = onSurface,
        surfaceVariant = variant,
        onSurfaceVariant = onSurface.copy(alpha = 0.75f),
        outline = accent.copy(alpha = 0.6f),
        secondary = accent, onSecondary = onColorFor(accent),
        tertiary = accent, onTertiary = onColorFor(accent)
    )
    return ChatThemeDef(
        id = spec.id, label = spec.label, colors = scheme,
        lightBars = lightTheme, bodyFont = font, titleFont = font,
        gradient = listOf(bg, surface),
        decoration = decorationByName(spec.decoration),
        decorationColor = accent,
        bubbleCornerDp = 20, shapeCornerDp = 14,
        previewBg = bg, previewFg = primary, previewAccent = accent
    )
}

/**
 * Som curto do tema ao enviar/receber (v3.13): tom gerado no
 * próprio aparelho, nada baixado. Respeita silencioso/vibrar.
 */
fun playThemeSound(context: Context, themeId: String, sent: Boolean) {
    try {
        val audio = context.getSystemService(Context.AUDIO_SERVICE)
            as? AudioManager ?: return
        if (audio.ringerMode != AudioManager.RINGER_MODE_NORMAL) return
        val base = 420 + (kotlin.math.abs(themeId.hashCode()) % 5) * 90
        val freq = if (sent) base * 1.5 else base.toDouble()
        val sampleRate = 44100
        val count = sampleRate * 14 / 100
        val buffer = ShortArray(count)
        for (i in 0 until count) {
            val envelope = 1.0 - i.toDouble() / count
            buffer[i] = (kotlin.math.sin(
                2.0 * Math.PI * freq * i / sampleRate
            ) * 5200 * envelope).toInt().toShort()
        }
        val track = AudioTrack.Builder()
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            .setAudioFormat(
                AudioFormat.Builder()
                    .setSampleRate(sampleRate)
                    .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                    .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                    .build()
            )
            .setBufferSizeInBytes(buffer.size * 2)
            .setTransferMode(AudioTrack.MODE_STATIC)
            .build()
        track.write(buffer, 0, buffer.size)
        track.play()
        Thread {
            try {
                Thread.sleep(220)
                track.stop(); track.release()
            } catch (_: Exception) {
            }
        }.start()
    } catch (_: Exception) {
    }
}

val LocalChatThemeStyle = staticCompositionLocalOf { ChatThemeStyle() }

data class ChatThemeDef(
    val id: String,
    val label: String,
    val colors: ColorScheme,
    val lightBars: Boolean = false,
    /** Fonte do tema (sistema); null = fonte escolhida em Fontes. */
    val bodyFont: FontFamily? = null,
    val titleFont: FontFamily? = null,
    /** Degradê do fundo; null = fundo liso da cor background. */
    val gradient: List<Color>? = null,
    val decoration: ThemeDecoration = ThemeDecoration.NONE,
    val decorationColor: Color = Color.White,
    val bubbleCornerDp: Int = 22,
    val shapeCornerDp: Int = 14,
    /** Prévia na lista de temas. */
    val previewBg: Color,
    val previewFg: Color,
    val previewAccent: Color
)

private fun dark(
    primary: Color, onPrimary: Color,
    background: Color, onBackground: Color,
    surface: Color, onSurface: Color,
    surfaceVariant: Color, onSurfaceVariant: Color,
    outline: Color,
    secondary: Color = primary, onSecondary: Color = onPrimary,
    tertiary: Color = secondary, onTertiary: Color = onSecondary,
    error: Color = Color(0xFFFF6B6B)
) = darkColorScheme(
    primary = primary, onPrimary = onPrimary,
    secondary = secondary, onSecondary = onSecondary,
    tertiary = tertiary, onTertiary = onTertiary,
    background = background, onBackground = onBackground,
    surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
    outline = outline, error = error,
    primaryContainer = surfaceVariant, onPrimaryContainer = onSurface,
    secondaryContainer = surfaceVariant, onSecondaryContainer = onSurface,
    tertiaryContainer = surfaceVariant, onTertiaryContainer = onSurface,
    errorContainer = surfaceVariant, onErrorContainer = error,
    surfaceTint = Color.Transparent
)

private fun light(
    primary: Color, onPrimary: Color,
    background: Color, onBackground: Color,
    surface: Color, onSurface: Color,
    surfaceVariant: Color, onSurfaceVariant: Color,
    outline: Color,
    secondary: Color = primary, onSecondary: Color = onPrimary,
    tertiary: Color = secondary, onTertiary: Color = onSecondary,
    error: Color = Color(0xFFB3261E)
) = lightColorScheme(
    primary = primary, onPrimary = onPrimary,
    secondary = secondary, onSecondary = onSecondary,
    tertiary = tertiary, onTertiary = onTertiary,
    background = background, onBackground = onBackground,
    surface = surface, onSurface = onSurface,
    surfaceVariant = surfaceVariant, onSurfaceVariant = onSurfaceVariant,
    outline = outline, error = error,
    primaryContainer = surfaceVariant, onPrimaryContainer = onSurface,
    secondaryContainer = surfaceVariant, onSecondaryContainer = onSurface,
    tertiaryContainer = surfaceVariant, onTertiaryContainer = onSurface,
    errorContainer = surfaceVariant, onErrorContainer = error,
    surfaceTint = Color.Transparent
)

val PretoColors = dark(
    primary = Color.White, onPrimary = Color.Black,
    background = Color.Black, onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF17171A), onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1F1F23), onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2A2A30)
)

val BrancoColors = light(
    primary = Color(0xFF111114), onPrimary = Color.White,
    background = Color.White, onBackground = Color(0xFF111114),
    surface = Color(0xFFF0F0F2), onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFE7E7EA), onSurfaceVariant = Color(0xFF5F5F68),
    outline = Color(0xFFDCDCE0), error = Color(0xFFD92D20)
)

private fun darkVariant(
    background: Color, surface: Color, surfaceVariant: Color, outline: Color
) = dark(
    primary = Color.White, onPrimary = Color.Black,
    background = background, onBackground = Color(0xFFF5F5F7),
    surface = surface, onSurface = Color(0xFFF5F5F7),
    surfaceVariant = surfaceVariant, onSurfaceVariant = Color(0xFFA8B0BC),
    outline = outline
)

val AzulColors = darkVariant(Color(0xFF0A1220), Color(0xFF14213A), Color(0xFF1B2C4D), Color(0xFF2A3F66))
val VerdeColors = darkVariant(Color(0xFF0A1710), Color(0xFF14261B), Color(0xFF1B3324), Color(0xFF2A4A36))
val RoxoColors = darkVariant(Color(0xFF150E24), Color(0xFF221740), Color(0xFF2D2054), Color(0xFF40306E))

val CHAT_THEMES: List<ChatThemeDef> = listOf(
    ChatThemeDef(
        id = "preto", label = "Preto", colors = PretoColors,
        previewBg = Color.Black, previewFg = Color.White,
        previewAccent = Color(0xFF3A3A40)
    ),
    ChatThemeDef(
        id = "branco", label = "Branco", colors = BrancoColors,
        lightBars = true,
        previewBg = Color.White, previewFg = Color(0xFF111114),
        previewAccent = Color(0xFFE7E7EA)
    ),
    ChatThemeDef(
        id = "azul", label = "Azul escuro", colors = AzulColors,
        previewBg = Color(0xFF0A1220), previewFg = Color(0xFF8AB4F8),
        previewAccent = Color(0xFF1B2C4D)
    ),
    ChatThemeDef(
        id = "verde", label = "Verde escuro", colors = VerdeColors,
        previewBg = Color(0xFF0A1710), previewFg = Color(0xFF81C784),
        previewAccent = Color(0xFF1B3324)
    ),
    ChatThemeDef(
        id = "roxo", label = "Roxo escuro", colors = RoxoColors,
        previewBg = Color(0xFF150E24), previewFg = Color(0xFFBA68C8),
        previewAccent = Color(0xFF2D2054)
    ),
    // 1. Terminal: tela de comando, verde no preto, monoespaçada.
    ChatThemeDef(
        id = "terminal", label = "Terminal",
        colors = dark(
            primary = Color(0xFF22C55E), onPrimary = Color.Black,
            background = Color.Black, onBackground = Color(0xFF57FF8A),
            surface = Color(0xFF031207), onSurface = Color(0xFF57FF8A),
            surfaceVariant = Color(0xFF07240F), onSurfaceVariant = Color(0xFF4CC96F),
            outline = Color(0xFF1E6B34),
            secondary = Color(0xFFFFB000), onSecondary = Color.Black,
            tertiary = Color(0xFF57FF8A), onTertiary = Color.Black
        ),
        bodyFont = FontFamily.Monospace, titleFont = FontFamily.Monospace,
        decoration = ThemeDecoration.SCANLINES,
        decorationColor = Color(0xFF22C55E),
        bubbleCornerDp = 4, shapeCornerDp = 2,
        previewBg = Color.Black, previewFg = Color(0xFF57FF8A),
        previewAccent = Color(0xFF14532D)
    ),
    // 2. Antigo: creme papel, serifada, verde escuro e coral.
    ChatThemeDef(
        id = "antigo", label = "Antigo",
        colors = light(
            primary = Color(0xFF003C33), onPrimary = Color(0xFFF7F2E7),
            background = Color(0xFFF7F2E7), onBackground = Color(0xFF14342B),
            surface = Color(0xFFFFFBF2), onSurface = Color(0xFF14342B),
            surfaceVariant = Color(0xFFEDE4D3), onSurfaceVariant = Color(0xFF54655C),
            outline = Color(0xFFD8CDB8),
            secondary = Color(0xFFFF7759), onSecondary = Color(0xFF3A1206),
            tertiary = Color(0xFF4C6EE6), onTertiary = Color.White
        ),
        lightBars = true,
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFFFAF5EA), Color(0xFFF3EBD8)),
        decoration = ThemeDecoration.BLOBS,
        decorationColor = Color(0xFFFF7759),
        bubbleCornerDp = 24, shapeCornerDp = 18,
        previewBg = Color(0xFFF7F2E7), previewFg = Color(0xFF003C33),
        previewAccent = Color(0xFFFF7759)
    ),
    // 3. Papel: caderno pautado, letra de mão.
    ChatThemeDef(
        id = "papel", label = "Papel",
        colors = light(
            primary = Color(0xFF2B5EA7), onPrimary = Color.White,
            background = Color(0xFFFDFBF3), onBackground = Color(0xFF1F3A5F),
            surface = Color(0xFFFFFEF8), onSurface = Color(0xFF1F3A5F),
            surfaceVariant = Color(0xFFF1EAD8), onSurfaceVariant = Color(0xFF5F6B7A),
            outline = Color(0xFFD9D2BE),
            secondary = Color(0xFFE4572E), onSecondary = Color.White,
            tertiary = Color(0xFF2B5EA7), onTertiary = Color.White
        ),
        lightBars = true,
        bodyFont = FontFamily.Cursive, titleFont = FontFamily.Cursive,
        decoration = ThemeDecoration.RULED,
        decorationColor = Color(0xFF9DB8D9),
        bubbleCornerDp = 18, shapeCornerDp = 12,
        previewBg = Color(0xFFFDFBF3), previewFg = Color(0xFF1F3A5F),
        previewAccent = Color(0xFFE4572E)
    ),
    // 4. Neon: preto, rosa e ciano brilhando.
    ChatThemeDef(
        id = "neon", label = "Neon",
        colors = dark(
            primary = Color(0xFFFF2E97), onPrimary = Color(0xFF1A0010),
            background = Color(0xFF05010D), onBackground = Color(0xFFF5E9FF),
            surface = Color(0xFF140A2E), onSurface = Color(0xFFF5E9FF),
            surfaceVariant = Color(0xFF1E1040), onSurfaceVariant = Color(0xFFC4B0F0),
            outline = Color(0xFF5B2EA6),
            secondary = Color(0xFF00E5FF), onSecondary = Color.Black,
            tertiary = Color(0xFF00E5FF), onTertiary = Color.Black
        ),
        gradient = listOf(Color(0xFF0D0221), Color(0xFF05010D), Color(0xFF12002E)),
        decoration = ThemeDecoration.DOTS,
        decorationColor = Color(0xFF00E5FF),
        bubbleCornerDp = 16, shapeCornerDp = 10,
        previewBg = Color(0xFF05010D), previewFg = Color(0xFFFF2E97),
        previewAccent = Color(0xFF00E5FF)
    ),
    // 5. Preto e ouro.
    ChatThemeDef(
        id = "preto_ouro", label = "Preto e ouro",
        colors = dark(
            primary = Color(0xFFD4AF37), onPrimary = Color(0xFF1A1405),
            background = Color(0xFF0A0906), onBackground = Color(0xFFF3E5C3),
            surface = Color(0xFF171410), onSurface = Color(0xFFF3E5C3),
            surfaceVariant = Color(0xFF221D15), onSurfaceVariant = Color(0xFFC9B48A),
            outline = Color(0xFF6B551F),
            secondary = Color(0xFFF0D98C), onSecondary = Color(0xFF1A1405),
            tertiary = Color(0xFFD4AF37), onTertiary = Color(0xFF1A1405)
        ),
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFF14100A), Color(0xFF0A0906)),
        decoration = ThemeDecoration.DOTS,
        decorationColor = Color(0xFFD4AF37),
        bubbleCornerDp = 18, shapeCornerDp = 12,
        previewBg = Color(0xFF0A0906), previewFg = Color(0xFFD4AF37),
        previewAccent = Color(0xFF6B551F)
    ),
    // 6. Oceano.
    ChatThemeDef(
        id = "oceano", label = "Oceano",
        colors = dark(
            primary = Color(0xFF22B8E6), onPrimary = Color(0xFF01222E),
            background = Color(0xFF02141F), onBackground = Color(0xFFE0F4FF),
            surface = Color(0xFF0A2E44), onSurface = Color(0xFFE0F4FF),
            surfaceVariant = Color(0xFF0E3D5C), onSurfaceVariant = Color(0xFF9CC8E0),
            outline = Color(0xFF1B6E8C),
            secondary = Color(0xFF2DD4BF), onSecondary = Color(0xFF01222E),
            tertiary = Color(0xFF7DD3FC), onTertiary = Color(0xFF01222E)
        ),
        gradient = listOf(Color(0xFF06405E), Color(0xFF02141F)),
        decoration = ThemeDecoration.BUBBLES,
        decorationColor = Color(0xFF7DD3FC),
        bubbleCornerDp = 24, shapeCornerDp = 16,
        previewBg = Color(0xFF02141F), previewFg = Color(0xFF22B8E6),
        previewAccent = Color(0xFF2DD4BF)
    ),
    // 7. Floresta.
    ChatThemeDef(
        id = "floresta", label = "Floresta",
        colors = dark(
            primary = Color(0xFF9BC53D), onPrimary = Color(0xFF0C1A10),
            background = Color(0xFF0C1A10), onBackground = Color(0xFFEAF3E4),
            surface = Color(0xFF16281A), onSurface = Color(0xFFEAF3E4),
            surfaceVariant = Color(0xFF1E3622), onSurfaceVariant = Color(0xFFA9C4A2),
            outline = Color(0xFF3E6B47),
            secondary = Color(0xFFD9A441), onSecondary = Color(0xFF241A05),
            tertiary = Color(0xFF7FB069), onTertiary = Color(0xFF0C1A10)
        ),
        gradient = listOf(Color(0xFF12291A), Color(0xFF0C1A10)),
        decoration = ThemeDecoration.DOTS,
        decorationColor = Color(0xFF9BC53D),
        bubbleCornerDp = 20, shapeCornerDp = 14,
        previewBg = Color(0xFF0C1A10), previewFg = Color(0xFF9BC53D),
        previewAccent = Color(0xFFD9A441)
    ),
    // 8. Pôr do sol.
    ChatThemeDef(
        id = "por_do_sol", label = "Pôr do sol",
        colors = dark(
            primary = Color(0xFFFF8C42), onPrimary = Color(0xFF2B1000),
            background = Color(0xFF2A1030), onBackground = Color(0xFFFFF1E6),
            surface = Color(0xFF3A1738), onSurface = Color(0xFFFFF1E6),
            surfaceVariant = Color(0xFF4A2048), onSurfaceVariant = Color(0xFFF0C4D8),
            outline = Color(0xFF8A4470),
            secondary = Color(0xFFFF5E8A), onSecondary = Color(0xFF2B0A14),
            tertiary = Color(0xFFFFC46B), onTertiary = Color(0xFF2B1000)
        ),
        gradient = listOf(
            Color(0xFF1E0A33), Color(0xFF5C1A4D),
            Color(0xFF93335C), Color(0xFFC65D3B)
        ),
        bubbleCornerDp = 22, shapeCornerDp = 16,
        previewBg = Color(0xFF5C1A4D), previewFg = Color(0xFFFF8C42),
        previewAccent = Color(0xFFFF5E8A)
    ),
    // 9. Game retrô: pixel, quadrado, cores de fliperama.
    ChatThemeDef(
        id = "game_retro", label = "Game retrô",
        colors = dark(
            primary = Color(0xFFFFE600), onPrimary = Color.Black,
            background = Color(0xFF0D0221), onBackground = Color(0xFFF8F7FF),
            surface = Color(0xFF1B0B38), onSurface = Color(0xFFF8F7FF),
            surfaceVariant = Color(0xFF2A1454), onSurfaceVariant = Color(0xFFC9BDF2),
            outline = Color(0xFF6A3DF0),
            secondary = Color(0xFFFF2975), onSecondary = Color.Black,
            tertiary = Color(0xFF00E5FF), onTertiary = Color.Black
        ),
        bodyFont = FontFamily.Monospace, titleFont = FontFamily.Monospace,
        decoration = ThemeDecoration.PIXELS,
        decorationColor = Color(0xFFFF2975),
        bubbleCornerDp = 2, shapeCornerDp = 0,
        previewBg = Color(0xFF0D0221), previewFg = Color(0xFFFFE600),
        previewAccent = Color(0xFFFF2975)
    ),
    // 10. Biblioteca: couro, dourado velho, serifada.
    ChatThemeDef(
        id = "biblioteca", label = "Biblioteca",
        colors = dark(
            primary = Color(0xFFC19A3D), onPrimary = Color(0xFF1E140D),
            background = Color(0xFF1E140D), onBackground = Color(0xFFF0E2CC),
            surface = Color(0xFF2B1D12), onSurface = Color(0xFFF0E2CC),
            surfaceVariant = Color(0xFF3A2818), onSurfaceVariant = Color(0xFFD3B98F),
            outline = Color(0xFF7A5A30),
            secondary = Color(0xFFE0B36A), onSecondary = Color(0xFF1E140D),
            tertiary = Color(0xFFC19A3D), onTertiary = Color(0xFF1E140D)
        ),
        bodyFont = FontFamily.Serif, titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFF2B1A0F), Color(0xFF1E140D)),
        decoration = ThemeDecoration.DOTS,
        decorationColor = Color(0xFFC19A3D),
        bubbleCornerDp = 14, shapeCornerDp = 8,
        previewBg = Color(0xFF1E140D), previewFg = Color(0xFFC19A3D),
        previewAccent = Color(0xFF8C4A2F)
    ),
    // 11. Espaço: estrelas e nebulosa.
    ChatThemeDef(
        id = "espaco", label = "Espaço",
        colors = dark(
            primary = Color(0xFFB3A8FF), onPrimary = Color(0xFF0B0530),
            background = Color(0xFF030014), onBackground = Color(0xFFECE9FF),
            surface = Color(0xFF12082E), onSurface = Color(0xFFECE9FF),
            surfaceVariant = Color(0xFF1C0F45), onSurfaceVariant = Color(0xFFBDB2F2),
            outline = Color(0xFF4A3599),
            secondary = Color(0xFF38BDF8), onSecondary = Color(0xFF02141F),
            tertiary = Color(0xFFF0ABFC), onTertiary = Color(0xFF2B0A2E)
        ),
        gradient = listOf(
            Color(0xFF12082E), Color(0xFF030014), Color(0xFF1B0533)
        ),
        decoration = ThemeDecoration.STARS,
        decorationColor = Color.White,
        bubbleCornerDp = 22, shapeCornerDp = 16,
        previewBg = Color(0xFF030014), previewFg = Color(0xFFB3A8FF),
        previewAccent = Color(0xFF38BDF8)
    ),
    // 12. Vidro: fosco translúcido sobre degradê suave.
    ChatThemeDef(
        id = "vidro", label = "Vidro",
        colors = light(
            primary = Color(0xFF4F6DF5), onPrimary = Color.White,
            background = Color(0xFFE8EEF9), onBackground = Color(0xFF1B2440),
            surface = Color.White.copy(alpha = 0.55f),
            onSurface = Color(0xFF1B2440),
            surfaceVariant = Color.White.copy(alpha = 0.45f),
            onSurfaceVariant = Color(0xFF3D4A6E),
            outline = Color(0xFFB9C6E8),
            secondary = Color(0xFF8B5CF6), onSecondary = Color.White,
            tertiary = Color(0xFF0EA5C6), onTertiary = Color.White
        ),
        lightBars = true,
        gradient = listOf(
            Color(0xFFA8C0FF), Color(0xFFD8E4FB), Color(0xFFFBC2EB)
        ),
        decoration = ThemeDecoration.BLOBS,
        decorationColor = Color.White,
        bubbleCornerDp = 26, shapeCornerDp = 20,
        previewBg = Color(0xFFD8E4FB), previewFg = Color(0xFF4F6DF5),
        previewAccent = Color(0xFFFBC2EB)
    ),
    // ---- v3.12: mais 10 temas pedidos pelo usuário ----
    // 13. Matrix: chuva de códigos verdes no preto.
    ChatThemeDef(
        id = "matrix", label = "Matrix",
        colors = dark(
            primary = Color(0xFF00E676), onPrimary = Color.Black,
            background = Color(0xFF010603), onBackground = Color(0xFFB9FFD2),
            surface = Color(0xFF04140A), onSurface = Color(0xFFB9FFD2),
            surfaceVariant = Color(0xFF08240F), onSurfaceVariant = Color(0xFF6FD598),
            outline = Color(0xFF14532D),
            secondary = Color(0xFF00C853), onSecondary = Color.Black,
            tertiary = Color(0xFF69F0AE), onTertiary = Color.Black
        ),
        bodyFont = FontFamily.Monospace, titleFont = FontFamily.Monospace,
        decoration = ThemeDecoration.MATRIX,
        decorationColor = Color(0xFF00E676),
        bubbleCornerDp = 10, shapeCornerDp = 6,
        previewBg = Color(0xFF010603), previewFg = Color(0xFF00E676),
        previewAccent = Color(0xFF14532D)
    ),
    // 14. Cinema: preto e vermelho, sala de cinema.
    ChatThemeDef(
        id = "cinema", label = "Cinema",
        colors = dark(
            primary = Color(0xFFE50914), onPrimary = Color.White,
            background = Color(0xFF0D0203), onBackground = Color(0xFFF7E8E9),
            surface = Color(0xFF1D0709), onSurface = Color(0xFFF7E8E9),
            surfaceVariant = Color(0xFF2B0B0E), onSurfaceVariant = Color(0xFFD8A7AB),
            outline = Color(0xFF6E1A20),
            secondary = Color(0xFFF5C518), onSecondary = Color(0xFF241A00),
            tertiary = Color(0xFFFF5252), onTertiary = Color(0xFF2B0003)
        ),
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFF2B0508), Color(0xFF0D0203)),
        decoration = ThemeDecoration.FILM,
        decorationColor = Color(0xFFE50914),
        bubbleCornerDp = 16, shapeCornerDp = 8,
        previewBg = Color(0xFF0D0203), previewFg = Color(0xFFE50914),
        previewAccent = Color(0xFFF5C518)
    ),
    // 15. Japão: branco, vermelho e preto, cerejeira.
    ChatThemeDef(
        id = "japao", label = "Japão",
        colors = light(
            primary = Color(0xFFD32F2F), onPrimary = Color.White,
            background = Color(0xFFFFFAF7), onBackground = Color(0xFF1A1A1A),
            surface = Color.White, onSurface = Color(0xFF1A1A1A),
            surfaceVariant = Color(0xFFFCE8EC), onSurfaceVariant = Color(0xFF5D4A4A),
            outline = Color(0xFFE8CFCF),
            secondary = Color(0xFF1A1A1A), onSecondary = Color.White,
            tertiary = Color(0xFFF48FB1), onTertiary = Color(0xFF3A0A16)
        ),
        lightBars = true,
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFFFFFBF8), Color(0xFFFDF0F2)),
        decoration = ThemeDecoration.SAKURA,
        decorationColor = Color(0xFFF48FB1),
        bubbleCornerDp = 20, shapeCornerDp = 12,
        previewBg = Color(0xFFFFFAF7), previewFg = Color(0xFFD32F2F),
        previewAccent = Color(0xFFF8BBD0)
    ),
    // 16. Deserto: areia, terracota, marrom quente.
    ChatThemeDef(
        id = "deserto", label = "Deserto",
        colors = light(
            primary = Color(0xFFB5502A), onPrimary = Color.White,
            background = Color(0xFFF7E8D5), onBackground = Color(0xFF3E2417),
            surface = Color(0xFFFFF6E9), onSurface = Color(0xFF3E2417),
            surfaceVariant = Color(0xFFEFDBBE), onSurfaceVariant = Color(0xFF7A5A44),
            outline = Color(0xFFD9B98F),
            secondary = Color(0xFFD97706), onSecondary = Color.White,
            tertiary = Color(0xFF92400E), onTertiary = Color.White
        ),
        lightBars = true,
        gradient = listOf(Color(0xFFFCEBD2), Color(0xFFF3D9B8)),
        decoration = ThemeDecoration.DUNES,
        decorationColor = Color(0xFFD97706),
        bubbleCornerDp = 20, shapeCornerDp = 14,
        previewBg = Color(0xFFF7E8D5), previewFg = Color(0xFFB5502A),
        previewAccent = Color(0xFFE8A15C)
    ),
    // 17. Gelo: branco azulado cristalino.
    ChatThemeDef(
        id = "gelo", label = "Gelo",
        colors = light(
            primary = Color(0xFF0288D1), onPrimary = Color.White,
            background = Color(0xFFEEF7FD), onBackground = Color(0xFF0C2D42),
            surface = Color(0xFFFFFFFF), onSurface = Color(0xFF0C2D42),
            surfaceVariant = Color(0xFFDCEFFA), onSurfaceVariant = Color(0xFF44657C),
            outline = Color(0xFFB3D9EF),
            secondary = Color(0xFF4FC3F7), onSecondary = Color(0xFF01222E),
            tertiary = Color(0xFF81D4FA), onTertiary = Color(0xFF01222E)
        ),
        lightBars = true,
        gradient = listOf(Color(0xFFF4FBFF), Color(0xFFD9EEFB)),
        decoration = ThemeDecoration.FROST,
        decorationColor = Color(0xFF4FC3F7),
        bubbleCornerDp = 22, shapeCornerDp = 16,
        previewBg = Color(0xFFEEF7FD), previewFg = Color(0xFF0288D1),
        previewAccent = Color(0xFFB3E5FC)
    ),
    // 18. Café: café com leite e chocolate.
    ChatThemeDef(
        id = "cafe", label = "Café",
        colors = light(
            primary = Color(0xFF6F4E37), onPrimary = Color.White,
            background = Color(0xFFF5EDE3), onBackground = Color(0xFF2E1B10),
            surface = Color(0xFFFFFBF4), onSurface = Color(0xFF2E1B10),
            surfaceVariant = Color(0xFFEADBC8), onSurfaceVariant = Color(0xFF7A5F4C),
            outline = Color(0xFFD8C2A8),
            secondary = Color(0xFFA67C52), onSecondary = Color.White,
            tertiary = Color(0xFF8D6E63), onTertiary = Color.White
        ),
        lightBars = true,
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFFFAF2E6), Color(0xFFF0E2D0)),
        decoration = ThemeDecoration.BEANS,
        decorationColor = Color(0xFF6F4E37),
        bubbleCornerDp = 20, shapeCornerDp = 14,
        previewBg = Color(0xFFF5EDE3), previewFg = Color(0xFF6F4E37),
        previewAccent = Color(0xFFC8A27A)
    ),
    // 19. Chuva: cinza azulado, gotas na janela.
    ChatThemeDef(
        id = "chuva", label = "Chuva",
        colors = dark(
            primary = Color(0xFF7FB3D5), onPrimary = Color(0xFF0A1A26),
            background = Color(0xFF101A24), onBackground = Color(0xFFE6F0F7),
            surface = Color(0xFF1A2938), onSurface = Color(0xFFE6F0F7),
            surfaceVariant = Color(0xFF24384C), onSurfaceVariant = Color(0xFFA8C0D4),
            outline = Color(0xFF3D5A75),
            secondary = Color(0xFFB0D4F1), onSecondary = Color(0xFF0A1A26),
            tertiary = Color(0xFF5D8AA8), onTertiary = Color.White
        ),
        gradient = listOf(Color(0xFF1C2E40), Color(0xFF101A24)),
        decoration = ThemeDecoration.RAIN,
        decorationColor = Color(0xFFB0D4F1),
        bubbleCornerDp = 22, shapeCornerDp = 16,
        previewBg = Color(0xFF101A24), previewFg = Color(0xFF7FB3D5),
        previewAccent = Color(0xFF3D5A75)
    ),
    // 20. Quadrinhos: cores fortes, contorno preto, HQ.
    ChatThemeDef(
        id = "quadrinhos", label = "Quadrinhos",
        colors = light(
            primary = Color(0xFFE53935), onPrimary = Color.White,
            background = Color(0xFFFFD600), onBackground = Color(0xFF111111),
            surface = Color.White, onSurface = Color(0xFF111111),
            surfaceVariant = Color(0xFFFFECB3), onSurfaceVariant = Color(0xFF333333),
            outline = Color(0xFF111111),
            secondary = Color(0xFF1E88E5), onSecondary = Color.White,
            tertiary = Color(0xFF111111), onTertiary = Color(0xFFFFD600)
        ),
        lightBars = true,
        titleFont = FontFamily.SansSerif,
        gradient = listOf(Color(0xFFFFE082), Color(0xFFFFCA28)),
        decoration = ThemeDecoration.HALFTONE,
        decorationColor = Color(0xFF111111),
        bubbleCornerDp = 18, shapeCornerDp = 10,
        previewBg = Color(0xFFFFD600), previewFg = Color(0xFF111111),
        previewAccent = Color(0xFFE53935)
    ),
    // 21. Anos 80: vaporwave, grade neon e sol listrado.
    ChatThemeDef(
        id = "anos_80", label = "Anos 80",
        colors = dark(
            primary = Color(0xFFFF2E97), onPrimary = Color.White,
            background = Color(0xFF12002E), onBackground = Color(0xFFFCE7FF),
            surface = Color(0xFF240046), onSurface = Color(0xFFFCE7FF),
            surfaceVariant = Color(0xFF34006B), onSurfaceVariant = Color(0xFFD8B4FE),
            outline = Color(0xFF7B2CBF),
            secondary = Color(0xFF00E5FF), onSecondary = Color.Black,
            tertiary = Color(0xFFFF9100), onTertiary = Color.Black
        ),
        gradient = listOf(
            Color(0xFF1A0533), Color(0xFF3C096C), Color(0xFF5A189A)
        ),
        decoration = ThemeDecoration.VAPOR,
        decorationColor = Color(0xFFFF2E97),
        bubbleCornerDp = 18, shapeCornerDp = 12,
        previewBg = Color(0xFF240046), previewFg = Color(0xFFFF2E97),
        previewAccent = Color(0xFF00E5FF)
    ),
    // 22. Natureza viva: folhas e flores nas bordas.
    ChatThemeDef(
        id = "natureza_viva", label = "Natureza viva",
        colors = dark(
            primary = Color(0xFF66BB6A), onPrimary = Color(0xFF06280F),
            background = Color(0xFF0A2E16), onBackground = Color(0xFFEAF7EA),
            surface = Color(0xFF123D20), onSurface = Color(0xFFEAF7EA),
            surfaceVariant = Color(0xFF1B522C), onSurfaceVariant = Color(0xFFB5D8B0),
            outline = Color(0xFF2E7D32),
            secondary = Color(0xFFFFD54F), onSecondary = Color(0xFF2B1E00),
            tertiary = Color(0xFFA5D6A7), onTertiary = Color(0xFF06280F)
        ),
        gradient = listOf(Color(0xFF0F3D1E), Color(0xFF0A2E16)),
        decoration = ThemeDecoration.LEAVES,
        decorationColor = Color(0xFF66BB6A),
        bubbleCornerDp = 24, shapeCornerDp = 18,
        previewBg = Color(0xFF0A2E16), previewFg = Color(0xFF66BB6A),
        previewAccent = Color(0xFFFFD54F)
    ),
    // ---- v3.13: mais 10 temas pedidos pelo usuário ----
    ChatThemeDef(
        id = "aquario", label = "Aquário",
        colors = dark(
            primary = Color(0xFF29B6F6), onPrimary = Color(0xFF01222E),
            background = Color(0xFF032A3A), onBackground = Color(0xFFE1F5FE),
            surface = Color(0xFF0A4258), onSurface = Color(0xFFE1F5FE),
            surfaceVariant = Color(0xFF0F5570), onSurfaceVariant = Color(0xFFA5D6E8),
            outline = Color(0xFF1B7A99),
            secondary = Color(0xFFFF9800), onSecondary = Color(0xFF2B1500),
            tertiary = Color(0xFF4DD0A6), onTertiary = Color(0xFF01251A)
        ),
        gradient = listOf(Color(0xFF0A5A7A), Color(0xFF032A3A)),
        decoration = ThemeDecoration.FISH,
        decorationColor = Color(0xFFFF9800),
        bubbleCornerDp = 24, shapeCornerDp = 16,
        previewBg = Color(0xFF032A3A), previewFg = Color(0xFF29B6F6),
        previewAccent = Color(0xFFFF9800)
    ),
    ChatThemeDef(
        id = "vulcao", label = "Vulcão",
        colors = dark(
            primary = Color(0xFFFF6D00), onPrimary = Color(0xFF2B1000),
            background = Color(0xFF120806), onBackground = Color(0xFFFFE8D6),
            surface = Color(0xFF241210), onSurface = Color(0xFFFFE8D6),
            surfaceVariant = Color(0xFF331A14), onSurfaceVariant = Color(0xFFD8B4A0),
            outline = Color(0xFF7A3A1E),
            secondary = Color(0xFFFFC400), onSecondary = Color(0xFF2B1E00),
            tertiary = Color(0xFFFF3D00), onTertiary = Color.White
        ),
        gradient = listOf(Color(0xFF2B0F08), Color(0xFF120806)),
        decoration = ThemeDecoration.LAVA,
        decorationColor = Color(0xFFFF6D00),
        bubbleCornerDp = 16, shapeCornerDp = 10,
        previewBg = Color(0xFF120806), previewFg = Color(0xFFFF6D00),
        previewAccent = Color(0xFFFFC400)
    ),
    ChatThemeDef(
        id = "candy", label = "Candy",
        colors = light(
            primary = Color(0xFFEC407A), onPrimary = Color.White,
            background = Color(0xFFFFF0F6), onBackground = Color(0xFF4A1030),
            surface = Color.White, onSurface = Color(0xFF4A1030),
            surfaceVariant = Color(0xFFFCE4F0), onSurfaceVariant = Color(0xFF8A5570),
            outline = Color(0xFFF5B8D4),
            secondary = Color(0xFF26A69A), onSecondary = Color.White,
            tertiary = Color(0xFFAB7BE8), onTertiary = Color.White
        ),
        lightBars = true,
        gradient = listOf(Color(0xFFFFE3F1), Color(0xFFE3F6F1), Color(0xFFF0E6FF)),
        decoration = ThemeDecoration.CANDY,
        decorationColor = Color(0xFFEC407A),
        bubbleCornerDp = 26, shapeCornerDp = 20,
        previewBg = Color(0xFFFFF0F6), previewFg = Color(0xFFEC407A),
        previewAccent = Color(0xFF80CBC4)
    ),
    ChatThemeDef(
        id = "cowboy", label = "Cowboy",
        colors = dark(
            primary = Color(0xFFD9A441), onPrimary = Color(0xFF2B1A05),
            background = Color(0xFF241408), onBackground = Color(0xFFF5E6CC),
            surface = Color(0xFF3A2410), onSurface = Color(0xFFF5E6CC),
            surfaceVariant = Color(0xFF4A3018), onSurfaceVariant = Color(0xFFD8BC94),
            outline = Color(0xFF8A6234),
            secondary = Color(0xFFB5502A), onSecondary = Color.White,
            tertiary = Color(0xFFE8C87A), onTertiary = Color(0xFF2B1A05)
        ),
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFF3A2410), Color(0xFF241408)),
        decoration = ThemeDecoration.ROPE,
        decorationColor = Color(0xFFD9A441),
        bubbleCornerDp = 14, shapeCornerDp = 8,
        previewBg = Color(0xFF241408), previewFg = Color(0xFFD9A441),
        previewAccent = Color(0xFFB5502A)
    ),
    ChatThemeDef(
        id = "pirata", label = "Pirata",
        colors = light(
            primary = Color(0xFF6D4C1E), onPrimary = Color(0xFFFFF3D6),
            background = Color(0xFFF0DFB8), onBackground = Color(0xFF33200C),
            surface = Color(0xFFF9EDCF), onSurface = Color(0xFF33200C),
            surfaceVariant = Color(0xFFE4CC96), onSurfaceVariant = Color(0xFF6E5636),
            outline = Color(0xFFB08D4F),
            secondary = Color(0xFFB03A2E), onSecondary = Color.White,
            tertiary = Color(0xFFC19A3D), onTertiary = Color(0xFF33200C)
        ),
        lightBars = true,
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFFF5E7C4), Color(0xFFE8D09E)),
        decoration = ThemeDecoration.MAP,
        decorationColor = Color(0xFF8A6234),
        bubbleCornerDp = 14, shapeCornerDp = 8,
        previewBg = Color(0xFFF0DFB8), previewFg = Color(0xFF6D4C1E),
        previewAccent = Color(0xFFB03A2E)
    ),
    ChatThemeDef(
        id = "robo", label = "Robô",
        colors = dark(
            primary = Color(0xFF00B0FF), onPrimary = Color(0xFF001A2B),
            background = Color(0xFF0E141B), onBackground = Color(0xFFE3F2FD),
            surface = Color(0xFF1B2733), onSurface = Color(0xFFE3F2FD),
            surfaceVariant = Color(0xFF263645), onSurfaceVariant = Color(0xFFA9C2D4),
            outline = Color(0xFF3D5A73),
            secondary = Color(0xFF69F0AE), onSecondary = Color(0xFF01251A),
            tertiary = Color(0xFF82B1FF), onTertiary = Color(0xFF001233)
        ),
        bodyFont = FontFamily.Monospace, titleFont = FontFamily.Monospace,
        gradient = listOf(Color(0xFF16222E), Color(0xFF0E141B)),
        decoration = ThemeDecoration.CIRCUIT,
        decorationColor = Color(0xFF00B0FF),
        bubbleCornerDp = 8, shapeCornerDp = 4,
        previewBg = Color(0xFF0E141B), previewFg = Color(0xFF00B0FF),
        previewAccent = Color(0xFF69F0AE)
    ),
    ChatThemeDef(
        id = "fada", label = "Fada",
        colors = light(
            primary = Color(0xFF8E5BD6), onPrimary = Color.White,
            background = Color(0xFFF6EFFF), onBackground = Color(0xFF331A52),
            surface = Color.White, onSurface = Color(0xFF331A52),
            surfaceVariant = Color(0xFFEADFFF), onSurfaceVariant = Color(0xFF6E5A8F),
            outline = Color(0xFFCDB2F2),
            secondary = Color(0xFFF48FB1), onSecondary = Color(0xFF3A0A16),
            tertiary = Color(0xFF7FD8C9), onTertiary = Color(0xFF01302A)
        ),
        lightBars = true,
        gradient = listOf(Color(0xFFF3E8FF), Color(0xFFFFE9F4), Color(0xFFE6FBF5)),
        decoration = ThemeDecoration.SPARKLES,
        decorationColor = Color(0xFFB388FF),
        bubbleCornerDp = 26, shapeCornerDp = 20,
        previewBg = Color(0xFFF6EFFF), previewFg = Color(0xFF8E5BD6),
        previewAccent = Color(0xFFF48FB1)
    ),
    ChatThemeDef(
        id = "egito", label = "Egito",
        colors = light(
            primary = Color(0xFF0E7C86), onPrimary = Color.White,
            background = Color(0xFFF5E3B8), onBackground = Color(0xFF33240A),
            surface = Color(0xFFFBF0D2), onSurface = Color(0xFF33240A),
            surfaceVariant = Color(0xFFEDD69E), onSurfaceVariant = Color(0xFF6E5A30),
            outline = Color(0xFFC4A24F),
            secondary = Color(0xFFC19A3D), onSecondary = Color(0xFF33240A),
            tertiary = Color(0xFFB5502A), onTertiary = Color.White
        ),
        lightBars = true,
        titleFont = FontFamily.Serif,
        gradient = listOf(Color(0xFFF9EBC6), Color(0xFFEFDBA6)),
        decoration = ThemeDecoration.HIERO,
        decorationColor = Color(0xFF0E7C86),
        bubbleCornerDp = 14, shapeCornerDp = 8,
        previewBg = Color(0xFFF5E3B8), previewFg = Color(0xFF0E7C86),
        previewAccent = Color(0xFFC19A3D)
    ),
    ChatThemeDef(
        id = "grafite", label = "Grafite",
        colors = dark(
            primary = Color(0xFFFF4081), onPrimary = Color(0xFF2B0014),
            background = Color(0xFF141414), onBackground = Color(0xFFF5F5F5),
            surface = Color(0xFF232323), onSurface = Color(0xFFF5F5F5),
            surfaceVariant = Color(0xFF303030), onSurfaceVariant = Color(0xFFBDBDBD),
            outline = Color(0xFF555555),
            secondary = Color(0xFF00E5FF), onSecondary = Color.Black,
            tertiary = Color(0xFFFFEA00), onTertiary = Color.Black
        ),
        gradient = listOf(Color(0xFF1E1E1E), Color(0xFF141414)),
        decoration = ThemeDecoration.SPRAY,
        decorationColor = Color(0xFFFF4081),
        bubbleCornerDp = 18, shapeCornerDp = 10,
        previewBg = Color(0xFF141414), previewFg = Color(0xFFFF4081),
        previewAccent = Color(0xFF00E5FF)
    ),
    ChatThemeDef(
        id = "outono", label = "Outono",
        colors = dark(
            primary = Color(0xFFE67E22), onPrimary = Color(0xFF2B1400),
            background = Color(0xFF2A140E), onBackground = Color(0xFFFBEEDD),
            surface = Color(0xFF3E2015), onSurface = Color(0xFFFBEEDD),
            surfaceVariant = Color(0xFF522A1A), onSurfaceVariant = Color(0xFFDCB69A),
            outline = Color(0xFF8A4A2A),
            secondary = Color(0xFFB03A3A), onSecondary = Color.White,
            tertiary = Color(0xFFF0B35E), onTertiary = Color(0xFF2B1400)
        ),
        gradient = listOf(Color(0xFF4A1E14), Color(0xFF2A140E)),
        decoration = ThemeDecoration.AUTUMN,
        decorationColor = Color(0xFFE67E22),
        bubbleCornerDp = 20, shapeCornerDp = 14,
        previewBg = Color(0xFF2A140E), previewFg = Color(0xFFE67E22),
        previewAccent = Color(0xFFB03A3A)
    )
)

fun chatThemeDef(
    themeName: String,
    customThemes: List<ChatThemeDef> = emptyList()
): ChatThemeDef =
    (CHAT_THEMES + customThemes).firstOrNull { it.id == themeName }
        ?: CHAT_THEMES.first()

/** Cor de destaque escolhida (hex "#RRGGBB"); vazio = padrão do tema. */
fun parseAccent(hex: String): Color? = try {
    if (hex.isBlank()) null else Color(android.graphics.Color.parseColor(hex))
} catch (_: Exception) {
    null
}

private fun onColorFor(bg: Color): Color {
    val luminance = 0.299 * bg.red + 0.587 * bg.green + 0.114 * bg.blue
    return if (luminance > 0.6) Color.Black else Color.White
}

/** Fonte escolhida via downloadable fonts do Google Fonts (com fallback do sistema). */
@OptIn(ExperimentalTextApi::class)
@Composable
fun rememberFontFamily(fontId: String): FontFamily {
    return remember(fontId) {
        val option = FONTS.firstOrNull { it.id == fontId }
        val googleName = option?.googleFontName
        if (googleName == null) {
            FontFamily.Default
        } else {
            try {
                val provider = GoogleFont.Provider(
                    providerAuthority = "com.google.android.gms.fonts",
                    providerPackage = "com.google.android.gms",
                    certificates = R.array.com_google_android_gms_fonts_certs
                )
                val font = GoogleFont(googleName)
                FontFamily(
                    GoogleFontEntry(googleFont = font, fontProvider = provider, weight = FontWeight.Normal),
                    GoogleFontEntry(googleFont = font, fontProvider = provider, weight = FontWeight.Medium),
                    GoogleFontEntry(googleFont = font, fontProvider = provider, weight = FontWeight.SemiBold),
                    GoogleFontEntry(googleFont = font, fontProvider = provider, weight = FontWeight.Bold)
                )
            } catch (_: Exception) {
                FontFamily.Default
            }
        }
    }
}

/**
 * A conversa está rolando agora (fluidez, v3.23.7): a lista de
 * mensagens avisa aqui e o fundo animado do tema congela durante a
 * rolagem, em vez de redesenhar a tela inteira a cada quadro
 * competindo com os balões. Volta a animar quando a rolagem para.
 */
object ConversationScroll {
    var scrolling by mutableStateOf(false)
}

/** Fundo do tema: degradê + decoração discreta desenhada. */
@Composable
private fun ThemeBackground(def: ChatThemeDef, animated: Boolean = false) {
    // Fundo animado (v3.13): fase lenta e leve, só quando ligado.
    // Fluidez (v3.23.7): a fase é lida só no desenho (não recompõe a
    // tela a cada quadro) e congela enquanto a conversa rola.
    val phaseState = if (animated) {
        val transition = rememberInfiniteTransition(label = "tema")
        transition.animateFloat(
            initialValue = 0f, targetValue = 1f,
            animationSpec = infiniteRepeatable(
                tween(14000, easing = LinearEasing),
                RepeatMode.Restart
            ), label = "fase"
        )
    } else null
    val frozenPhase = remember { object { var value = 0f } }
    val gradient = def.gradient
    Box(
        Modifier
            .fillMaxSize()
            .then(
                if (gradient != null) {
                    Modifier.background(Brush.verticalGradient(gradient))
                } else {
                    Modifier.background(def.colors.background.copy(alpha = 1f))
                }
            )
    ) {
        if (def.decoration != ThemeDecoration.NONE) {
            // Pontos fixos (mesma semente): decoração não pula
            // a cada recomposição.
            val points = remember(def.id) {
                val random = Random(def.id.hashCode())
                List(90) {
                    Triple(random.nextFloat(), random.nextFloat(), random.nextFloat())
                }
            }
            if (animated && phaseState != null) {
                // Animado: desenha ao vivo, mas congela a fase
                // enquanto a conversa rola (fluidez, v3.23.7).
                Canvas(Modifier.fillMaxSize()) {
                    val ph = if (ConversationScroll.scrolling) {
                        frozenPhase.value
                    } else {
                        frozenPhase.value = phaseState.value
                        phaseState.value
                    }
                    drawThemeDecoration(def, points, ph)
                }
            } else {
                // Parado: decoração desenhada UMA vez numa imagem
                // guardada; rolar a conversa só mostra a imagem,
                // sem redesenhar centenas de formas por quadro.
                // key(): trocar de tema refaz a imagem guardada.
                key(def.id, def.decoration.name, def.decorationColor.toArgb()) {
                Box(
                    Modifier.fillMaxSize().drawWithCache {
                        val bitmap = ImageBitmap(
                            size.width.toInt().coerceAtLeast(1),
                            size.height.toInt().coerceAtLeast(1)
                        )
                        CanvasDrawScope().draw(
                            this, layoutDirection,
                            GraphicsCanvas(bitmap), size
                        ) {
                            drawThemeDecoration(def, points, 0f)
                        }
                        onDrawBehind { drawImage(bitmap) }
                    }
                )
                }
            }
        }
    }
}


/**
 * Desenho da decoração do tema (fluidez, v3.23.7): mesmo desenho de
 * antes, separado para poder ser guardado numa imagem quando o fundo
 * está parado e desenhado ao vivo quando animado.
 */
private fun DrawScope.drawThemeDecoration(
    def: ChatThemeDef,
    points: List<Triple<Float, Float, Float>>,
    ph: Float
) {
    val color = def.decorationColor
                val w = size.width
                val h = size.height
                fun wrap(v: Float): Float = ((v % 1f) + 1f) % 1f
                when (def.decoration) {
                    ThemeDecoration.SCANLINES -> {
                        var y = 0f
                        while (y < h) {
                            drawLine(
                                color.copy(alpha = 0.05f),
                                Offset(0f, y), Offset(w, y), strokeWidth = 1.5f
                            )
                            y += 7f
                        }
                    }
                    ThemeDecoration.RULED -> {
                        // Pauta do caderno + margem vermelha.
                        var y = 56f
                        while (y < h) {
                            drawLine(
                                color.copy(alpha = 0.35f),
                                Offset(0f, y), Offset(w, y), strokeWidth = 1.2f
                            )
                            y += 34f
                        }
                        drawLine(
                            Color(0xFFE4572E).copy(alpha = 0.35f),
                            Offset(42f, 0f), Offset(42f, h), strokeWidth = 1.5f
                        )
                    }
                    ThemeDecoration.STARS -> points.forEach { (x, y, s) ->
                        drawCircle(
                            color.copy(alpha = 0.25f + s * 0.65f * (0.6f + 0.4f * sin((s + ph) * 12.56f))),
                            radius = 1f + s * 2.2f,
                            center = Offset(x * w, y * h)
                        )
                    }
                    ThemeDecoration.BUBBLES -> points.take(45).forEach { (x, y, s) ->
                        drawCircle(
                            color.copy(alpha = 0.10f + s * 0.16f),
                            radius = 4f + s * 16f,
                            center = Offset(x * w, wrap(y - ph * (0.25f + s * 0.5f)) * h),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(1.4f)
                        )
                    }
                    ThemeDecoration.PIXELS -> points.take(60).forEachIndexed { i, (x, y, s) ->
                        val side = 5f + s * 9f
                        drawRect(
                            (if (i % 3 == 0) Color(0xFF00E5FF) else color)
                                .copy(alpha = 0.10f + s * 0.20f),
                            topLeft = Offset(x * w, y * h),
                            size = androidx.compose.ui.geometry.Size(side, side)
                        )
                    }
                    ThemeDecoration.BLOBS -> {
                        // Manchas suaves tipo vidro fosco/papel quente.
                        val centers = listOf(
                            Triple(0.12f, 0.10f, 0.55f),
                            Triple(0.92f, 0.28f, 0.45f),
                            Triple(0.20f, 0.88f, 0.50f),
                            Triple(0.88f, 0.92f, 0.40f)
                        )
                        centers.forEach { (x, y, s) ->
                            val radius = w * s
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(
                                        color.copy(alpha = 0.20f),
                                        color.copy(alpha = 0f)
                                    ),
                                    center = Offset(x * w, y * h),
                                    radius = radius
                                ),
                                radius = radius,
                                center = Offset(x * w, y * h)
                            )
                        }
                    }
                    ThemeDecoration.DOTS -> points.take(55).forEach { (x, y, s) ->
                        val twinkle = 0.5f + 0.5f * sin(s * 12.56f)
                        drawCircle(
                            color.copy(alpha = 0.05f + twinkle * 0.16f),
                            radius = 1.5f + s * 3f,
                            center = Offset(x * w, y * h)
                        )
                    }
                    ThemeDecoration.MATRIX -> {
                        // Chuva de códigos: colunas de tracinhos
                        // verdes de tamanhos variados (parada,
                        // discreta atrás da conversa).
                        points.take(70).forEach { (x, y, s) ->
                            val len = 14f + s * 46f
                            val yy = wrap(y + ph * (0.6f + s)) * h
                            drawLine(
                                color.copy(alpha = 0.06f + s * 0.20f),
                                Offset(x * w, yy),
                                Offset(x * w, yy + len),
                                strokeWidth = 2.2f
                            )
                            drawCircle(
                                color.copy(alpha = 0.10f + s * 0.25f),
                                radius = 1.8f,
                                center = Offset(x * w, yy + len)
                            )
                        }
                    }
                    ThemeDecoration.FILM -> {
                        // Furos de película nas duas bordas.
                        val holeW = 16f
                        var y = 18f
                        while (y < h) {
                            drawRect(
                                color.copy(alpha = 0.14f),
                                topLeft = Offset(6f, y),
                                size = androidx.compose.ui.geometry.Size(holeW, 22f)
                            )
                            drawRect(
                                color.copy(alpha = 0.14f),
                                topLeft = Offset(w - holeW - 6f, y),
                                size = androidx.compose.ui.geometry.Size(holeW, 22f)
                            )
                            y += 44f
                        }
                    }
                    ThemeDecoration.SAKURA -> {
                        // Pétalas de cerejeira espalhadas.
                        points.take(42).forEach { (x, y, s) ->
                            val r = 4f + s * 8f
                            drawCircle(
                                color.copy(alpha = 0.18f + s * 0.30f),
                                radius = r,
                                center = Offset((x + 0.03f * sin((s + ph) * 12.56f)) * w, wrap(y + ph * (0.2f + s * 0.4f)) * h)
                            )
                            drawCircle(
                                Color.White.copy(alpha = 0.35f),
                                radius = r * 0.45f,
                                center = Offset(x * w - r * 0.3f, y * h - r * 0.3f)
                            )
                        }
                    }
                    ThemeDecoration.DUNES -> {
                        // Ondas de duna embaixo.
                        for (i in 0..3) {
                            val baseY = h * (0.78f + i * 0.06f)
                            val path = androidx.compose.ui.graphics.Path().apply {
                                moveTo(0f, baseY)
                                cubicTo(
                                    w * 0.3f, baseY - 46f - i * 8f,
                                    w * 0.65f, baseY + 30f,
                                    w, baseY - 22f
                                )
                                lineTo(w, h); lineTo(0f, h); close()
                            }
                            drawPath(
                                path,
                                color.copy(alpha = 0.07f + i * 0.05f)
                            )
                        }
                        // Sol discreto no canto.
                        drawCircle(
                            Color(0xFFFFB74D).copy(alpha = 0.30f),
                            radius = w * 0.10f,
                            center = Offset(w * 0.85f, h * 0.12f)
                        )
                    }
                    ThemeDecoration.FROST -> {
                        // Cristais/flocos discretos.
                        points.take(48).forEach { (x, y, s) ->
                            val r = 4f + s * 10f
                            val c = Offset(x * w, y * h)
                            val a = 0.14f + s * 0.30f
                            drawLine(color.copy(alpha = a), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 1.4f)
                            drawLine(color.copy(alpha = a), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 1.4f)
                            drawLine(color.copy(alpha = a), Offset(c.x - r * 0.7f, c.y - r * 0.7f), Offset(c.x + r * 0.7f, c.y + r * 0.7f), 1.2f)
                            drawLine(color.copy(alpha = a), Offset(c.x + r * 0.7f, c.y - r * 0.7f), Offset(c.x - r * 0.7f, c.y + r * 0.7f), 1.2f)
                        }
                    }
                    ThemeDecoration.BEANS -> {
                        // Grãos de café: elipse com risquinho.
                        points.take(34).forEach { (x, y, s) ->
                            val rw = 7f + s * 9f
                            val rh = rw * 1.35f
                            val c = Offset(x * w, y * h)
                            drawOval(
                                color.copy(alpha = 0.10f + s * 0.16f),
                                topLeft = Offset(c.x - rw / 2, c.y - rh / 2),
                                size = androidx.compose.ui.geometry.Size(rw, rh)
                            )
                            drawLine(
                                Color(0xFFF5EDE3).copy(alpha = 0.35f),
                                Offset(c.x, c.y - rh / 2 + 2f),
                                Offset(c.x, c.y + rh / 2 - 2f),
                                strokeWidth = 1.6f
                            )
                        }
                    }
                    ThemeDecoration.RAIN -> {
                        // Gotas e riscos de chuva na janela.
                        points.take(65).forEach { (x, y, s) ->
                            val len = 16f + s * 38f
                            val yy = wrap(y + ph * (1.2f + s)) * h
                            drawLine(
                                color.copy(alpha = 0.08f + s * 0.20f),
                                Offset(x * w, yy),
                                Offset(x * w - len * 0.18f, yy + len),
                                strokeWidth = 1.8f
                            )
                            drawCircle(
                                color.copy(alpha = 0.10f + s * 0.22f),
                                radius = 2f + s * 2.5f,
                                center = Offset(x * w, yy)
                            )
                        }
                    }
                    ThemeDecoration.HALFTONE -> {
                        // Pontinhos de HQ (meio-tom) em grade.
                        var gy = 14f
                        var row = 0
                        while (gy < h) {
                            var gx = if (row % 2 == 0) 14f else 28f
                            while (gx < w) {
                                drawCircle(
                                    color.copy(alpha = 0.10f),
                                    radius = 3.2f,
                                    center = Offset(gx, gy)
                                )
                                gx += 28f
                            }
                            gy += 28f
                            row++
                        }
                    }
                    ThemeDecoration.VAPOR -> {
                        // Sol listrado + grade neon embaixo.
                        val sunC = Offset(w * 0.5f, h * 0.30f)
                        val sunR = w * 0.26f
                        drawCircle(
                            brush = Brush.verticalGradient(
                                listOf(
                                    Color(0xFFFFD600).copy(alpha = 0.55f),
                                    Color(0xFFFF2E97).copy(alpha = 0.55f)
                                ),
                                startY = sunC.y - sunR, endY = sunC.y + sunR
                            ),
                            radius = sunR, center = sunC
                        )
                        var sy = sunC.y + sunR * 0.15f
                        var gap = 3f
                        while (sy < sunC.y + sunR) {
                            drawRect(
                                Color(0xFF240046).copy(alpha = 0.85f),
                                topLeft = Offset(sunC.x - sunR, sy),
                                size = androidx.compose.ui.geometry.Size(sunR * 2, gap)
                            )
                            sy += gap + 12f
                            gap += 2.5f
                        }
                        // Grade em perspectiva no terço de baixo.
                        val horizon = h * 0.72f
                        var gy = horizon
                        var step = 8f
                        while (gy < h) {
                            drawLine(
                                color.copy(alpha = 0.35f),
                                Offset(0f, gy), Offset(w, gy), 1.6f
                            )
                            gy += step
                            step *= 1.45f
                        }
                        for (i in -6..6) {
                            drawLine(
                                Color(0xFF00E5FF).copy(alpha = 0.28f),
                                Offset(w * 0.5f + i * w * 0.035f, horizon),
                                Offset(w * 0.5f + i * w * 0.16f, h),
                                1.6f
                            )
                        }
                    }
                    ThemeDecoration.LEAVES -> {
                        // Folhas nas bordas e florzinhas amarelas.
                        points.take(52).forEachIndexed { i, (x, y, s) ->
                            // Concentra perto das bordas.
                            val ex = if (x < 0.5f) x * 0.36f else 1f - (1f - x) * 0.36f
                            val c = Offset(ex * w, y * h)
                            val rw = 10f + s * 20f
                            val rh = rw * 0.45f
                            drawOval(
                                color.copy(alpha = 0.14f + s * 0.26f),
                                topLeft = Offset(c.x - rw / 2, c.y - rh / 2),
                                size = androidx.compose.ui.geometry.Size(rw, rh)
                            )
                            if (i % 7 == 0) {
                                drawCircle(
                                    Color(0xFFFFD54F).copy(alpha = 0.55f),
                                    radius = 3.5f + s * 3f,
                                    center = c
                                )
                            }
                        }
                    }
                    ThemeDecoration.FISH -> {
                        // Peixinhos, bolhas e plantas embaixo.
                        points.take(14).forEachIndexed { i, (x, y, s) ->
                            val dir = if (i % 2 == 0) 1f else -1f
                            val fx = wrap(x + dir * ph * (0.15f + s * 0.25f)) * w
                            val fy = (0.12f + y * 0.62f) * h
                            val bw = 22f + s * 26f
                            val bh = bw * 0.45f
                            val fishColor = when (i % 3) {
                                0 -> color
                                1 -> Color(0xFF4DD0A6)
                                else -> Color(0xFF7DD3FC)
                            }
                            drawOval(
                                fishColor.copy(alpha = 0.35f + s * 0.3f),
                                topLeft = Offset(fx - bw / 2, fy - bh / 2),
                                size = androidx.compose.ui.geometry.Size(bw, bh)
                            )
                            val tail = Path().apply {
                                moveTo(fx - dir * bw / 2, fy)
                                lineTo(fx - dir * (bw / 2 + bw * 0.35f), fy - bh * 0.55f)
                                lineTo(fx - dir * (bw / 2 + bw * 0.35f), fy + bh * 0.55f)
                                close()
                            }
                            drawPath(tail, fishColor.copy(alpha = 0.35f + s * 0.3f))
                            drawCircle(
                                Color.White.copy(alpha = 0.8f), radius = 2.2f,
                                center = Offset(fx + dir * bw * 0.28f, fy - bh * 0.12f)
                            )
                        }
                        points.drop(14).take(30).forEach { (x, y, s) ->
                            drawCircle(
                                Color.White.copy(alpha = 0.08f + s * 0.16f),
                                radius = 2f + s * 7f,
                                center = Offset(x * w, wrap(y - ph * (0.3f + s * 0.5f)) * h),
                                style = Stroke(1.2f)
                            )
                        }
                        var px = 8f
                        var pi = 0
                        while (px < w) {
                            val phgt = 40f + (pi % 5) * 16f
                            drawLine(
                                Color(0xFF2E9E6B).copy(alpha = 0.4f),
                                Offset(px, h), Offset(px + 7f, h - phgt), 4f
                            )
                            px += 26f; pi++
                        }
                    }
                    ThemeDecoration.LAVA -> {
                        // Rachaduras de lava e brasas subindo.
                        points.take(22).forEach { (x, y, s) ->
                            val len = 40f + s * 110f
                            val glow = 0.14f + s * 0.3f *
                                (0.7f + 0.3f * sin((s + ph) * 12.56f))
                            drawLine(
                                color.copy(alpha = glow),
                                Offset(x * w, y * h),
                                Offset(x * w + len * 0.4f, y * h + len * 0.3f), 2.6f
                            )
                            drawLine(
                                Color(0xFFFFC400).copy(alpha = glow * 0.8f),
                                Offset(x * w + len * 0.4f, y * h + len * 0.3f),
                                Offset(x * w + len * 0.75f, y * h + len * 0.22f), 2f
                            )
                        }
                        points.drop(22).take(36).forEach { (x, y, s) ->
                            drawCircle(
                                Color(0xFFFF9100).copy(alpha = 0.18f + s * 0.4f),
                                radius = 1.6f + s * 3f,
                                center = Offset(x * w, wrap(y - ph * (0.35f + s * 0.6f)) * h)
                            )
                        }
                    }
                    ThemeDecoration.CANDY -> {
                        // Docinhos e pirulitos pastel.
                        val pastel = listOf(
                            Color(0xFFF48FB1), Color(0xFF80CBC4),
                            Color(0xFFCE93D8), Color(0xFFFFCC80)
                        )
                        points.take(40).forEachIndexed { i, (x, y, s) ->
                            val c = Offset(x * w, wrap(y + ph * 0.08f) * h)
                            val r = 6f + s * 15f
                            drawCircle(
                                pastel[i % 4].copy(alpha = 0.20f + s * 0.28f),
                                radius = r, center = c
                            )
                            drawCircle(
                                Color.White.copy(alpha = 0.35f),
                                radius = r * 0.55f, center = c, style = Stroke(2f)
                            )
                        }
                    }
                    ThemeDecoration.ROPE -> {
                        // Cordas diagonais e estrelinhas de xerife.
                        var rx = -h
                        while (rx < w) {
                            drawLine(
                                color.copy(alpha = 0.10f),
                                Offset(rx, 0f), Offset(rx + h * 0.6f, h), 5f
                            )
                            rx += 90f
                        }
                        points.take(16).forEach { (x, y, s) ->
                            val c = Offset(x * w, y * h)
                            val r = 7f + s * 9f
                            val star = Path()
                            for (k in 0 until 10) {
                                val ang = -Math.PI / 2 + k * Math.PI / 5
                                val rad = if (k % 2 == 0) r else r * 0.45f
                                val px2 = c.x + (rad * kotlin.math.cos(ang)).toFloat()
                                val py2 = c.y + (rad * kotlin.math.sin(ang)).toFloat()
                                if (k == 0) star.moveTo(px2, py2) else star.lineTo(px2, py2)
                            }
                            star.close()
                            drawPath(star, color.copy(alpha = 0.16f + s * 0.26f))
                        }
                    }
                    ThemeDecoration.MAP -> {
                        // Rota tracejada do mapa e X do tesouro.
                        val route = Path().apply {
                            moveTo(w * 0.08f, h * 0.85f)
                            cubicTo(w * 0.3f, h * 0.55f, w * 0.55f, h * 0.75f, w * 0.72f, h * 0.42f)
                            cubicTo(w * 0.82f, h * 0.25f, w * 0.88f, h * 0.3f, w * 0.9f, h * 0.18f)
                        }
                        drawPath(
                            route, color.copy(alpha = 0.4f),
                            style = Stroke(
                                width = 2.6f,
                                pathEffect = androidx.compose.ui.graphics.PathEffect
                                    .dashPathEffect(floatArrayOf(12f, 10f), ph * 44f)
                            )
                        )
                        val tx = w * 0.9f; val ty = h * 0.18f; val tr = 15f
                        drawLine(Color(0xFFB03A2E).copy(alpha = 0.65f),
                            Offset(tx - tr, ty - tr), Offset(tx + tr, ty + tr), 5f)
                        drawLine(Color(0xFFB03A2E).copy(alpha = 0.65f),
                            Offset(tx + tr, ty - tr), Offset(tx - tr, ty + tr), 5f)
                        points.take(26).forEach { (x, y, s) ->
                            drawCircle(
                                color.copy(alpha = 0.10f + s * 0.16f),
                                radius = 3f + s * 9f,
                                center = Offset(x * w, y * h), style = Stroke(1.3f)
                            )
                        }
                    }
                    ThemeDecoration.CIRCUIT -> {
                        // Trilhas de circuito com nós.
                        points.take(30).forEach { (x, y, s) ->
                            val sx = x * w; val sy = y * h
                            val len = 40f + s * 90f
                            val a = 0.12f + s * 0.26f
                            drawLine(color.copy(alpha = a), Offset(sx, sy), Offset(sx + len, sy), 2f)
                            drawLine(color.copy(alpha = a), Offset(sx + len, sy),
                                Offset(sx + len, sy + len * 0.45f), 2f)
                            drawCircle(
                                color.copy(alpha = a + 0.18f), radius = 3.4f,
                                center = Offset(sx + len, sy + len * 0.45f)
                            )
                            drawCircle(
                                Color(0xFF69F0AE).copy(alpha = a), radius = 2.4f,
                                center = Offset(sx, sy)
                            )
                        }
                    }
                    ThemeDecoration.SPARKLES -> {
                        // Brilhinhos de fada e asinhas translúcidas.
                        points.take(44).forEach { (x, y, s) ->
                            val c = Offset(x * w, wrap(y - ph * 0.12f) * h)
                            val r = 5f + s * 11f
                            val a = (0.18f + s * 0.45f) *
                                (0.65f + 0.35f * sin((s + ph) * 12.56f))
                            drawLine(color.copy(alpha = a), Offset(c.x - r, c.y), Offset(c.x + r, c.y), 2f)
                            drawLine(color.copy(alpha = a), Offset(c.x, c.y - r), Offset(c.x, c.y + r), 2f)
                            drawCircle(Color.White.copy(alpha = a), radius = 2f, center = c)
                        }
                        points.drop(44).take(8).forEach { (x, y, s) ->
                            val c = Offset(x * w, y * h)
                            val rw = 26f + s * 30f
                            drawOval(
                                Color.White.copy(alpha = 0.16f),
                                topLeft = Offset(c.x - rw, c.y - rw * 0.35f),
                                size = androidx.compose.ui.geometry.Size(rw, rw * 0.7f)
                            )
                            drawOval(
                                color.copy(alpha = 0.14f),
                                topLeft = Offset(c.x, c.y - rw * 0.35f),
                                size = androidx.compose.ui.geometry.Size(rw, rw * 0.7f)
                            )
                        }
                    }
                    ThemeDecoration.HIERO -> {
                        // Hieróglifos discretos em colunas.
                        val cols = 5
                        for (col in 0 until cols) {
                            val cx = w * (0.1f + col * 0.2f)
                            var gy = h * 0.07f
                            var row = 0
                            while (gy < h * 0.95f) {
                                val a = 0.13f + ((col + row) % 3) * 0.05f
                                when ((col + row) % 4) {
                                    0 -> drawCircle(color.copy(alpha = a), radius = 9f,
                                        center = Offset(cx, gy), style = Stroke(2.2f))
                                    1 -> {
                                        // Ankh simples.
                                        drawCircle(color.copy(alpha = a), radius = 6f,
                                            center = Offset(cx, gy - 8f), style = Stroke(2.2f))
                                        drawLine(color.copy(alpha = a),
                                            Offset(cx, gy - 2f), Offset(cx, gy + 16f), 2.6f)
                                        drawLine(color.copy(alpha = a),
                                            Offset(cx - 9f, gy + 4f), Offset(cx + 9f, gy + 4f), 2.6f)
                                    }
                                    2 -> drawRect(
                                        color.copy(alpha = a),
                                        topLeft = Offset(cx - 10f, gy - 7f),
                                        size = androidx.compose.ui.geometry.Size(20f, 14f),
                                        style = Stroke(2.2f)
                                    )
                                    else -> drawLine(color.copy(alpha = a),
                                        Offset(cx - 11f, gy), Offset(cx + 11f, gy), 2.6f)
                                }
                                gy += 58f; row++
                            }
                        }
                    }
                    ThemeDecoration.SPRAY -> {
                        // Spray colorido e respingos na parede.
                        val spray = listOf(
                            Color(0xFFFF4081), Color(0xFF00E5FF),
                            Color(0xFFFFEA00), Color(0xFF76FF03),
                            Color(0xFFB388FF)
                        )
                        points.take(46).forEachIndexed { i, (x, y, s) ->
                            val c = Offset(x * w, y * h)
                            val r = 8f + s * 34f
                            drawCircle(
                                brush = Brush.radialGradient(
                                    listOf(spray[i % 5].copy(alpha = 0.20f + s * 0.18f),
                                        spray[i % 5].copy(alpha = 0f)),
                                    center = c, radius = r
                                ),
                                radius = r, center = c
                            )
                            drawCircle(
                                spray[(i + 2) % 5].copy(alpha = 0.35f),
                                radius = 1.8f + s * 2.6f,
                                center = Offset(c.x + r * 0.7f, c.y + r * 0.4f)
                            )
                        }
                    }
                    ThemeDecoration.AUTUMN -> {
                        // Folhas de outono caindo.
                        val leafColors = listOf(
                            Color(0xFFE67E22), Color(0xFFB03A3A),
                            Color(0xFFF0B35E), Color(0xFF8A4A2A)
                        )
                        points.take(48).forEachIndexed { i, (x, y, s) ->
                            val c = Offset(
                                (x + 0.04f * sin((s + ph) * 12.56f)) * w,
                                wrap(y + ph * (0.18f + s * 0.35f)) * h
                            )
                            val rw = 12f + s * 20f
                            drawOval(
                                leafColors[i % 4].copy(alpha = 0.20f + s * 0.32f),
                                topLeft = Offset(c.x - rw / 2, c.y - rw * 0.22f),
                                size = androidx.compose.ui.geometry.Size(rw, rw * 0.45f)
                            )
                            drawLine(
                                leafColors[i % 4].copy(alpha = 0.4f),
                                Offset(c.x - rw / 2, c.y), Offset(c.x + rw / 2, c.y), 1.6f
                            )
                        }
                    }
                    ThemeDecoration.NONE -> Unit
                }
}

@Composable
fun ChatTheme(
    themeName: String,
    fontFamily: FontFamily,
    accentHex: String = "",
    customThemes: List<ChatThemeDef> = emptyList(),
    animatedBackground: Boolean = false,
    touchEffect: Boolean = false,
    content: @Composable () -> Unit
) {
    val def = chatThemeDef(themeName, customThemes)
    val accent = parseAccent(accentHex)
    val base = def.colors
    // Temas com degradê/decoração: o fundo das telas fica um
    // pouco translúcido para o fundo do tema aparecer atrás,
    // sem perder a leitura.
    val themedBackground = if (def.gradient != null ||
        def.decoration != ThemeDecoration.NONE
    ) {
        base.background.copy(alpha = 0.86f)
    } else {
        base.background
    }
    val colors = base.copy(
        background = themedBackground,
        primary = accent ?: base.primary,
        onPrimary = if (accent != null) onColorFor(accent) else base.onPrimary
    )
    val body = def.bodyFont ?: fontFamily
    val title = def.titleFont ?: body
    // Letra de mão (Papel) é menor na tela: sobe um pouco.
    val bodyScale = if (def.id == "papel") 1.12f else 1f
    val typography = Typography(
        bodyLarge = TextStyle(
            fontFamily = body, fontSize = (16f * bodyScale).sp,
            lineHeight = (24f * bodyScale).sp
        ),
        bodyMedium = TextStyle(
            fontFamily = body, fontSize = (14.5f * bodyScale).sp,
            lineHeight = (21f * bodyScale).sp
        ),
        bodySmall = TextStyle(
            fontFamily = body, fontSize = (12.5f * bodyScale).sp,
            lineHeight = (17f * bodyScale).sp
        ),
        titleLarge = TextStyle(
            fontFamily = title, fontSize = 22.sp, fontWeight = FontWeight.Bold
        ),
        titleMedium = TextStyle(
            fontFamily = title, fontSize = 17.sp, fontWeight = FontWeight.SemiBold
        ),
        titleSmall = TextStyle(
            fontFamily = title, fontSize = 15.sp, fontWeight = FontWeight.SemiBold
        ),
        labelLarge = TextStyle(
            fontFamily = body, fontSize = 14.sp, fontWeight = FontWeight.SemiBold
        ),
        labelMedium = TextStyle(
            fontFamily = body, fontSize = 12.5.sp, fontWeight = FontWeight.Medium
        ),
        labelSmall = TextStyle(
            fontFamily = body, fontSize = 11.5.sp, fontWeight = FontWeight.Medium
        )
    )
    val corner = def.shapeCornerDp.dp
    val shapes = Shapes(
        extraSmall = RoundedCornerShape(corner / 2),
        small = RoundedCornerShape(corner),
        medium = RoundedCornerShape(corner + 2.dp),
        large = RoundedCornerShape(corner + 6.dp),
        extraLarge = RoundedCornerShape(corner + 12.dp)
    )
    // Barra dos botões do Android acompanha o tema (v3.3):
    // fundo igual ao do tema, ícones escuros nos temas
    // claros e claros nos escuros, em todas as telas.
    val view = LocalView.current
    val barColor = def.gradient?.first() ?: base.background.copy(alpha = 1f)
    val lightBars = def.lightBars
    SideEffect {
        val window = (view.context as? Activity)?.window
            ?: return@SideEffect
        window.navigationBarColor = barColor.toArgb()
        window.statusBarColor = barColor.toArgb()
        WindowCompat.getInsetsController(window, view).apply {
            isAppearanceLightNavigationBars = lightBars
            isAppearanceLightStatusBars = lightBars
        }
    }
    MaterialTheme(colorScheme = colors, typography = typography, shapes = shapes) {
        CompositionLocalProvider(
            LocalChatThemeStyle provides ChatThemeStyle(
                themeId = def.id,
                bubbleCornerDp = def.bubbleCornerDp,
                lightBars = def.lightBars,
                bubbleShape = bubbleShapeFor(def.id),
                cursorColor = if (def.colors.primary == Color.White ||
                    def.colors.primary == Color.Black
                ) def.colors.secondary else def.colors.primary,
                iconColor = if (def.colors.primary == Color.White ||
                    def.colors.primary == Color.Black
                ) def.colors.onSurface else def.colors.primary,
                iconCornerDp = def.shapeCornerDp,
                cursorStyle = cursorStyleFor(def.id)
            )
        ) {
            // Efeito ao tocar (v3.14): quem observa o toque é a
            // caixa PAI, na passagem Initial e sem consumir
            // nada. Na v3.13 a camada do efeito ficava POR CIMA
            // de tudo com pointerInput próprio: no Compose só
            // o filho mais de cima entra no caminho do toque,
            // então os botões embaixo nunca recebiam o toque e
            // ficava só a marquinha (relato dele no aparelho).
            // Pai observando não rouba: botão, rolagem,
            // seleção, composer e controle dela recebem tudo.
            val touchParticles = remember {
                mutableStateListOf<TouchParticle>()
            }
            var touchNowMs by remember { mutableStateOf(0L) }
            LaunchedEffect(touchParticles.size) {
                while (touchParticles.isNotEmpty()) {
                    withFrameMillis { touchNowMs = it }
                    touchParticles.removeAll {
                        touchNowMs - it.startMs > 650
                    }
                }
            }
            Box(
                Modifier.fillMaxSize().then(
                    if (touchEffect) {
                        Modifier.pointerInput(Unit) {
                            awaitPointerEventScope {
                                while (true) {
                                    val event = awaitPointerEvent(
                                        PointerEventPass.Initial
                                    )
                                    event.changes.forEach { change ->
                                        if (change.pressed &&
                                            !change.previousPressed
                                        ) {
                                            if (touchParticles.size > 14) {
                                                touchParticles.removeAt(0)
                                            }
                                            touchParticles.add(
                                                TouchParticle(
                                                    change.position,
                                                    System.currentTimeMillis()
                                                )
                                            )
                                            touchNowMs =
                                                System.currentTimeMillis()
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        Modifier
                    }
                )
            ) {
                ThemeBackground(def, animatedBackground)
                content()
                if (touchEffect && touchParticles.isNotEmpty()) {
                    // Só desenho, sem pointerInput: não entra no
                    // caminho do toque de jeito nenhum.
                    TouchEffectCanvas(
                        particles = touchParticles,
                        nowMs = touchNowMs,
                        color = if (def.colors.primary == Color.White ||
                            def.colors.primary == Color.Black
                        ) def.colors.secondary else def.colors.primary,
                        leaf = bubbleShapeFor(def.id) == "folha"
                    )
                }
            }
        }
    }
}

/** Partícula do efeito ao tocar (v3.14). */
private data class TouchParticle(val pos: Offset, val startMs: Long)

/**
 * Desenho do efeito ao tocar (v3.14): Canvas puro, SEM
 * pointerInput — nunca consome nem bloqueia toque, botão,
 * rolagem ou seleção. Quem observa o toque é a caixa pai em
 * [ChatTheme], na passagem Initial, sem consumir o evento.
 */
@Composable
private fun TouchEffectCanvas(
    particles: List<TouchParticle>,
    nowMs: Long,
    color: Color,
    leaf: Boolean
) {
    Canvas(Modifier.fillMaxSize()) {
        particles.forEach { particle ->
            val age = (nowMs - particle.startMs)
                .coerceIn(0, 650) / 650f
            val alpha = (1f - age) * 0.75f
            val radius = 10f + age * 46f
            drawCircle(
                color.copy(alpha = alpha * 0.35f),
                radius = radius, center = particle.pos
            )
            drawCircle(
                color.copy(alpha = alpha),
                radius = radius, center = particle.pos,
                style = Stroke(width = 2.6f)
            )
            for (k in 0 until 6) {
                val ang = k * Math.PI / 3 + age * 1.2
                val d = radius * (0.75f + age * 0.55f)
                val c = Offset(
                    particle.pos.x +
                        (d * kotlin.math.cos(ang)).toFloat(),
                    particle.pos.y +
                        (d * kotlin.math.sin(ang)).toFloat()
                )
                if (leaf) {
                    drawOval(
                        color.copy(alpha = alpha),
                        topLeft = Offset(c.x - 7f, c.y - 3.5f),
                        size = androidx.compose.ui.geometry
                            .Size(14f, 7f)
                    )
                } else {
                    drawCircle(
                        color.copy(alpha = alpha),
                        radius = 3.2f, center = c
                    )
                }
            }
        }
    }
}
