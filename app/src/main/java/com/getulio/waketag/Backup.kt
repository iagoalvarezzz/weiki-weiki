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

    class Invalid(message: String) : Exception(message)

    fun fileName(date: java.time.LocalDate): String = "weiki-weiki-$date.json"

    fun encode(d: BackupData): String {
        val root = JSONObject()
        root.put("app", APP)
        root.put("format", VERSION)
        root.put("exportedAt", d.exportedAt)
        root.put("qrText", d.qrText)
        root.put("rampSeconds", d.rampSeconds)
        root.put("lastArmedAt", d.lastArmedAt)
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
                put(JSONObject().apply { put("bed", e.bed); put("wake", e.wake) })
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
            throw Invalid("El archivo no es una copia de weiki-weiki")
        }
        if (root.optString("app") != APP) throw Invalid("El archivo no es una copia de weiki-weiki")
        val format = root.optInt("format", -1)
        if (format > VERSION) throw Invalid("La copia es de una versión más nueva de la app: actualízala antes")
        if (format < 1) throw Invalid("El archivo no es una copia de weiki-weiki")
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
                val e = SleepEntry(o.getLong("bed"), o.getLong("wake"))
                check(e.wake > 0 && e.bed >= 0 && (!e.bedKnown || e.bed < e.wake))
                sleep += e
            }
            val dozes = mutableListOf<Doze>()
            root.getJSONArray("dozes").forEachObject { o ->
                val z = Doze(o.getLong("start"), o.getInt("minutes"), o.getString("activity").trim())
                check(z.start > 0 && z.minutes > 0 && '\n' !in z.activity)
                dozes += z
            }
            return BackupData(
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
            throw Invalid("La copia está incompleta o dañada")
        } catch (e: IllegalStateException) {
            throw Invalid("La copia tiene datos imposibles: está dañada")
        }
    }

    /** Resumen para confirmar antes de restaurar. */
    fun summary(d: BackupData): String = buildString {
        append(count(d.alarms.size, "alarma", "alarmas"))
        append(" · ").append(count(d.sleep.size, "noche o siesta", "noches y siestas"))
        append(" · ").append(count(d.dozes.size, "cabezada", "cabezadas"))
    }

    private fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"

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
                if (buf.size() > MAX_BYTES) throw BackupFormat.Invalid("El archivo no es una copia de weiki-weiki")
            }
            buf.toByteArray()
        }
        return BackupFormat.decode(String(bytes, Charsets.UTF_8))
    }

    /** Sustituye todo lo guardado por la copia y reprograma las alarmas. */
    fun restore(c: Context, d: BackupData) {
        Prefs.restore(c, d.qrText, d.rampSeconds, d.lastArmedAt, d.alarms, d.tones)
        SleepLog.replaceAll(c, d.sleep)
        DozeLog.replaceAll(c, d.dozes)
        AlarmScheduler.scheduleFromPrefs(c)
    }
}
