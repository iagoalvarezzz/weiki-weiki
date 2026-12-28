package com.getulio.waketag

import android.content.Context
import java.io.File
import java.time.ZoneId

/**
 * Cabezada: quedarse dormido sin querer. Se apunta a mano: cuándo empezó, cuánto duró
 * (aproximado) y qué estabas haciendo.
 */
data class Doze(val start: Long, val minutes: Int, val activity: String)

/** Reglas de las cabezadas, sin dependencias de Android para poder probarlas. */
object DozePlan {
    /** Actividades que se ofrecen al escribir, además de las que ya hayas usado. */
    val SUGGESTED = mapOf(
        Lang.ES to listOf("En clase", "Estudiando", "Viendo una serie", "Leyendo", "En el transporte", "En el sofá"),
        Lang.EN to listOf("In class", "Studying", "Watching a series", "Reading", "On public transport", "On the sofa"),
        Lang.GL to listOf("Na clase", "Estudando", "Vendo unha serie", "Lendo", "No transporte", "No sofá"),
    )

    /** Duraciones que se ofrecen, en minutos. */
    val DURATIONS = intArrayOf(1, 2, 5, 10, 15, 20, 30, 45, 60, 90, 120)

    fun durationLabel(min: Int): String = SleepText.duration(min * 60_000L)

    /** Una por línea: "inicio,minutos,actividad". La actividad va al final y puede llevar comas. */
    fun encode(d: Doze): String = "${d.start},${d.minutes},${d.activity.replace('\n', ' ').trim()}"

    fun decode(line: String): Doze? {
        val p = line.trimEnd('\n', '\r').split(",", limit = 3)
        if (p.size != 3) return null
        val start = p[0].toLongOrNull() ?: return null
        val minutes = p[1].toIntOrNull() ?: return null
        return Doze(start, minutes, p[2])
    }

    /** Actividades para sugerir: las tuyas más recientes primero, luego las de serie, sin repetir. */
    fun suggestions(dozes: List<Doze>, lang: Lang): List<String> =
        (dozes.sortedByDescending { it.start }.map { it.activity } + SUGGESTED.getValue(lang))
            .filter { it.isNotBlank() }
            .distinctBy { it.lowercase() }

    data class Summary(val count: Int, val avgMinutes: Int, val topActivity: String?)

    fun summary(dozes: List<Doze>, now: Long, days: Int = 7): Summary? {
        val recent = dozes.filter { it.start <= now && now - it.start < days * 86_400_000L }
        if (recent.isEmpty()) return null
        val top = recent.filter { it.activity.isNotBlank() }
            .groupBy { it.activity.lowercase() }
            .maxByOrNull { it.value.size }?.takeIf { it.value.size >= 2 }?.value?.first()?.activity
        return Summary(recent.size, recent.sumOf { it.minutes } / recent.size, top)
    }

    fun byDay(dozes: List<Doze>, zone: ZoneId) = dozes.sortedBy { it.start }.groupBy { SleepPlan.day(it.start, zone) }
}

/** Cabezadas guardadas en un fichero de texto en el almacenamiento accesible antes de desbloquear. */
object DozeLog {
    private const val FILE = "dozes.csv"
    private val lock = Any()

    private fun file(c: Context): File = File(c.createDeviceProtectedStorageContext().filesDir, FILE)

    fun read(c: Context): List<Doze> = synchronized(lock) {
        val f = file(c)
        if (!f.exists()) emptyList()
        else f.readLines().mapNotNull { DozePlan.decode(it) }.sortedBy { it.start }
    }

    private fun write(c: Context, dozes: List<Doze>) {
        synchronized(lock) {
            val f = file(c)
            val tmp = File(f.parentFile, "$FILE.tmp")
            tmp.writeText(dozes.sortedBy { it.start }.joinToString("") { DozePlan.encode(it) + "\n" })
            if (!tmp.renameTo(f)) throw java.io.IOException("No se pudieron guardar las cabezadas")
        }
    }

    fun add(c: Context, d: Doze) {
        synchronized(lock) { write(c, read(c) + d) }
    }

    /** Sustituye todo (al importar una copia). */
    fun replaceAll(c: Context, items: List<Doze>) {
        synchronized(lock) { write(c, items) }
    }

    fun delete(c: Context, d: Doze) {
        synchronized(lock) { write(c, read(c).filter { it != d }) }
    }
}
