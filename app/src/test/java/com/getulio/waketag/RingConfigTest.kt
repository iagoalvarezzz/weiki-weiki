package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RingConfigTest {
    @Test
    fun silenciosFueraDeRangoSeAjustan() {
        assertEquals(0, RingConfig.mutes(-3))
        assertEquals(RingConfig.MAX_MUTES, RingConfig.mutes(99))
        assertEquals(5, RingConfig.mutes(5))
    }

    @Test
    fun duracionQueNoSeOfreceVuelveALaDeSerie() {
        assertEquals(120, RingConfig.muteSeconds(120))
        assertEquals(RingConfig.DEFAULT_MUTE_SECONDS, RingConfig.muteSeconds(7))
        assertEquals(RingConfig.DEFAULT_MUTE_SECONDS, RingConfig.muteSeconds(100_000))
    }

    @Test
    fun etiquetas() {
        assertEquals("30 s", RingConfig.durationLabel(30))
        assertEquals("2 min", RingConfig.durationLabel(120))
        assertEquals("1 min 30 s", RingConfig.durationLabel(90))
    }

    private fun hm(h: Int, m: Int = 0) = h * 60 + m

    @Test
    fun sinProteccionSiempreSePuedeCambiar() {
        assertTrue(SettingsLock.editable(false, hm(12), hm(22), hm(7)))
    }

    @Test
    fun horarioDeDia() {
        assertTrue(SettingsLock.editable(true, hm(12), hm(22), hm(12)))
        assertTrue(SettingsLock.editable(true, hm(12), hm(22), hm(21, 59)))
        assertFalse(SettingsLock.editable(true, hm(12), hm(22), hm(22)))
        // Recién despertado: bloqueado.
        assertFalse(SettingsLock.editable(true, hm(12), hm(22), hm(7, 5)))
    }

    @Test
    fun horarioQueCruzaLaMedianoche() {
        assertTrue(SettingsLock.editable(true, hm(20), hm(2), hm(23)))
        assertTrue(SettingsLock.editable(true, hm(20), hm(2), hm(1, 30)))
        assertFalse(SettingsLock.editable(true, hm(20), hm(2), hm(7)))
    }

    @Test
    fun horarioDemasiadoCortoNoVale() {
        assertFalse(SettingsLock.validWindow(hm(12), hm(13)))
        assertFalse(SettingsLock.validWindow(hm(12), hm(12)))
        assertTrue(SettingsLock.validWindow(hm(12), hm(14)))
        assertTrue(SettingsLock.validWindow(hm(23), hm(1)))
        assertFalse(SettingsLock.validWindow(hm(12), 1440))
    }
}
