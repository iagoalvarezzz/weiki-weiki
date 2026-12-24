package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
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
        assertEquals("Martes 15 dic", SleepText.morning(at(15, 7, 55), zone, Lang.ES))
        assertEquals("Tuesday 15 Dec", SleepText.morning(at(15, 7, 55), zone, Lang.EN))
    }

    // --- Siestas ---------------------------------------------------------------------------

    private val manana = SleepEntry(at(14, 23, 30), at(15, 7, 30))

    @Test
    fun siestaPocoDespuesDeLevantarseSeApunta() {
        // Antes se descartaba por caer a menos de 4 h del despertar anterior.
        val e = SleepPlan.entry(lastArmed = at(15, 9, 0), wake = at(15, 9, 40), previous = manana)
        assertEquals(SleepEntry(at(15, 9, 0), at(15, 9, 40)), e)
    }

    @Test
    fun alarmaPuestaTrasLevantarseYAntesDeLas21EsSiesta() {
        val siesta = SleepEntry(at(15, 15, 10), at(15, 15, 40))
        assertTrue(SleepPlan.isNap(siesta, listOf(manana, siesta), zone))
    }

    @Test
    fun aLas21YaEsNoche() {
        val noche = SleepEntry(at(15, 21, 0), at(16, 7, 0))
        assertFalse(SleepPlan.isNap(noche, listOf(manana, noche), zone))
    }

    @Test
    fun acostarseDeMadrugadaNoEsSiesta() {
        // 01:30 es antes de las 21:00, pero ese día aún no te habías levantado.
        val noche = SleepEntry(at(16, 1, 30), at(16, 9, 0))
        assertFalse(SleepPlan.isNap(noche, listOf(manana, noche), zone))
    }

    @Test
    fun sinDespertarApuntadoEseDiaCuentaDesdeLas12() {
        val tarde = SleepEntry(at(17, 16, 0), at(17, 16, 30))
        val manana = SleepEntry(at(17, 9, 0), at(17, 10, 0))
        assertTrue(SleepPlan.isNap(tarde, listOf(tarde), zone))
        assertFalse(SleepPlan.isNap(manana, listOf(manana), zone))
    }

    @Test
    fun laSiestaVaEnElMismoDiaYNoCuentaParaLaHoraDeAcostarse() {
        val siesta = SleepEntry(at(15, 15, 10), at(15, 15, 40))
        val all = listOf(manana, siesta)
        val day = SleepPlan.days(all, zone).single()
        assertEquals(listOf(manana), day.nights)
        assertEquals(listOf(siesta), day.naps)
        val s = SleepPlan.summary(all, now = at(15, 20, 0), zone = zone)!!
        assertEquals(1, s.nights)
        assertEquals("23:30", SleepText.clock(s.avgBedMin))
        assertEquals(1, s.naps)
        assertEquals("30 min", SleepText.duration(s.avgNapMs))
    }

    @Test
    fun alarmaQueSuenaDeNocheAntesDeMedianocheEsSiesta() {
        // Puesta después de las 21:00, pero suena a las 22:00 / 23:15: nunca es el despertar.
        val a = SleepEntry(at(15, 21, 20), at(15, 22, 0))
        val b = SleepEntry(at(15, 22, 30), at(15, 23, 15))
        val all = listOf(manana, a, b)
        assertTrue(SleepPlan.isNap(a, all, zone))
        assertTrue(SleepPlan.isNap(b, all, zone))
        assertEquals(listOf(a, b), SleepPlan.days(all, zone).single().naps)
    }

    @Test
    fun alarmaDeNocheSinHoraDePonerlaTambienEsSiesta() {
        val e = SleepEntry(0, at(15, 23, 15))
        assertTrue(SleepPlan.isNap(e, listOf(manana, e), zone))
    }

    @Test
    fun despuesDeMedianocheYaNoCuentaPorLaHoraDeSonar() {
        val e = SleepEntry(at(15, 23, 0), at(16, 0, 30))
        assertFalse(SleepPlan.isNap(e, listOf(manana, e), zone))
    }

    // --- Volver a la cama ------------------------------------------------------------------

    private val noche = SleepEntry(at(14, 23, 40), at(15, 7, 0))

    @Test
    fun volverALaCamaAlargaLaNocheYNoEsSiesta() {
        // Apaga a las 07:00, pone otra a las 07:02 para las 07:22.
        val r = SleepPlan.record(lastArmed = at(15, 7, 2), wake = at(15, 7, 22), previous = noche)
        val updated = SleepEntry(at(14, 23, 40), at(15, 7, 22), awakeMs = 2 * 60_000L)
        assertEquals(SleepPlan.Record.Extend(noche, updated), r)
        // Duerme 7 h 20 + 20 min; los 2 min despierto no cuentan.
        assertEquals("7 h 40 min", SleepText.duration(updated.durationMs))
        val days = SleepPlan.days(listOf(updated), zone)
        assertEquals(listOf(updated), days.single().nights)
        assertTrue(days.single().naps.isEmpty())
        val sum = SleepPlan.summary(listOf(updated), now = at(15, 12, 0), zone = zone)!!
        assertEquals(7 * 60 + 22, sum.avgWakeMin)
        assertEquals(0, sum.naps)
    }

    @Test
    fun volverALaCamaVariasVecesSumaLoDespierto() {
        val r1 = SleepPlan.record(at(15, 7, 1), at(15, 7, 20), noche) as SleepPlan.Record.Extend
        val r2 = SleepPlan.record(at(15, 7, 25), at(15, 7, 45), r1.updated) as SleepPlan.Record.Extend
        assertEquals(at(15, 7, 45), r2.updated.wake)
        assertEquals(6 * 60_000L, r2.updated.awakeMs)
        assertEquals(at(14, 23, 40), r2.updated.bed)
    }

    @Test
    fun alarmaPuestaMasDeMediaHoraDespuesSigueSiendoSiesta() {
        val r = SleepPlan.record(lastArmed = at(15, 7, 31), wake = at(15, 8, 0), previous = noche)
        assertEquals(SleepPlan.Record.Add(SleepEntry(at(15, 7, 31), at(15, 8, 0))), r)
        val all = listOf(noche, (r as SleepPlan.Record.Add).entry)
        assertTrue(SleepPlan.isNap(r.entry, all, zone))
    }

    @Test
    fun alargarUnaSiesta() {
        val siesta = SleepEntry(at(15, 15, 0), at(15, 15, 30))
        val r = SleepPlan.record(at(15, 15, 31), at(15, 15, 50), siesta) as SleepPlan.Record.Extend
        val all = listOf(noche, r.updated)
        assertTrue(SleepPlan.isNap(r.updated, all, zone))
        assertEquals("49 min", SleepText.duration(r.updated.durationMs))
    }

    @Test
    fun trasUnaSiestaDeNocheIrseADormirEsUnaNocheNueva() {
        // Siesta hasta las 22:30; a las 22:35 pone la alarma de la mañana: más de 4 h, noche nueva.
        val siesta = SleepEntry(at(14, 21, 30), at(14, 22, 30))
        val r = SleepPlan.record(at(14, 22, 35), at(15, 7, 0), siesta)
        assertEquals(SleepPlan.Record.Add(SleepEntry(at(14, 22, 35), at(15, 7, 0))), r)
    }

    @Test
    fun alarmaDeRespaldoSinPonerNingunaNuevaSigueSinApuntarse() {
        assertNull(SleepPlan.record(lastArmed = at(14, 23, 40), wake = at(15, 7, 15), previous = noche))
    }

    @Test
    fun codificacionConRatoDespierto() {
        val e = SleepEntry(at(14, 23, 40), at(15, 7, 22), 120_000L)
        assertEquals(e, SleepPlan.decode(SleepPlan.encode(e)))
        assertEquals("1,2", SleepPlan.encode(SleepEntry(1, 2)))
        assertNull(SleepPlan.decode("1,2,-5"))
    }

    @Test
    fun elDiarioAntiguoSeCorrigeAlLeerlo() {
        // Lo que guardaba la versión anterior: dos "siestas" al volver a la cama y una siesta de verdad.
        val guardado = listOf(
            SleepEntry(at(14, 23, 40), at(15, 7, 0)),
            SleepEntry(at(15, 7, 2), at(15, 7, 22)),
            SleepEntry(at(15, 7, 25), at(15, 7, 45)),
            SleepEntry(at(15, 15, 0), at(15, 15, 40)),
        )
        val corregido = SleepPlan.mergeBackToBed(guardado)
        assertEquals(
            listOf(
                SleepEntry(at(14, 23, 40), at(15, 7, 45), awakeMs = 5 * 60_000L),
                SleepEntry(at(15, 15, 0), at(15, 15, 40)),
            ),
            corregido,
        )
        assertEquals(corregido, SleepPlan.mergeBackToBed(corregido))
        val sum = SleepPlan.summary(corregido, now = at(15, 20, 0), zone = zone)!!
        assertEquals(1, sum.nights)
        assertEquals(1, sum.naps)
        assertEquals(7 * 60 + 45, sum.avgWakeMin)
    }

    @Test
    fun alCorregirNoSeTocanLasNochesSinHoraNiLasSiestasDeVerdad() {
        val guardado = listOf(
            SleepEntry(at(14, 23, 40), at(15, 7, 0)),
            SleepEntry(0L, at(15, 7, 20)), // sin hora de ponerla: no se sabe si volvió a la cama
            SleepEntry(at(15, 9, 0), at(15, 9, 40)), // puesta 1 h 40 después: siesta
        )
        assertEquals(guardado, SleepPlan.mergeBackToBed(guardado))
    }
}
