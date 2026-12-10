package com.getulio.waketag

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
        val lockedBoot = action == Intent.ACTION_LOCKED_BOOT_COMPLETED // encendido, antes del PIN
        val boot = lockedBoot || action == Intent.ACTION_BOOT_COMPLETED
        val relevant = boot ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED ||
            action == Intent.ACTION_TIME_CHANGED ||
            action == Intent.ACTION_TIMEZONE_CHANGED ||
            action == ACTION_EXACT_PERMISSION_CHANGED
        if (!relevant) return

        // Recién actualizada desde una versión antigua y aún sin desbloquear: los datos siguen en el
        // almacenamiento cifrado. Se espera a BOOT_COMPLETED, que llega tras el desbloqueo.
        if (lockedBoot && !Prefs.readyBeforeUnlock(context)) return

        // Al encender: si una alarma tocaba mientras el móvil estaba apagado, suena ya.
        // (Las dos señales de arranque pueden llegar seguidas; la segunda solo reprograma
        // la misma alarma del sistema, así que no suena dos veces.)
        if (boot && !Prefs.ringing(context) &&
            BootPlan.missed(Prefs.scheduledTrigger(context), System.currentTimeMillis())
        ) {
            AlarmScheduler.fireMissed(context, Prefs.scheduledIds(context), 2_000L)
            return
        }

        AlarmScheduler.scheduleFromPrefs(context)

        // Si el móvil se apagó (o la app se actualizó) con la alarma sonando sin apagar,
        // se vuelve a disparar en 2 s mediante una alarma exacta, que puede arrancar el servicio
        // aunque la app esté en segundo plano.
        if ((boot || action == Intent.ACTION_MY_PACKAGE_REPLACED) && Prefs.ringing(context)) {
            AlarmScheduler.scheduleOneShot(context, 2_000L, AlarmScheduler.RC_RESUME)
        }
    }
}
