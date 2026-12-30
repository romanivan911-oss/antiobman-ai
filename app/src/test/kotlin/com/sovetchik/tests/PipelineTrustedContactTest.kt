package com.sovetchik.tests

import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.policy.match
import com.sovetchik.core.policy.tokens
import com.sovetchik.core.score.evaluateState
import com.sovetchik.core.store.StorePort
import com.sovetchik.platform.AsrPort
import com.sovetchik.platform.AudioCapture
import com.sovetchik.platform.NetClient
import com.sovetchik.platform.OverlayPort
import com.sovetchik.service.AnalysisPipeline
import kotlin.test.*

class PipelineTrustedContactTest {
    private class FakeStore : StorePort {
        private var ctx: CallContext? = null
        private var risk: RiskState? = RiskState(RiskLevel.CALM, 0, emptyList(), "", "")
        private val sessions = mutableListOf<SessionRecord>()
        private val hits = mutableListOf<TriggerHit>()
        private var appState = AppState()
        override fun getCategories(): List<Category> = builtInCategories()
        override fun saveCategories(categories: List<Category>) {}
        override fun getCaregivers(): List<Caregiver> = emptyList()
        override fun saveCaregivers(caregivers: List<Caregiver>) {}
        override fun getSessions(): List<SessionRecord> = sessions
        override fun saveSessions(sessions: List<SessionRecord>) { this.sessions.clear(); this.sessions.addAll(sessions) }
        override fun getAppState(): AppState = appState
        override fun saveAppState(state: AppState) { appState = state }
        override fun getInstallId(): String = "test-install"
        override fun saveInstallId(installId: String) {}
        override fun isOnboardingDone(): Boolean = true
        override fun setOnboardingDone(done: Boolean) {}
        override fun isSosEnabled(): Boolean = true
        override fun setSosEnabled(enabled: Boolean) {}
        override fun getTriggerHits(): List<TriggerHit> = hits
        override fun saveTriggerHits(hits: List<TriggerHit>) { this.hits.clear(); this.hits.addAll(hits) }
        override fun getCallContext(): CallContext? = ctx
        override fun saveCallContext(context: CallContext) { this.ctx = context }
        override fun getRiskState(): RiskState? = risk
        override fun saveRiskState(state: RiskState) { risk = state }
    }

    private class FakeOverlay : OverlayPort {
        override var listeningStarted: Boolean = false
        override var onRedCardDismissed: (() -> Unit)? = null
        var redCardsShown = 0
        var hideCalls = 0
        override fun showRedCard(text: String) { redCardsShown++ }
        override fun showDoorstepBanner(text: String) { redCardsShown++ }
        override fun hide() { hideCalls++ }
    }

    @Test fun trustedContactHelperRespectsManualAndBlacklist() {
        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 10, isBlacklisted = false)
        assertTrue(daughter.isTrustedContact(manual = false))
        assertFalse(daughter.isTrustedContact(manual = true))

        val blacklistedContact = daughter.copy(isBlacklisted = true)
        assertFalse(blacklistedContact.isTrustedContact(manual = false))

