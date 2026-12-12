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

object IceCardStore {
    private val json = Json { ignoreUnknownKeys = true }

    fun load(ctx: Context): IceCard {
        val raw = ctx.getSharedPreferences("obereg_ice_card", Context.MODE_PRIVATE).getString("ice_json", null) ?: return IceCard()
        return try { json.decodeFromString<IceCard>(raw) } catch (_: Throwable) { IceCard() }
    }

    fun save(ctx: Context, card: IceCard) {
        ctx.getSharedPreferences("obereg_ice_card", Context.MODE_PRIVATE).edit().putString("ice_json", json.encodeToString(card)).apply()
    }
}

@Composable
fun IceCardScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    var card by remember { mutableStateOf(IceCardStore.load(ctx)) }
    var savedMsg by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("Экстренная карта (ICE)", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        Text(
            "Показывает важные сведения для врачей и близких. В профиле «Аллергии, риск анафилаксии» карта и инструкция автоматически уходят вместе с SOS.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        OutlinedTextField(value = card.fullName, onValueChange = { card = card.copy(fullName = it); savedMsg = false }, label = { Text("ФИО") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.bloodType, onValueChange = { card = card.copy(bloodType = it); savedMsg = false }, label = { Text("Группа крови и резус") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.allergies, onValueChange = { card = card.copy(allergies = it); savedMsg = false }, label = { Text("Аллергены и непереносимость") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.autoInjectorExpiry, onValueChange = { card = card.copy(autoInjectorExpiry = it); savedMsg = false }, label = { Text("Автоинжектор и срок годности (напр. 10.2027)") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.bystanderInstructions, onValueChange = { card = card.copy(bystanderInstructions = it); savedMsg = false }, label = { Text("Инструкция для окружающих при реакции") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.voiceCodeWord, onValueChange = { card = card.copy(voiceCodeWord = it); savedMsg = false }, label = { Text("Кодовое голосовое слово SOS") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.conditions, onValueChange = { card = card.copy(conditions = it); savedMsg = false }, label = { Text("Хронические состояния") }, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(value = card.medications, onValueChange = { card = card.copy(medications = it); savedMsg = false }, label = { Text("Постоянные препараты") }, modifier = Modifier.fillMaxWidth())

        Button(
            onClick = { IceCardStore.save(ctx, card); savedMsg = true },
            modifier = Modifier.fillMaxWidth().height(54.dp)
        ) { Text("Записать карту", fontSize = 18.sp, fontWeight = FontWeight.Bold) }

        if (savedMsg) Text("Карта записана.", fontSize = 15.sp, color = MaterialTheme.colorScheme.primary)

        FilledTonalButton(
            onClick = {
                try { ctx.startActivity(Intent("android.settings.USER_EMERGENCY_INFO").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
                catch (_: Throwable) { try { ctx.startActivity(Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {} }
            },
            modifier = Modifier.fillMaxWidth().height(52.dp)
        ) { Text("Открыть системную экстренную информацию", fontSize = 15.sp, fontWeight = FontWeight.SemiBold) }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Назад", fontSize = 18.sp) }
    }
}
