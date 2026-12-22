package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmTextTest {

    private val madrid = ZoneId.of("Europe/Madrid")

    // Lunes 7 dic 2026, 22:00
    private val now = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, madrid)

    private fun at(d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(2026, 12, d, h, mi, 0, 0, madrid).toInstant().toEpochMilli()

    @Test
    fun cuandoHoyMananaYOtroDia() {
        assertEquals("hoy a las 23:05", AlarmText.whenText(at(7, 23, 5), now, Lang.ES))
        assertEquals("mañana a las 07:00", AlarmText.whenText(at(8, 7, 0), now, Lang.ES))
        assertEquals("el sáb 12 dic a las 09:30", AlarmText.whenText(at(12, 9, 30), now, Lang.ES))
    }

    @Test
    fun tiempoRestanteRedondeaHaciaArriba() {
        assertEquals("1 min", AlarmText.until(1_000L))
        assertEquals("45 min", AlarmText.until(45 * 60_000L))
        assertEquals("8 h", AlarmText.until(8 * 3_600_000L))
        assertEquals("9 h 1 min", AlarmText.until(9 * 3_600_000L + 1L))
        assertEquals("0 min", AlarmText.until(-5_000L))
    }

    @Test
    fun resumenDeDias() {
        assertEquals("Lunes a viernes", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.WEEKDAYS, true), now, Lang.ES))
        assertEquals("Fines de semana", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.WEEKEND, true), now, Lang.ES))
        assertEquals("Todos los días", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.ALL_DAYS, true), now, Lang.ES))
        assertEquals("L X V", AlarmText.days(AlarmSpec(1, 7, 0, 0b0010101, true), now, Lang.ES))
    }

    @Test
    fun unaVezDiceHoyOManana() {
        assertEquals("Una vez · hoy", AlarmText.days(AlarmSpec(1, 23, 30, 0, true), now, Lang.ES))
        assertEquals("Una vez · mañana", AlarmText.days(AlarmSpec(1, 7, 0, 0, true), now, Lang.ES))
        assertEquals("Una vez", AlarmText.days(AlarmSpec(1, 7, 0, 0, false), now, Lang.ES))
    }

    @Test
    fun tituloDeLaNotificacion() {
        assertEquals("Hay una alarma para mañana a las 07:00", AlarmText.notificationTitle(at(8, 7, 0), now, Lang.ES))
        assertEquals("Hay una alarma para hoy a las 23:15", AlarmText.notificationTitle(at(7, 23, 15), now, Lang.ES))
    }

    @Test
    fun fraseDeTiempoRestante() {
        val min = 60_000L
        val hour = 60 * min
        assertEquals("Quedan 8 horas y 15 minutos para que suene", AlarmText.remainingSentence(8 * hour + 15 * min, Lang.ES))
        assertEquals("Queda 1 hora y 5 minutos para que suene", AlarmText.remainingSentence(hour + 5 * min, Lang.ES))
        assertEquals("Quedan 2 horas para que suene", AlarmText.remainingSentence(2 * hour, Lang.ES))
        assertEquals("Queda 1 minuto para que suene", AlarmText.remainingSentence(20_000L, Lang.ES))
        assertEquals("Quedan 45 minutos para que suene", AlarmText.remainingSentence(44 * min + 1, Lang.ES))
        assertEquals("Quedan 2 días, 3 horas y 1 minuto para que suene",
            AlarmText.remainingSentence(2 * 24 * hour + 3 * hour + min, Lang.ES))
        assertEquals("Está a punto de sonar", AlarmText.remainingSentence(0L, Lang.ES))
    }

    @Test
    fun palabraDelDia() {
        assertEquals("hoy", AlarmText.dayWord(at(7, 23, 0), now, Lang.ES))
        assertEquals("mañana", AlarmText.dayWord(at(8, 7, 0), now, Lang.ES))
        assertEquals("sáb 12 dic", AlarmText.dayWord(at(12, 7, 0), now, Lang.ES))
    }

    @Test
    fun englishTexts() {
        assertEquals("today at 23:05", AlarmText.whenText(at(7, 23, 5), now, Lang.EN))
        assertEquals("tomorrow at 07:00", AlarmText.whenText(at(8, 7, 0), now, Lang.EN))
        assertEquals("Sat 12 Dec at 09:30", AlarmText.whenText(at(12, 9, 30), now, Lang.EN))
        assertEquals("Alarm set for tomorrow at 07:00", AlarmText.notificationTitle(at(8, 7, 0), now, Lang.EN))
        assertEquals("8 hours and 15 minutes until it rings", AlarmText.remainingSentence(8 * 3_600_000L + 15 * 60_000L, Lang.EN))
        assertEquals("1 minute until it rings", AlarmText.remainingSentence(20_000L, Lang.EN))
        assertEquals("About to ring", AlarmText.remainingSentence(0L, Lang.EN))
        assertEquals("Weekdays", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.WEEKDAYS, true), now, Lang.EN))
        assertEquals("Mon Wed Fri", AlarmText.days(AlarmSpec(1, 7, 0, 0b0010101, true), now, Lang.EN))
        assertEquals("Once · tomorrow", AlarmText.days(AlarmSpec(1, 7, 0, 0, true), now, Lang.EN))
        assertEquals("Sat 12 Dec", AlarmText.dayWord(at(12, 7, 0), now, Lang.EN))
    }
}
