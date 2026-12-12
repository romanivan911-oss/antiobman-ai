package com.sovetchik.core.store

import android.content.Context
import com.sovetchik.core.health.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.SetSerializer
import kotlinx.serialization.json.Json

object HealthProfileStore {
    private val json = Json { ignoreUnknownKeys = true }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("obereg_health_profiles", Context.MODE_PRIVATE)

    fun getActiveProfiles(ctx: Context): Set<HealthProfile> {
        val raw = prefs(ctx).getString("active_profiles", null)
        if (raw.isNullOrBlank()) return setOf(HealthProfile.SENIOR)
        return try {
            val loaded = json.decodeFromString(SetSerializer(HealthProfile.serializer()), raw)
            loaded.ifEmpty { setOf(HealthProfile.SENIOR) }
        } catch (_: Throwable) {
            setOf(HealthProfile.SENIOR)
        }
    }

    fun setActiveProfiles(ctx: Context, profiles: Set<HealthProfile>) {
        val nonEmpty = profiles.ifEmpty { setOf(HealthProfile.SENIOR) }
        prefs(ctx).edit().putString("active_profiles", json.encodeToString(SetSerializer(HealthProfile.serializer()), nonEmpty)).apply()
    }

    fun getMedications(ctx: Context): List<MedicationItem> {
        val raw = prefs(ctx).getString("medications", null) ?: return emptyList()
        return try { json.decodeFromString(ListSerializer(MedicationItem.serializer()), raw) } catch (_: Throwable) { emptyList() }
    }

    fun saveMedications(ctx: Context, items: List<MedicationItem>) {
        prefs(ctx).edit().putString("medications", json.encodeToString(ListSerializer(MedicationItem.serializer()), items)).apply()
    }

    fun getMeasurements(ctx: Context): List<Measurement> {
        val raw = prefs(ctx).getString("measurements", null) ?: return emptyList()
        return try { json.decodeFromString(ListSerializer(Measurement.serializer()), raw) } catch (_: Throwable) { emptyList() }
    }

    fun addMeasurement(ctx: Context, m: Measurement): List<Measurement> {
        val updated = (getMeasurements(ctx) + m).takeLast(500)
        prefs(ctx).edit().putString("measurements", json.encodeToString(ListSerializer(Measurement.serializer()), updated)).apply()
        return updated
    }
}
