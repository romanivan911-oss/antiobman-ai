package com.sovetchik.health

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.sovetchik.platform.CommonStoreAdapter
import com.sovetchik.screen.OberegPalette
import com.sovetchik.screen.SovetchikTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)
        val sharedText = if (intent?.action == Intent.ACTION_SEND && intent.type == "text/plain") {
            intent.getStringExtra(Intent.EXTRA_TEXT).orEmpty()
        } else ""
        val store = CommonStoreAdapter(applicationContext)
        setContent {
            SovetchikTheme(palette = OberegPalette.HEALTH) {
                AppRoot(store = store, context = applicationContext, initialSharedText = sharedText)
            }
        }
    }
}
