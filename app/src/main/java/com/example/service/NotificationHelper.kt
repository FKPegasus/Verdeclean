package com.example.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.engine.ByteFormatter

object NotificationHelper {
    const val CHANNEL_TASKS = "verdeclean_tasks"
    private const val NOTIF_ID_SCHEDULE = 42101
    private const val NOTIF_ID_UNINSTALL = 42102
    private const val NOTIF_ID_BATCH = 42103

    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val existing = manager.getNotificationChannel(CHANNEL_TASKS)
            if (existing != null) return
            val channel = NotificationChannel(
                CHANNEL_TASKS,
                "Tareas y alertas de limpieza",
                NotificationManager.IMPORTANCE_DEFAULT
            ).apply {
                description = "Resumen de limpiezas programadas y residuos detectados al desinstalar apps."
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    private fun mainActivityIntent(context: Context): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    fun showScheduledCleanComplete(context: Context, itemsDeleted: Int, reclaimedBytes: Long) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val body = if (itemsDeleted > 0) {
            "Se eliminaron $itemsDeleted elemento(s) · ${ByteFormatter.format(reclaimedBytes)} liberados."
        } else {
            "El almacenamiento ya estaba limpio."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Limpieza programada completada")
            .setContentText(body)
            .setContentIntent(mainActivityIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_SCHEDULE, notification) }
    }

    fun showOrphanDetected(
        context: Context,
        removedPackage: String,
        remnantsCount: Int,
        autoDeleted: Boolean
    ) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val title = if (autoDeleted) {
            "Residuos eliminados automáticamente"
        } else {
            "Residuos detectados tras desinstalar"
        }
        val text = if (autoDeleted) {
            "Se limpiaron $remnantsCount carpeta(s) huérfana(s) de $removedPackage."
        } else {
            "Se encontraron $remnantsCount carpeta(s) restante(s) de $removedPackage. Toca para revisar."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setContentIntent(mainActivityIntent(context))
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_UNINSTALL, notification) }
    }

    fun showBatchCacheProgress(context: Context, completed: Int, total: Int, currentApp: String?) {
        if (!canPostNotifications(context)) return
        ensureChannel(context)
        val cancelIntent = Intent(context, BatchCacheCancelReceiver::class.java)
        val cancelPending = PendingIntent.getBroadcast(
            context,
            42104,
            cancelIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val contentText = if (currentApp != null) {
            "Procesando $currentApp ($completed/$total)"
        } else {
            "Completado ($completed/$total apps)"
        }
        val builder = NotificationCompat.Builder(context, CHANNEL_TASKS)
            .setSmallIcon(R.drawable.ic_launcher_foreground)
            .setContentTitle("Limpieza de caché por lotes")
            .setContentText(contentText)
            .setContentIntent(mainActivityIntent(context))
            .setOnlyAlertOnce(true)
        if (currentApp != null) {
            builder.setProgress(total.coerceAtLeast(1), completed.coerceAtMost(total), false)
                .setOngoing(true)
                .addAction(0, "Cancelar", cancelPending)
        } else {
            builder.setAutoCancel(true).setProgress(0, 0, false)
        }
        runCatching { NotificationManagerCompat.from(context).notify(NOTIF_ID_BATCH, builder.build()) }
    }

    fun cancelBatchProgress(context: Context) {
        runCatching { NotificationManagerCompat.from(context).cancel(NOTIF_ID_BATCH) }
    }
}
