package com.sovetchik.platform.audio

import android.content.Context
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit
import kotlin.math.abs

data class DownloadOutcome(val ok: Boolean, val warning: String? = null)

object WhisperSources {
    private const val HF = "https://huggingface.co/URSco/obereg-gemma4/resolve/main/"
    private const val MIRROR = "https://hf-mirror.com/URSco/obereg-gemma4/resolve/main/"

    fun fileName(preset: WhisperPreset): String = when (preset) {
        WhisperPreset.MAX -> "ggml-small-q8_0.bin"
        WhisperPreset.BALANCE -> "ggml-small-q5_1.bin"
        WhisperPreset.FAST -> "ggml-base-q5_1.bin"
        WhisperPreset.MINIMUM -> "ggml-tiny-q5_1.bin"
    }

    fun urls(preset: WhisperPreset): List<String> = fileName(preset).let { listOf(HF + it, MIRROR + it) }
}

object WhisperModelStore {
    private const val DIR = "llm"
    private const val MIN_BYTES = 25L * 1024L * 1024L
    private const val PART_SUFFIX = ".part"

    private val http: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15L, TimeUnit.SECONDS)
            .readTimeout(60L, TimeUnit.SECONDS)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    fun dir(ctx: Context): File = File(ctx.noBackupFilesDir, DIR).also { if (!it.isDirectory) it.mkdirs() }
    fun modelFile(ctx: Context, preset: WhisperPreset): File = File(dir(ctx), preset.fileName)
    fun sizeBytes(ctx: Context, preset: WhisperPreset): Long = modelFile(ctx, preset).takeIf { it.isFile }?.length() ?: 0L
    fun totalBytes(ctx: Context): Long = WhisperPreset.all().sumOf { sizeBytes(ctx, it) }

    fun isInstalled(ctx: Context, preset: WhisperPreset): Boolean {
        val f = modelFile(ctx, preset)
        return f.isFile && f.length() >= MIN_BYTES && hasGgmlMagic(f)
    }

    private fun hasGgmlMagic(f: File): Boolean = runCatching {
        FileInputStream(f).use { ins ->
            val h = ByteArray(4)
            ins.read(h) == 4 && h[0] == 0x6C.toByte() && h[1] == 0x6D.toByte() && h[2] == 0x67.toByte() && h[3] == 0x67.toByte()
        }
    }.getOrDefault(false)

    fun download(ctx: Context, preset: WhisperPreset, onProgress: (Long, Long) -> Unit = { _, _ -> }, onCancel: () -> Boolean = { false }): DownloadOutcome {
        var last = "нет соединения"
        for (url in WhisperSources.urls(preset)) {
            val out = downloadOnce(ctx, preset, url, onProgress, onCancel)
            if (out.ok) return out
            last = out.warning ?: last
            if (onCancel()) return DownloadOutcome(false, "отменено")
        }
        return DownloadOutcome(false, last)
    }

    private fun downloadOnce(ctx: Context, preset: WhisperPreset, url: String, onProgress: (Long, Long) -> Unit, onCancel: () -> Boolean): DownloadOutcome {
        val dst = modelFile(ctx, preset)
        val part = File(dst.parentFile, dst.name + PART_SUFFIX)
        if (part.exists()) part.delete()
        var written = 0L; var magicOk = false
        try {
            val req = Request.Builder().url(url).header("User-Agent", "ursco-antiscam/1.0").build()
            http.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return DownloadOutcome(false, "HTTP ${resp.code}")
                val body = resp.body ?: return DownloadOutcome(false, "пустой ответ")
                val total = body.contentLength().takeIf { it > 0 } ?: 0L
                body.byteStream().use { ins ->
                    FileOutputStream(part).use { out ->
                        val buf = ByteArray(1 shl 16); var read = ins.read(buf)
                        while (read > 0) {
                            if (onCancel()) { part.delete(); return DownloadOutcome(false, "отменено") }
                            if (written == 0L && read >= 4) magicOk = buf[0] == 0x6C.toByte() && buf[1] == 0x6D.toByte() && buf[2] == 0x67.toByte() && buf[3] == 0x67.toByte()
                            out.write(buf, 0, read); written += read
                            onProgress(written, if (total > 0) total else written); read = ins.read(buf)
                        }
                        out.fd.sync()
                    }
                }
            }
        } catch (t: Throwable) { part.delete(); return DownloadOutcome(false, t.message ?: "ошибка сети") }
        if (!magicOk || written < MIN_BYTES) { part.delete(); return DownloadOutcome(false, "неверный файл модели (${preset.wrongModelHint})") }
        if (dst.exists()) dst.delete()
        if (!part.renameTo(dst)) return DownloadOutcome(false, "не удалось сохранить модель")
        val diff = abs(written - preset.expectedBytes).toDouble() / preset.expectedBytes.toDouble()
        val warn = if (diff > 0.05) "Внимание: размер файла отличается от ожидаемого (${preset.wrongModelHint})" else null
        return DownloadOutcome(true, warn)
    }

    fun delete(ctx: Context, preset: WhisperPreset) {
        val f = modelFile(ctx, preset); f.delete(); File(f.parentFile, f.name + PART_SUFFIX).delete()
    }
}
