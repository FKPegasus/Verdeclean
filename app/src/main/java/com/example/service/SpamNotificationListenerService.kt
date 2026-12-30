package com.example.service

import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import com.example.data.local.VerdeDatabase
import com.example.data.local.VerdeRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Servicio opt-in para contabilizar qué apps envían más notificaciones y así identificar
 * rápidamente el spam de notificaciones sin leer ni almacenar el contenido de los mensajes.
 */
class SpamNotificationListenerService : NotificationListenerService() {
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (pkg == packageName || sbn.isOngoing) return

        serviceScope.launch {
            val label = runCatching {
                val appInfo = packageManager.getApplicationInfo(pkg, 0)
                packageManager.getApplicationLabel(appInfo).toString()
            }.getOrDefault(pkg)
            val repo = VerdeRepository(VerdeDatabase.getInstance(applicationContext).verdeDao())
            repo.recordNotification(packageName = pkg, appLabel = label)
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }
}
