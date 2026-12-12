package com.sovetchik.platform

import android.content.Context
import androidx.room.Room
import com.sovetchik.core.Constants
import com.sovetchik.core.Types.*
import com.sovetchik.core.policy.builtInCategories
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.util.concurrent.Executors

class StoreAdapter private constructor(
    private val database: AppDatabase,
    private val context: Context
) {
    
    companion object {
        @Volatile
        private var INSTANCE: StoreAdapter? = null
        
        fun getInstance(context: Context): StoreAdapter {
            return INSTANCE ?: synchronized(this) {
                val instance = StoreAdapter(
                    Room.databaseBuilder(
                        context.applicationContext,
                        AppDatabase::class.java,
                        "advisor_database"
                    ).build(),
                    context
                )
                INSTANCE = instance
                instance
            }
        }
    }
    
    private val executor = Executors.newFixedThreadPool(2)
    
    // State flows
    private val _appState = MutableStateFlow<AppState>(AppState(
        categories = builtInCategories(),
        caregivers = emptyList(),
        sessions = emptyList(),
        installId = "",
        onboardingDone = false,
        sosEnabled = false
    ))
    
    val appState: StateFlow<AppState> = _appState
    
    // Categories
    fun getCategories(): Flow<List<Category>> {
        return database.categoryDao().getAll()
    }
    
    suspend fun updateCategory(category: Category) {
        database.categoryDao().update(category)
        refreshAppState()
    }
    
    suspend fun insertCategory(category: Category) {
        database.categoryDao().insert(category)
        refreshAppState()
    }
    
    // Caregivers
    fun getCaregivers(): Flow<List<Caregiver>> {
        return database.caregiverDao().getAll()
    }
    
    suspend fun updateCaregiver(caregiver: Caregiver) {
        database.caregiverDao().update(caregiver)
        refreshAppState()
    }
    
    suspend fun insertCaregiver(caregiver: Caregiver) {
        database.caregiverDao().insert(caregiver)
        refreshAppState()
    }
    
    suspend fun deleteCaregiver(caregiver: Caregiver) {
        database.caregiverDao().delete(caregiver)
        refreshAppState()
    }
    
    // Sessions
    fun getSessions(): Flow<List<SessionRecord>> {
        return database.sessionDao().getAll()
    }
    
    suspend fun insertSession(session: SessionRecord) {
        database.sessionDao().insert(session)
        refreshAppState()
    }
    
    suspend fun deleteOldSessions() {
        val cutoffTime = System.currentTimeMillis() - (Constants.LOG_TTL_DAYS * 24L * 60 * 60 * 1000)
        database.sessionDao().deleteBefore(cutoffTime)
        refreshAppState()
    }
    
    // App state
    suspend fun updateAppState(newState: AppState) {
        _appState.value = newState
        
        // Update install ID if needed
        if (newState.installId.isNotEmpty() && _appState.value.installId != newState.installId) {
            database.appStateDao().updateInstallId(newState.installId)
        }
        
        // Update onboarding status
        database.appStateDao().updateOnboardingDone(newState.onboardingDone)
        
        // Update SOS enabled status
        database.appStateDao().updateSosEnabled(newState.sosEnabled)
    }
    
    suspend fun getOrCreateAppState(): AppState {
        val dbState = database.appStateDao().get()
        return if (dbState != null) {
            dbState
        } else {
            val newState = AppState(
                categories = builtInCategories(),
                caregivers = emptyList(),
                sessions = emptyList(),
                installId = "",
                onboardingDone = false,
                sosEnabled = false
            )
            database.appStateDao().insert(newState)
            newState
        }
    }
    
    // Trigger hits
    suspend fun insertTriggerHit(hit: TriggerHit) {
        database.triggerHitDao().insert(hit)
    }
    
    fun getRecentTriggerHits(): Flow<List<TriggerHit>> {
        return database.triggerHitDao().getRecent()
    }
    
    // Call context
    suspend fun insertCallContext(context: CallContext) {
        database.callContextDao().insert(context)
    }
    
    private suspend fun refreshAppState() {
        val categories = database.categoryDao().getAll().firstOrNull() ?: emptyList()
        val caregivers = database.caregiverDao().getAll().firstOrNull() ?: emptyList()
        val sessions = database.sessionDao().getAll().firstOrNull() ?: emptyList()
        val appState = database.appStateDao().get()
        
        _appState.value = AppState(
            categories = categories,
            caregivers = caregivers,
            sessions = sessions,
            installId = appState?.installId ?: "",
            onboardingDone = appState?.onboardingDone ?: false,
            sosEnabled = appState?.sosEnabled ?: false
        )
    }
}
