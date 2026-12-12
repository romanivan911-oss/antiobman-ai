package com.sovetchik.screen.settings

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import com.sovetchik.core.common.CommonState as AppState
import com.sovetchik.platform.FamilySecretGuard
import com.sovetchik.core.common.CommonConstants.MAX_CAREGIVERS
import com.sovetchik.core.common.CaregiverRules

private data class ContactItem(val name: String, val phone: String)

private fun normPhone(raw: String): String {
    val t = raw.trim()
    val d = t.filter { it.isDigit() }
    if (d.isEmpty()) return t
    return when {
        d.length == 11 && d.startsWith("8") -> "+7" + d.substring(1)
        d.length == 11 && d.startsWith("7") -> "+$d"
        d.length == 10 -> "+7$d"
        t.startsWith("+") -> "+$d"
        else -> d
    }
}

private fun findContacts(ctx: Context, query: String): List<ContactItem> {
    val q = query.trim()
    if (q.length < 2) return emptyList()
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return emptyList()
    val out = mutableListOf<ContactItem>()
    val seen = mutableSetOf<String>()
    val proj = arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER)
    try {
        ctx.contentResolver.query(
            ContactsContract.CommonDataKinds.Phone.CONTENT_URI, proj,
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} LIKE ?", arrayOf("%$q%"),
            "${ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME} ASC"
        )?.use { c ->
            val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
            val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
            while (c.moveToNext() && out.size < 5) {
                val n = if (ni >= 0) c.getString(ni)?.trim().orEmpty() else ""
                val p = if (pi >= 0) normPhone(c.getString(pi).orEmpty()) else ""
                if (n.isNotEmpty() && p.any { it.isDigit() } && seen.add("$n|$p")) out.add(ContactItem(n, p))
            }
        }
    } catch (_: Throwable) {}
    return out
}

private fun readPickedContact(ctx: Context, uri: Uri): ContactItem? {
    if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) != PackageManager.PERMISSION_GRANTED) return null
    try {
        ctx.contentResolver.query(uri, arrayOf(ContactsContract.Contacts._ID, ContactsContract.Contacts.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val id = c.getString(0) ?: return null
                val name = c.getString(1)?.trim().orEmpty()
                ctx.contentResolver.query(
                    ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                    arrayOf(ContactsContract.CommonDataKinds.Phone.NUMBER),
                    "${ContactsContract.CommonDataKinds.Phone.CONTACT_ID} = ?", arrayOf(id), null
                )?.use { pc ->
                    if (pc.moveToFirst()) {
                        val p = normPhone(pc.getString(0).orEmpty())
                        if (p.any { it.isDigit() }) return ContactItem(name, p)
                    }
                }
            }
        }
    } catch (_: Throwable) {}
    return null
}

@Composable
fun CaregiversScreen(state: AppState, onAdd: (String, String) -> Unit, onRemove: (String) -> Unit, onBack: () -> Unit) {
    val ctx = LocalContext.current
    var name by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("") }
    var err by remember { mutableStateOf<String?>(null) }
    var secretWord by remember { mutableStateOf(FamilySecretGuard.getSecretWord(ctx)) }
    var secretSaved by remember { mutableStateOf(false) }
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED)
    }

    val matches = remember(name, hasPerm) { if (hasPerm) findContacts(ctx, name) else emptyList() }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickContact()) { uri ->
        val item = uri?.let { readPickedContact(ctx, it) }
        if (item != null) { name = item.name; phone = item.phone; err = null }
        else if (uri != null) err = "У контакта не указан номер телефона"
    }
    val askPerm = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        hasPerm = ok
        if (ok) picker.launch(null) else err = "Нет доступа к контактам"
    }

    Column(Modifier.fillMaxSize().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Близкие (${state.caregivers.size} из $MAX_CAREGIVERS)", fontSize = 28.sp, fontWeight = FontWeight.Bold)
        Card(
            modifier = Modifier.fillMaxWidth(),
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f))
        ) {
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🔑 Семейный пароль (от схемы «родственник в ДТП»)", fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = secretWord,
                        onValueChange = { secretWord = it; secretSaved = false },
                        label = { Text("Кодовое слово (напр. Подсолнух)", fontSize = 14.sp) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = { FamilySecretGuard.setSecretWord(ctx, secretWord); secretSaved = true },
                        modifier = Modifier.height(56.dp)
                    ) { Text(if (secretSaved) "✅" else "Сохранить", fontSize = 16.sp) }
                }
            }
        }
        if (CaregiverRules.canAdd(state.caregivers)) {
            OutlinedButton(
                onClick = { if (hasPerm) picker.launch(null) else askPerm.launch(Manifest.permission.READ_CONTACTS) },
                modifier = Modifier.fillMaxWidth().height(56.dp)
            ) { Text("📒 Выбрать из телефонной книги", fontSize = 18.sp) }

            OutlinedTextField(
                value = name,
                onValueChange = { v ->
                    name = v; err = null
                    findContacts(ctx, v).firstOrNull { it.name.equals(v.trim(), true) }?.let { phone = it.phone }
                },
                label = { Text("Имя (как в контактах, например: Мария)", fontSize = 17.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            if (matches.isNotEmpty() && !matches.any { it.name.equals(name.trim(), true) && it.phone == phone }) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Найдено в контактах (нажмите):", fontSize = 14.sp, color = MaterialTheme.colorScheme.primary)
                    matches.forEach { m ->
                        Card(
                            modifier = Modifier.fillMaxWidth().clickable { name = m.name; phone = m.phone; err = null },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f))
                        ) {
                            Row(Modifier.fillMaxWidth().padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(m.name, fontSize = 17.sp, fontWeight = FontWeight.Bold)
                                Text(m.phone, fontSize = 17.sp)
                            }
                        }
                    }
                }
            }

            OutlinedTextField(
                value = phone,
                onValueChange = { phone = it; err = null },
                label = { Text("Телефон (подставится сам или +7...)", fontSize = 17.sp) },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )

            err?.let { Text(it, color = Color(0xFFB71C1C), fontSize = 16.sp) }

            Button(
                onClick = {
                    val clean = normPhone(phone)
                    when {
                        name.isBlank() -> err = "Введите имя или выберите из контактов"
                        clean.count { it.isDigit() } < 7 -> err = "Введите номер телефона (например: +79001234567)"
                        else -> { onAdd(name.trim(), clean); name = ""; phone = ""; err = null }
                    }
                },
                modifier = Modifier.fillMaxWidth().height(60.dp)
            ) { Text("Добавить близкого", fontSize = 20.sp) }
        }

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(state.caregivers) { cg ->
                Card(Modifier.fillMaxWidth()) {
                    Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Column(Modifier.weight(1f)) {
                            Text(cg.name, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                            Text("Телефон: ${cg.chatId}", fontSize = 18.sp)
                        }
                        TextButton(onClick = { onRemove(cg.id) }) { Text("Удалить", fontSize = 18.sp) }
                    }
                }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.fillMaxWidth().height(60.dp)) {
            Text("Назад", fontSize = 20.sp)
        }
    }
}
