package com.getulio.waketag

import android.app.AlarmManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.util.Log
import java.time.ZonedDateTime

/**
 * Notificación fija mientras haya alguna alarma activada:
 * "Hay una alarma para mañana a las 07:00" / "Quedan 8 horas y 15 minutos para que suene".
 *
 * El texto se rehace cada vez que cambia el minuto restante. Para eso se programa una alarma
 * del sistema que NO despierta el móvil (RTC): con la pantalla apagada no se entrega y no gasta
 * batería; al encenderla llega enseguida y la notificación se pone al día.
 */
object NextAlarmNotification {
    private const val CHANNEL_ID = "next_alarm"
    private const val NOTIF_ID = 43
    private const val TAG = "WakeTag"

    fun update(base: Context, next: AlarmPlan.Next?) {
        // Puede llamarse desde un receptor o desde el arranque: se aplica aquí el idioma elegido.
        val c = Locales.wrap(base)
        val lang = Lang.of(c)
        val nm = c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val am = c.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val refresh = refreshIntent(c)
        if (next == null) {
            nm.cancel(NOTIF_ID)
            am.cancel(refresh)
            return
        }
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, c.getString(R.string.channel_next), NotificationManager.IMPORTANCE_LOW).apply {
                description = c.getString(R.string.channel_next_desc)
                setShowBadge(false)
            }
        )

        val now = ZonedDateTime.now()
        val remaining = next.trigger - now.toInstant().toEpochMilli()
        val open = PendingIntent.getActivity(
            c, 11, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = Notification.Builder(c, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(c.getColor(R.color.ink))
            .setContentTitle(AlarmText.notificationTitle(next.trigger, now, lang))
            .setContentText(AlarmText.remainingSentence(remaining, lang))
            .setShowWhen(false)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(Notification.CATEGORY_REMINDER)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setContentIntent(open)
            // Android 14+ deja deslizar las notificaciones fijas: si se quita, vuelve a aparecer.
            .setDeleteIntent(refresh)
            .build()
        nm.notify(NOTIF_ID, notification)

        // Próximo cambio del minuto mostrado (el texto redondea hacia arriba).
        if (remaining > 0) {
            val step = remaining % 60_000L
            val at = System.currentTimeMillis() + (if (step == 0L) 60_000L else step) + 200L
            try {
                am.setExact(AlarmManager.RTC, at, refresh)
            } catch (e: SecurityException) {
                Log.w(TAG, "Sin alarma exacta: la notificación se actualizará con menos precisión", e)
                am.set(AlarmManager.RTC, at, refresh)
            }
        }
    }

    private fun refreshIntent(c: Context): PendingIntent =
        PendingIntent.getBroadcast(
            c, 12, Intent(c, AlarmReceiver::class.java).setAction(AlarmReceiver.ACTION_REFRESH_NOTIFICATION),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
}
