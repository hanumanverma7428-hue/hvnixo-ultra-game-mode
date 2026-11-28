package com.example.service

import android.app.Notification
import android.os.Build
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.HvnixoApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class GameNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        sbn ?: return
        val session = GamingSessionStateHolder.state.value
        if (!session.isActive) return
        if (sbn.packageName == packageName) return
        if (sbn.isOngoing) return

        val category = sbn.notification.category
        if (category == Notification.CATEGORY_ALARM || category == Notification.CATEGORY_CALL) {
            return
        }

        val app = applicationContext as? HvnixoApplication ?: return
        serviceScope.launch {
            val settings = app.repository.getSettingsOnce()
            if (settings.blockNotifications || settings.blockFloatingNotifications) {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    runCatching {
                        snoozeNotification(sbn.key, 30 * 60 * 1000L)
                    }.onFailure {
                        runCatching { cancelNotification(sbn.key) }
                    }
                } else {
                    runCatching { cancelNotification(sbn.key) }
                }
                GamingSessionStateHolder.incrementBlockedNotifications()
            }
        }
    }
}
