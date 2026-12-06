package com.getulio.waketag

import java.time.ZonedDateTime

/**
 * Una alarma de la lista, como en el reloj del móvil.
 * [days]: bit0 = lunes ... bit6 = domingo. Sin días marcados, suena una sola vez y se desactiva.
 */
data class AlarmSpec(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val days: Int,
    val enabled: Boolean,
) {
    val oneShot: Boolean get() = (days and ALL_DAYS) == 0

    /** Próximo disparo estrictamente posterior a [from]. Una alarma de una vez cae hoy o mañana. */
    fun nextTrigger(from: ZonedDateTime): Long? =
        NextTrigger.compute(hour, minute, if (oneShot) ALL_DAYS else days, from)

    fun encode(): String = "$id,$hour,$minute,$days,${if (enabled) 1 else 0}"

    companion object {
        const val ALL_DAYS = 0b1111111
        const val WEEKDAYS = 0b0011111
        const val WEEKEND = 0b1100000

        fun encodeAll(alarms: List<AlarmSpec>): String = alarms.joinToString(";") { it.encode() }

        /** Ignora las entradas mal formadas en lugar de fallar: la lista vive en SharedPreferences. */
        fun decodeAll(text: String): List<AlarmSpec> =
            text.split(';').mapNotNull { entry ->
                val p = entry.split(',')
                if (p.size != 5) return@mapNotNull null
                val id = p[0].toIntOrNull() ?: return@mapNotNull null
                val hour = p[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return@mapNotNull null
                val minute = p[2].toIntOrNull()?.takeIf { it in 0..59 } ?: return@mapNotNull null
                val days = p[3].toIntOrNull() ?: return@mapNotNull null
                AlarmSpec(id, hour, minute, days and ALL_DAYS, p[4] == "1")
            }
    }
}

object AlarmPlan {
    /** Instante del próximo disparo y alarmas que suenan en él (puede haber varias a la misma hora). */
    data class Next(val trigger: Long, val ids: List<Int>)

    fun next(alarms: List<AlarmSpec>, from: ZonedDateTime): Next? {
        val times = alarms.filter { it.enabled }.mapNotNull { a -> a.nextTrigger(from)?.let { a.id to it } }
        val soonest = times.minOfOrNull { it.second } ?: return null
        return Next(soonest, times.filter { it.second == soonest }.map { it.first })
    }
}
