package com.getulio.waketag

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import java.time.Duration
import java.time.ZonedDateTime

object AlarmScheduler {
    const val RC_ALARM = 1
    const val RC_TEST = 2
    private const val RC_SHOW = 3
    const val RC_RESUME = 4
    private const val TAG = "WakeTag"

    private fun fire(
        c: Context,
        requestCode: Int,
        reschedule: Boolean,
        alarmIds: IntArray = IntArray(0),
    ): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .putExtra(AlarmReceiver.EXTRA_RESCHEDULE, reschedule)
            .putExtra(AlarmReceiver.EXTRA_ALARM_IDS, alarmIds)
            // La reanudación solo debe sonar si la alarma sigue sin apagar cuando se dispara.
            .putExtra(AlarmReceiver.EXTRA_ONLY_IF_RINGING, requestCode == RC_RESUME)
        return PendingIntent.getBroadcast(
            c, requestCode, i,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun show(c: Context): PendingIntent =
        PendingIntent.getActivity(
            c, RC_SHOW, Intent(c, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

    private fun alarmManager(c: Context): AlarmManager =
        c.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    /** En Android 12+ el usuario puede retirar el permiso de alarma exacta. */
    fun canScheduleExact(c: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 31) alarmManager(c).canScheduleExactAlarms() else true

    /**
     * Próximo disparo entre las alarmas activas, o null si no hay ninguna.
     * [minAheadMs] evita reprogramar la misma ocurrencia que acaba de sonar.
     */
    fun nextTrigger(c: Context, minAheadMs: Long = 0L): AlarmPlan.Next? {
        val from = ZonedDateTime.now().plus(Duration.ofMillis(minAheadMs))
        return AlarmPlan.next(Prefs.alarms(c), from)
    }

    /** setAlarmClock está exenta de Doze. Si falta el permiso de alarma exacta, cae a una alarma inexacta. */
    private fun setClock(c: Context, trigger: Long, pi: PendingIntent) {
        val am = alarmManager(c)
        try {
            am.setAlarmClock(AlarmManager.AlarmClockInfo(trigger, show(c)), pi)
        } catch (e: SecurityException) {
            Log.e(TAG, "Sin permiso de alarma exacta: se programa una alarma inexacta", e)
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, trigger, pi)
        }
    }

    /**
     * Programa la más próxima de las alarmas activas (o cancela si no queda ninguna).
     * Basta con una alarma del sistema: al sonar, AlarmReceiver programa la siguiente.
     */
    fun scheduleFromPrefs(c: Context, minAheadMs: Long = 0L): Long? {
        val next = nextTrigger(c, minAheadMs)
        NextAlarmNotification.update(c, next)
        if (next == null) {
            Prefs.setScheduled(c, 0L, emptyList())
            alarmManager(c).cancel(fire(c, RC_ALARM, true))
            return null
        }
        // Se guarda para saber, al encender el móvil, si esta alarma tocaba mientras estaba apagado.
        Prefs.setScheduled(c, next.trigger, next.ids)
        setClock(c, next.trigger, fire(c, RC_ALARM, true, next.ids.toIntArray()))
        return next.trigger
    }

    /**
     * Dispara ya una alarma que tocaba mientras el móvil estaba apagado. Usa el mismo camino que
     * una alarma normal: al sonar desactiva las de una vez y programa la siguiente.
     */
    fun fireMissed(c: Context, ids: IntArray, delayMs: Long) {
        setClock(c, System.currentTimeMillis() + delayMs, fire(c, RC_ALARM, true, ids))
    }

    /** Cancela una reanudación pendiente (se llama al apagar la alarma con el QR). */
    fun cancelResume(c: Context) {
        alarmManager(c).cancel(fire(c, RC_RESUME, false))
    }

    /** Disparo único (prueba o reanudación tras reinicio). No reprograma la alarma regular. */
    fun scheduleOneShot(c: Context, delayMs: Long, requestCode: Int) {
        setClock(c, System.currentTimeMillis() + delayMs, fire(c, requestCode, false))
    }
}
