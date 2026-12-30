package com.sovetchik.platform
import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.database.ContentObserver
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
        val t = d10(num); if (t.isEmpty()) return null
        return try {
            ctx.contentResolver.query(ContactsContract.CommonDataKinds.Phone.CONTENT_URI, arrayOf(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME, ContactsContract.CommonDataKinds.Phone.NUMBER), null, null, null)?.use { c ->
                val ni = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.DISPLAY_NAME)
                val pi = c.getColumnIndex(ContactsContract.CommonDataKinds.Phone.NUMBER)
                while (c.moveToNext()) { if (d10(if (pi >= 0) c.getString(pi).orEmpty() else "") == t) return@use if (ni >= 0) c.getString(ni) else "онтакт" }
                null
            }
        } catch (_: Throwable) { null }
    }
    fun registerObserver(onChange: () -> Unit): ContentObserver? {
        if (!ok()) return null
        val o = object : ContentObserver(Handler(Looper.getMainLooper())) { override fun onChange(s: Boolean) { onChange() } }
        ctx.contentResolver.registerContentObserver(ContactsContract.Contacts.CONTENT_URI, true, o)
        return o
    }

    fun resolveContactNames(numbers: Iterable<String>): Map<String, String> {
        val targetMap = mutableMapOf<String, MutableList<String>>()
        for (raw in numbers) {
            val d = raw.filter { it.isDigit() }
            if (d.length >= 7) targetMap.getOrPut(d.takeLast(10)) { mutableListOf() }.add(raw)
        }
        if (targetMap.isEmpty()) return emptyMap()
        val result = mutableMapOf<String, String>()
        for (rawList in targetMap.values) {
            val sample = rawList.first()
            val name = contactName(sample)
            if (name != null) {
                for (raw in rawList) result[raw] = name
            }
        }
        return result
    }
}
