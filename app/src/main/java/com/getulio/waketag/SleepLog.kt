package com.getulio.waketag

import android.content.Context
import java.io.File
import java.time.Instant
import java.time.ZoneId

/** Una noche del diario. [bed] = 0 si esa noche no se activó ninguna alarma (hora desconocida). */
data class SleepEntry(val bed: Long, val wake: Long) {
    val bedKnown: Boolean get() = bed > 0
    val durationMs: Long get() = if (bedKnown) wake - bed else 0L
}

/** Reglas del diario de sueño, sin dependencias de Android para poder probarlas. */
object SleepPlan {
    /** Más de esto entre activar la alarma y apagarla no se toma como una noche. */
    const val MAX_NIGHT_MS = 16 * 3_600_000L

    /** Otra alarma apagada en menos de esto tras la anterior es la misma mañana: no se apunta. */
    const val SAME_MORNING_MS = 4 * 3_600_000L

    /**
     * Noche que se apunta al apagar la alarma a las [wake], o null si no hay que apuntar nada.
     * [lastArmed]: última vez que se activó o guardó una alarma. [previous]: última noche apuntada.
     */
    fun entry(lastArmed: Long, wake: Long, previous: SleepEntry?): SleepEntry? {
        if (previous != null && wake - previous.wake in 0 until SAME_MORNING_MS) return null
        val fresh = lastArmed > 0 && lastArmed < wake && wake - lastArmed <= MAX_NIGHT_MS &&
            (previous == null || lastArmed > previous.wake)
        return SleepEntry(if (fresh) lastArmed else 0L, wake)
    }

    data class Summary(val nights: Int, val avgSleepMs: Long, val avgBedMin: Int, val avgWakeMin: Int)

    /** Medias de las noches con hora de acostarse conocida cuyo despertar cae en los últimos [days] días. */
    fun summary(entries: List<SleepEntry>, now: Long, zone: ZoneId, days: Int = 7): Summary? {
        val recent = entries.filter { it.bedKnown && it.wake <= now && now - it.wake < days * 86_400_000L }
        if (recent.isEmpty()) return null
        return Summary(
            nights = recent.size,
            avgSleepMs = recent.sumOf { it.durationMs } / recent.size,
            avgBedMin = meanClock(recent.map { minuteOfDay(it.bed, zone) }),
            avgWakeMin = meanClock(recent.map { minuteOfDay(it.wake, zone) }),
        )
    }

    fun minuteOfDay(t: Long, zone: ZoneId): Int =
        Instant.ofEpochMilli(t).atZone(zone).let { it.hour * 60 + it.minute }

    /**
     * Media de horas del día contando desde el mediodía, para que las 23:30 y las 00:30 den 00:00
     * y no las 12:00. Vale mientras nadie se acueste o se levante justo alrededor del mediodía.
     */
    fun meanClock(minutes: List<Int>): Int {
        val shifted = minutes.map { (it + 720) % 1440 }
        val mean = Math.round(shifted.average()).toInt()
        return (mean - 720 + 1440) % 1440
    }

    fun encode(e: SleepEntry): String = "${e.bed},${e.wake}"

    fun decode(line: String): SleepEntry? {
        val p = line.trim().split(",")
        if (p.size != 2) return null
        val bed = p[0].toLongOrNull() ?: return null
        val wake = p[1].toLongOrNull() ?: return null
        return SleepEntry(bed, wake)
    }
}

/** Textos del diario. */
object SleepText {
    /** Duración redondeada hacia abajo al minuto: "7 h 25 min", "45 min", "8 h". */
    fun duration(ms: Long): String {
        val totalMin = maxOf(ms, 0L) / 60_000L
        val h = totalMin / 60
        val m = totalMin % 60
        return when {
            h == 0L -> "$m min"
            m == 0L -> "$h h"
            else -> "$h h $m min"
        }
    }

    fun clock(minuteOfDay: Int): String = AlarmText.hhmm(minuteOfDay / 60, minuteOfDay % 60)

    private val DAYS = listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo")
    private val MONTHS = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

    /** Fecha de la mañana: "Lunes 15 dic". */
    fun morning(wake: Long, zone: ZoneId): String {
        val t = Instant.ofEpochMilli(wake).atZone(zone)
        return "${DAYS[t.dayOfWeek.value - 1]} ${t.dayOfMonth} ${MONTHS[t.monthValue - 1]}"
    }
}

/**
 * Diario guardado en un fichero de texto (una noche por línea: "acostarse,despertar" en ms)
 * en el almacenamiento accesible antes de desbloquear, porque la alarma se puede apagar con el
 * móvil recién encendido y aún bloqueado.
 */
object SleepLog {
    private const val FILE = "sleep_log.csv"
    private val lock = Any()

    private fun file(c: Context): File = File(c.createDeviceProtectedStorageContext().filesDir, FILE)

    fun read(c: Context): List<SleepEntry> = synchronized(lock) {
        val f = file(c)
        if (!f.exists()) emptyList()
        else f.readLines().mapNotNull { SleepPlan.decode(it) }.sortedBy { it.wake }
    }

    private fun write(c: Context, entries: List<SleepEntry>) {
        synchronized(lock) {
            val f = file(c)
            val tmp = File(f.parentFile, "$FILE.tmp")
            tmp.writeText(entries.sortedBy { it.wake }.joinToString("") { SleepPlan.encode(it) + "\n" })
            if (!tmp.renameTo(f)) throw java.io.IOException("No se pudo guardar el diario")
        }
    }

    /** Se llama al apagar una alarma real (no la de prueba). */
    fun recordWake(c: Context, wake: Long) {
        synchronized(lock) {
            val all = read(c)
            val e = SleepPlan.entry(Prefs.lastArmedAt(c), wake, all.lastOrNull()) ?: return
            write(c, all + e)
        }
    }

    fun delete(c: Context, entry: SleepEntry) {
        synchronized(lock) { write(c, read(c).filter { it != entry }) }
    }
}
