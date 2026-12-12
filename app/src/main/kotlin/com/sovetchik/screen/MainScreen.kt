package com.sovetchik.screen


import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

@Composable
fun MainScreen(
    caregiversCount: Int = 0,
    maxCaregivers: Int = 3,
    isInCall: Boolean = true,
    isListening: Boolean = false,
    onListen: () -> Unit = {},
    onSettings: () -> Unit = {},
    onLog: () -> Unit = {},
    onMedDiary: () -> Unit = {},
    onScamCheck: () -> Unit = {},
    sosEnabled: Boolean = true,
    onSos: () -> Unit = {}
) {
    val haptic = LocalHapticFeedback.current
    var holding by remember { mutableStateOf(false) }
    val fill by animateFloatAsState(
        targetValue = if (holding) 1f else 0f,
        animationSpec = tween(durationMillis = if (holding) 2000 else 150, easing = LinearEasing),
        label = "sosFill"
    )

    LaunchedEffect(holding) {
        if (holding) {
            delay(2000L)
            if (holding) {
                haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                holding = false
                onSos()
            }
        }
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = WindowInsets.safeDrawing
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(Modifier.height(16.dp))
            Text("Оберег • Антимошенник", fontSize = 28.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            Text(
                text = when {
                    isListening -> "Слушаю разговор"
                    isInCall -> "Автозащита включена"
                    else -> "Ожидаю звонок"
                },
                fontSize = 22.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = "Опекуны: $caregiversCount из $maxCaregivers",
                fontSize = 18.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.weight(1f))

            if (sosEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(78.dp)
                        .clip(RoundedCornerShape(20.dp))
                        .background(Color(0xFFC62828))
                        .pointerInput(Unit) {
                            detectTapGestures(
                                onPress = {
                                    holding = true
                                    tryAwaitRelease()
                                    holding = false
                                }
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxHeight()
                            .fillMaxWidth(fill)
                            .align(Alignment.CenterStart)
                            .background(Color(0xFF8E0000))
                    )
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = if (holding) "Удерживайте..." else "🆘 ПОМОЩЬ (SOS)",
                            fontSize = 23.sp,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = "Нажмите и держите 2 секунды",
                            fontSize = 14.sp,
                            color = Color.White.copy(alpha = 0.9f)
                        )
                    }
                }
                Spacer(Modifier.height(14.dp))
            }

            Button(
                onClick = onListen,
                enabled = isInCall,
                modifier = Modifier.fillMaxWidth().heightIn(min = 84.dp),
                shape = RoundedCornerShape(20.dp)
            ) {
                Text(
                    text = if (isListening) "Остановить проверку" else "Проверить сейчас вручную",
                    fontSize = 23.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(12.dp))
            Text(
                text = if (isInCall) "При звонке защита включится сама. Нажмите «Динамик» во время разговора."
                else "Кнопка станет активной, когда пойдёт звонок",
                fontSize = 16.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(24.dp))
            OutlinedButton(
                onClick = onSettings,
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Настройки", fontSize = 20.sp) }

            if (false) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onMedDiary,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("❤️ Дневник давления", fontSize = 20.sp) }
            } else {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onScamCheck,
                    modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                    shape = RoundedCornerShape(16.dp)
                ) { Text("🔍 Проверить сообщение", fontSize = 20.sp) }
            }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLog,
                modifier = Modifier.fillMaxWidth().heightIn(min = 58.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Журнал", fontSize = 20.sp) }
            Spacer(Modifier.height(20.dp))
        }
    }
}
