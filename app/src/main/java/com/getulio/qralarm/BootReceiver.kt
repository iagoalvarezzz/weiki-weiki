package com.getulio.qralarm

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

class BootReceiver : BroadcastReceiver() {

    companion object {
        // Literal en vez de la constante de API 31 para no depender del nivel de API al compilar.
        private const val ACTION_EXACT_PERMISSION_CHANGED =
            "android.app.action.SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED"
    }

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val relevant = action == Intent.ACTION_BOOT_COMPLETED ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == ACTION_EXACT_PERMISSION_CHANGED
        if (!relevant) return

        AlarmScheduler.scheduleFromPrefs(context)

        // Si el móvil se reinició (o la app se actualizó) con la alarma sonando sin apagar,
        // se vuelve a disparar en 2 s mediante una alarma exacta, que puede arrancar el servicio
        // aunque la app esté en segundo plano.
        val restarted = action == Intent.ACTION_BOOT_COMPLETED || action == Intent.ACTION_MY_PACKAGE_REPLACED
        if (restarted && Prefs.ringing(context)) {
            AlarmScheduler.scheduleOneShot(context, 2_000L, AlarmScheduler.RC_RESUME)
        }
    }
}
