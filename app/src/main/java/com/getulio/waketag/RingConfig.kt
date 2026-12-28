package com.getulio.waketag

/** Cómo se comporta la alarma al sonar: silencios. Sin dependencias de Android para poder probarlo. */
object RingConfig {
    const val DEFAULT_MUTES = 3
    const val MAX_MUTES = 10

    /** Duraciones que se ofrecen para cada silencio, en segundos. */
    val MUTE_SECONDS = intArrayOf(10, 15, 20, 30, 45, 60, 90, 120, 180, 300, 600)
    const val DEFAULT_MUTE_SECONDS = 30

    fun mutes(value: Int): Int = value.coerceIn(0, MAX_MUTES)

    /** Una de las duraciones ofrecidas; cualquier otro valor (p. ej. de una copia rara) vuelve a la de serie. */
    fun muteSeconds(value: Int): Int = if (value in MUTE_SECONDS) value else DEFAULT_MUTE_SECONDS

    /** "30 s", "2 min", "1 min 30 s". Igual en los dos idiomas. */
    fun durationLabel(seconds: Int): String = when {
        seconds < 60 -> "$seconds s"
        seconds % 60 == 0 -> "${seconds / 60} min"
        else -> "${seconds / 60} min ${seconds % 60} s"
    }
}

/**
 * Protección de los ajustes: si está activada, solo se pueden cambiar dentro de un horario
 * (p. ej. de 12:00 a 22:00), para no poder ablandar la alarma recién despertado.
 * Las horas van en minutos desde medianoche; el horario puede cruzar la medianoche.
 */
object SettingsLock {
    const val DEFAULT_FROM_MIN = 12 * 60
    const val DEFAULT_TO_MIN = 22 * 60

    /** Horario mínimo: evita dejarse sin ningún momento para cambiar nada. */
    const val MIN_WINDOW_MIN = 2 * 60

    fun inWindow(fromMin: Int, toMin: Int, nowMin: Int): Boolean =
        if (fromMin <= toMin) nowMin in fromMin until toMin else nowMin >= fromMin || nowMin < toMin

    fun editable(enabled: Boolean, fromMin: Int, toMin: Int, nowMin: Int): Boolean =
        !enabled || inWindow(fromMin, toMin, nowMin)

    fun windowLength(fromMin: Int, toMin: Int): Int = ((toMin - fromMin) % 1440 + 1440) % 1440

    fun validWindow(fromMin: Int, toMin: Int): Boolean =
        fromMin in 0 until 1440 && toMin in 0 until 1440 && windowLength(fromMin, toMin) >= MIN_WINDOW_MIN
}
