package com.sovetchik.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sovetchik.core.common.*
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.util.UUID

class CommonStoreAdapter(ctx: Context, storeName: String = "obereg_common_store") {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs: SharedPreferences = try {
        val mk = MasterKey.Builder(ctx).setKeyScheme(MasterKey.KeyScheme.AES256_GCM).build()
        EncryptedSharedPreferences.create(
            ctx, storeName, mk,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Throwable) {
        ctx.getSharedPreferences(storeName + "_plain", Context.MODE_PRIVATE)
    }

    fun getInstallId(): String {
        val existing = prefs.getString("install_id", null)
        if (!existing.isNullOrBlank()) return existing
        val created = UUID.randomUUID().toString()
        prefs.edit().putString("install_id", created).apply()
        return created
    }

    fun getState(): CommonState {
        val raw = prefs.getString("common_state", null)
        if (raw.isNullOrBlank()) return CommonState(installId = getInstallId())
        return try { json.decodeFromString<CommonState>(raw) } catch (_: Throwable) { CommonState(installId = getInstallId()) }
    }

    fun saveState(state: CommonState) {
        prefs.edit().putString("common_state", json.encodeToString(state)).apply()
    }
}
