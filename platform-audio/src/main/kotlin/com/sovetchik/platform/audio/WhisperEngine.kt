package com.sovetchik.platform.audio

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.Process
import android.os.SystemClock
import android.util.Log
import java.util.concurrent.Executors

object WhisperJni {
    init { runCatching { System.loadLibrary("whisper") }; System.loadLibrary("sovetchik_whisper") }

    external fun nativeLoad(path: String): Int
    external fun nativeConfigure(minCtx: Int, pad: Int, maxTokensCap: Int, tempInc: Float)
    external fun nativeLastEncMs(): Long
    external fun nativeLastAudioCtx(): Int
    external fun nativeTranscribe(pcm: ByteArray, sampleRate: Int): String
    external fun nativeSetThreads(threads: Int)
    external fun nativeThreads(): Int
    external fun nativeFree()
}

class WhisperEngine(private val context: Context) {
    private val main = Handler(Looper.getMainLooper())
    private val worker = Executors.newSingleThreadExecutor { r ->
        Thread(r, "sovetchik-whisper").also { it.isDaemon = true }
    }

    @Volatile private var state: WhisperEngineState = WhisperEngineState.NotInstalled
    @Volatile private var loadedPreset: WhisperPreset? = null
    @Volatile private var lastActivityAt: Long = 0L

    private fun resolvePreset(): WhisperPreset {
        val cur = WhisperPresets.current(context)
        if (WhisperModelStore.isInstalled(context, cur)) return cur
        val alt = WhisperPreset.all().firstOrNull { WhisperModelStore.isInstalled(context, it) }
        if (alt != null) {
            WhisperPresets.select(context, alt)
            return alt
        }
        return cur
    }


    fun currentEngineState(): WhisperEngineState {
        val preset = resolvePreset()
        if (!isModelInstalled(preset)) { state = WhisperEngineState.NotInstalled; loadedPreset = null }
        else if (state is WhisperEngineState.NotInstalled) { state = WhisperEngineState.Loading }
        return state
    }

    fun loadedPreset(): WhisperPreset? = loadedPreset
    fun isModelInstalled(preset: WhisperPreset = WhisperPresets.current(context)): Boolean =
        WhisperModelStore.isInstalled(context, preset)

    fun preload(onDone: (() -> Unit)? = null) {
        lastActivityAt = SystemClock.elapsedRealtime()
        val preset = resolvePreset()
        if (!isModelInstalled(preset)) { state = WhisperEngineState.NotInstalled; onDone?.invoke(); return }
        if (state is WhisperEngineState.Ready && loadedPreset == preset) { onDone?.invoke(); return }
        state = WhisperEngineState.Loading
        worker.execute {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            loadLocked(preset)
            main.post { onDone?.invoke() }
        }
    }

    fun selectPreset(preset: WhisperPreset) {
        WhisperPresets.select(context, preset)
        worker.execute {
            runCatching { WhisperJni.nativeFree() }
            loadedPreset = null
            state = if (WhisperModelStore.isInstalled(context, preset)) WhisperEngineState.Loading else WhisperEngineState.NotInstalled
        }
    }

    private fun loadLocked(preset: WhisperPreset): Int {
        val f = WhisperModelStore.modelFile(context, preset)
        runCatching { WhisperJni.nativeConfigure(preset.minAudioCtx, preset.audioCtxPad, preset.maxTokensCap, 0.0f) }
        val rc = runCatching { WhisperJni.nativeLoad(f.absolutePath) }.getOrElse { Log.e(TAG, "nativeLoad exc", it); -2 }
        state = when (rc) {
            0 -> WhisperEngineState.Ready
            -1 -> WhisperEngineState.Unavailable("файл модели не найден")
            else -> WhisperEngineState.Unavailable("движок whisper не загрузился ($rc)")
        }
        if (rc == 0) loadedPreset = preset
        Log.i(TAG, "loadLocked preset=${preset.id} file=${f.name} rc=$rc")
        return rc
    }

    fun transcribe(pcm: ByteArray, onResult: (String) -> Unit) {
        lastActivityAt = SystemClock.elapsedRealtime()
        val preset = resolvePreset()
        if (!isModelInstalled(preset)) { state = WhisperEngineState.NotInstalled; pcm.fill(0); main.post { onResult("") }; return }
        worker.execute {
            runCatching { Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO) }
            if (state !is WhisperEngineState.Ready || loadedPreset != preset) {
                if (loadLocked(preset) != 0) { pcm.fill(0); main.post { onResult("") }; return@execute }
            }
            val text = try { WhisperJni.nativeTranscribe(pcm, SAMPLE_RATE) }
            catch (t: Throwable) { Log.e(TAG, "nativeTranscribe", t); state = WhisperEngineState.Unavailable("ошибка распознавания"); "" }
            finally { pcm.fill(0) }
            WhisperPresets.recordSpeed(context, preset, runCatching { WhisperJni.nativeLastEncMs() }.getOrDefault(0L), runCatching { WhisperJni.nativeLastAudioCtx() }.getOrDefault(0))
            Log.i(TAG, "transcribe text='$text'")
            main.post { onResult(text) }
        }
    }

    fun onIdleTick(nowMs: Long, idleTimeoutMs: Long = IDLE_TIMEOUT_MS) {
        if (state is WhisperEngineState.Ready && lastActivityAt > 0L && nowMs - lastActivityAt >= idleTimeoutMs) free()
    }

    fun free() {
        lastActivityAt = 0L
        worker.execute { runCatching { WhisperJni.nativeFree() }; loadedPreset = null; state = WhisperEngineState.NotInstalled }
    }

    companion object {
        private const val TAG = "SovetchikWhisper"
        const val SAMPLE_RATE = 16000
        const val IDLE_TIMEOUT_MS = 1_800_000L
    }
}
