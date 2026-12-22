package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class VolumeRampTest {

    @Test
    fun ceroSegundosEsVolumenMaximoDesdeElPrincipio() {
        assertEquals(1f, VolumeRamp.gain(0, 0), 0f)
    }

    @Test
    fun empiezaBajoPeroNoEnSilencio() {
        val g = VolumeRamp.gain(0, 30)
        assertEquals(0.01f, g, 0.0001f)
    }

    @Test
    fun aLaMitadVa20dBPorDebajo() {
        assertEquals(0.1f, VolumeRamp.gain(15_000, 30), 0.0001f)
    }

    @Test
    fun alFinalYDespuesEsElMaximo() {
        assertEquals(1f, VolumeRamp.gain(30_000, 30), 0f)
        assertEquals(1f, VolumeRamp.gain(10 * 60_000, 30), 0f)
        assertTrue(VolumeRamp.done(30_000, 30))
    }

    @Test
    fun subeSinParar() {
        var prev = -1f
        for (ms in 0L..60_000L step 500) {
            val g = VolumeRamp.gain(ms, 60)
            assertTrue("baja en $ms ms", g >= prev)
            prev = g
        }
    }

    @Test
    fun relojAtrasadoSuenaFuerte() {
        assertEquals(1f, VolumeRamp.gain(-5_000, 30), 0f)
    }

    @Test
    fun fueraDeRangoSeLimitaA60s() {
        assertEquals(VolumeRamp.gain(30_000, 60), VolumeRamp.gain(30_000, 600), 0f)
    }

    @Test
    fun textos() {
        assertEquals("Al máximo desde el primer segundo", VolumeRamp.label(0, Lang.ES))
        assertEquals("Llega al máximo en 45 s", VolumeRamp.label(45, Lang.ES))
        assertEquals("Reaches full volume in 45 s", VolumeRamp.label(45, Lang.EN))
    }
}
