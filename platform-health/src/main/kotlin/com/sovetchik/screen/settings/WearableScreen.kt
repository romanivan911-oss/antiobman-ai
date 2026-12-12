package com.sovetchik.screen.settings

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.sovetchik.platform.ScannedWatch
import com.sovetchik.platform.WearableBridge
import com.sovetchik.platform.WearableState
import kotlinx.coroutines.delay

@Composable
fun WearableScreen(
    onBack: () -> Unit,
    onTestPulseAlert: () -> Unit = {}
) {
    val ctx = LocalContext.current
    val bridge = remember { WearableBridge(ctx) }
    var scanning by remember { mutableStateOf(false) }
    val foundList = remember { mutableStateListOf<ScannedWatch>() }
    var savedName by remember { mutableStateOf(WearableBridge.getSavedName(ctx)) }
    var status by remember { mutableStateOf(WearableState.statusText) }
    var bpm by remember { mutableIntStateOf(WearableState.lastBpm) }

    val permLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { res ->
        if (res.values.all { it }) {
            foundList.clear()
            scanning = true
            bridge.startScan { dev ->
                if (foundList.none { it.address == dev.address }) foundList.add(dev)
            }
        } else {
            status = "Нужно разрешение Bluetooth для поиска часов"
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            status = WearableState.statusText
            bpm = WearableState.lastBpm
            delay(1000L)
        }
    }

    DisposableEffect(Unit) {
        onDispose {
            bridge.stopScan()
            bridge.disconnect()
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Умные часы и пульс", fontSize = 26.sp, fontWeight = FontWeight.Bold)

        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
        ) {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = if (savedName.isNotBlank()) "Часы: $savedName" else "Часы не выбраны",
                    fontSize = 19.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(text = status, fontSize = 16.sp, color = MaterialTheme.colorScheme.primary)
                if (bpm > 0) {
                    Text(
                        text = "❤️ $bpm уд/мин",
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (bpm < 42 || bpm > 135) Color(0xFFB71C1C) else Color(0xFF1B5E20)
                    )
                }
            }
        }

        if (savedName.isNotBlank()) {
            OutlinedButton(
                onClick = {
                    WearableBridge.clearWatch(ctx)
                    savedName = ""
                    bpm = 0
                    status = "Часы отключены"
                },
                modifier = Modifier.fillMaxWidth().height(54.dp)
            ) { Text("Отвязать часы", fontSize = 18.sp) }
        }

        Button(
            onClick = {
                if (scanning) {
                    bridge.stopScan()
                    scanning = false
                } else {
                    val perms = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        arrayOf(Manifest.permission.BLUETOOTH_SCAN, Manifest.permission.BLUETOOTH_CONNECT)
                    } else {
                        arrayOf(Manifest.permission.ACCESS_FINE_LOCATION)
                    }
                    permLauncher.launch(perms)
                }
            },
            modifier = Modifier.fillMaxWidth().height(58.dp),
            shape = RoundedCornerShape(16.dp)
        ) {
            Text(
                text = if (scanning) "Остановить поиск..." else "⌚ Найти часы рядом",
                fontSize = 20.sp
            )
        }

        Text(
            "Совет: включите на браслете/часах «Трансляция пульса» (Heart Rate Broadcast).",
            fontSize = 14.sp,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        LazyColumn(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(foundList) { dev ->
                Card(
                    modifier = Modifier.fillMaxWidth().clickable {
                        bridge.stopScan()
                        scanning = false
                        WearableBridge.saveWatch(ctx, dev.name, dev.address)
                        savedName = dev.name
                        status = "Сохранено: ${dev.name}. Подключаемся в фоне..."
                    }
                ) {
                    Row(
                        Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(Modifier.weight(1f)) {
                            Text(dev.name, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                            Text(dev.address, fontSize = 14.sp, color = Color.Gray)
                        }
                        Text("Выбрать", fontSize = 16.sp, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        OutlinedButton(onClick = onTestPulseAlert, modifier = Modifier.fillMaxWidth().height(54.dp)) {
            Text("Тест тревоги по пульсу (10 сек)", fontSize = 18.sp)
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(58.dp)) {
            Text("Назад в настройки", fontSize = 20.sp)
        }
    }
}
