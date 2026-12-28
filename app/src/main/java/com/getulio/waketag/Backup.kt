package com.getulio.waketag

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

/** Todo lo que el usuario ha configurado o apuntado. El estado de una alarma sonando no entra. */
data class BackupData(
    val qrText: String,
    val rampSeconds: Int,
    val lastArmedAt: Long,
    val alarms: List<AlarmSpec>,
    val tones: Map<Int, String>,
    val sleep: List<SleepEntry>,
    val dozes: List<Doze>,
    val exportedAt: Long = 0L,
    val maxMutes: Int = RingConfig.DEFAULT_MUTES,
    val muteSeconds: Int = RingConfig.DEFAULT_MUTE_SECONDS,
    val vibrate: Boolean = true,
    val lockEnabled: Boolean = false,
    val lockFrom: Int = SettingsLock.DEFAULT_FROM_MIN,
    val lockTo: Int = SettingsLock.DEFAULT_TO_MIN,
)

/**
 * Formato del fichero de copia (JSON legible). Sin acceso a Context, para poder probarlo.
 * Al leer es estricto: una copia con un solo dato imposible se rechaza entera, antes de tocar
 * nada, en lugar de restaurar a medias.
 */
object BackupFormat {
    const val APP = "weiki-weiki"
    const val VERSION = 1
    const val MIME = "application/json"

    enum class Problem { NOT_BACKUP, NEWER, INCOMPLETE, IMPOSSIBLE }

    /** Copia que no se puede importar; la pantalla traduce [problem] al idioma elegido. */
    class Invalid(val problem: Problem) : Exception(problem.name)

    fun fileName(date: java.time.LocalDate): String = "weiki-weiki-$date.json"

    fun encode(d: BackupData): String {
        val root = JSONObject()
        root.put("app", APP)
        root.put("format", VERSION)
        root.put("exportedAt", d.exportedAt)
        root.put("qrText", d.qrText)
        root.put("rampSeconds", d.rampSeconds)
        root.put("lastArmedAt", d.lastArmedAt)
        root.put("maxMutes", d.maxMutes)
        root.put("muteSeconds", d.muteSeconds)
        root.put("vibrate", d.vibrate)
        root.put("lock", JSONObject().apply {
            put("enabled", d.lockEnabled); put("fromMin", d.lockFrom); put("toMin", d.lockTo)
        })
        root.put("alarms", JSONArray().apply {
            d.alarms.sortedBy { it.id }.forEach { a ->
                put(JSONObject().apply {
                    put("id", a.id)
                    put("hour", a.hour)
                    put("minute", a.minute)
                    put("days", a.days)
                    put("enabled", a.enabled)
                    put("tone", d.tones[a.id] ?: Tones.DEFAULT)
                })
            }
        })
        root.put("sleep", JSONArray().apply {
            d.sleep.sortedBy { it.wake }.forEach { e ->
                put(JSONObject().apply {
                    put("bed", e.bed); put("wake", e.wake)
                    if (e.awakeMs > 0) put("awake", e.awakeMs)
                })
            }
        })
        root.put("dozes", JSONArray().apply {
            d.dozes.sortedBy { it.start }.forEach { z ->
                put(JSONObject().apply {
                    put("start", z.start); put("minutes", z.minutes); put("activity", z.activity)
                })
            }
        })
        return root.toString(2)
    }

