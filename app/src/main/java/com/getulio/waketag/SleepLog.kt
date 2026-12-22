package com.getulio.waketag

import android.content.Context
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/** Una noche (o siesta) del diario. [bed] = 0 si no se activó ninguna alarma antes (hora desconocida). */
data class SleepEntry(val bed: Long, val wake: Long) {
    val bedKnown: Boolean get() = bed > 0
    val durationMs: Long get() = if (bedKnown) wake - bed else 0L
}

/** Reglas del diario de sueño, sin dependencias de Android para poder probarlas. */
object SleepPlan {
    /** Más de esto entre activar la alarma y apagarla no se toma como una noche. */
    const val MAX_NIGHT_MS = 16 * 3_600_000L

    /**
     * Otra alarma apagada en menos de esto tras la anterior, sin haber puesto ninguna alarma
     * nueva entretanto (p. ej., una de respaldo), es la misma mañana: no se apunta.
     */
    const val SAME_MORNING_MS = 4 * 3_600_000L

    /** Una alarma puesta antes de esta hora (21:00), después de haberte levantado, es una siesta. */
    const val NAP_BEFORE_MIN = 21 * 60

    /** Sin ningún despertar apuntado ese día, solo cuenta como siesta si se puso desde esta hora (12:00). */
    const val NAP_WITHOUT_MORNING_FROM_MIN = 12 * 60

    /**
     * Noche que se apunta al apagar la alarma a las [wake], o null si no hay que apuntar nada.
     * [lastArmed]: última vez que se activó o guardó una alarma. [previous]: última noche apuntada.
     */
    fun entry(lastArmed: Long, wake: Long, previous: SleepEntry?): SleepEntry? {
        val armedSincePrevious = previous == null || lastArmed > previous.wake
        if (previous != null && !armedSincePrevious && wake - previous.wake in 0 until SAME_MORNING_MS) return null
        val fresh = lastArmed > 0 && lastArmed < wake && wake - lastArmed <= MAX_NIGHT_MS && armedSincePrevious
        return SleepEntry(if (fresh) lastArmed else 0L, wake)
    }

    /**
     * Siesta: alarma puesta antes de las 21:00 después de haberte levantado ese mismo día (hay un
     * despertar apuntado ese día antes de ponerla). Si ese día no hay ningún despertar apuntado
     * (te levantaste sin alarma), cuenta como siesta si la pusiste desde las 12:00; antes de esa
     * hora no se puede distinguir de acostarse de madrugada.
     */
    fun isNap(e: SleepEntry, all: List<SleepEntry>, zone: ZoneId): Boolean {
        if (!e.bedKnown) return false
        val bed = Instant.ofEpochMilli(e.bed).atZone(zone)
        val bedMin = bed.hour * 60 + bed.minute
        if (bedMin >= NAP_BEFORE_MIN) return false
        val date = bed.toLocalDate()
        val wokeEarlier = all.any { it.wake < e.bed && day(it.wake, zone) == date }
        return wokeEarlier || bedMin >= NAP_WITHOUT_MORNING_FROM_MIN
    }

    fun day(t: Long, zone: ZoneId): LocalDate = Instant.ofEpochMilli(t).atZone(zone).toLocalDate()

    /** Un día del diario: la noche que terminó esa mañana (si la hay) y las siestas de ese día. */
    data class Day(val date: LocalDate, val nights: List<SleepEntry>, val naps: List<SleepEntry>)

    /** Agrupa por el día en que te despertaste; del más reciente al más antiguo. */
    fun days(all: List<SleepEntry>, zone: ZoneId): List<Day> =
        all.sortedBy { it.wake }.groupBy { day(it.wake, zone) }.map { (date, list) ->
            val (naps, nights) = list.partition { isNap(it, all, zone) }
            Day(date, nights, naps)
        }.sortedByDescending { it.date }

    data class Summary(
        val nights: Int, val avgSleepMs: Long, val avgBedMin: Int, val avgWakeMin: Int,
        val naps: Int, val avgNapMs: Long,
    )

    /**
     * Medias de los últimos [days] días: de las noches con hora de acostarse conocida (las siestas
     * no cuentan para la hora de acostarse ni de levantarse) y, aparte, de las siestas.
     */
    fun summary(entries: List<SleepEntry>, now: Long, zone: ZoneId, days: Int = 7): Summary? {
        val inRange = entries.filter { it.wake <= now && now - it.wake < days * 86_400_000L }
        val naps = inRange.filter { isNap(it, entries, zone) }
        val recent = inRange.filter { it.bedKnown && it !in naps }
        if (recent.isEmpty() && naps.isEmpty()) return null
        if (recent.isEmpty()) return Summary(0, 0, 0, 0, naps.size, naps.sumOf { it.durationMs } / naps.size)
        return Summary(
            naps = naps.size,
            avgNapMs = if (naps.isEmpty()) 0L else naps.sumOf { it.durationMs } / naps.size,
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
    fun morning(wake: Long, zone: ZoneId): String = date(SleepPlan.day(wake, zone))

    fun date(d: LocalDate): String = "${DAYS[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${MONTHS[d.monthValue - 1]}"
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
