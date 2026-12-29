package com.sovetchik.screen.settings

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.platform.audio.*
import kotlinx.coroutines.*
import java.util.Locale

private const val REPO_URL = "https://huggingface.co/URSco/obereg-gemma4"

@Composable
fun SpeechScreen(whisperEngine: WhisperEngine, onBack: () -> Unit) {
    val ctx = LocalContext.current
    val scope = rememberCoroutineScope()
    val clipboard = LocalClipboardManager.current
    var linkCopied by remember { mutableStateOf(false) }
    var activePreset by remember { mutableStateOf(WhisperPresets.current(ctx)) }
    val recPreset = remember { WhisperPresets.recommend(ctx) }
    var installedIds by remember { mutableStateOf(WhisperPreset.all().filter { WhisperModelStore.isInstalled(ctx, it) }.map { it.id }.toSet()) }
    var downloadingPresetId by remember { mutableStateOf<String?>(null) }
    var downloadPct by remember { mutableIntStateOf(0) }
    var downloadJob by remember { mutableStateOf<Job?>(null) }
    var modelError by remember { mutableStateOf<String?>(null) }
    var tick by remember { mutableIntStateOf(0) }
    var useSystemFallback by remember { mutableStateOf(AiModelPrefs.getAsrEngine(ctx) == "SYSTEM") }

    val diskUsageLine = remember(tick, installedIds) { "Занято: ${WhisperModelStore.totalBytes(ctx) / (1024 * 1024)} МБ из 524 МБ" }
    val deviceSpeedLine = remember(tick, activePreset) {
        WhisperPresets.speedMsPerCtxTok(ctx, activePreset).let { sp ->
            if (sp > 0f) String.format(Locale.US, "Скорость: %.2f мс/токен • Фраза 5 с: ~%d мс", sp, WhisperPresets.estimateFiveSecondsMs(ctx, activePreset)) else ""
        }
    }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
            OutlinedButton(onClick = onBack, shape = RoundedCornerShape(12.dp)) { Text("← Назад", fontSize = 17.sp) }
            Text("Распознавание речи", fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        }
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Модели whisper.cpp", fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Text(REPO_URL, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                OutlinedButton(onClick = { clipboard.setText(AnnotatedString(REPO_URL)); linkCopied = true }, modifier = Modifier.fillMaxWidth()) {
                    Text(if (linkCopied) "Ссылка скопирована" else "Скопировать ссылку")
                }
                WhisperPreset.all().forEach { pr ->
                    val installed = installedIds.contains(pr.id)
                    val selected = activePreset == pr
                    val busy = downloadingPresetId == pr.id
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text((if (selected) "● " else "○ ") + pr.title + (if (recPreset == pr) " ★" else ""), fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium, fontSize = 15.sp, modifier = Modifier.weight(1f))
                            if (installed) {
                                if (!selected) OutlinedButton(onClick = { whisperEngine.selectPreset(pr); activePreset = pr; whisperEngine.preload(); tick++ }, enabled = downloadingPresetId == null) { Text("Выбрать") }
                                Button(onClick = {
                                    WhisperModelStore.delete(ctx, pr)
                                    installedIds = installedIds - pr.id
                                    if (activePreset == pr) whisperEngine.free()
                                    tick++
                                }, enabled = downloadingPresetId == null, colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFD32F2F), contentColor = Color.White)) { Text("Удалить", color = Color.White) }
                            } else if (busy) {
                                OutlinedButton(onClick = { downloadJob?.cancel() }) { Text("$downloadPct% ✕") }
                            } else {
                                Button(onClick = {
                                    modelError = null; downloadPct = 0; downloadingPresetId = pr.id
                                    downloadJob = scope.launch(Dispatchers.IO) {
                                        val out = WhisperModelStore.download(ctx, pr, onProgress = { done, tot ->
                                            downloadPct = if (tot > 0) ((done * 100) / tot).toInt() else 0
                                        }, onCancel = { !isActive })
                                        withContext(Dispatchers.Main) {
                                            downloadingPresetId = null
                                            if (out.ok) {
                                                installedIds = installedIds + pr.id
                                                whisperEngine.selectPreset(pr); activePreset = pr; whisperEngine.preload()
                                                useSystemFallback = false; AiModelPrefs.setAsrEngine(ctx, "WHISPER")
                                                modelError = out.warning; tick++
                                            } else modelError = out.warning ?: "Ошибка скачивания"
                                        }
                                    }
                                }, enabled = downloadingPresetId == null) { Text("Скачать") }
                            }
                        }
                        Text(pr.quality, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
                if (downloadingPresetId != null) LinearProgressIndicator(progress = { downloadPct / 100f }, modifier = Modifier.fillMaxWidth())
                if (modelError != null) Text(modelError!!, fontSize = 13.sp, color = MaterialTheme.colorScheme.error)
                if (diskUsageLine.isNotEmpty()) Text(diskUsageLine, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (deviceSpeedLine.isNotEmpty()) Text(deviceSpeedLine, fontSize = 12.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Card(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(16.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Системное распознавание (резерв)", fontSize = 16.sp, modifier = Modifier.weight(1f))
                Switch(checked = useSystemFallback, onCheckedChange = { checked ->
                    useSystemFallback = checked; AiModelPrefs.setAsrEngine(ctx, if (checked) "SYSTEM" else "WHISPER")
                })
            }
        }
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp)) { Text("Назад", fontSize = 20.sp) }
    }
}
