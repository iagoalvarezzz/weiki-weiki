package com.getulio.waketag

import android.content.Context
import android.content.SharedPreferences

/** Estado persistente. commit() síncrono: el estado "sonando" debe sobrevivir a una muerte del proceso. */
object Prefs {
    const val MAX_MUTES = 3
    const val MUTE_MS = 30_000L

    private fun sp(c: Context): SharedPreferences =
        c.applicationContext.getSharedPreferences("waketag", Context.MODE_PRIVATE)

    fun hour(c: Context): Int = sp(c).getInt("hour", 7)
    fun minute(c: Context): Int = sp(c).getInt("minute", 0)

    /** bit0 = lunes ... bit6 = domingo. Por defecto lunes a viernes. */
    fun days(c: Context): Int = sp(c).getInt("days", 0b0011111)
    fun enabled(c: Context): Boolean = sp(c).getBoolean("enabled", false)
    fun secret(c: Context): String = sp(c).getString("secret", "") ?: ""
    fun ringing(c: Context): Boolean = sp(c).getBoolean("ringing", false)
    fun muteUsed(c: Context): Int = sp(c).getInt("muteUsed", 0)
    fun muteUntil(c: Context): Long = sp(c).getLong("muteUntil", 0L)

    fun setTime(c: Context, hour: Int, minute: Int) {
        sp(c).edit().putInt("hour", hour).putInt("minute", minute).commit()
    }

    fun setDays(c: Context, mask: Int) {
        sp(c).edit().putInt("days", mask).commit()
    }

    fun setEnabled(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("enabled", value).commit()
    }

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
