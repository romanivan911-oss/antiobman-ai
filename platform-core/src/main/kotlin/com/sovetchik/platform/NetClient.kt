package com.sovetchik.platform

import com.sovetchik.core.common.Caregiver
import com.sovetchik.core.common.AlertMessage as SummaryBlock
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.util.concurrent.TimeUnit

@Serializable
data class AlertPayload(
    val installId: String,
    val sessionId: String,
    val level: String,
    val text: String,
    val createdAt: Long,
    val chatIds: List<String>
)

@Serializable
data class OutboxData(val items: List<AlertPayload> = emptyList())

class OutboxQueue(private val file: File) {
    private val json = Json { ignoreUnknownKeys = true }
    private val maxItems = 20
    private val ttlMs = 24 * 60 * 60 * 1000L

    @Synchronized
    fun enqueue(item: AlertPayload, now: Long = System.currentTimeMillis()) {
        val list = load(now).toMutableList()
        if (list.any { it.sessionId == item.sessionId && it.level == item.level }) return
        list.add(item)
        save(list.takeLast(maxItems))
    }

    @Synchronized
    fun load(now: Long = System.currentTimeMillis()): List<AlertPayload> {
        if (!file.exists()) return emptyList()
        return try {
            json.decodeFromString(OutboxData.serializer(), file.readText())
                .items.filter { now - it.createdAt <= ttlMs }
        } catch (_: Throwable) {
            emptyList()
        }
    }

    @Synchronized
    fun remove(item: AlertPayload) {
        val rest = load().filterNot { it.sessionId == item.sessionId && it.level == item.level }
        save(rest)
    }

    private fun save(list: List<AlertPayload>) {
        file.parentFile?.mkdirs()
        file.writeText(json.encodeToString(OutboxData.serializer(), OutboxData(list)))
    }
}

class NetClient(
    private val baseUrl: String,
    private val installId: String,
    private val outbox: OutboxQueue? = null
) {
    private val json = Json { ignoreUnknownKeys = true }
    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    fun postAlert(block: SummaryBlock, caregivers: List<Caregiver>): Boolean {
        val activeChats = caregivers.filter { it.enabled }.map { it.chatId }
        if (activeChats.isEmpty()) return true
        val payload = AlertPayload(
            installId = installId,
            sessionId = block.sessionId,
            level = block.severity.name,
            text = block.text,
            createdAt = block.createdAt,
            chatIds = activeChats
        )
        if (sendWithRetry(payload)) return true
        outbox?.enqueue(payload)
        return false
    }

    fun flushOutbox(): Int {
        val q = outbox ?: return 0
        var sent = 0
        for (item in q.load()) {
            if (sendWithRetry(item)) {
                q.remove(item)
                sent++
            }
        }
        return sent
    }

    private fun sendWithRetry(payload: AlertPayload): Boolean {
        val delays = longArrayOf(0L, 1000L, 4000L, 12000L)
        val body = json.encodeToString(AlertPayload.serializer(), payload)
            .toRequestBody("application/json; charset=utf-8".toMediaType())
        for (d in delays) {
            if (d > 0L) try { Thread.sleep(d) } catch (_: InterruptedException) { return false }
            try {
                val req = Request.Builder().url("$baseUrl/v1/alert").post(body).build()
                client.newCall(req).execute().use { resp -> if (resp.isSuccessful) return true }
            } catch (_: Throwable) {}
        }
        return false
    }
}