    fun decode(text: String): BackupData {
        val root = try {
            JSONObject(text)
        } catch (e: JSONException) {
            throw Invalid(Problem.NOT_BACKUP)
        }
        if (root.optString("app") != APP) throw Invalid(Problem.NOT_BACKUP)
        val format = root.optInt("format", -1)
        if (format > VERSION) throw Invalid(Problem.NEWER)
        if (format < 1) throw Invalid(Problem.NOT_BACKUP)
        try {
            val alarms = mutableListOf<AlarmSpec>()
            val tones = mutableMapOf<Int, String>()
            root.getJSONArray("alarms").forEachObject { o ->
                val a = AlarmSpec(
                    id = o.getInt("id").also { check(it > 0 && alarms.none { x -> x.id == it }) },
                    hour = o.getInt("hour").also { check(it in 0..23) },
                    minute = o.getInt("minute").also { check(it in 0..59) },
                    days = o.getInt("days") and AlarmSpec.ALL_DAYS,
                    enabled = o.getBoolean("enabled"),
                )
                alarms += a
                tones[a.id] = o.optString("tone", Tones.DEFAULT).ifBlank { Tones.DEFAULT }
            }
            val sleep = mutableListOf<SleepEntry>()
            root.getJSONArray("sleep").forEachObject { o ->
                val e = SleepEntry(o.getLong("bed"), o.getLong("wake"), o.optLong("awake", 0L))
                check(e.wake > 0 && e.bed >= 0 && e.awakeMs >= 0 && (!e.bedKnown || e.bed + e.awakeMs < e.wake))
                sleep += e
            }
            val dozes = mutableListOf<Doze>()
            root.getJSONArray("dozes").forEachObject { o ->
                val z = Doze(o.getLong("start"), o.getInt("minutes"), o.getString("activity").trim())
                check(z.start > 0 && z.minutes > 0 && '\n' !in z.activity)
                dozes += z
            }
            // Copias de antes de estos ajustes: valores de serie.
            val lock = root.optJSONObject("lock")
            val lockFrom = lock?.optInt("fromMin", SettingsLock.DEFAULT_FROM_MIN) ?: SettingsLock.DEFAULT_FROM_MIN
            val lockTo = lock?.optInt("toMin", SettingsLock.DEFAULT_TO_MIN) ?: SettingsLock.DEFAULT_TO_MIN
            check(SettingsLock.validWindow(lockFrom, lockTo))
            return BackupData(
                maxMutes = RingConfig.mutes(root.optInt("maxMutes", RingConfig.DEFAULT_MUTES)),
                muteSeconds = RingConfig.muteSeconds(root.optInt("muteSeconds", RingConfig.DEFAULT_MUTE_SECONDS)),
                vibrate = root.optBoolean("vibrate", true),
                lockEnabled = lock?.optBoolean("enabled", false) ?: false,
                lockFrom = lockFrom,
                lockTo = lockTo,
                qrText = root.getString("qrText").trim(),
                rampSeconds = root.getInt("rampSeconds").coerceIn(0, VolumeRamp.MAX_SECONDS),
                lastArmedAt = root.optLong("lastArmedAt", 0L).coerceAtLeast(0L),
                alarms = alarms,
                tones = tones,
                sleep = sleep.sortedBy { it.wake },
                dozes = dozes.sortedBy { it.start },
                exportedAt = root.optLong("exportedAt", 0L),
            )
        } catch (e: JSONException) {
            throw Invalid(Problem.INCOMPLETE)
        } catch (e: IllegalStateException) {
            throw Invalid(Problem.IMPOSSIBLE)
        }
    }

    private inline fun JSONArray.forEachObject(block: (JSONObject) -> Unit) {
        for (i in 0 until length()) block(getJSONObject(i))
    }
}

/** Exportar e importar la copia a un archivo que elige el usuario (Descargas, Drive...). */
object Backup {
    /** Una copia normal pesa unos KB; esto solo evita leer en memoria un archivo equivocado enorme. */
    private const val MAX_BYTES = 10 * 1024 * 1024

    fun collect(c: Context, now: Long): BackupData {
        val alarms = Prefs.alarms(c)
        return BackupData(
            qrText = Prefs.secret(c),
            rampSeconds = Prefs.rampSeconds(c),
            lastArmedAt = Prefs.lastArmedAt(c),
            alarms = alarms,
            tones = alarms.associate { it.id to Prefs.tone(c, it.id) },
            sleep = SleepLog.read(c),
            dozes = DozeLog.read(c),
            exportedAt = now,
            maxMutes = Prefs.maxMutes(c),
            muteSeconds = Prefs.muteSeconds(c),
            vibrate = Prefs.vibrate(c),
            lockEnabled = Prefs.lockEnabled(c),
            lockFrom = Prefs.lockFrom(c),
            lockTo = Prefs.lockTo(c),
        )
    }

    fun write(c: Context, uri: Uri, d: BackupData) {
        val out = c.contentResolver.openOutputStream(uri, "wt") ?: throw java.io.IOException("No se pudo abrir el archivo")
        out.use { it.write(BackupFormat.encode(d).toByteArray(Charsets.UTF_8)) }
    }

    fun read(c: Context, uri: Uri): BackupData {
        val input = c.contentResolver.openInputStream(uri) ?: throw java.io.IOException("No se pudo abrir el archivo")
        val bytes = input.use { s ->
            val buf = java.io.ByteArrayOutputStream()
            val chunk = ByteArray(64 * 1024)
            while (true) {
                val n = s.read(chunk)
                if (n < 0) break
                buf.write(chunk, 0, n)
                if (buf.size() > MAX_BYTES) throw BackupFormat.Invalid(BackupFormat.Problem.NOT_BACKUP)
            }
            buf.toByteArray()
        }
        return BackupFormat.decode(String(bytes, Charsets.UTF_8))
    }

    /** Sustituye todo lo guardado por la copia y reprograma las alarmas. */
    fun restore(c: Context, d: BackupData) {
        Prefs.restore(c, d.qrText, d.rampSeconds, d.lastArmedAt, d.alarms, d.tones)
        Prefs.setMaxMutes(c, d.maxMutes)
        Prefs.setMuteSeconds(c, d.muteSeconds)
        Prefs.setVibrate(c, d.vibrate)
        Prefs.setLock(c, d.lockEnabled, d.lockFrom, d.lockTo)
        SleepLog.replaceAll(c, d.sleep)
        DozeLog.replaceAll(c, d.dozes)
        AlarmScheduler.scheduleFromPrefs(c)
    }
}
