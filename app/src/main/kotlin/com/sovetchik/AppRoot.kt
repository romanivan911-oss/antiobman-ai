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
import com.sovetchik.service.AnalysisPipeline
import com.sovetchik.service.AnalysisService
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AppRoot(store: StoreAdapter, context: Context, initialSharedText: String = "") {
    var liveHeardText by remember { mutableStateOf("") }
    val voskAsr = remember { VoskAsr(context) }
    val systemAsr = remember { SystemAsr(context) }
    val overlayCtrl = remember { OverlayController(context) }
    val pipeline = remember {
        AnalysisPipeline(
            store = store,
            audioCapture = AudioCapture(),
            primaryAsr = object : AsrPort {
                override fun start(onPartial: (String) -> Unit): Boolean {
                    val mode = AiModelPrefs.getAsrEngine(context)
                    return if (mode == "VOSK") voskAsr.start(onPartial) else systemAsr.start(onPartial)
                }
                override fun feed(pcm: ShortArray) {
                    if (AiModelPrefs.getAsrEngine(context) == "VOSK") voskAsr.feed(pcm) else systemAsr.feed(pcm)
                }
                override fun stop() {
                    voskAsr.stop()
                    systemAsr.stop()
                }
            },
            fallbackAsr = voskAsr,
            overlay = overlayCtrl,
            netClient = NetClient("https://sovetnik.local", store.getInstallId()),
            enableSpeakerFn = { SpeakerController(context).enableSpeaker() },
            disableSpeakerFn = { SpeakerController(context).disableSpeaker() },
            answerCallFn = { CallAnswerController(context).answerIfRinging() },
            onPushAlert = { block, cgs -> AlertNotifier.showHighAlertPush(context, block, cgs) },
            gemmaAnalyzer = GemmaAnalyzer(context),
            appContext = context,
            onLiveTranscript = { txt -> liveHeardText = txt }
        )
    }
    var state by remember { mutableStateOf(syncBuiltInCategories(store.getAppState()).also { store.saveAppState(it) }) }
    var sharedPayload by remember { mutableStateOf(initialSharedText) }
    var screen by remember { mutableStateOf(when { initialSharedText.isNotBlank() -> "scam_check"; state.onboardingDone -> "main"; else -> "onboarding" }) }
    var catIdx by remember { mutableStateOf(0) }
    var listening by remember { mutableStateOf(false) }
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
                            Manifest.permission.READ_CONTACTS, Manifest.permission.SEND_SMS
                        )
                    )
                    screen = "main"
                }
            }
            "main" -> Column(Modifier.fillMaxSize()) {
                if (listening) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = Color(0xFFE8F5E9)),
                        modifier = Modifier.fillMaxWidth().safeDrawingPadding().padding(horizontal = 16.dp, vertical = 4.dp)
                    ) {
                        Text(
                            if (liveHeardText.isBlank()) "🟢 Защита активна: говорите..." else "🟢 Услышано: $liveHeardText",
                            modifier = Modifier.padding(14.dp),
                            fontSize = 18.sp,
                            fontWeight = FontWeight.Medium,
                            color = Color(0xFF1B5E20)
                        )
                    }
                }
                Box(Modifier.weight(1f)) {
                    MainScreen(
                        caregiversCount = state.caregivers.size,
                        maxCaregivers = MAX_CAREGIVERS,
                        isInCall = true,
                        isListening = listening,
                        onListen = {
                            if (!listening) {
                                try { ContextCompat.startForegroundService(context, Intent(context, AnalysisService::class.java)) } catch (_: Throwable) {}
                                pipeline.startSession(CallRegistry.current() ?: CallContext("Неизвестный", false, null, System.currentTimeMillis(), 0, false))
                                listening = true
                            } else {
                                try { context.stopService(Intent(context, AnalysisService::class.java)) } catch (_: Throwable) {}
                                pipeline.stopSession()
                                state = store.getAppState()
                                overlayCtrl.hide()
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
                            val now = System.currentTimeMillis()
                            val cur = CallRegistry.current()
                            val num = cur?.number ?: "Кнопка SOS"
                            val sosBlock = SummaryBlock("sos_$now", RiskLevel.HIGH, "🆘 СРОЧНАЯ ПОМОЩЬ! Нажата кнопка SOS в приложении «Оберег». Номер: $num", now)
                            val acts = AlertNotifier.showHighAlertPush(context, sosBlock, state.caregivers)
                            alertTitle = "🆘 СИГНАЛ SOS ОТПРАВЛЕН"
                            alertMsg = sosBlock.text + if (acts.isNotEmpty()) "\n\n" + acts.joinToString("\n") else ""
                            state = appendSession(state, SessionRecord("sos_$now", num, now, 0, RiskLevel.HIGH, listOf("manual_sos"), listOf("Нажата кнопка ПОМОЩЬ (SOS)"), acts)).also { store.saveAppState(it) }
                        }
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
                    seniorGuardEnabled = seniorGuardOn,
                    onToggleSeniorGuard = { v ->
                        seniorGuardOn = v
                        context.getSharedPreferences("sovetchik_ui", Context.MODE_PRIVATE).edit().putBoolean("senior_guard", v).apply()
                    },
                    onTestFall = { seniorAlarmReason = "Тест: падение и неподвижность"; screen = "main" },
                    onAiModel = { screen = "ai_model" },
                    onWearable = { screen = "wearable" },
                    onCategories = { screen = "categories" },
                    onCaregivers = { screen = "caregivers" },
                    onPermissions = {
                        try {
                            val intent = Intent(
                                Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                android.net.Uri.parse("package:${context.packageName}")
                            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                            context.startActivity(intent)
                        } catch (_: Throwable) {}
                    },
                    onAccessibilityMic = {
                        context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                    onNotificationAccess = {
                        context.startActivity(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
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
            "ai_model" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) { AiModelScreen { screen = "settings" } }
            "wearable" -> Box(Modifier.fillMaxSize().safeDrawingPadding()) {
                WearableScreen(
                    onBack = {
                        if (seniorGuardOn) {
                            try {
                                context.stopService(Intent(context, AnalysisService::class.java))
                                ContextCompat.startForegroundService(context, Intent(context, AnalysisService::class.java))
                            } catch (_: Throwable) {}
                        }
                        screen = "settings"
                    },
                    onTestPulseAlert = {
                        seniorAlarmReason = "Критический пульс на часах: 148 уд/мин"
                        screen = "main"
                    }
                )
            }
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
                CaregiversScreen(state, { n, c -> state = addCaregiver(state, n, c).also { store.saveAppState(it) } }, { id -> state = removeCaregiver(state, id).also { store.saveAppState(it) } }, { screen = "settings" })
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
