package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId

class DozePlanTest {
    private val zone = ZoneId.of("Europe/Madrid")
    private fun at(d: Int, h: Int, m: Int) =
        LocalDateTime.of(2026, 12, d, h, m).atZone(zone).toInstant().toEpochMilli()

    @Test
    fun codificacionConComasEnLaActividad() {
        val d = Doze(at(15, 16, 20), 15, "Viendo una serie, en el sofá")
        assertEquals(d, DozePlan.decode(DozePlan.encode(d)))
        assertNull(DozePlan.decode("basura"))
    }

    @Test
    fun sugerenciasPrimeroLasTuyasSinRepetir() {
        val mine = listOf(Doze(at(14, 10, 0), 5, "En clase"), Doze(at(15, 10, 0), 5, "Conduciendo"))
        val s = DozePlan.suggestions(mine, Lang.ES)
        assertEquals("Conduciendo", s[0])
        assertEquals("En clase", s[1])
        assertEquals(1, s.count { it == "En clase" })
    }

    @Test
    fun resumenDeLaSemana() {
        val dozes = listOf(
            Doze(at(14, 10, 0), 10, "En clase"),
            Doze(at(15, 10, 0), 20, "en clase"),
            Doze(at(15, 22, 0), 30, "Viendo una serie"),
            Doze(at(1, 10, 0), 60, "Leyendo"), // hace más de 7 días
        )
        val s = DozePlan.summary(dozes, now = at(16, 12, 0))!!
        assertEquals(3, s.count)
        assertEquals(20, s.avgMinutes)
        assertEquals("En clase", s.topActivity)
    }

    @Test
    fun porDia() {
        val dozes = listOf(Doze(at(15, 23, 50), 10, "Leyendo"), Doze(at(15, 10, 0), 5, "En clase"))
        val days = DozePlan.byDay(dozes, zone)
        assertEquals(1, days.size)
        assertEquals(2, days.values.single().size)
    }

    @Test
    fun duracion() {
        assertEquals("1 h 30 min", DozePlan.durationLabel(90))
        assertEquals("5 min", DozePlan.durationLabel(5))
    }
}
