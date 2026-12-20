package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class SleepPlanTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private fun at(d: Int, h: Int, m: Int) =
        LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun nocheNormal() {
        val e = SleepPlan.entry(lastArmed = at(14, 23, 40), wake = at(15, 7, 55), previous = null)
        assertEquals(SleepEntry(at(14, 23, 40), at(15, 7, 55)), e)
        assertEquals("8 h 15 min", SleepText.duration(e!!.durationMs))
    }

    @Test
    fun sinActivarAlarmaEsaNocheLaHoraDeAcostarseQuedaEnBlanco() {
        val prev = SleepEntry(at(14, 0, 10), at(14, 7, 50))
        // La última activación es de antes de la noche anterior: alarma repetida que no se tocó.
        val e = SleepPlan.entry(lastArmed = at(14, 0, 10), wake = at(15, 7, 50), previous = prev)
        assertEquals(SleepEntry(0, at(15, 7, 50)), e)
    }

    @Test
    fun activacionDeHaceMasDe16HorasNoCuenta() {
        val e = SleepPlan.entry(lastArmed = at(14, 12, 0), wake = at(15, 7, 0), previous = null)
        assertEquals(0L, e!!.bed)
    }

    @Test
    fun segundaAlarmaDeLaMismaMananaNoSeApunta() {
        val prev = SleepEntry(at(14, 23, 0), at(15, 7, 0))
        assertNull(SleepPlan.entry(lastArmed = at(14, 23, 0), wake = at(15, 7, 15), previous = prev))
    }

    @Test
    fun siesta() {
        val prev = SleepEntry(at(14, 23, 0), at(15, 7, 0))
        val e = SleepPlan.entry(lastArmed = at(15, 15, 0), wake = at(15, 15, 40), previous = prev)
        assertEquals(SleepEntry(at(15, 15, 0), at(15, 15, 40)), e)
    }

    @Test
    fun mediaDeHorasQueCruzanMedianoche() {
        assertEquals(0, SleepPlan.meanClock(listOf(23 * 60 + 30, 30)))
        assertEquals(7 * 60 + 45, SleepPlan.meanClock(listOf(7 * 60 + 30, 8 * 60)))
    }

    @Test
    fun resumenDeLaSemana() {
        val nights = listOf(
            SleepEntry(at(10, 23, 0), at(11, 7, 0)), // 8 h
            SleepEntry(at(11, 23, 30), at(12, 7, 0)), // 7 h 30
            SleepEntry(0, at(13, 7, 0)), // desconocida: no cuenta
            SleepEntry(at(1, 23, 0), at(2, 7, 0)), // hace más de 7 días: no cuenta
        )
        val s = SleepPlan.summary(nights, now = at(13, 12, 0), zone = zone)!!
        assertEquals(2, s.nights)
        assertEquals("7 h 45 min", SleepText.duration(s.avgSleepMs))
        assertEquals("23:15", SleepText.clock(s.avgBedMin))
        assertEquals("07:00", SleepText.clock(s.avgWakeMin))
    }

    @Test
    fun sinNochesNoHayResumen() {
        assertNull(SleepPlan.summary(emptyList(), now = at(13, 12, 0), zone = zone))
    }

    @Test
    fun codificacion() {
        val e = SleepEntry(at(14, 23, 40), at(15, 7, 55))
        assertEquals(e, SleepPlan.decode(SleepPlan.encode(e)))
        assertNull(SleepPlan.decode("basura"))
    }

    @Test
    fun fecha() {
        assertEquals("Martes 15 dic", SleepText.morning(at(15, 7, 55), zone))
    }
}
