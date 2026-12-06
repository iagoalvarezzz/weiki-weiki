package com.getulio.waketag

import android.content.Context
import android.content.SharedPreferences

/** Estado persistente. commit() síncrono: el estado "sonando" debe sobrevivir a una muerte del proceso. */
object Prefs {
    const val MAX_MUTES = 3
    const val MUTE_MS = 30_000L

    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("waketag", Context.MODE_PRIVATE)

    /**
     * Lista de alarmas. La primera vez que se lee, convierte la alarma única de la versión
     * anterior (claves hour/minute/days/enabled) en el primer elemento de la lista.
     */
    fun alarms(c: Context): List<AlarmSpec> {
        val prefs = sp(c)
        prefs.getString("alarms", null)?.let { return AlarmSpec.decodeAll(it) }
        val migrated = if (prefs.contains("hour") || prefs.contains("enabled")) {
            listOf(
                AlarmSpec(
                    id = 1,
                    hour = prefs.getInt("hour", 7),
                    minute = prefs.getInt("minute", 0),
                    days = prefs.getInt("days", AlarmSpec.WEEKDAYS),
                    enabled = prefs.getBoolean("enabled", false),
                )
            )
        } else {
            emptyList()
        }
        setAlarms(c, migrated)
        return migrated
    }

    fun setAlarms(c: Context, alarms: List<AlarmSpec>) {
        sp(c).edit().putString("alarms", AlarmSpec.encodeAll(alarms))
            .remove("hour").remove("minute").remove("days").remove("enabled").commit()
    }

    fun upsertAlarm(c: Context, alarm: AlarmSpec) {
        setAlarms(c, alarms(c).filter { it.id != alarm.id } + alarm)
    }

    fun deleteAlarm(c: Context, id: Int) {
        setAlarms(c, alarms(c).filter { it.id != id })
    }

    fun newAlarmId(c: Context): Int = (alarms(c).maxOfOrNull { it.id } ?: 0) + 1

    /** Las alarmas de una sola vez se desactivan al sonar, como en el reloj del móvil. */
    fun disableOneShots(c: Context, ids: IntArray) {
        val list = alarms(c)
        if (list.none { it.id in ids && it.oneShot && it.enabled }) return
        setAlarms(c, list.map { if (it.id in ids && it.oneShot) it.copy(enabled = false) else it })
    }

    fun secret(c: Context): String = sp(c).getString("secret", "") ?: ""
    fun ringing(c: Context): Boolean = sp(c).getBoolean("ringing", false)
    fun muteUsed(c: Context): Int = sp(c).getInt("muteUsed", 0)
    fun muteUntil(c: Context): Long = sp(c).getLong("muteUntil", 0L)

    fun setSecret(c: Context, value: String) {
        sp(c).edit().putString("secret", value).commit()
    }

    fun setRinging(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("ringing", value).commit()
    }

    fun resetMutes(c: Context) {
        sp(c).edit().putInt("muteUsed", 0).putLong("muteUntil", 0L).commit()
    }

    fun useMute(c: Context, until: Long) {
        sp(c).edit().putInt("muteUsed", muteUsed(c) + 1).putLong("muteUntil", until).commit()
    }

    fun clearRingState(c: Context) {
        sp(c).edit().putBoolean("ringing", false).putLong("muteUntil", 0L).commit()
    }
}
