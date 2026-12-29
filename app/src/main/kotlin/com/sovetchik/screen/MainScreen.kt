package com.sovetchik.screen

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
    canListen: Boolean = true,
    isListening: Boolean = false,
    onListen: () -> Unit = {},
    onSettings: () -> Unit = {},
    onLog: () -> Unit = {},
    onMedDiary: () -> Unit = {},
    onScamCheck: () -> Unit = {},
    sosEnabled: Boolean = true,
    onSos: () -> Unit = {},
    onAddCaregiver: () -> Unit = {}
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
            Spacer(Modifier.weight(1f))
            Text("АнтиОбман ИИ", fontSize = 26.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(4.dp))
            Text(
                text = when {
                    isListening -> "Слушаю рядом..."
                    canListen -> "Автозащита включена"
                    else -> "Ожидаю звонок"
                },
                fontSize = 20.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Доверенные лица: $caregiversCount из $maxCaregivers",
                fontSize = 16.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.weight(1f))

            if (caregiversCount == 0) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFFFFF8E1)),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .clickable { onAddCaregiver() }
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(horizontal = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "⚠️ Не выбрано ни одного доверенного лица. Нажмите, чтобы добавить.",
                            color = Color(0xFF8D6E00),
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Medium,
                            textAlign = TextAlign.Center
                        )
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            if (sosEnabled) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(76.dp)
                        .clip(RoundedCornerShape(18.dp))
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
                            fontSize = 22.sp,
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
                Spacer(Modifier.height(12.dp))
            }

            Button(
                onClick = onListen,
                enabled = canListen,
                modifier = Modifier.fillMaxWidth().height(76.dp),
                shape = RoundedCornerShape(18.dp)
            ) {
                androidx.compose.foundation.Canvas(modifier = Modifier.size(38.dp)) {
                    val w = size.width
                    val h = size.height
                    val path = androidx.compose.ui.graphics.Path().apply {
                        moveTo(w * 0.5f, h * 0.04f)
                        lineTo(w * 0.12f, h * 0.21f)
                        lineTo(w * 0.12f, h * 0.46f)
                        cubicTo(w * 0.12f, h * 0.69f, w * 0.28f, h * 0.90f, w * 0.5f, h * 0.96f)
                        cubicTo(w * 0.72f, h * 0.90f, w * 0.88f, h * 0.69f, w * 0.88f, h * 0.46f)
                        lineTo(w * 0.88f, h * 0.21f)
                        close()
                    }
                    drawPath(path = path, color = if (isListening) Color(0xFF69F0AE) else Color.White)
                }
                Spacer(Modifier.width(10.dp))
                Text(
                    text = if (isListening) "Остановить" else "Слушать рядом",
                    fontSize = 22.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }

            Spacer(Modifier.height(10.dp))
            Text(
                text = "Для стационарного телефона на громкой или разговора у двери. Запись не ведётся.",
                fontSize = 15.sp,
                lineHeight = 20.sp,
                textAlign = TextAlign.Center,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(Modifier.height(14.dp))
            OutlinedButton(
                onClick = onSettings,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Настройки", fontSize = 19.sp) }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onScamCheck,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("🔍 Проверить сообщение", fontSize = 19.sp) }

            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onLog,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                shape = RoundedCornerShape(16.dp)
            ) { Text("Журнал", fontSize = 19.sp) }


            Spacer(Modifier.height(10.dp))
            Text(
                text = "Разработчик: URSco • 2026",
                fontSize = 13.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f)
            )
            Spacer(Modifier.height(10.dp))
        }
    }
}
