package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AlarmPlanTest {

    private val madrid = ZoneId.of("Europe/Madrid")

    private fun at(d: Int, h: Int, mi: Int): Long =
        ZonedDateTime.of(2026, 12, d, h, mi, 0, 0, madrid).toInstant().toEpochMilli()

    // Lunes 7 dic 2026, 22:00
    private val mondayNight = ZonedDateTime.of(2026, 12, 7, 22, 0, 0, 0, madrid)

    @Test
    fun codificarYDecodificarConservaLaLista() {
        val list = listOf(
            AlarmSpec(1, 7, 0, AlarmSpec.WEEKDAYS, true),
            AlarmSpec(2, 9, 30, 0, false),
        )
        assertEquals(list, AlarmSpec.decodeAll(AlarmSpec.encodeAll(list)))
    }

    @Test
    fun listaVaciaYEntradasRotasSeIgnoran() {
        assertEquals(emptyList<AlarmSpec>(), AlarmSpec.decodeAll(""))
        assertEquals(
            listOf(AlarmSpec(3, 6, 15, 1, true)),
            AlarmSpec.decodeAll("basura;1,25,0,1,1;3,6,15,1,1;4,7")
        )
    }

    @Test
    fun sinAlarmasActivasNoHayProxima() {
        assertNull(AlarmPlan.next(emptyList(), mondayNight))
        assertNull(AlarmPlan.next(listOf(AlarmSpec(1, 7, 0, AlarmSpec.ALL_DAYS, false)), mondayNight))
    }

    @Test
    fun eligeLaMasProximaEntreVarias() {
        val alarms = listOf(
            AlarmSpec(1, 7, 30, AlarmSpec.WEEKDAYS, true),
            AlarmSpec(2, 6, 45, AlarmSpec.WEEKDAYS, true),
            AlarmSpec(3, 5, 0, AlarmSpec.WEEKDAYS, false), // desactivada: no cuenta
        )
        assertEquals(AlarmPlan.Next(at(8, 6, 45), listOf(2)), AlarmPlan.next(alarms, mondayNight))
    }

    @Test
    fun dosAlarmasALaMismaHoraSuenanJuntas() {
        val alarms = listOf(
            AlarmSpec(1, 7, 0, AlarmSpec.WEEKDAYS, true),
            AlarmSpec(2, 7, 0, 0, true),
        )
        val next = AlarmPlan.next(alarms, mondayNight)!!
        assertEquals(at(8, 7, 0), next.trigger)
        assertEquals(setOf(1, 2), next.ids.toSet())
    }

    @Test
    fun unaVezCaeHoySiLaHoraNoHaPasado() {
        val alarm = AlarmSpec(1, 23, 15, 0, true)
        assertTrue(alarm.oneShot)
        assertEquals(at(7, 23, 15), alarm.nextTrigger(mondayNight))
    }

    @Test
    fun unaVezCaeMananaSiLaHoraYaPaso() {
        assertEquals(at(8, 7, 0), AlarmSpec(1, 7, 0, 0, true).nextTrigger(mondayNight))
    }

    @Test
    fun unaRepetidaNoEsDeUnaVez() {
        assertFalse(AlarmSpec(1, 7, 0, AlarmSpec.WEEKEND, true).oneShot)
        // Sábado 12 dic a las 7:00.
        assertEquals(at(12, 7, 0), AlarmSpec(1, 7, 0, AlarmSpec.WEEKEND, true).nextTrigger(mondayNight))
    }
}
