package com.sovetchik.screen

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.platform.GemmaAnalyzer
import com.sovetchik.platform.LinkAndApkGuard

@Composable
fun ScamCheckScreen(initialSharedText: String = "", onBack: () -> Unit) {
    val ctx = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val gemma = remember { GemmaAnalyzer(ctx) }
    var inputText by remember(initialSharedText) { mutableStateOf(initialSharedText) }
    var aiResult by remember { mutableStateOf<String?>(null) }
    var statusMsg by remember { mutableStateOf<String?>(null) }
    var analyzing by remember { mutableStateOf(false) }

    DisposableEffect(Unit) {
        onDispose { gemma.release() }
    }

    LaunchedEffect(initialSharedText) {
        if (initialSharedText.isNotBlank() && aiResult == null && !analyzing) {
            analyzing = true
            LinkAndApkGuard.analyzeNotification(ctx, "shared.text", "", initialSharedText)
            gemma.analyzeMessageTextAsync(initialSharedText, onStatus = { statusMsg = it }) { res ->
                aiResult = res; statusMsg = null; analyzing = false
            }
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("🔍 Проверка сообщения", fontSize = 26.sp, fontWeight = FontWeight.Bold)
        statusMsg?.let { Card(Modifier.fillMaxWidth()) { Text(it, modifier = Modifier.padding(12.dp), fontSize = 14.sp, color = MaterialTheme.colorScheme.error) } }

        OutlinedButton(
            onClick = {
                val clip = clipboard.getText()?.text.orEmpty()
                if (clip.isNotBlank()) { inputText = clip; aiResult = null }
            },
            modifier = Modifier.fillMaxWidth().height(54.dp),
            shape = RoundedCornerShape(14.dp)
        ) { Text("📋 Вставить скопированный текст", fontSize = 18.sp) }

        OutlinedTextField(
            value = inputText,
            onValueChange = { inputText = it },
            label = { Text("Текст переписки или сообщения", fontSize = 16.sp) },
            minLines = 4, maxLines = 8,
            modifier = Modifier.fillMaxWidth()
        )

        Button(
            onClick = {
                if (inputText.isNotBlank() && !analyzing) {
                    analyzing = true; aiResult = null
                    LinkAndApkGuard.analyzeNotification(ctx, "manual.check", "", inputText)
                    gemma.analyzeMessageTextAsync(inputText, onStatus = { statusMsg = it }) { res ->
                        aiResult = res; statusMsg = null; analyzing = false
                    }
                }
            },
            enabled = inputText.isNotBlank() && !analyzing,
            modifier = Modifier.fillMaxWidth().height(60.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(if (analyzing) "🧠 ИИ работает..." else "Проверить через ИИ", fontSize = 20.sp, fontWeight = FontWeight.SemiBold)
        }

        if (analyzing) LinearProgressIndicator(modifier = Modifier.fillMaxWidth())

        aiResult?.let { res ->
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer)
            ) {
                Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Результат проверки ИИ:", fontSize = 18.sp, fontWeight = FontWeight.Bold)
                    Text(res, fontSize = 17.sp)
                }
            }
        }

        Spacer(Modifier.height(8.dp))
        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp), shape = RoundedCornerShape(16.dp)) {
            Text("На главный экран", fontSize = 20.sp)
        }
    }
}
