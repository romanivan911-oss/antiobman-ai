package com.sovetchik.screen.settings

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

@Composable
fun PermissionsScreen() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(16.dp)
    ) {
        Text("Разрешения")
        // Здесь будет реализация экрана разрешений
    }
}

// Функция для получения состояния разрешений
fun permissionState(): List<Pair<String, Boolean>> {
    // Возвращаем список пар: имя разрешения и его состояние (true - есть, false - нет)
    return listOf(
        "READ_CONTACTS" to true,
        "RECORD_AUDIO" to false,
        "MODIFY_AUDIO_SETTINGS" to true,
        "ANSWER_PHONE_CALLS" to false,
        "READ_PHONE_STATE" to true,
        "SYSTEM_ALERT_WINDOW" to false,
        "POST_NOTIFICATIONS" to true,
        "FOREGROUND_SERVICE" to true,
        "FOREGROUND_SERVICE_MICROPHONE" to false,
        "INTERNET" to true,
        "ACCESS_NETWORK_STATE" to true
    )
}
