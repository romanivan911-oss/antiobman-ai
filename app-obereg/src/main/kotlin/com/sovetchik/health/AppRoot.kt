package com.sovetchik.health
import android.Manifest
import android.content.*
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.*
import androidx.core.content.ContextCompat
import com.sovetchik.core.common.*
import com.sovetchik.core.common.CommonConstants.MAX_CAREGIVERS
import com.sovetchik.core.common.CommonState as AppState
import com.sovetchik.core.common.AlertMessage as SummaryBlock
import com.sovetchik.core.common.EventRecord as SessionRecord
import com.sovetchik.core.common.AlertSeverity as RiskLevel
import com.sovetchik.platform.*
import com.sovetchik.screen.*
import com.sovetchik.screen.settings.*
import com.sovetchik.service.SeniorGuardService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
@Composable
fun AppRoot(store: CommonStoreAdapter, context: Context, initialSharedText: String = "") {
    var state by remember { mutableStateOf(store.getState()) }
    var screen by remember { mutableStateOf(if (state.onboardingDone) "main" else "onboarding") }
    var alertMsg by remember { mutableStateOf<String?>(null) }
    var alertTitle by remember { mutableStateOf("🆘 СИГНАЛ SOS ОТПРАВЛЕН") }
    var seniorAlarmReason by remember { mutableStateOf<String?>(null) }
    var seniorGuardOn by remember { mutableStateOf(context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("senior_guard", true)) }
    var sosVisible by remember { mutableStateOf(context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("sos_visible", true)) }
    val rootScope = rememberCoroutineScope()
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}
    LaunchedEffect(seniorGuardOn) {
        val i = Intent(context, SeniorGuardService::class.java)
        if (seniorGuardOn) { try { ContextCompat.startForegroundService(context, i) } catch (_: Throwable) {} }
        else { try { context.stopService(i) } catch (_: Throwable) {} }
        while (seniorGuardOn) { SeniorGuardService.pendingReason?.let { SeniorGuardService.pendingReason = null; seniorAlarmReason = it }; delay(1000L) }
    }
    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            "onboarding" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { Onboarding { state = state.copy(onboardingDone = true).also { store.saveState(it) }; perms.launch(arrayOf(Manifest.permission.RECORD_AUDIO, Manifest.permission.POST_NOTIFICATIONS, Manifest.permission.ACCESS_FINE_LOCATION)); screen = "main" } }
            "main" -> Box(Modifier.fillMaxSize()) {
                MainScreen(state.caregivers.size, MAX_CAREGIVERS, seniorGuardOn, { state = store.getState(); screen = "settings" }, { state = store.getState(); screen = "log" }, { screen = "med_diary" }, sosVisible) {
                    val now = System.currentTimeMillis(); val b = SummaryBlock("sos_$now", RiskLevel.URGENT, "🆘 СРОЧНАЯ ПОМОЩЬ! Нажата кнопка SOS в «Оберег: Забота».", now)
                    val acts = AlertNotifier.showHighAlertPush(context, b, state.caregivers); alertTitle = "🆘 СИГНАЛ SOS ОТПРАВЛЕН"; alertMsg = b.text + if (acts.isNotEmpty()) "\n\n" + acts.joinToString("\n") else ""
                    state = state.copy(events = state.events + SessionRecord("sos_$now", "SOS", now, 0, RiskLevel.URGENT, listOf("manual_sos"), listOf("SOS"), acts)).also { store.saveState(it) }
                }
                alertMsg?.let { msg -> AlertDialog(onDismissRequest = { alertMsg = null }, title = { Text(alertTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C)) }, text = { Text(msg, fontSize = 18.sp) }, confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Понятно", fontSize = 20.sp) } }) }
            }
            "med_diary" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { MedicalDiaryScreen { screen = "main" } }
            "settings" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                SettingsHome(sosVisible, { v -> sosVisible = v; context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("sos_visible", v).apply() }, seniorGuardOn, { v -> seniorGuardOn = v; context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("senior_guard", v).apply() }, { seniorAlarmReason = "Тест: падение и неподвижность"; screen = "main" }, { screen = "ai_model" }, { screen = "wearable" }, { screen = "caregivers" }, { try { context.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (_: Throwable) {} }, { screen = "help" }, { screen = "main" })
            }
            "ai_model" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { HelpScreen { screen = "settings" } }
            "wearable" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { WearableScreen({ if (seniorGuardOn) { try { context.stopService(Intent(context, SeniorGuardService::class.java)); ContextCompat.startForegroundService(context, Intent(context, SeniorGuardService::class.java)) } catch (_: Throwable) {} }; screen = "settings" }, { seniorAlarmReason = "Критический пульс на часах: 148 уд/мин"; screen = "main" }) }
            "caregivers" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { CaregiversScreen(state, { n, c -> state = state.copy(caregivers = CaregiverRules.add(state.caregivers, n, c)).also { store.saveState(it) } }, { id -> state = state.copy(caregivers = CaregiverRules.remove(state.caregivers, id)).also { store.saveState(it) } }, { screen = "settings" }) }
            "log" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { EventLogScreen(state.events, { screen = "main" }, { state = state.copy(events = emptyList()).also { store.saveState(it) } }) }
            "help" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { HelpScreen { screen = "settings" } }
        }
        seniorAlarmReason?.let { reason ->
            SeniorAlarmOverlay(reason = reason, onCancelSafe = { seniorAlarmReason = null }, onTimeoutAlert = {
                val now = System.currentTimeMillis(); val baseText = "🚨 ТРЕВОГА (Охрана 24/7): $reason. Ответа на проверку нет!"
                val block = SummaryBlock("fall_$now", RiskLevel.URGENT, baseText, now); val acts = AlertNotifier.showHighAlertPush(context, block, state.caregivers)
                seniorAlarmReason = null; alertTitle = "🚨 СИГНАЛ ТРЕВОГИ ОТПРАВЛЕН"; alertMsg = baseText + "\n\n🎙️ Идёт анализ обстановки вокруг (7 сек)..."
                rootScope.launch { val rep = AudioHealthVerifier.assessEnvironment(context); val full = "$baseText $rep"; val fb = SummaryBlock("fall_audio_$now", RiskLevel.URGENT, full, System.currentTimeMillis()); val a2 = AlertNotifier.showHighAlertPush(context, fb, state.caregivers); val all = (acts + a2).distinct(); alertMsg = full + if (all.isNotEmpty()) "\n\n" + all.joinToString("\n") else ""; state = state.copy(events = state.events + SessionRecord("fall_$now", "Охрана 24/7", now, 7, RiskLevel.URGENT, listOf("senior_guard"), listOf(reason, rep), all)).also { store.saveState(it) } }
            })
        }
    }
}