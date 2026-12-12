package com.sovetchik.core.store
import com.sovetchik.platform.WearableBridge
import com.sovetchik.platform.HealthConnectBridge

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

@Serializable
data class HealthEntry(
    val id: String,
    val timestampMs: Long,
    val sys: Int,
    val dia: Int,
    val pulse: Int,
    val note: String = "",
    val spo2: Double? = null,
    val hrvRmssd: Double? = null,
    val stressLevel: String? = null,
    val steps: Long? = null
)

@Serializable
data class MedicationEntry(
    val id: String,
    val timestampMs: Long,
    val name: String,
    val dose: String = ""
)

object MedicalDiaryStore {
    private const val PREFS = "sovetchik_med_diary"
    private const val KEY = "entries_json"
    private const val MED_KEY = "meds_json"
    private val json = Json { ignoreUnknownKeys = true }

    fun loadAll(ctx: Context): List<HealthEntry> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY, null) ?: return emptyList()
        return try { json.decodeFromString<List<HealthEntry>>(raw).sortedByDescending { it.timestampMs } } catch (_: Throwable) { emptyList() }
    }

    fun addEntry(ctx: Context, entry: HealthEntry): List<HealthEntry> {
        val updated = (listOf(entry) + loadAll(ctx)).take(300)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.encodeToString(updated)).apply()
        return updated
    }

    fun removeEntry(ctx: Context, id: String): List<HealthEntry> {
        val updated = loadAll(ctx).filterNot { it.id == id }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(KEY, json.encodeToString(updated)).apply()
        return updated
    }

    fun loadMeds(ctx: Context): List<MedicationEntry> {
        val raw = ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(MED_KEY, null) ?: return emptyList()
        return try { json.decodeFromString<List<MedicationEntry>>(raw).sortedByDescending { it.timestampMs } } catch (_: Throwable) { emptyList() }
    }

    fun addMed(ctx: Context, med: MedicationEntry): List<MedicationEntry> {
        val updated = (listOf(med) + loadMeds(ctx)).take(300)
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MED_KEY, json.encodeToString(updated)).apply()
        return updated
    }

    fun removeMed(ctx: Context, id: String): List<MedicationEntry> {
        val updated = loadMeds(ctx).filterNot { it.id == id }
        ctx.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putString(MED_KEY, json.encodeToString(updated)).apply()
        return updated
    }
}
