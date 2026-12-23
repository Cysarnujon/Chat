package com.cysarnujon.chat.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
fun ChatTheme(themeName: String, fontFamily: FontFamily, content: @Composable () -> Unit) {
    val colors = if (themeName == "branco") BrancoColors else PretoColors
    val typography = Typography(
        bodyLarge = TextStyle(fontFamily = fontFamily, fontSize = 16.sp, lineHeight = 24.sp),
        bodyMedium = TextStyle(fontFamily = fontFamily, fontSize = 14.5.sp, lineHeight = 21.sp),
        titleLarge = TextStyle(fontFamily = fontFamily, fontSize = 22.sp, fontWeight = FontWeight.Bold),
        titleMedium = TextStyle(fontFamily = fontFamily, fontSize = 17.sp, fontWeight = FontWeight.SemiBold),
        labelLarge = TextStyle(fontFamily = fontFamily, fontSize = 14.sp, fontWeight = FontWeight.SemiBold)
    )
    MaterialTheme(colorScheme = colors, typography = typography, content = content)
}
