package com.sovetchik.tests
import com.sovetchik.core.*
import com.sovetchik.platform.*
import java.io.File
import kotlin.test.*
class OfflineSummaryTest {
    @Test fun queuesFailedAlertsAndDeduplicates() {
        val tmp = File.createTempFile("outbox", ".json").apply { deleteOnExit() }
        val q = OutboxQueue(tmp)
        val block = SummaryBlock("sess-1", RiskLevel.HIGH, "РЎРІРѕРґРєР°", 1000L)
        val client = NetClient("http://127.0.0.1:59999", "inst-1", q)
        assertFalse(client.postAlert(block, listOf(Caregiver("c1", "РЎС‹РЅ", 123L, true))))
        assertEquals(1, q.load(2000L).size)
        q.enqueue(block.let { AlertPayload("inst-1", it.sessionId, it.level.name, it.text, it.createdAt, listOf(123L)) }, 2000L)
        assertEquals(1, q.load(2000L).size)
    }
}

