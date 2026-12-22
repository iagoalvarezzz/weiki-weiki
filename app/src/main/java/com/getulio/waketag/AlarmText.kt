package com.getulio.waketag

import java.time.Instant
import java.time.ZonedDateTime

/**
 * Textos de las alarmas para la lista y la notificación, en español o inglés. Sin APIs de Android
 * ni de Locale, para que salgan igual en cualquier móvil y se puedan probar en el ordenador.
 */
object AlarmText {
    private val DAY_LETTERS = mapOf(
        Lang.ES to listOf("L", "M", "X", "J", "V", "S", "D"),
        // En inglés las iniciales se repiten (T, S): se usan abreviaturas.
        Lang.EN to listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
    )
    private val DAY_SHORT = mapOf(
        Lang.ES to listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom"),
        Lang.EN to listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
    )
    private val MONTH_SHORT = mapOf(
        Lang.ES to listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"),
        Lang.EN to listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
    )

    fun hhmm(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    private fun shortDate(t: ZonedDateTime, lang: Lang): String =
        "${DAY_SHORT.getValue(lang)[t.dayOfWeek.value - 1]} ${t.dayOfMonth} ${MONTH_SHORT.getValue(lang)[t.monthValue - 1]}"

    private fun daysAhead(trigger: Long, now: ZonedDateTime): Pair<ZonedDateTime, Long> {
        val t = Instant.ofEpochMilli(trigger).atZone(now.zone)
        return t to java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())
    }

    /** "hoy a las 07:00", "mañana a las 07:00" o "el sáb 12 dic a las 07:00". */
    fun whenText(trigger: Long, now: ZonedDateTime, lang: Lang): String {
        val (t, days) = daysAhead(trigger, now)
        val time = hhmm(t.hour, t.minute)
        return when (lang) {
            Lang.ES -> when (days) {
                0L -> "hoy a las $time"
                1L -> "mañana a las $time"
                else -> "el ${shortDate(t, lang)} a las $time"
            }
            Lang.EN -> when (days) {
                0L -> "today at $time"
                1L -> "tomorrow at $time"
                else -> "${shortDate(t, lang)} at $time"
            }
        }
    }

    /** "hoy", "mañana" o "sáb 12 dic". */
    fun dayWord(trigger: Long, now: ZonedDateTime, lang: Lang): String {
        val (t, days) = daysAhead(trigger, now)
        return when (days) {
            0L -> if (lang == Lang.ES) "hoy" else "today"
            1L -> if (lang == Lang.ES) "mañana" else "tomorrow"
            else -> shortDate(t, lang)
        }
    }

    /** Título de la notificación: "Hay una alarma para mañana a las 07:00". */
    fun notificationTitle(trigger: Long, now: ZonedDateTime, lang: Lang): String = when (lang) {
        Lang.ES -> "Hay una alarma para ${whenText(trigger, now, lang)}"
        Lang.EN -> "Alarm set for ${whenText(trigger, now, lang)}"
    }

    /**
     * Texto de la notificación: "Quedan 8 horas y 15 minutos para que suene".
     * Redondea hacia arriba al minuto, igual que [until].
     */
    fun remainingSentence(ms: Long, lang: Lang): String {
        if (ms <= 0L) return if (lang == Lang.ES) "Está a punto de sonar" else "About to ring"
        val totalMin = (ms + 59_999L) / 60_000L
        val d = totalMin / 1440
        val h = (totalMin % 1440) / 60
        val m = totalMin % 60
        val es = lang == Lang.ES
        val parts = buildList {
            if (d > 0) add(plural(d, if (es) "día" else "day", if (es) "días" else "days"))
            if (h > 0) add(plural(h, if (es) "hora" else "hour", if (es) "horas" else "hours"))
            if (m > 0) add(plural(m, if (es) "minuto" else "minute", if (es) "minutos" else "minutes"))
        }
        val and = if (es) " y " else " and "
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + and + parts.last()
        if (!es) return "$joined until it rings"
        val first = if (d > 0) d else if (h > 0) h else m
        return "${if (first == 1L) "Queda" else "Quedan"} $joined para que suene"
    }

    private fun plural(n: Long, one: String, many: String) = "$n ${if (n == 1L) one else many}"

    /** Tiempo restante redondeado hacia arriba al minuto: "45 min", "8 h", "8 h 15 min". Igual en los dos idiomas. */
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
    fun days(alarm: AlarmSpec, now: ZonedDateTime, lang: Lang): String {
        val es = lang == Lang.ES
        return when {
            alarm.oneShot -> {
                val next = if (alarm.enabled) alarm.nextTrigger(now) else null
                val once = if (es) "Una vez" else "Once"
                if (next == null) once
                else {
                    val day = Instant.ofEpochMilli(next).atZone(now.zone).toLocalDate()
                    val word = if (day == now.toLocalDate()) (if (es) "hoy" else "today") else (if (es) "mañana" else "tomorrow")
                    "$once · $word"
                }
            }
            alarm.days == AlarmSpec.ALL_DAYS -> if (es) "Todos los días" else "Every day"
            alarm.days == AlarmSpec.WEEKDAYS -> if (es) "Lunes a viernes" else "Weekdays"
            alarm.days == AlarmSpec.WEEKEND -> if (es) "Fines de semana" else "Weekends"
            else -> DAY_LETTERS.getValue(lang).filterIndexed { i, _ -> ((alarm.days shr i) and 1) == 1 }.joinToString(" ")
        }
    }
}
