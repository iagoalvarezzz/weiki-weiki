package com.getulio.waketag

import java.time.Instant
import java.time.ZonedDateTime

/**
 * Textos de las alarmas para la lista y la notificación, en español, inglés o gallego. Sin APIs de Android
 * ni de Locale, para que salgan igual en cualquier móvil y se puedan probar en el ordenador.
 */
object AlarmText {
    /** Palabras de cada idioma. */
    private class Words(
        val dayLetters: List<String>,
        val dayShort: List<String>,
        val monthShort: List<String>,
        val today: String,
        val tomorrow: String,
        /** "hoy a las 07:00" a partir del día ("hoy") y la hora. */
        val atTime: (day: String, time: String) -> String,
        /** "el sáb 12 dic" a partir de "sáb 12 dic". */
        val onDate: (date: String) -> String,
        val alarmFor: (whenText: String) -> String,
        val aboutToRing: String,
        val day: Pair<String, String>,
        val hour: Pair<String, String>,
        val minute: Pair<String, String>,
        val and: String,
        /** Frase final a partir de las partes ("8 horas y 15 minutos") y si la primera es singular. */
        val remaining: (joined: String, singular: Boolean) -> String,
        val once: String,
        val everyDay: String,
        val weekdays: String,
        val weekends: String,
    )

    private val ES = Words(
        dayLetters = listOf("L", "M", "X", "J", "V", "S", "D"),
        dayShort = listOf("lun", "mar", "mié", "jue", "vie", "sáb", "dom"),
        monthShort = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"),
        today = "hoy", tomorrow = "mañana",
        atTime = { d, t -> "$d a las $t" },
        onDate = { "el $it" },
        alarmFor = { "Hay una alarma para $it" },
        aboutToRing = "Está a punto de sonar",
        day = "día" to "días", hour = "hora" to "horas", minute = "minuto" to "minutos",
        and = " y ",
        remaining = { j, one -> "${if (one) "Queda" else "Quedan"} $j para que suene" },
        once = "Una vez", everyDay = "Todos los días", weekdays = "Lunes a viernes", weekends = "Fines de semana",
    )

    private val EN = Words(
        // En inglés las iniciales se repiten (T, S): se usan abreviaturas.
        dayLetters = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
        dayShort = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"),
        monthShort = listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
        today = "today", tomorrow = "tomorrow",
        atTime = { d, t -> "$d at $t" },
        onDate = { it },
        alarmFor = { "Alarm set for $it" },
        aboutToRing = "About to ring",
        day = "day" to "days", hour = "hour" to "hours", minute = "minute" to "minutes",
        and = " and ",
        remaining = { j, _ -> "$j until it rings" },
        once = "Once", everyDay = "Every day", weekdays = "Weekdays", weekends = "Weekends",
    )

    private val GL = Words(
        // Martes e mércores empezan igual: "Mé" para o mércores.
        dayLetters = listOf("L", "M", "Mé", "X", "V", "S", "D"),
        dayShort = listOf("lun", "mar", "mér", "xov", "ven", "sáb", "dom"),
        monthShort = listOf("xan", "feb", "mar", "abr", "mai", "xuñ", "xul", "ago", "set", "out", "nov", "dec"),
        today = "hoxe", tomorrow = "mañá",
        atTime = { d, t -> "$d ás $t" },
        onDate = { "o $it" },
        alarmFor = { "Hai unha alarma para $it" },
        aboutToRing = "Está a piques de soar",
        day = "día" to "días", hour = "hora" to "horas", minute = "minuto" to "minutos",
        and = " e ",
        remaining = { j, one -> "${if (one) "Queda" else "Quedan"} $j para que soe" },
        once = "Unha vez", everyDay = "Todos os días", weekdays = "De luns a venres", weekends = "Fins de semana",
    )

    private fun words(lang: Lang): Words = when (lang) {
        Lang.ES -> ES
        Lang.EN -> EN
        Lang.GL -> GL
    }

    fun hhmm(hour: Int, minute: Int): String = "%02d:%02d".format(hour, minute)

    private fun shortDate(t: ZonedDateTime, w: Words): String =
        "${w.dayShort[t.dayOfWeek.value - 1]} ${t.dayOfMonth} ${w.monthShort[t.monthValue - 1]}"

    private fun daysAhead(trigger: Long, now: ZonedDateTime): Pair<ZonedDateTime, Long> {
        val t = Instant.ofEpochMilli(trigger).atZone(now.zone)
        return t to java.time.temporal.ChronoUnit.DAYS.between(now.toLocalDate(), t.toLocalDate())
    }

    /** "hoy a las 07:00", "mañana a las 07:00" o "el sáb 12 dic a las 07:00". */
    fun whenText(trigger: Long, now: ZonedDateTime, lang: Lang): String {
        val w = words(lang)
        val (t, days) = daysAhead(trigger, now)
        val day = when (days) {
            0L -> w.today
            1L -> w.tomorrow
            else -> w.onDate(shortDate(t, w))
        }
        return w.atTime(day, hhmm(t.hour, t.minute))
    }

    /** "hoy", "mañana" o "sáb 12 dic". */
    fun dayWord(trigger: Long, now: ZonedDateTime, lang: Lang): String {
        val w = words(lang)
        val (t, days) = daysAhead(trigger, now)
        return when (days) {
            0L -> w.today
            1L -> w.tomorrow
            else -> shortDate(t, w)
        }
    }

    /** Título de la notificación: "Hay una alarma para mañana a las 07:00". */
    fun notificationTitle(trigger: Long, now: ZonedDateTime, lang: Lang): String =
        words(lang).alarmFor(whenText(trigger, now, lang))

    /**
     * Texto de la notificación: "Quedan 8 horas y 15 minutos para que suene".
     * Redondea hacia arriba al minuto, igual que [until].
     */
    fun remainingSentence(ms: Long, lang: Lang): String {
        val w = words(lang)
        if (ms <= 0L) return w.aboutToRing
        val totalMin = (ms + 59_999L) / 60_000L
        val d = totalMin / 1440
        val h = (totalMin % 1440) / 60
        val m = totalMin % 60
        val parts = buildList {
            if (d > 0) add(plural(d, w.day))
            if (h > 0) add(plural(h, w.hour))
            if (m > 0) add(plural(m, w.minute))
        }
        val joined = if (parts.size == 1) parts[0] else parts.dropLast(1).joinToString(", ") + w.and + parts.last()
        val first = if (d > 0) d else if (h > 0) h else m
        return w.remaining(joined, first == 1L)
    }

    private fun plural(n: Long, forms: Pair<String, String>) = "$n ${if (n == 1L) forms.first else forms.second}"

    /** Tiempo restante redondeado hacia arriba al minuto: "45 min", "8 h", "8 h 15 min". Igual en todos los idiomas. */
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
        val w = words(lang)
        return when {
            alarm.oneShot -> {
                val next = if (alarm.enabled) alarm.nextTrigger(now) else null
                if (next == null) w.once
                else {
                    val day = Instant.ofEpochMilli(next).atZone(now.zone).toLocalDate()
                    "${w.once} · ${if (day == now.toLocalDate()) w.today else w.tomorrow}"
                }
            }
            alarm.days == AlarmSpec.ALL_DAYS -> w.everyDay
            alarm.days == AlarmSpec.WEEKDAYS -> w.weekdays
            alarm.days == AlarmSpec.WEEKEND -> w.weekends
            else -> w.dayLetters.filterIndexed { i, _ -> ((alarm.days shr i) and 1) == 1 }.joinToString(" ")
        }
    }
}
