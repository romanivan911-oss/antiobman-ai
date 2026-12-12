package com.sovetchik.screen

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.RiskLevel

// Константа для времени автосворачивания (в миллисекундах)
private const val OVERLAY_COLLAPSE_MS = 60_000L

@Composable
fun InCallBar(
    riskLevel: RiskLevel,
    isExpanded: Boolean,
    onToggleExpand: () -> Unit
) {
    // Определяем цвет уровня риска
    val barColor = when (riskLevel) {
        RiskLevel.CALM -> Color(0xFF4CAF50)  // Зеленый
        RiskLevel.ATTENTION -> Color(0xFFFF9800)  // Оранжевый
        RiskLevel.SUSPICIOUS -> Color(0xFFFF5722)  // Красный
        RiskLevel.HIGH -> Color(0xFFE91E63)  // Пурпурный
    }

    // Высота плашки в dp
    val barHeightDp = 48.dp

    // Сворачиваемая плашка
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(barHeightDp)
            .background(color = barColor)
            .clickable { onToggleExpand() }
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Start
        ) {
            // Эмодзи уровня риска
            val emoji = when (riskLevel) {
                RiskLevel.CALM -> "🟢"
                RiskLevel.ATTENTION -> "🟡"
                RiskLevel.SUSPICIOUS -> "🔴"
                RiskLevel.HIGH -> "💥"
            }
            
            Text(
                text = emoji,
                fontSize = 20.sp,
                modifier = Modifier.padding(end = 8.dp)
            )
            
            // Заголовок уровня риска
            val levelText = when (riskLevel) {
                RiskLevel.CALM -> "СПОКОЙНО"
                RiskLevel.ATTENTION -> "ВНИМАНИЕ"
                RiskLevel.SUSPICIOUS -> "ПОДОЗРИТЕЛЬНО"
                RiskLevel.HIGH -> "ВЫСОКИЙ РИСК"
            }
            
            Text(
                text = levelText,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold,
                color = Color.White
            )
        }
    }
}
