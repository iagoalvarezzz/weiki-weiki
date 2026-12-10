package com.getulio.waketag

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.PowerManager
import android.util.Log

class AlarmReceiver : BroadcastReceiver() {

    companion object {
        const val ACTION_FIRE = "com.getulio.waketag.FIRE"
        const val ACTION_REPOST = "com.getulio.waketag.REPOST_NEXT"
        const val EXTRA_RESCHEDULE = "reschedule"
        const val EXTRA_ONLY_IF_RINGING = "only_if_ringing"
        const val EXTRA_ALARM_IDS = "alarm_ids"
        private const val TAG = "WakeTag"
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == ACTION_REPOST) {
            // Se deslizó la notificación de la próxima alarma: se vuelve a poner.
            AlarmScheduler.scheduleFromPrefs(context)
            return
        }
        if (intent.action != ACTION_FIRE) return
        if (intent.getBooleanExtra(EXTRA_ONLY_IF_RINGING, false) && !Prefs.ringing(context)) return

        // Mantiene la CPU despierta hasta que el servicio tome su propio wake lock.
        (context.getSystemService(Context.POWER_SERVICE) as PowerManager)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "waketag:fire")
            .acquire(30_000L)

        // Reprograma ya la siguiente ocurrencia (al menos 1 min después, para no repetir la actual).
        if (intent.getBooleanExtra(EXTRA_RESCHEDULE, true)) {
            intent.getIntArrayExtra(EXTRA_ALARM_IDS)?.let { Prefs.disableOneShots(context, it) }
            AlarmScheduler.scheduleFromPrefs(context, 60_000L)
        }
        try {
            context.startForegroundService(
                Intent(context, AlarmService::class.java).setAction(AlarmService.ACTION_START)
            )
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo iniciar el servicio de alarma", e)
        }
    }
}
