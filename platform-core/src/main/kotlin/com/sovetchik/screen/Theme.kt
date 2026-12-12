package com.sovetchik.screen

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

enum class OberegPalette {
    ANTISCAM,
    HEALTH
}

val SovetnikTypography = Typography(
    bodyLarge = TextStyle(fontSize = 20.sp),
    headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp)
)

@Composable
fun SovetchikTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    palette: OberegPalette = OberegPalette.ANTISCAM,
    content: @Composable () -> Unit
) {
    val colors = when (palette) {
        OberegPalette.ANTISCAM -> if (darkTheme) {
            darkColorScheme(primary = Color(0xFFBB86FC))
        } else {
            lightColorScheme(primary = Color(0xFF6750A4))
        }
        OberegPalette.HEALTH -> if (darkTheme) {
            darkColorScheme(
                primary = Color(0xFF4DB6AC),
                onPrimary = Color(0xFF003731),
                primaryContainer = Color(0xFF005047),
                onPrimaryContainer = Color(0xFFA7F3EB),
                secondary = Color(0xFF80CBC4),
                secondaryContainer = Color(0xFF1B3A36),
                background = Color(0xFF0E1715),
                surface = Color(0xFF131F1D),
                surfaceVariant = Color(0xFF1E2F2C)
            )
        } else {
            lightColorScheme(
                primary = Color(0xFF00695C),
                onPrimary = Color.White,
                primaryContainer = Color(0xFFB2DFDB),
                onPrimaryContainer = Color(0xFF00251E),
                secondary = Color(0xFF2E7D32),
                secondaryContainer = Color(0xFFDCEEE9),
                onSecondaryContainer = Color(0xFF0B2E29),
                background = Color(0xFFF3F8F6),
                surface = Color(0xFFFFFFFF),
                surfaceVariant = Color(0xFFE2EFEA)
            )
        }
    }
    MaterialTheme(colorScheme = colors, typography = SovetnikTypography, content = content)
}
