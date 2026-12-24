package com.cysarnujon.chat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import android.app.Activity
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font as GoogleFontEntry
import androidx.compose.ui.text.googlefonts.GoogleFont
import androidx.compose.ui.unit.sp
import com.cysarnujon.chat.R
import com.cysarnujon.chat.data.FONTS

val PretoColors = darkColorScheme(
    primary = Color.White,
    onPrimary = Color.Black,
    background = Color.Black,
    onBackground = Color(0xFFF5F5F7),
    surface = Color(0xFF17171A),
    onSurface = Color(0xFFF5F5F7),
    surfaceVariant = Color(0xFF1F1F23),
    onSurfaceVariant = Color(0xFFA1A1AA),
    outline = Color(0xFF2A2A30),
    error = Color(0xFFFF6B6B)
)

val BrancoColors = lightColorScheme(
    primary = Color(0xFF111114),
    onPrimary = Color.White,
    background = Color.White,
    onBackground = Color(0xFF111114),
    surface = Color(0xFFF0F0F2),
    onSurface = Color(0xFF111114),
    surfaceVariant = Color(0xFFE7E7EA),
    onSurfaceVariant = Color(0xFF5F5F68),
    outline = Color(0xFFDCDCE0),
    error = Color(0xFFD92D20)
)

private fun darkVariant(
    background: Color, surface: Color, surfaceVariant: Color, outline: Color
) = darkColorScheme(
    primary = Color.White, onPrimary = Color.Black,
    background = background, onBackground = Color(0xFFF5F5F7),
    surface = surface, onSurface = Color(0xFFF5F5F7),
    surfaceVariant = surfaceVariant, onSurfaceVariant = Color(0xFFA8B0BC),
    outline = outline, error = Color(0xFFFF6B6B)
)

val AzulColors = darkVariant(Color(0xFF0A1220), Color(0xFF14213A), Color(0xFF1B2C4D), Color(0xFF2A3F66))
val VerdeColors = darkVariant(Color(0xFF0A1710), Color(0xFF14261B), Color(0xFF1B3324), Color(0xFF2A4A36))
val RoxoColors = darkVariant(Color(0xFF150E24), Color(0xFF221740), Color(0xFF2D2054), Color(0xFF40306E))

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

@Composable
fun ChatTheme(
    themeName: String,
    fontFamily: FontFamily,
    accentHex: String = "",
    content: @Composable () -> Unit
) {
    val base = when (themeName) {
        "branco" -> BrancoColors
        "azul" -> AzulColors
        "verde" -> VerdeColors
        "roxo" -> RoxoColors
        else -> PretoColors
    }
    val accent = parseAccent(accentHex)
    val colors = if (accent != null) {
        base.copy(primary = accent, onPrimary = onColorFor(accent))
    } else base
    val typography = Typography(
        bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 14.5.sp, lineHeight = 21.sp),
        titleLarge = TextStyle(fontFamily = fontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = fontFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    )
    // Barra dos botões do Android acompanha o tema (v3.3 —
    // captura dele: app no branco e a barra embaixo preta).
    // Fundo da barra de navegação e da barra de status iguais
    // ao fundo do tema escolhido, com ícones escuros no tema
    // claro e claros nos escuros, em todas as telas.
    val view = LocalView.current
    val barColor = colors.background
    val lightBars = themeName == "branco"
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
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
