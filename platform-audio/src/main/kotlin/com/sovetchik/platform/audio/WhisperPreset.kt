package com.sovetchik.platform.audio

import android.app.ActivityManager
import android.content.Context
import java.io.File

enum class WhisperPreset(
    val id: String, val title: String, val quality: String, val fileName: String,
    val expectedBytes: Long, val approxMb: Int, val minAudioCtx: Int,
    val audioCtxPad: Int, val maxTokensCap: Int, val wrongModelHint: String
) {
    MAX("max", "Максимум", "small · q8_0 · 252 МБ — лучшее качество", "whisper_small_q8.bin", 264_464_607L, 252, 256, 16, 384, "нужен ggml-small-q8_0.bin (264 464 607 байт)"),
    BALANCE("balance", "Баланс", "small · q5_1 · 181 МБ", "whisper_small_q5.bin", 190_085_487L, 181, 256, 16, 384, "нужен ggml-small-q5_1.bin (190 085 487 байт)"),
    FAST("fast", "Быстро", "base · q5_1 · 59 МБ — качество среднее", "whisper_base_q5.bin", 59_707_625L, 59, 128, 16, 320, "нужен ggml-base-q5_1.bin (59 707 625 байт)"),
    MINIMUM("minimum", "Минимум", "tiny · q5_1 · 32 МБ — текст часто с ошибками", "whisper_tiny_q5.bin", 32_152_673L, 32, 96, 16, 256, "нужен ggml-tiny-q5_1.bin (32 152 673 байт)");

    companion object {
        fun byId(id: String?): WhisperPreset = values().firstOrNull { it.id == id } ?: BALANCE
        fun all(): List<WhisperPreset> = values().toList()
    }
}

data class DeviceProfile(val ramGb: Int, val bigCores: Int) {
    val isStrong: Boolean get() = ramGb >= 6 && bigCores >= 4
    val isWeak: Boolean get() = ramGb < 4 || bigCores <= 2
}

object WhisperPresets {
    private const val PREF = "whisper_preset"
    private const val KEY_ID = "id"

    fun detect(context: Context): DeviceProfile {
        val am = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val mi = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(mi)
        return DeviceProfile((mi.totalMem / (1024L * 1024L * 1024L)).toInt(), bigCores())
    }

    fun bigCores(): Int {
        val freqs = (0 until 8).map { cpu ->
            runCatching { File("/sys/devices/system/cpu/cpu$cpu/cpufreq/cpuinfo_max_freq").readText().trim().toLongOrNull() ?: 0L }.getOrDefault(0L)
        }
        val max = freqs.maxOrNull() ?: 0L
        if (max <= 0L) return 4
        return freqs.count { it > 0 && it * 10 >= max * 7 }.coerceIn(1, 4)
    }

    fun recommend(context: Context): WhisperPreset = detect(context).let {
        when { it.isWeak -> WhisperPreset.MINIMUM; it.isStrong -> WhisperPreset.BALANCE; else -> WhisperPreset.FAST }
    }

    fun current(context: Context): WhisperPreset {
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val id = sp.getString(KEY_ID, null) ?: recommend(context).also { sp.edit().putString(KEY_ID, it.id).apply() }.id
        return WhisperPreset.byId(id)
    }

    fun select(context: Context, preset: WhisperPreset) { context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putString(KEY_ID, preset.id).apply() }

    fun recordSpeed(context: Context, preset: WhisperPreset, encMs: Long, audioCtx: Int) {
        if (encMs <= 0 || audioCtx <= 0) return
        val sp = context.getSharedPreferences(PREF, Context.MODE_PRIVATE)
        val key = "hist_${preset.id}"
        val prev = sp.getString(key, "").orEmpty().split(',').mapNotNull { it.toFloatOrNull() }
        val next = (prev + (encMs.toFloat() / audioCtx)).takeLast(5)
        sp.edit().putString(key, next.joinToString(",")).apply()
    }

    fun speedMsPerCtxTok(context: Context, preset: WhisperPreset = current(context)): Float {
        val vals = context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getString("hist_${preset.id}", "").orEmpty()
            .split(',').mapNotNull { it.toFloatOrNull() }.sorted()
        return if (vals.isEmpty()) 0f else vals[vals.size / 2]
    }

    fun estimateFiveSecondsMs(context: Context, preset: WhisperPreset = current(context)): Int =
        speedMsPerCtxTok(context, preset).let { if (it <= 0f) 0 else (it * 266f).toInt() }

    fun shouldSuggestMax(context: Context): Boolean {
        val sp = speedMsPerCtxTok(context, current(context))
        return sp > 0f && sp < 4.0f && WhisperModelStore.isInstalled(context, WhisperPreset.MAX)
    }
}
