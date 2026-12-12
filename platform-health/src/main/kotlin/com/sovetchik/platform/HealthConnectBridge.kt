package com.sovetchik.platform

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.result.contract.ActivityResultContract
import androidx.health.connect.client.HealthConnectClient
import androidx.health.connect.client.PermissionController
import androidx.health.connect.client.permission.HealthPermission
import androidx.health.connect.client.records.OxygenSaturationRecord
import androidx.health.connect.client.records.StepsRecord
import androidx.health.connect.client.request.AggregateRequest
import androidx.health.connect.client.request.ReadRecordsRequest
import androidx.health.connect.client.time.TimeRangeFilter
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.temporal.ChronoUnit

object HealthConnectBridge {

    val REQUIRED_PERMISSIONS = setOf(
        HealthPermission.getReadPermission(OxygenSaturationRecord::class),
        HealthPermission.getReadPermission(StepsRecord::class)
    )

    @Volatile var lastSpo2Percent: Double? = null
        private set
    @Volatile var lastSpo2Timestamp: Instant? = null
        private set
    @Volatile var todayStepsCount: Long? = null
        private set

    fun isAvailable(context: Context): Boolean {
        return HealthConnectClient.getSdkStatus(context) == HealthConnectClient.SDK_AVAILABLE
    }

    fun getRequestPermissionsContract(): ActivityResultContract<Set<String>, Set<String>> {
        return PermissionController.createRequestPermissionResultContract()
    }

    suspend fun hasPermissions(context: Context): Boolean {
        if (!isAvailable(context)) return false
        val client = HealthConnectClient.getOrCreate(context)
        val granted = client.permissionController.getGrantedPermissions()
        return granted.containsAll(REQUIRED_PERMISSIONS)
    }

    fun openHealthConnectSettings(context: Context) {
        val intent = Intent("androidx.health.ACTION_HEALTH_CONNECT_SETTINGS").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        try {
            context.startActivity(intent)
        } catch (_: Exception) {
            val market = Intent(
                Intent.ACTION_VIEW,
                Uri.parse("market://details?id=com.google.android.apps.healthdata")
            ).apply { addFlags(Intent.FLAG_ACTIVITY_NEW_TASK) }
            runCatching { context.startActivity(market) }
        }
    }

    /**
     * Обновляет кэш SpO2 (за последние 24 часа) и шагов (с 00:00 текущих суток).
     */
    suspend fun syncLatestVitals(context: Context): Pair<Double?, Long?> {
        if (!hasPermissions(context)) return Pair(null, null)
        val client = HealthConnectClient.getOrCreate(context)
        val now = Instant.now()

        // 1. Чтение последнего SpO2 за последние 24 часа
        val spo2Response = runCatching {
            client.readRecords(
                ReadRecordsRequest(
                    recordType = OxygenSaturationRecord::class,
                    timeRangeFilter = TimeRangeFilter.between(now.minus(24, ChronoUnit.HOURS), now)
                )
            )
        }.getOrNull()

        val latestSpo2 = spo2Response?.records?.maxByOrNull { it.time }
        if (latestSpo2 != null) {
            lastSpo2Percent = latestSpo2.percentage.value
            lastSpo2Timestamp = latestSpo2.time
        }

        // 2. Агрегация шагов с начала текущего дня (убирает дубли от телефона и часов)
        val startOfDay = LocalDate.now().atStartOfDay(ZoneId.systemDefault()).toInstant()
        val stepsResponse = runCatching {
            client.aggregate(
                AggregateRequest(
                    metrics = setOf(StepsRecord.COUNT_TOTAL),
                    timeRangeFilter = TimeRangeFilter.between(startOfDay, now)
                )
            )
        }.getOrNull()

        val steps = stepsResponse?.get(StepsRecord.COUNT_TOTAL)
        if (steps != null) {
            todayStepsCount = steps
        }

        return Pair(lastSpo2Percent, todayStepsCount)
    }

    /**
     * Проверка критического снижения сатурации (< 92%) для тревоги.
     */
    fun isCriticalHypoxia(): Boolean {
        val spo2 = lastSpo2Percent ?: return false
        val time = lastSpo2Timestamp ?: return false
        val isFresh = ChronoUnit.MINUTES.between(time, Instant.now()) <= 30
        return isFresh && spo2 < 92.0
    }
}
