package com.sovetchik.platform

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.sovetchik.core.*
import com.sovetchik.core.policy.builtInCategories
import com.sovetchik.core.store.*
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

class StoreAdapter(ctx: Context) : StorePort {
    private val json = Json { ignoreUnknownKeys = true }
    private val prefs: SharedPreferences = try {
        val masterKey = MasterKey.Builder(ctx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            ctx,
            "sovetchik_store",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM
        )
    } catch (_: Throwable) {
        ctx.getSharedPreferences("sovetchik_store_fallback", Context.MODE_PRIVATE)
    }

    override fun getAppState(): AppState {
        val raw = try {
            prefs.getString("app_state", null)?.let { json.decodeFromString(AppState.serializer(), it) }
                ?: emptyState(Identity.installId(prefs))
        } catch (_: Throwable) {
            emptyState(Identity.installId(prefs))
        }
        val builtInMap = builtInCategories().associateBy { it.id }
        val mergedCats = raw.categories.map { c ->
            val fresh = builtInMap[c.id] ?: return@map c
            c.copy(proposedTriggers = (c.proposedTriggers + fresh.proposedTriggers).distinct())
        }
        return raw.copy(categories = mergedCats)
    }

    override fun saveAppState(state: AppState) {
        prefs.edit().putString("app_state", json.encodeToString(AppState.serializer(), state)).commit()
    }

    override fun getCategories(): List<Category> = getAppState().categories
    override fun saveCategories(categories: List<Category>) = saveAppState(getAppState().copy(categories = categories))
    override fun getCaregivers(): List<Caregiver> = getAppState().caregivers
    override fun saveCaregivers(caregivers: List<Caregiver>) = saveAppState(getAppState().copy(caregivers = caregivers))
    override fun getSessions(): List<SessionRecord> = getAppState().sessions
    override fun saveSessions(sessions: List<SessionRecord>) = saveAppState(getAppState().copy(sessions = sessions))
    override fun getInstallId(): String = getAppState().installId.ifBlank { Identity.installId(prefs) }
    override fun saveInstallId(installId: String) = saveAppState(getAppState().copy(installId = installId))
    override fun isOnboardingDone(): Boolean = getAppState().onboardingDone
    override fun setOnboardingDone(done: Boolean) = saveAppState(getAppState().copy(onboardingDone = done))
    override fun isSosEnabled(): Boolean = getAppState().sosEnabled
    override fun setSosEnabled(enabled: Boolean) = saveAppState(getAppState().copy(sosEnabled = enabled))

    override fun getTriggerHits(): List<TriggerHit> = try {
        prefs.getString("hits", null)?.let { json.decodeFromString(ListSerializer(TriggerHit.serializer()), it) } ?: emptyList()
    } catch (_: Throwable) { emptyList() }

    override fun saveTriggerHits(hits: List<TriggerHit>) {
        prefs.edit().putString("hits", json.encodeToString(ListSerializer(TriggerHit.serializer()), hits)).commit()
    }

    override fun getCallContext(): CallContext? = try {
        prefs.getString("call_ctx", null)?.let { json.decodeFromString(CallContext.serializer(), it) }
    } catch (_: Throwable) { null }

    override fun saveCallContext(context: CallContext) {
        prefs.edit().putString("call_ctx", json.encodeToString(CallContext.serializer(), context)).commit()
    }

    override fun getRiskState(): RiskState? = try {
        prefs.getString("risk_state", null)?.let { json.decodeFromString(RiskState.serializer(), it) }
    } catch (_: Throwable) { null }

    override fun saveRiskState(state: RiskState) {
        prefs.edit().putString("risk_state", json.encodeToString(RiskState.serializer(), state)).commit()
    }
}
