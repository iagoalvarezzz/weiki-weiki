package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.ZoneId
import java.time.ZonedDateTime

class NextTriggerTest {

    private val madrid = ZoneId.of("Europe/Madrid")
    private val weekdays = 0b0011111 // lunes a viernes
    private val everyDay = 0b1111111

    private fun at(y: Int, mo: Int, d: Int, h: Int, mi: Int, s: Int = 0): ZonedDateTime =
        ZonedDateTime.of(y, mo, d, h, mi, s, 0, madrid)

    private fun next(hour: Int, minute: Int, mask: Int, now: ZonedDateTime): ZonedDateTime? =
        NextTrigger.compute(hour, minute, mask, now)?.let { Instant.ofEpochMilli(it).atZone(madrid) }

    @Test
    fun sinDiasDevuelveNull() {
        assertNull(NextTrigger.compute(7, 0, 0, at(2026, 12, 7, 6, 0)))
    }

    @Test
    fun bitsFueraDeLaSemanaSeIgnoran() {
        assertNull(NextTrigger.compute(7, 0, 0b10000000, at(2026, 12, 7, 6, 0)))
    }

    @Test
    fun mismoDiaSiLaHoraNoHaPasado() {
        // 7 dic 2026 es lunes.
        assertEquals(at(2026, 12, 7, 7, 0), next(7, 0, weekdays, at(2026, 12, 7, 6, 30)))
    }

    @Test
    fun alDiaSiguienteSiLaHoraYaPaso() {
        assertEquals(at(2026, 12, 8, 7, 0), next(7, 0, weekdays, at(2026, 12, 7, 7, 30)))
    }

    @Test
    fun exactamenteALaHoraPasaAlSiguiente() {
        // "Estrictamente posterior": a las 7:00:00 en punto no se repite la de hoy.
        assertEquals(at(2026, 12, 8, 7, 0), next(7, 0, weekdays, at(2026, 12, 7, 7, 0)))
    }

    @Test
    fun viernesTardeSaltaAlLunes() {
        // 11 dic 2026 es viernes.
        assertEquals(at(2026, 12, 14, 7, 0), next(7, 0, weekdays, at(2026, 12, 11, 8, 0)))
    }

    @Test
    fun unSoloDiaYaPasadoEsperaUnaSemana() {
        val mondayOnly = 0b0000001
        assertEquals(at(2026, 12, 14, 7, 0), next(7, 0, mondayOnly, at(2026, 12, 7, 7, 1)))
    }

    @Test
    fun domingoEsElBit6() {
        val sundayOnly = 0b1000000
        // 13 dic 2026 es domingo.
        assertEquals(at(2026, 12, 13, 9, 30), next(9, 30, sundayOnly, at(2026, 12, 7, 12, 0)))
    }

    @Test
    fun margenDeUnMinutoNoRepiteLaAlarmaQueAcabaDeSonar() {
        // AlarmReceiver reprograma con 60 s de margen justo cuando suena.
        val ringing = at(2026, 12, 7, 7, 0, 1)
        assertEquals(at(2026, 12, 8, 7, 0), next(7, 0, everyDay, ringing.plusMinutes(1)))
    }

    @Test
    fun cambioDeHorarioDeVerano() {
        // 29 mar 2026 (domingo): en Madrid se pasa de 2:00 a 3:00. Una alarma a las 2:30
        // cae en el hueco y se mueve a la primera hora válida (3:30), no se pierde.
        val result = next(2, 30, everyDay, at(2026, 3, 29, 1, 0))!!
        assertEquals(at(2026, 3, 29, 3, 30), result)
    }
}
