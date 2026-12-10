package com.getulio.waketag

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.ZonedDateTime

/**
 * Notificación fija mientras haya alguna alarma activada: para cuándo es y cuánto falta.
 * La cuenta atrás la lleva el propio sistema (cronómetro descendente), así que se actualiza
 * sola cada segundo sin despertar la app.
 */
object NextAlarmNotification {
    private const val CHANNEL_ID = "next_alarm"
    private const val NOTIF_ID = 43

    fun update(c: Context, next: AlarmPlan.Next?) {
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (next == null) {
            nm.cancel(NOTIF_ID)
            return
        }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Próxima alarma", NotificationManager.IMPORTANCE_LOW).apply {
                description = "Aviso fijo con la próxima alarma y la cuenta atrás"
                setShowBadge(false)
            }
        )

        val now = ZonedDateTime.now()
        val ringing = Prefs.alarms(c).filter { it.id in next.ids }
        val title = "⏰ " + AlarmText.whenText(next.trigger, now).replaceFirstChar { it.uppercase() }
        // El tiempo restante no va en el texto (se quedaría congelado): lo muestra el cronómetro.
        val text = ringing.joinToString(" · ") { AlarmText.days(it, now) }.ifEmpty { "Alarma activada" }

        val open = PendingIntent.getActivity(
            c, 11, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        // Android 14+ deja deslizar las notificaciones fijas: si se quita, vuelve a aparecer.
        val repost = PendingIntent.getBroadcast(
            c, 12, Intent(c, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_REPOST),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val notification = Notification.Builder(c, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(c.getColor(R.color.pink))
            .setContentTitle(title)
            .setContentText(text)
            .setWhen(next.trigger)
            .setShowWhen(true)
            .setUsesChronometer(true)
            .setChronometerCountDown(true)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            .setDeleteIntent(repost)
            .build()
        nm.notify(NOTIF_ID, notification)
    }
}
