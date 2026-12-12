package com.sovetchik.service

import android.app.*
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.BatteryManager
import android.os.Build
import android.os.IBinder
import com.sovetchik.core.common.AlertMessage
import com.sovetchik.core.common.AlertSeverity
import com.sovetchik.core.health.SeniorCheckInPolicy
import com.sovetchik.core.health.SeniorMonitorState
import com.sovetchik.core.health.SeniorTriggerAction
import com.sovetchik.core.store.HealthProfileStore
import com.sovetchik.platform.AlertNotifier
import com.sovetchik.platform.CommonStoreAdapter
import com.sovetchik.platform.SeniorGuardEngine
import com.sovetchik.platform.WearableBridge
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class SeniorGuardService : Service() {
    companion object {
        @Volatile var isRunning = false
        @Volatile var pendingReason: String? = null
        @Volatile var pendingAt: Long = 0L
        @Volatile var morningPromptPending: Boolean = false

        fun todayKey(): String = SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

        fun loadMonitorState(ctx: Context): SeniorMonitorState {
            val p = ctx.getSharedPreferences("obereg_senior_checkin", Context.MODE_PRIVATE)
            val prompted = p.getLong("prompted_at", 0L).takeIf { it > 0L }
            return SeniorMonitorState(
                morningPromptSentAtMs = prompted,
                morningAnsweredTodayKey = p.getString("answered_day", "").orEmpty(),
                lowBatteryAlertedInCycle = p.getBoolean("low_bat_alerted", false)
            )
        }

        fun saveMonitorState(ctx: Context, st: SeniorMonitorState) {
            ctx.getSharedPreferences("obereg_senior_checkin", Context.MODE_PRIVATE).edit()
                .putLong("prompted_at", st.morningPromptSentAtMs ?: 0L)
                .putString("answered_day", st.morningAnsweredTodayKey)
                .putBoolean("low_bat_alerted", st.lowBatteryAlertedInCycle)
                .apply()
        }

        fun answerMorningCheckIn(ctx: Context) {
            val cur = loadMonitorState(ctx)
            saveMonitorState(ctx, cur.copy(morningPromptSentAtMs = null, morningAnsweredTodayKey = todayKey()))
            morningPromptPending = false
        }
    }

    private var engine: SeniorGuardEngine? = null
    private var wearable: WearableBridge? = null
    private var monitorThread: Thread? = null

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == "ACTION_STOP_SENIOR") {
            stopSelf()
            return START_NOT_STICKY
        }

        val ch = "sovetchik_senior_247"
        val nm = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            nm.createNotificationChannel(NotificationChannel(ch, "Контроль удара, чек-ина и батареи", NotificationManager.IMPORTANCE_LOW))
        }
        val pi = PendingIntent.getActivity(this, 301, (packageManager.getLaunchIntentForPackage(packageName) ?: Intent()), PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
        val notif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, ch).setContentTitle("Оберег: контроль 24/7 активен").setContentText("Контроль удара, утреннего чек-ина и заряда батареи").setSmallIcon(android.R.drawable.ic_menu_compass).setContentIntent(pi).build()
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this).setContentTitle("Оберег: контроль 24/7 активен").setSmallIcon(android.R.drawable.ic_menu_compass).build()
        }

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) startForeground(301, notif, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
            else startForeground(301, notif)
        } catch (_: Throwable) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (!isRunning) {
            engine = SeniorGuardEngine(applicationContext) { reason ->
                pendingReason = reason
                pendingAt = System.currentTimeMillis()
                val launch = Intent(applicationContext, (packageManager.getLaunchIntentForPackage(packageName)?.component?.let { Class.forName(it.className) } ?: Any::class.java)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("senior_alarm_reason", reason)
                }
                try { startActivity(launch) } catch (_: Throwable) {}
            }.also { it.start() }

            wearable = WearableBridge(applicationContext) { reason ->
                pendingReason = reason
                pendingAt = System.currentTimeMillis()
                val launch = Intent(applicationContext, (packageManager.getLaunchIntentForPackage(packageName)?.component?.let { Class.forName(it.className) } ?: Any::class.java)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
                    putExtra("senior_alarm_reason", reason)
                }
                try { startActivity(launch) } catch (_: Throwable) {}
            }.also { it.connectSavedIfAny() }

            monitorThread = Thread {
                while (isRunning) {
                    try {
                        runPeriodicCheck(nm, ch, pi)
                        Thread.sleep(60_000L)
                    } catch (_: InterruptedException) { break } catch (_: Throwable) {}
                }
            }.apply { isDaemon = true; start() }
            isRunning = true
        }
        return START_STICKY
    }

    private fun runPeriodicCheck(nm: NotificationManager, ch: String, pi: PendingIntent) {
        val ctx = applicationContext
        val profiles = HealthProfileStore.getActiveProfiles(ctx)
        var st = loadMonitorState(ctx)
        val now = System.currentTimeMillis()
        val hour = Calendar.getInstance().apply { timeInMillis = now }.get(Calendar.HOUR_OF_DAY)
        val today = todayKey()

        val batIntent = ctx.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
        val level = batIntent?.getIntExtra(BatteryManager.EXTRA_LEVEL, -1) ?: -1
        val scale = batIntent?.getIntExtra(BatteryManager.EXTRA_SCALE, 100) ?: 100
        val status = batIntent?.getIntExtra(BatteryManager.EXTRA_STATUS, -1) ?: -1
        val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING || status == BatteryManager.BATTERY_STATUS_FULL
        if (isCharging && st.lowBatteryAlertedInCycle) {
            st = st.copy(lowBatteryAlertedInCycle = false)
            saveMonitorState(ctx, st)
        } else if (level >= 0 && scale > 0) {
            val pct = (level * 100) / scale
            if (SeniorCheckInPolicy.evaluateBattery(profiles, st, pct, isCharging) == SeniorTriggerAction.ALERT_CAREGIVERS_LOW_BATTERY) {
                val caregivers = CommonStoreAdapter(ctx).getState().caregivers
                AlertNotifier.showHighAlertPush(ctx, AlertMessage("bat_$now", AlertSeverity.ATTENTION, "Заряд телефона ниже 15% (осталось $pct%). Напомнили поставить телефон на зарядку.", now), caregivers)
                st = st.copy(lowBatteryAlertedInCycle = true)
                saveMonitorState(ctx, st)
            }
        }

        when (SeniorCheckInPolicy.evaluateCheckIn(profiles, st, now, hour, today)) {
            SeniorTriggerAction.SHOW_MORNING_PROMPT -> {
                st = st.copy(morningPromptSentAtMs = now)
                saveMonitorState(ctx, st)
                morningPromptPending = true
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val promptNotif = Notification.Builder(ctx, ch).setContentTitle("Утренний вопрос Оберега").setContentText("Нажмите «Утро доброе, я в порядке» в приложении").setSmallIcon(android.R.drawable.ic_dialog_info).setContentIntent(pi).setAutoCancel(true).build()
                    nm.notify(302, promptNotif)
                }
            }
            SeniorTriggerAction.ALERT_CAREGIVERS_MISSED_CHECKIN -> {
                val caregivers = CommonStoreAdapter(ctx).getState().caregivers
                AlertNotifier.showHighAlertPush(ctx, AlertMessage("checkin_$now", AlertSeverity.URGENT, "Не ответил на утренний вопрос 20 минут.", now), caregivers)
                st = st.copy(morningPromptSentAtMs = null, morningAnsweredTodayKey = today)
                saveMonitorState(ctx, st)
                morningPromptPending = false
            }
            else -> {}
        }
    }

    override fun onDestroy() {
        isRunning = false
        monitorThread?.interrupt()
        monitorThread = null
        engine?.stop()
        engine = null
        wearable?.disconnect()
        wearable = null
        stopForeground(STOP_FOREGROUND_REMOVE)
        super.onDestroy()
    }
}