        val stranger = CallContext("+79990000000", isContact = false, contactName = null, startedAt = 1000L, durationSec = 10, isBlacklisted = false)
        assertFalse(stranger.isTrustedContact(manual = false))
    }

    @Test fun trustedContactNeverProducesRiskEvenWithCriticalTriggers() {
        val cats = builtInCategories()
        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 300, isBlacklisted = false)
        val hits = match(cats, tokens("назовите код из смс срочно переведите деньги на безопасный счёт"), 2000L)
        val risk = evaluateState(daughter, hits, cats)
        assertEquals(RiskLevel.CALM, risk.level)
        assertEquals(0, risk.score)
        assertTrue(risk.hits.isEmpty())
    }

    @Test fun pipelineSkipsAsrSpeakerAndAnswerOnTrustedContactTick() {
        var asrStarted = false
        var speakerCalled = false
        var answerCalled = false
        var trustedNotified: Boolean? = null

        val fakeAsr = object : AsrPort {
            override fun start(onPartial: (String) -> Unit): Boolean { asrStarted = true; return true }
            override fun feed(pcm: ShortArray) {}
            override fun stop() {}
        }
        val store = FakeStore()
        val overlay = FakeOverlay()
        val pipeline = AnalysisPipeline(
            store = store,
            audioCapture = AudioCapture(),
            primaryAsr = fakeAsr,
            overlay = overlay,
            netClient = NetClient("https://sovetnik.local", "test"),
            enableSpeakerFn = { speakerCalled = true; true },
            answerCallFn = { answerCalled = true; true },
            onTrustedContactChanged = { trustedNotified = it }
        )

        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 0, isBlacklisted = false)
        pipeline.startSession(daughter, now = 1000L, manual = false)
        pipeline.onTick(now = 6000L)

        assertFalse(asrStarted)
        assertFalse(speakerCalled)
        assertFalse(answerCalled)
        assertEquals(true, trustedNotified)
        assertEquals(0, overlay.redCardsShown)
        assertEquals(5, store.getCallContext()?.durationSec)
        assertEquals(RiskLevel.CALM, store.getRiskState()?.level)

        pipeline.stopSession(now = 7000L)
        assertFalse(overlay.listeningStarted)
        assertTrue(overlay.hideCalls >= 1)
    }

    @Test fun decideContactSessionOnIdleRecordsOnlyAnsweredTrustedCalls() {
        val daughter = CallContext("+79991112233", isContact = true, contactName = "Дочь", startedAt = 1000L, durationSec = 0, isBlacklisted = false)
        // Пропущенный звонок от контакта (wasOffhook = false) не пишется
        assertNull(decideContactSessionOnIdle(daughter, wasOffhook = false, answeredAtMs = 0L, nowMs = 9000L, id = "1"))

        // Отвеченный звонок от контакта пишется с номером, реальной длительностью и меткой
        val rec = decideContactSessionOnIdle(daughter, wasOffhook = true, answeredAtMs = 3000L, nowMs = 15000L, id = "2")
        assertNotNull(rec)
        assertEquals("+79991112233", rec.number)
        assertEquals(12, rec.durationSec)
        assertEquals(RiskLevel.CALM, rec.level)
        assertEquals("contact_call", CONTACT_CALL_ACTION_TAG)
        assertTrue("contact_call" in rec.actions)

        // Звонок незнакомца не пишется через ветку контактов
        val stranger = CallContext("+79990000000", isContact = false, contactName = null, startedAt = 1000L, durationSec = 0, isBlacklisted = false)
        assertNull(decideContactSessionOnIdle(stranger, wasOffhook = true, answeredAtMs = 2000L, nowMs = 10000L, id = "3"))
    }

    @Test fun filterLogSessionsHidesOnlyRoutineContactCallsWhenDisabled() {
        val contactRec = SessionRecord("c1", "+79991112233", 1000L, 45, RiskLevel.CALM, emptyList(), emptyList(), listOf(CONTACT_CALL_ACTION_TAG))
        val calmStrangerRec = SessionRecord("s1", "+79990001122", 2000L, 30, RiskLevel.CALM, emptyList(), emptyList(), emptyList())
        val dangerStrangerRec = SessionRecord("s2", "+79990003344", 3000L, 60, RiskLevel.HIGH, listOf("sms_code"), listOf("код из смс"), listOf("Показан красный баннер"))

        assertTrue(contactRec.isRoutineContactCall())
        assertFalse(calmStrangerRec.isRoutineContactCall())
        assertFalse(dangerStrangerRec.isRoutineContactCall())

        val all = listOf(contactRec, calmStrangerRec, dangerStrangerRec)
        val filtered = filterLogSessions(all, showAllCalls = false)
        assertEquals(listOf("s2", "s1"), filtered.map { it.id })

        val full = filterLogSessions(all, showAllCalls = true)
        assertEquals(listOf("s2", "s1", "c1"), full.map { it.id })
    }
}
