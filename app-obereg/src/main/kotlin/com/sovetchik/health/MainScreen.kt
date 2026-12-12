package com.sovetchik.health

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import kotlinx.coroutines.delay

@Composable
fun MainScreen(
    caregiversCount: Int = 0, maxCaregivers: Int = 3, seniorGuardOn: Boolean = true,
    onSettings: () -> Unit = {}, onLog: () -> Unit = {}, onMedDiary: () -> Unit = {},
    sosEnabled: Boolean = true, onSos: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    val fill by animateFloatAsState(if (holding) 1f else 0f, tween(if (holding) 2000 else 150, easing = LinearEasing), label = "sosFill")
    LaunchedEffect(holding) {
        if (holding) { delay(2000L); if (holding) { haptic.performHapticFeedback(HapticFeedbackType.LongPress); holding = false; onSos() } }
    }
    Scaffold(containerColor = MaterialTheme.colorScheme.background, contentWindowInsets = WindowInsets.safeDrawing) { inner ->
        Column(Modifier.fillMaxSize().padding(inner).padding(horizontal = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(16.dp))
            Text("Оберег • Забота", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(if (seniorGuardOn) "Охрана 24/7 активна" else "Охрана 24/7 выключена", fontSize = 22.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(6.dp))
            Text("Близкие: $caregiversCount из $maxCaregivers", fontSize = 18.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.weight(1f))
            if (sosEnabled) {
                Box(Modifier.fillMaxWidth().height(84.dp).clip(RoundedCornerShape(20.dp)).background(Color(0xFFC62828)).pointerInput(Unit) { detectTapGestures(onPress = { holding = true; tryAwaitRelease(); holding = false }) }, contentAlignment = Alignment.Center) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(fill).align(Alignment.CenterStart).background(Color(0xFF8E0000)))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(if (holding) "Удерживайте..." else "🆘 ПОМОЩЬ (SOS)", fontSize = 23.sp, fontWeight = FontWeight.Bold, color = Color.White)
                        Text("Нажмите и держите 2 секунды", fontSize = 14.sp, color = Color.White.copy(alpha = 0.9f))
                    }
                }
                Spacer(Modifier.height(14.dp))
            }
            Button(onClick = onMedDiary, modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp), shape = RoundedCornerShape(20.dp)) {
                Text("❤️ Дневник давления и пульса", fontSize = 22.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
            Spacer(Modifier.height(24.dp))
            OutlinedButton(onClick = onSettings, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(16.dp)) { Text("Настройки", fontSize = 20.sp) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(onClick = onLog, modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp), shape = RoundedCornerShape(16.dp)) { Text("Журнал событий", fontSize = 20.sp) }
            Spacer(Modifier.height(20.dp))
        }
    }
}
