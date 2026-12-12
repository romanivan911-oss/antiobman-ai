package com.sovetchik.screen
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
val SovetnikTypography = Typography(bodyLarge = TextStyle(fontSize = 20.sp), headlineLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 32.sp), headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 28.sp), labelLarge = TextStyle(fontWeight = FontWeight.Bold, fontSize = 20.sp))
@Composable fun SovetchikTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) { MaterialTheme(colorScheme = if (darkTheme) darkColorScheme(primary = Color(0xFFBB86FC)) else lightColorScheme(primary = Color(0xFF6750A4)), typography = SovetnikTypography, content = content) }
