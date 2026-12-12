package com.sovetchik.screen

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.core.health.IceCard
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Composable
fun IceCardScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val prefs = remember { ctx.getSharedPreferences("obereg_ice_card", Context.MODE_PRIVATE) }
    val json = remember { Json { ignoreUnknownKeys = true } }
    var card by remember {
        mutableStateOf(
            prefs.getString("ice_json", null)?.let {
                try { json.decodeFromString<IceCard>(it) } catch (_: Throwable) { IceCard() }
            } ?: IceCard()
        )
    }
    var savedMsg by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Экстренная карта (ICE)", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Показывает важные сведения для врачей и близких. Продублируйте их в системную экстренную информацию телефона, чтобы они отображались на экране блокировки.",
            fontSize = 15.sp
        )
        OutlinedTextField(value = card.fullName, onValueChange = { card = card.copy(fullName = it); savedMsg = false }, label = { Text("ФИО") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.bloodType, onValueChange = { card = card.copy(bloodType = it); savedMsg = false }, label = { Text("Группа крови и резус") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.allergies, onValueChange = { card = card.copy(allergies = it); savedMsg = false }, label = { Text("Аллергии и непереносимость") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.conditions, onValueChange = { card = card.copy(conditions = it); savedMsg = false }, label = { Text("Хронические состояния") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.medications, onValueChange = { card = card.copy(medications = it); savedMsg = false }, label = { Text("Постоянные препараты") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = {
                prefs.edit().putString("ice_json", json.encodeToString(card)).apply()
                savedMsg = true
            },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Записать карту", fontSize = 18.sp, fontWeight = FontWeight.Bold) }

        if (savedMsg) Text("Карта записана.", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)

        FilledTonalButton(
            onClick = {
                try {
                    ctx.startActivity(Intent("android.settings.USER_EMERGENCY_INFO").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                } catch (_: Throwable) {
                    try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {}
                }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Открыть системную экстренную информацию", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(54.dp)) { Text("Назад", fontSize = 18.sp) }
    }
}
