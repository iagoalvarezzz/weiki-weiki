package com.getulio.waketag

import java.time.Instant
import java.time.ZonedDateTime

/**
 * Textos de las alarmas para la lista y la notificación. Sin APIs de Android ni de Locale,
 * para que salgan igual en cualquier móvil y se puedan probar en el ordenador.
 */
object AlarmText {
    private val DAY_LETTERS = listOf("L", "M", "X", "J", "V", "S", "D")
    private val DAY_SHORT = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom")
    private val MONTH_SHORT = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    fun hhmm(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    /** "hoy a las 07:00", "mañana a las 07:00" o "el sáb 12 dic a las 07:00". */
    fun whenText(trigger: Long, now: ZonedDateTime): String {
        val t = Instant.ofEpochMilli(trigger).atZone(now.zone)
        val time = hhmm(t.hour, t.minute)
        val days = java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())
        return when (days) {
            0L -> "hoy a las $time"
            1L -> "mañana a las $time"
            else -> "el ${DAY_SHORT[t.dayOfWeek.value - 1]} ${t.dayOfMonth} ${MONTH_SHORT[t.monthValue - 1]} a las $time"
        }
    }

    /** "hoy", "mañana" o "sáb 12 dic". */
    fun dayWord(trigger: Long, now: ZonedDateTime): String {
        val t = Instant.ofEpochMilli(trigger).atZone(now.zone)
        return when (java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())) {
            0L -> "hoy"
            1L -> "mañana"
            else -> "${DAY_SHORT[t.dayOfWeek.value - 1]} ${t.dayOfMonth} ${MONTH_SHORT[t.monthValue - 1]}"
        }
    }

    /** Título de la notificación: "Hay una alarma para mañana a las 07:00". */
    fun notificationTitle(trigger: Long, now: ZonedDateTime): String =
        "Hay una alarma para ${whenText(trigger, now)}"

    /**
     * Texto de la notificación: "Quedan 8 horas y 15 minutos para que suene".
     * Redondea hacia arriba al minuto, igual que [until].
     */
    fun remainingSentence(ms: Long): String {
        if (ms <= 0L) return "Está a punto de sonar"
        val totalMin = (ms + 59_999L) / 60_000L
        val d = totalMin / 1440
        val h = (totalMin % 1440) / 60
        val m = totalMin % 60
        val parts = buildList {
            if (d > 0) add(plural(d, "día", "días"))
            if (h > 0) add(plural(h, "hora", "horas"))
            if (m > 0) add(plural(m, "minuto", "minutos"))
        }
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + " y " + parts.last()
        val first = if (d > 0) d else if (h > 0) h else m
        return "${if (first == 1L) "Queda" else "Quedan"} $joined para que suene"
    }

    private fun plural(n: Long, one: String, many: String) = "$n ${if (n == 1L) one else many}"

    /** Tiempo restante redondeado hacia arriba al minuto: "45 min", "8 h", "8 h 15 min". */
    fun until(ms: Long): String {
        val totalMin = (maxOf(ms, 0L) + 59_999L) / 60_000L
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m min"
        }
    }

    /** Resumen de los días: "Lunes a viernes", "L X V", "Una vez · mañana"... */
    fun days(alarm: AlarmSpec, now: ZonedDateTime): String = when {
        alarm.oneShot -> {
            val next = if (alarm.enabled) alarm.nextTrigger(now) else null
            if (next == null) "Una vez"
            else {
                val day = Instant.ofEpochMilli(next).atZone(now.zone).toLocalDate()
                if (day == now.toLocalDate()) "Una vez · hoy" else "Una vez · mañana"
            }
        }
        alarm.days == AlarmSpec.ALL_DAYS -> "Todos los días"
        alarm.days == AlarmSpec.WEEKDAYS -> "Lunes a viernes"
        alarm.days == AlarmSpec.WEEKEND -> "Fines de semana"
        else -> DAY_LETTERS.filterIndexed { i, _ -> ((alarm.days shr i) and 1) == 1 }.joinToString(" ")
    }
}
