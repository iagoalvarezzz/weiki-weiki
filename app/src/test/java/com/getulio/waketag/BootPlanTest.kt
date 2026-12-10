package com.getulio.waketag

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BootPlanTest {
    private val now = 1_800_000_000_000L
    private val min = 60_000L

    @Test
    fun alarmaQueTocabaConElMovilApagadoSuena() {
        // Apagado a las 6:55 para esquivar la de las 7:00, encendido a las 7:20.
        assertTrue(BootPlan.missed(now - 20 * min, now))
    }

    @Test
    fun alarmaFuturaNoSeConsideraPerdida() {
        assertFalse(BootPlan.missed(now + 5 * min, now))
    }

    @Test
    fun sinAlarmaProgramadaNoHayNadaQueRecuperar() {
        assertFalse(BootPlan.missed(0L, now))
    }

    @Test
    fun masAllaDeSeisHorasSeDaPorPerdida() {
        assertTrue(BootPlan.missed(now - 6 * 60 * min, now))
        assertFalse(BootPlan.missed(now - 6 * 60 * min - 1, now))
    }
}
