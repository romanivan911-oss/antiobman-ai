package com.sovetchik

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sovetchik.platform.ShieldWidgetProvider
import com.sovetchik.platform.StoreAdapter
import com.sovetchik.screen.SovetchikTheme
import com.sovetchik.service.AnalysisService

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        handleWidgetIntent(intent)
        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        } else ""
        val store = StoreAdapter(applicationContext)
        setContent {
            SovetchikTheme {
                AppRoot(store = store, context = applicationContext, initialSharedText = sharedText)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleWidgetIntent(intent)
    }

    private fun handleWidgetIntent(intent: Intent?) {
        if (intent?.getBooleanExtra(ShieldWidgetProvider.EXTRA_START_MANUAL, false) == true) {
            intent.removeExtra(ShieldWidgetProvider.EXTRA_START_MANUAL)
            AnalysisService.startManual(applicationContext)
        }
    }
}
