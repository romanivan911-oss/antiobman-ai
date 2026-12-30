package com.sovetchik.platform

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.ContactsContract
import androidx.core.content.ContextCompat

class ContactsAdapter(private val ctx: Context) {
    private fun d10(r: String) = r.filter { it.isDigit() }.takeLast(10)
    private fun ok() = ContextCompat.checkSelfPermission(ctx, Manifest.permission.READ_CONTACTS) == PackageManager.PERMISSION_GRANTED

    fun isContact(num: String): Boolean = contactName(num) != null

    fun contactName(num: String): String? {
        if (!ok()) return null
        val t = d10(num); if (t.length < 7) return null
        return try {
            val lookupUri = Uri.withAppendedPath(ContactsContract.PhoneLookup.CONTENT_FILTER_URI, Uri.encode(num))
            ctx.contentResolver.query(lookupUri, arrayOf(ContactsContract.PhoneLookup.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    val ni = c.getColumnIndex(ContactsContract.PhoneLookup.DISPLAY_NAME)
                    (if (ni >= 0) c.getString(ni) else null)?.takeIf { it.isNotBlank() } ?: "Контакт"
                } else null
            }
        } catch (_: Throwable) {
            resolveContactNames(listOf(num))[num]
        }
    }

    fun resolveContactNames(numbers: Iterable<String>): Map<String, String> {
        if (!ok()) return emptyMap()
        val targetMap = mutableMapOf<String, MutableList<String>>()
        for (raw in numbers) {
            val t = d10(raw)
            if (t.length >= 7) targetMap.getOrPut(t) { mutableListOf() }.add(raw)
        }
        if (targetMap.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        try {
            ctx.contentResolver.query(
                ContactsContract.CommonDataKinds.Phone.CONTENT_URI,
                arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER),
                null,
                null,
                null
            )?.use { c ->
                val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                val expected = targetMap.values.sumOf { it.size }
                while (c.moveToNext() && result.size < expected) {
                    val key = d10(if (pi >= 0) c.getString(pi).orEmpty() else "")
                    if (key.length < 7) continue
                    val matchedRaws = targetMap[key] ?: continue
                    val name = (if (ni >= 0) c.getString(ni) else null)?.takeIf { it.isNotBlank() } ?: "Контакт"
                    for (raw in matchedRaws) {
                        result.putIfAbsent(raw, name)
                    }
                }
            }
        } catch (_: Throwable) {}
        return result
    }

    fun registerObserver(onChange: () -> Unit): ContentObserver? {
        if (!ok()) return null
        return runCatching {
            val o = object : ContentObserver(Handler(Looper.getMainLooper())) {
                override fun onChange(s: Boolean) { onChange() }
            }
            ctx.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, o)
            o
        }.getOrNull()
    }

    fun unregisterObserver(observer: ContentObserver?) {
        if (observer != null) {
            runCatching { ctx.contentResolver.unregisterContentObserver(observer) }
        }
    }
}
