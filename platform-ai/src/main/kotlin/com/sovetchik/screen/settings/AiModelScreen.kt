package com.sovetchik.screen.settings

import android.app.ActivityManager
import android.content.Context
import android.net.Uri
import android.os.StatFs
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class GemmaVariant(
    val id: String, val title: String, val sizeLabel: String,
    val minRamGb: Int, val minBytes: Long, val desc: String, val fileName: String, val url: String
) {
    NONE("none", "Без нейросети (только быстрый код)", "0 МБ", 2, 0L, "Мгновенный поиск по 180 фразам и правилам без нейросети.", "", ""),
    GEMMA3_1B(
        "gemma3_1b", "Gemma 3 1B (Лёгкая и быстрая)", "555 МБ", 4, 450_000_000L,
        "Быстрый анализ на любом смартфоне от 4 ГБ ОЗУ. Ответ за 1.5–2 сек.",
        "gemma3-1b-it-int4.task",
        "https://huggingface.co/URSco/obereg-gemma4/resolve/main/gemma3-1b-it-int4.task"
    ),
    GEMMA4_E2B(
        "gemma4_e2b", "Gemma 4 E2B (Сбалансированная)", "2.59 ГБ", 6, 2_200_000_000L,
        "Понимает скрытый обман без прямых слов (LiteRT-LM). Для смартфонов от 6 ГБ ОЗУ.",
        "gemma-4-E2B-it.litertlm",
        "https://huggingface.co/URSco/obereg-gemma4/resolve/main/gemma-4-E2B-it.litertlm"
    ),
    GEMMA4_E4B(
        "gemma4_e4b", "Gemma 4 E4B (Максимум)", "3.66 ГБ", 8, 3_200_000_000L,
        "Максимальная глубина анализа (LiteRT-LM). Только для телефонов с 8+ ГБ ОЗУ.",
        "gemma-4-E4B-it.litertlm",
        "https://huggingface.co/URSco/obereg-gemma4/resolve/main/gemma-4-E4B-it.litertlm"
    )
}

