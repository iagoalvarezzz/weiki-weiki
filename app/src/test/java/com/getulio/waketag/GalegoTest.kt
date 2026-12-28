package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

class GalegoTest {
    private val madrid = ZoneId.of("Europe/Madrid")
    private val now = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, madrid) // luns 7 dec 2026, 22:00
    private fun at(d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(2026, 12, d, h, mi, 0, 0, madrid).toInstant().toEpochMilli()

    @Test
    fun cando() {
        assertEquals("hoxe ás 23:05", AlarmText.whenText(at(7, 23, 5), now, Lang.GL))
        assertEquals("mañá ás 07:00", AlarmText.whenText(at(8, 7, 0), now, Lang.GL))
        assertEquals("o sáb 12 dec ás 09:30", AlarmText.whenText(at(12, 9, 30), now, Lang.GL))
        assertEquals("Hai unha alarma para mañá ás 07:00", AlarmText.notificationTitle(at(8, 7, 0), now, Lang.GL))
    }

    @Test
    fun tempoQueFalta() {
        assertEquals("Quedan 8 horas e 15 minutos para que soe", AlarmText.remainingSentence((8 * 60 + 15) * 60_000L, Lang.GL))
        assertEquals("Queda 1 hora para que soe", AlarmText.remainingSentence(3_600_000L, Lang.GL))
        assertEquals("Quedan 2 días, 1 hora e 1 minuto para que soe", AlarmText.remainingSentence((2 * 1440 + 61) * 60_000L, Lang.GL))
        assertEquals("Está a piques de soar", AlarmText.remainingSentence(0L, Lang.GL))
    }

    @Test
    fun dias() {
        assertEquals("De luns a venres", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.WEEKDAYS, true), now, Lang.GL))
        assertEquals("Fins de semana", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.WEEKEND, true), now, Lang.GL))
        assertEquals("Todos os días", AlarmText.days(AlarmSpec(1, 7, 0, AlarmSpec.ALL_DAYS, true), now, Lang.GL))
        // Luns, mércores e venres.
        assertEquals("L Mé V", AlarmText.days(AlarmSpec(1, 7, 0, 0b0010101, true), now, Lang.GL))
    }

    @Test
    fun datasEVolume() {
        assertEquals("Mércores 23 dec", SleepText.date(LocalDate.of(2026, 12, 23), Lang.GL))
        assertEquals("Xoves 1 xan", SleepText.date(LocalDate.of(2026, 1, 1), Lang.GL))
        assertEquals("Chega ao máximo en 30 s", VolumeRamp.label(30, Lang.GL))
        assertTrue("Na clase" in DozePlan.suggestions(emptyList(), Lang.GL))
    }

    /** Ningún idioma se queda sen textos montados en Kotlin (fallaría ao mostralos). */
    @Test
    fun todosOsIdiomasTenTextos() {
        for (lang in Lang.values()) {
            AlarmText.whenText(at(12, 9, 30), now, lang)
            AlarmText.days(AlarmSpec(1, 7, 0, 0b0010101, true), now, lang)
            SleepText.date(LocalDate.of(2026, 12, 23), lang)
            VolumeRamp.label(0, lang)
            assertTrue(DozePlan.suggestions(emptyList(), lang).isNotEmpty())
        }
    }
}
