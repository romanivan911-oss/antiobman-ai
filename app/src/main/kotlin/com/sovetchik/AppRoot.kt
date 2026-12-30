package com.sovetchik

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sovetchik.core.*
import com.sovetchik.core.Constants.MAX_CAREGIVERS
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.tokens
import com.sovetchik.core.score.evaluateState
import com.sovetchik.core.store.*
import com.sovetchik.core.summary.SummaryBuilder
import com.sovetchik.platform.*
import com.sovetchik.screen.*
import com.sovetchik.screen.settings.*
import com.sovetchik.service.AnalysisService
import com.sovetchik.service.PipelineState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppRoot(store: StoreAdapter, context: Context, initialSharedText: String = "") {
    var liveHeardText by remember { mutableStateOf(PipelineState.liveText) }
    val whisperEngine = remember { com.sovetchik.platform.audio.WhisperEngine(context) }
    var state by remember { mutableStateOf(syncBuiltInCategories(store.getAppState()).also { store.saveAppState(it) }) }
    var sharedPayload by remember { mutableStateOf(initialSharedText) }
    var screen by remember { mutableStateOf(when { initialSharedText.isNotBlank() -> "scam_check"; state.onboardingDone -> "main"; else -> "onboarding" }) }
    var catIdx by remember { mutableStateOf(0) }
    var listening by remember { mutableStateOf(PipelineState.isRunning) }
    LaunchedEffect(Unit) {
        while (true) {
            val nowRun = PipelineState.isRunning
            if (listening && !nowRun) {
                state = store.getAppState()
            }
            listening = nowRun
            liveHeardText = PipelineState.liveText
            delay(350L)
        }
    }
    var alertMsg by remember { mutableStateOf<String?>(null) }
    var seniorAlarmReason by remember { mutableStateOf<String?>(null) }
    var seniorGuardOn by remember { mutableStateOf(false && context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("senior_guard", true)) }
    val rootScope = rememberCoroutineScope()
    var alertTitle by remember { mutableStateOf("🔴 ТРЕВОГА (тест)") }
    var sosVisible by remember { mutableStateOf(context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).getBoolean("sos_visible", true)) }
    val perms = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) {}

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        when (screen) {
            "onboarding" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                Onboarding {
                    state = state.copy(onboardingDone = true).also { store.saveAppState(it) }
                    perms.launch(
                        arrayOf(
                            Manifest.permission.RECORD_AUDIO,
                            Manifest.permission.POST_NOTIFICATIONS,
                                                        Manifest.permission.READ_PHONE_STATE, Manifest.permission.READ_CALL_LOG,
                            Manifest.permission.READ_CONTACTS, Manifest.permission.SEND_SMS, Manifest.permission.CALL_PHONE
                        )
                    )
                    screen = "main"
                }
            }
            "main" -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (listening || com.sovetchik.service.PipelineState.isTrustedContact) Color(0xFFE8F5E9) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier.fillMaxWidth().height(74.dp).padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Box(Modifier.fillMaxSize().padding(horizontal = 14.dp), contentAlignment = androidx.compose.ui.Alignment.CenterStart) {
                        Text(
                            text = when {
                                com.sovetchik.service.PipelineState.isTrustedContact -> "🛡️ Разговор с контактом — алармы отключены"
                                !listening -> "🛡️ Нажмите «Слушать рядом» для проверки речи"
                                liveHeardText.isBlank() -> "🟢 Защита активна: говорите..."
                                else -> "🟢 Услышано: $liveHeardText"
                            },
                            maxLines = 2,
                            overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Medium,
                            color = if (listening || com.sovetchik.service.PipelineState.isTrustedContact) Color(0xFF1B5E20) else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    MainScreen(
                        caregiversCount = state.caregivers.size,
                        maxCaregivers = MAX_CAREGIVERS,
                        canListen = true,
                        isListening = listening,
                        onListen = {
                            if (!listening) {
                                AnalysisService.startManual(context)
                                listening = true
                            } else {
                                AnalysisService.stop(context)
                                liveHeardText = ""
                                listening = false
                            }
                        },
                        onSettings = { state = store.getAppState(); screen = "settings" },
                        onLog = { state = store.getAppState(); screen = "log" },
                        onMedDiary = { screen = "med_diary" },
                        onScamCheck = { sharedPayload = ""; screen = "scam_check" },
                        sosEnabled = sosVisible,
                        onSos = {
                            val activeCgs = com.sovetchik.core.policy.activePhoneCaregivers(state.caregivers)
                            if (activeCgs.isEmpty()) {
                                screen = "caregivers"
                            } else {
                                val now = System.currentTimeMillis()
                                val num = CallRegistry.current()?.number ?: "Кнопка SOS"
                                val sosBlock = SummaryBlock("sos_$now", RiskLevel.HIGH, "🆘 СРОЧНАЯ ПОМОЩЬ! Нажата кнопка SOS в приложении «АнтиОбман ИИ». Номер: $num", now)
                                alertTitle = "🆘 ВЫЗОВ БЛИЗКИХ (SOS)"
                                alertMsg = "Сбрасываем вызов и звоним: ${activeCgs.joinToString(", ") { it.name }}..."
                                SosCaller.startSosSequence(context, state.caregivers, sosBlock) { resText, acts ->
                                    rootScope.launch {
                                        alertTitle = "🆘 ИТОГ ВЫЗОВА SOS"
                                        alertMsg = resText
                                        state = appendSession(store.getAppState(), SessionRecord("sos_$now", num, now, 0, RiskLevel.HIGH, listOf("manual_sos"), listOf("Нажата кнопка ПОМОЩЬ (SOS)"), acts)).also { store.saveAppState(it) }
                                    }
                                }
                            }
                        },
                        onAddCaregiver = { screen = "caregivers" }
                    )
                }
                alertMsg?.let { msg ->
                    AlertDialog(
                        onDismissRequest = { alertMsg = null },
                        title = { Text(alertTitle, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = Color(0xFFB71C1C)) },
                        text = { Text(msg, fontSize = 18.sp) },
                        confirmButton = { TextButton(onClick = { alertMsg = null }) { Text("Понятно", fontSize = 20.sp) } }
                    )
                }
            }
            "settings" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                SettingsHome(
                    sosEnabled = sosVisible,
                    onToggleSos = { v ->
                        sosVisible = v
                        context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("sos_visible", v).apply()
                    },
                    onCategories = { screen = "categories" },
                    onCaregivers = { screen = "caregivers" },
                    onSpeech = { screen = "speech" },
                    onAiModel = { screen = "ai_model" },
                    onPermissions = { screen = "permissions" },
                    onPhoneSettings = { screen = "phone_settings" },
                    onHelp = { screen = "help" },
                    onTestAlert = {
                        val now = System.currentTimeMillis()
                        val ctx = CallContext("+79001112233", false, null, now - 45000L, 45, false)
                        val hits = match(state.categories, tokens("продиктуйте код из смс"), now)
                        val risk = evaluateState(ctx, hits, state.categories)
                        val sumBlock = SummaryBuilder.buildIfNeeded(ctx, risk, state.categories, now)
                        alertTitle = "🔴 ТРЕВОГА (тест)"; alertMsg = sumBlock?.text ?: risk.adviceRu
                        val acts = if (sumBlock != null) AlertNotifier.showHighAlertPush(context, sumBlock, state.caregivers) else emptyList()
                        state = appendSession(state, SessionRecord("t_$now", ctx.number, ctx.startedAt, 45, risk.level, hits.map { it.categoryId }, hits.map { it.phrase }, acts)).also { store.saveAppState(it) }
                        screen = "main"
                    },
                    onBack = { screen = "main" }
                )
            }
            "speech" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { SpeechScreen(whisperEngine) { screen = "settings" } }
            "permissions" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { PermissionsScreen { screen = "settings" } }
            "phone_settings" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { PhoneSettingsScreen { screen = "settings" } }
            "ai_model" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { AiModelScreen { screen = "settings" } }
            "categories" -> Column(Modifier.fillMaxSize().safeDrawingPadding()) {
                Box(Modifier.weight(1f)) {
                    CategoriesScreen(state, { i -> state = state.copy(categories = state.categories.mapIndexed { idx, c -> if (idx == i) c.copy(enabled = !c.enabled) else c }).also { store.saveAppState(it) } }, { i -> catIdx = i; screen = "cat_detail" })
                }
                OutlinedButton(onClick = { screen = "settings" }, modifier = Modifier.fillMaxWidth().padding(16.dp).height(60.dp)) { Text("Назад", fontSize = 20.sp) }
            }
            "cat_detail" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                state.categories.getOrNull(catIdx)?.let { cat ->
                    CategoryDetail(cat, { screen = "categories" }, { w -> state = state.copy(categories = state.categories.mapIndexed { i, c -> if (i == catIdx) c.copy(userTriggers = c.userTriggers + w) else c }).also { store.saveAppState(it) } }, { w -> state = state.copy(categories = state.categories.mapIndexed { i, c -> if (i == catIdx) c.copy(userTriggers = c.userTriggers - w) else c }).also { store.saveAppState(it) } })
                } ?: run { screen = "categories" }
            }
            "caregivers" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                CaregiversScreen(com.sovetchik.core.common.CommonState(caregivers = state.caregivers), { n, c -> state = addCaregiver(state, n, c).also { store.saveAppState(it) } }, { id -> state = removeCaregiver(state, id).also { store.saveAppState(it) } }, { screen = "settings" })
            }
            "med_diary" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { Unit }
            "scam_check" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { ScamCheckScreen(initialSharedText = sharedPayload) { sharedPayload = ""; screen = "main" } }
            "help" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { HelpScreen { screen = "settings" } }
            "log" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                LogScreen(state, { screen = "main" }, { state = state.copy(sessions = emptyList()).also { store.saveAppState(it) } })
            }
        }
            }
}
