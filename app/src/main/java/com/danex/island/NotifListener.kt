package com.danex.island

import android.app.Notification
import android.graphics.drawable.Drawable
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification

class NotifListener : NotificationListenerService() {

    private var lastSig = ""
    private var lastTime = 0L

    override fun onNotificationPosted(sbn: StatusBarNotification) {
        if (sbn.packageName == packageName) return
        val n = sbn.notification
        if (n.flags and Notification.FLAG_GROUP_SUMMARY != 0) return

        val isMedia = n.category == Notification.CATEGORY_TRANSPORT
        val isCall = n.category == Notification.CATEGORY_CALL
        if (n.flags and Notification.FLAG_ONGOING_EVENT != 0 && !isMedia && !isCall) return

        val extras = n.extras
        val title = extras.getCharSequence(Notification.EXTRA_TITLE)?.toString().orEmpty()
        val text = extras.getCharSequence(Notification.EXTRA_TEXT)?.toString().orEmpty()
        if (title.isBlank() && text.isBlank()) return

        val sig = sbn.packageName + title + text
        val now = System.currentTimeMillis()
        if (sig == lastSig && now - lastTime < 3000) return
        lastSig = sig
        lastTime = now

        val head = if (isMedia) "♪ $title" else title
        val icon: Drawable? = try {
            n.getLargeIcon()?.loadDrawable(this) ?: n.smallIcon?.loadDrawable(this)
        } catch (_: Exception) {
            null
        }
        IslandBus.service?.show(head, text, n.contentIntent, icon)
    }
}
