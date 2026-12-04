package com.getulio.qralarm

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
    private const val TAG = "QrAlarm"

    private fun fire(c: Context, requestCode: Int, reschedule: Boolean): PendingIntent {
        val i = Intent(c, AlarmReceiver::class.java)
            .setAction(AlarmReceiver.ACTION_FIRE)
            .putExtra(AlarmReceiver.EXTRA_RESCHEDULE, reschedule)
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
     * Próximo disparo según las preferencias, o null si la alarma está desactivada o sin días.
     * [minAheadMs] evita reprogramar la misma ocurrencia que acaba de sonar.
     */
    fun nextTrigger(c: Context, minAheadMs: Long = 0L): Long? {
        if (!Prefs.enabled(c)) return null
        val from = ZonedDateTime.now().plus(Duration.ofMillis(minAheadMs))
        return NextTrigger.compute(Prefs.hour(c), Prefs.minute(c), Prefs.days(c), from)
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

    /** Programa (o cancela) la alarma regular. */
    fun scheduleFromPrefs(c: Context, minAheadMs: Long = 0L): Long? {
        val trigger = nextTrigger(c, minAheadMs)
        val pi = fire(c, RC_ALARM, true)
        if (trigger == null) {
            alarmManager(c).cancel(pi)
            return null
        }
        setClock(c, trigger, pi)
        return trigger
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
