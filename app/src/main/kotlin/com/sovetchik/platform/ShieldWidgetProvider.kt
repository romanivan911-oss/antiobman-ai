package com.sovetchik.platform

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.sovetchik.MainActivity
import com.sovetchik.R

class ShieldWidgetProvider : AppWidgetProvider() {
    companion object {
        const val EXTRA_START_MANUAL = "EXTRA_START_MANUAL"
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        for (id in appWidgetIds) {
            val intent = Intent(context, MainActivity::class.java).apply {
                putExtra(EXTRA_START_MANUAL, true)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP
            }
            val pi = PendingIntent.getActivity(
                context,
                id,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            val views = RemoteViews(context.packageName, R.layout.widget_shield).apply {
                setOnClickPendingIntent(R.id.widget_root, pi)
                setOnClickPendingIntent(R.id.widget_btn_listen, pi)
            }
            appWidgetManager.updateAppWidget(id, views)
        }
    }
}