object AiModelPrefs {
    private const val PREFS = "sovetchik_ai_prefs"
    fun getActive(ctx: Context): GemmaVariant =
        GemmaVariant.entries.firstOrNull { it.id == ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("active", "none") } ?: GemmaVariant.NONE
    fun setActive(ctx: Context, v: GemmaVariant) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("active", v.id).apply()
    fun getHfToken(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("hf_token", "").orEmpty()
    fun setHfToken(ctx: Context, token: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("hf_token", token.trim()).apply()
    fun modelFile(ctx: Context, v: GemmaVariant): File =
        File(File(ctx.filesDir, "models").apply { mkdirs() }, v.fileName)
    fun isInstalled(ctx: Context, v: GemmaVariant): Boolean {
        if (v == GemmaVariant.NONE) return true
        val f = modelFile(ctx, v)
        return f.exists() && f.length() >= v.minBytes
    }
    fun getBackend(ctx: Context): String =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString("backend", "GPU") ?: "GPU"
    fun setBackend(ctx: Context, b: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("backend", b).apply()
    fun getAsrEngine(ctx: Context): String {
        val sp = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = sp.getString("asr_engine", "WHISPER") ?: "WHISPER"
        if (raw == "VOSK") {
            sp.edit().putString("asr_engine", "WHISPER").apply()
            return "WHISPER"
        }
        return raw
    }
    fun setAsrEngine(ctx: Context, e: String) =
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString("asr_engine", e).apply()
}

@Composable
fun AiModelScreen(onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    var active by remember { mutableStateOf(AiModelPrefs.getActive(ctx)) }
    var backend by remember { mutableStateOf(AiModelPrefs.getBackend(ctx)) }
    var asrEngine by remember { mutableStateOf(AiModelPrefs.getAsrEngine(ctx)) }
    var callPromptText by remember { mutableStateOf(AiPromptsStore.getCallPrompt(ctx)) }
    var smsPromptText by remember { mutableStateOf(AiPromptsStore.getSmsPrompt(ctx)) }
    var savedBanner by remember { mutableStateOf(false) }
    var busyFor by remember { mutableStateOf<GemmaVariant?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }

    val ramGb = remember {
        val mi = ActivityManager.MemoryInfo()
        (ctx.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(mi)
        mi.totalMem / 1073741824.0
    }
    val freeGb = remember(tick) { StatFs(ctx.filesDir.absolutePath).availableBytes / 1073741824.0 }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp), contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)) {
                Text("← Назад", fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            }
            Text("Умный анализ (ИИ)", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Card(Modifier.fillMaxWidth()) {
            Column(Modifier.padding(14.dp)) {
                Text(String.format(Locale.US, "ОЗУ: %.1f ГБ • Свободно: %.1f ГБ", ramGb, freeGb), fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Text(if (ramGb < 5.5) "⚠️ Мало ОЗУ — оставьте «Выключено»" else "✅ ОЗУ хватает для нейросети", fontSize = 15.sp, color = if (ramGb < 5.5) Color(0xFFB71C1C) else Color(0xFF1B5E20))
            }
        }
        status?.let { Text(it, color = Color(0xFF1B5E20), fontSize = 16.sp) }
        error?.let { Text(it, color = Color(0xFFB71C1C), fontSize = 16.sp) }
        if (busyFor != null) {
            Text("Загрузка ${busyFor?.title}: ${(progress * 100).toInt()}%", fontSize = 17.sp, fontWeight = FontWeight.Bold)
            LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
        }

        GemmaVariant.entries.forEach { v ->
            val installed = remember(tick) { AiModelPrefs.isInstalled(ctx, v) }
            Card(Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = active == v, onClick = {
                            if (installed) { AiModelPrefs.setActive(ctx, v); active = v; status = "Выбрано: ${v.title}"; error = null }
                            else error = "Сначала установите ${v.title}"
                        })
                        Column(Modifier.weight(1f)) {
                            Text(v.title, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text("${v.sizeLabel} • ОЗУ от ${v.minRamGb} ГБ", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Text(v.desc, fontSize = 15.sp)
                    if (v != GemmaVariant.NONE) {
                        if (installed) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("✅ Установлена", color = Color(0xFF1B5E20), fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                                OutlinedButton(onClick = {
                                    AiModelPrefs.modelFile(ctx, v).delete()
                                    if (active == v) { AiModelPrefs.setActive(ctx, GemmaVariant.NONE); active = GemmaVariant.NONE }
                                    tick++; status = "Модель удалена"
                                }) { Text("Удалить") }
                            }
                        } else if (busyFor == null) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Button(onClick = {
                                    scope.launch {
                                        busyFor = v; progress = 0f; error = null; status = "Подключение..."
                                        val errReason = withContext(Dispatchers.IO) {
                                            try {
                                                val client = OkHttpClient.Builder().connectTimeout(30, TimeUnit.SECONDS).readTimeout(60, TimeUnit.SECONDS).build()
                                                val rb = Request.Builder().url(v.url)
                                                                                                client.newCall(rb.build()).execute().use { r ->
                                                    if (r.code == 401 || r.code == 403) return@withContext "Ошибка HTTP ${r.code}: доступ запрещён (проверьте, что репозиторий Public)"
                                                    if (!r.isSuccessful) return@withContext "Ошибка сервера HTTP ${r.code}"
                                                    val b = r.body ?: return@withContext "Пустой ответ"
                                                    val tot = b.contentLength()
                                                    val dest = AiModelPrefs.modelFile(ctx, v)
                                                    b.byteStream().use { inp -> dest.outputStream().use { out ->
                                                        val buf = ByteArray(65536); var sum = 0L
                                                        while (true) { val n = inp.read(buf); if (n <= 0) break; out.write(buf, 0, n); sum += n; if (tot > 0) progress = sum.toFloat() / tot }
                                                    }}
                                                    if (!dest.exists() || dest.length() < v.minBytes || (tot > 0 && dest.length() < tot)) { dest.delete(); return@withContext "Загрузка оборвалась (${dest.length() / 1048576} МБ). Повторите скачивание при стабильном Wi-Fi." }
                                                    null
                                                }
                                            } catch (e: Throwable) { "Сбой сети: ${e.javaClass.simpleName} (${e.message ?: "проверьте сеть"})" }
                                        }
                                        busyFor = null
                                        if (errReason == null) { AiModelPrefs.setActive(ctx, v); active = v; tick++; status = "Установлена!" }
                                        else { AiModelPrefs.modelFile(ctx, v).delete(); error = errReason }
                                    }
                                }, modifier = Modifier.weight(1f)) { Text("Скачать (${v.sizeLabel})", fontSize = 14.sp) }
                                                            }
                        }
                    }
                }
            }
        }
        Spacer(Modifier.height(4.dp))
        Text("Распознавание речи (Голос → Текст)", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
            listOf(
                "SYSTEM" to "1. Системный ИИ Android (точная речь)",
                "WHISPER" to "2. Офлайн Whisper (полностью без Google)",
                "GEMMA4_AUDIO" to "3. Gemma 4 E4B (усиленный ИИ-анализ речи)"
            ).forEach { (code, label) ->
                FilterChip(
                    selected = asrEngine == code,
                    onClick = {
                        asrEngine = code
                        AiModelPrefs.setAsrEngine(ctx, code)
                        if (code == "GEMMA4_AUDIO" && AiModelPrefs.isInstalled(ctx, GemmaVariant.GEMMA4_E4B)) {
                            AiModelPrefs.setActive(ctx, GemmaVariant.GEMMA4_E4B)
                            active = GemmaVariant.GEMMA4_E4B
                        }
                    },
                    label = { Text(label, fontSize = 15.sp, modifier = Modifier.padding(vertical = 4.dp)) },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Ускоритель вычислений", fontSize = 19.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            listOf("GPU" to "GPU (быстро)", "CPU" to "CPU (совместимость)").forEach { (code, label) ->
                FilterChip(
                    selected = backend == code,
                    onClick = { backend = code; AiModelPrefs.setBackend(ctx, code) },
                    label = { Text(label, fontSize = 15.sp) },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(4.dp))
        Text("Системные инструкции (Промпты ИИ)", fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Text(
            "Здесь задаётся, как нейросеть проверяет телефонные звонки и входящие сообщения. Текст можно изменить под себя.",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedTextField(
            value = callPromptText,
            onValueChange = { callPromptText = it; savedBanner = false },
            label = { Text("1. Промпт: Антимошенник в звонке", fontSize = 14.sp) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = smsPromptText,
            onValueChange = { smsPromptText = it; savedBanner = false },
            label = { Text("2. Промпт: Проверка СМС и сообщений", fontSize = 14.sp) },
            minLines = 3,
            modifier = Modifier.fillMaxWidth()
        )

        if (savedBanner) {
            Text("✅ Инструкции сохранены и сразу применяются в работе!", fontSize = 15.sp, fontWeight = FontWeight.Bold, color = Color(0xFF1B5E20))
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = {
                    AiPromptsStore.setCallPrompt(ctx, callPromptText)
                    AiPromptsStore.setSmsPrompt(ctx, smsPromptText)
                    savedBanner = true
                },
                modifier = Modifier.weight(1.3f).height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Сохранить промпты", fontSize = 16.sp, fontWeight = FontWeight.Bold) }

            OutlinedButton(
                onClick = {
                    callPromptText = AiPromptsStore.DEFAULT_CALL_PROMPT
                    smsPromptText = AiPromptsStore.DEFAULT_SMS_PROMPT
                    AiPromptsStore.setCallPrompt(ctx, callPromptText)
                    AiPromptsStore.setSmsPrompt(ctx, smsPromptText)
                    savedBanner = true
                },
                modifier = Modifier.weight(1f).height(52.dp),
                shape = RoundedCornerShape(14.dp)
            ) { Text("Сбросить", fontSize = 16.sp) }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp)) { Text("Назад", fontSize = 20.sp) }
    }
}
