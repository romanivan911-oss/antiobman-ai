package com.sovetchik.core.store
import com.sovetchik.core.AppState
import com.sovetchik.core.policy.builtInCategories
fun emptyState(installId: String): AppState = AppState(builtInCategories(), emptyList(), emptyList(), installId, false, false)
