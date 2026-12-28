package com.getulio.waketag

import android.content.Context
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

/**
 * Una noche (o siesta) del diario. [bed] = 0 si no se activó ninguna alarma antes (hora desconocida).
 * [awakeMs]: rato despierto en medio, si apagaste la alarma y volviste a la cama (ver SleepPlan.record).
 */
data class SleepEntry(val bed: Long, val wake: Long, val awakeMs: Long = 0L) {
    val bedKnown: Boolean get() = bed > 0
    val durationMs: Long get() = if (bedKnown) maxOf(wake - bed - awakeMs, 0L) else 0L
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

    /**
     * Volver a la cama: una alarma puesta menos de esto (30 min) después de apagar la anterior, y que
     * suena antes de SAME_MORNING_MS desde entonces, sigue la misma noche o siesta (no es una siesta nueva).
     */
    const val BACK_TO_BED_MS = 30 * 60_000L

    /** Una alarma puesta antes de esta hora (21:00), después de haberte levantado, es una siesta. */
    const val NAP_BEFORE_MIN = 21 * 60

    /** Sin ningún despertar apuntado ese día, solo cuenta como siesta si se puso desde esta hora (12:00). */
    const val NAP_WITHOUT_MORNING_FROM_MIN = 12 * 60

    /** Una alarma apagada desde esta hora (21:00) hasta medianoche nunca es el despertar de la mañana: siesta. */
    const val EVENING_WAKE_FROM_MIN = 21 * 60

    /** Qué hacer en el diario al apagar una alarma. */
    sealed class Record {
        data class Add(val entry: SleepEntry) : Record()

        /** Volviste a la cama: [old] se sustituye por [updated], que acaba más tarde. */
        data class Extend(val old: SleepEntry, val updated: SleepEntry) : Record()
    }

    /**
     * Al apagar la alarma a las [wake]: alarga la última noche o siesta si volviste a la cama
     * (pusiste esta alarma poco después de apagar la anterior), o apunta una nueva con [entry].
     */
    fun record(lastArmed: Long, wake: Long, previous: SleepEntry?): Record? {
        if (previous != null) backToBed(previous, lastArmed, wake)?.let { return Record.Extend(previous, it) }
        return entry(lastArmed, wake, previous)?.let { Record.Add(it) }
    }

    /** [previous] alargada hasta [wake] si la alarma se puso ([armed]) al volver a la cama; si no, null. */
    private fun backToBed(previous: SleepEntry, armed: Long, wake: Long): SleepEntry? {
        if (armed <= previous.wake || armed >= wake) return null
        if (armed - previous.wake > BACK_TO_BED_MS || wake - previous.wake >= SAME_MORNING_MS) return null
        return previous.copy(wake = wake, awakeMs = previous.awakeMs + (armed - previous.wake))
    }

    /**
     * Aplica "volver a la cama" a un diario ya guardado: une cada noche o siesta que empezó poco
     * después de apagar la anterior con esa anterior. Corrige lo apuntado antes de que existiera
     * la regla (salía como siesta) y las copias antiguas. Aplicarlo dos veces no cambia nada.
     */
    fun mergeBackToBed(entries: List<SleepEntry>): List<SleepEntry> {
        val out = ArrayList<SleepEntry>(entries.size)
        for (e in entries.sortedBy { it.wake }) {
            val prev = out.lastOrNull()
            val merged = if (prev != null && e.bedKnown) backToBed(prev, e.bed, e.wake) else null
            if (merged != null) {
                out[out.size - 1] = merged.copy(awakeMs = merged.awakeMs + e.awakeMs)
            } else {
                out += e
            }
        }
        return out
    }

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
     * Siesta, en cualquiera de estos casos:
     *  - la alarma se apagó entre las 21:00 y las 23:59 (nunca es el despertar de la mañana);
     *  - se puso antes de las 21:00 después de haberte levantado ese mismo día (hay un despertar
     *    apuntado ese día antes de ponerla);
     *  - se puso antes de las 21:00 y desde las 12:00, si ese día no hay ningún despertar apuntado
     *    (te levantaste sin alarma); antes de las 12:00 no se distingue de acostarse de madrugada.
     */
    fun isNap(e: SleepEntry, all: List<SleepEntry>, zone: ZoneId): Boolean {
        if (minuteOfDay(e.wake, zone) >= EVENING_WAKE_FROM_MIN) return true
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
        val knownNaps = naps.filter { it.bedKnown }
        val avgNap = if (knownNaps.isEmpty()) 0L else knownNaps.sumOf { it.durationMs } / knownNaps.size
        if (recent.isEmpty()) return Summary(0, 0, 0, 0, naps.size, avgNap)
        return Summary(
            naps = naps.size,
            avgNapMs = avgNap,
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

    /** "acostarse,despertar" y, si volviste a la cama, ",rato despierto" (todo en ms). */
    fun encode(e: SleepEntry): String = if (e.awakeMs > 0) "${e.bed},${e.wake},${e.awakeMs}" else "${e.bed},${e.wake}"

    fun decode(line: String): SleepEntry? {
        val p = line.trim().split(",")
        if (p.size != 2 && p.size != 3) return null
        val bed = p[0].toLongOrNull() ?: return null
        val wake = p[1].toLongOrNull() ?: return null
        val awake = if (p.size == 3) p[2].toLongOrNull()?.takeIf { it >= 0 } ?: return null else 0L
        return SleepEntry(bed, wake, awake)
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

    private val DAYS = mapOf(
        Lang.ES to listOf("Lunes", "Martes", "Miércoles", "Jueves", "Viernes", "Sábado", "Domingo"),
        Lang.EN to listOf("Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"),
        Lang.GL to listOf("Luns", "Martes", "Mércores", "Xoves", "Venres", "Sábado", "Domingo"),
    )
    private val MONTHS = mapOf(
        Lang.ES to listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic"),
        Lang.EN to listOf("Jan", "Feb", "Mar", "Apr", "May", "Jun", "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"),
        Lang.GL to listOf("xan", "feb", "mar", "abr", "mai", "xuñ", "xul", "ago", "set", "out", "nov", "dec"),
    )

    /** Fecha de la mañana: "Lunes 15 dic" / "Monday 15 Dec". */
    fun morning(wake: Long, zone: ZoneId, lang: Lang): String = date(SleepPlan.day(wake, zone), lang)

    fun date(d: LocalDate, lang: Lang): String =
        "${DAYS.getValue(lang)[d.dayOfWeek.value - 1]} ${d.dayOfMonth} ${MONTHS.getValue(lang)[d.monthValue - 1]}"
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
        else SleepPlan.mergeBackToBed(f.readLines().mapNotNull { SleepPlan.decode(it) })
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
            when (val r = SleepPlan.record(Prefs.lastArmedAt(c), wake, all.lastOrNull())) {
                is SleepPlan.Record.Add -> write(c, all + r.entry)
                is SleepPlan.Record.Extend -> write(c, all.filter { it != r.old } + r.updated)
                null -> {}
            }
        }
    }

    /** Sustituye todo (al importar una copia). */
    fun replaceAll(c: Context, items: List<SleepEntry>) {
        synchronized(lock) { write(c, items) }
    }

    fun delete(c: Context, entry: SleepEntry) {
        synchronized(lock) { write(c, read(c).filter { it != entry }) }
    }
}
