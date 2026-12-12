package com.sovetchik.service

import android.app.Notification
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.sovetchik.platform.LinkAndApkGuard
import com.sovetchik.platform.OtpGuard

class OtpNotificationListener : NotificationListenerService() {
    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val item = sbn ?: return
        val extras = item.notification?.extras ?: return
        val pkg = item.packageName.orEmpty()
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        val bigText = extras.getCharSequence(Notification.EXTRA_BIG_TEXT)?.toString().orEmpty()
        val combined = if (bigText.length > text.length) bigText else text
        OtpGuard.onNotificationText(applicationContext, pkg, title, combined)
        LinkAndApkGuard.analyzeNotification(applicationContext, pkg, title, combined)
    }
}
