package com.sovetchik.tests

import com.sovetchik.core.*
import com.sovetchik.platform.*
import java.io.File
import kotlin.test.*

class OfflineSummaryTest {
    @Test fun queuesFailedAlertsAndDeduplicates() {
        val tmp = File.createTempFile("outbox", ".json").apply { deleteOnExit() }
        val q = OutboxQueue(tmp)
        val block = SummaryBlock("sess-1", RiskLevel.HIGH, "Сводка", 1000L)
        val client = NetClient("http://127.0.0.1:59999", "inst-1", q)
        assertFalse(client.postSummaryAlert(block, listOf(Caregiver("c1", "Сын", "+79001111111", true))))
        assertEquals(1, q.load(2000L).size)
    }
}
