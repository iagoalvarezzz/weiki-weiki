package com.getulio.waketag

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RandomToneTest {
    private val a = Tones.builtIn("marimba")
    private val b = Tones.builtIn("kalimba")
    private val c = Tones.SYSTEM

    @Test
    fun codificaYRecuperaLasOpciones() {
        val v = Tones.random(listOf(a, b, c))
        assertTrue(Tones.isRandom(v))
        assertEquals(listOf(a, b, c), Tones.randomOptions(v))
    }

    @Test
    fun conMenosDeDosNoEsAleatorio() {
        assertEquals(a, Tones.random(listOf(a, a)))
        assertEquals(Tones.DEFAULT, Tones.random(emptyList()))
        assertFalse(Tones.isRandom(Tones.random(listOf(b))))
    }

    @Test
    fun elMismoTonoDuranteTodaLaAlarma() {
        val v = Tones.random(listOf(a, b, c))
        val seed = 1_766_380_000_000L
        val first = Tones.resolve(v, seed)
        repeat(20) { assertEquals(first, Tones.resolve(v, seed)) }
        assertTrue(first in listOf(a, b, c))
    }

    @Test
    fun conDistintasAlarmasSalenTodos() {
        val v = Tones.random(listOf(a, b, c))
        val seen = (0 until 200).map { Tones.resolve(v, 1_766_000_000_000L + it * 86_400_000L) }.toSet()
        assertEquals(setOf(a, b, c), seen)
    }

    @Test
    fun unTonoNormalNoCambia() {
        assertEquals(b, Tones.resolve(b, 123L))
        assertEquals(Tones.DEFAULT, Tones.resolve("random:", 123L))
    }
}
