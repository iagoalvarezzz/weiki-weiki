package com.getulio.waketag

import android.content.Context
import android.content.SharedPreferences
import android.os.UserManager

/**
 * Estado persistente. commit() síncrono: el estado "sonando" debe sobrevivir a una muerte del proceso.
 *
 * Vive en el almacenamiento protegido por dispositivo (Direct Boot): se puede leer nada más
 * encender el móvil, antes de meter el PIN. Así la alarma puede volver a sonar en la pantalla
 * de bloqueo tras un reinicio.
 */
object Prefs {
    private const val NAME = "waketag"
    private const val KEY_DE_READY = "deReady"

    @Volatile
    private var migrationChecked = false

    private fun sp(c: Context): SharedPreferences {
        val app = c.applicationContext
        val de = app.createDeviceProtectedStorageContext()
        if (!migrationChecked) {
            // Las versiones anteriores guardaban los datos en el almacenamiento normal, que solo se
            // puede leer tras desbloquear. Se mueven una vez, en cuanto el móvil está desbloqueado.
            val um = app.getSystemService(Context.USER_SERVICE) as UserManager
            if (um.isUserUnlocked) {
                de.moveSharedPreferencesFrom(app, NAME)
                de.getSharedPreferences(NAME, Context.MODE_PRIVATE).edit().putBoolean(KEY_DE_READY, true).commit()
                migrationChecked = true
            }
        }
        return de.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    }

    /**
     * true si los datos ya están en el almacenamiento accesible antes del desbloqueo.
     * Justo después de actualizar desde una versión antigua, y sin haber desbloqueado aún,
     * es false: entonces no se toca nada hasta el desbloqueo.
     */
    fun readyBeforeUnlock(c: Context): Boolean = sp(c).getBoolean(KEY_DE_READY, false)

    /** Hora (epoch ms) y alarmas de la última programación; 0 si no hay ninguna pendiente. */
    fun scheduledTrigger(c: Context): Long = sp(c).getLong("scheduledTrigger", 0L)

    fun scheduledIds(c: Context): IntArray =
        sp(c).getString("scheduledIds", "").orEmpty().split(',').mapNotNull { it.toIntOrNull() }.toIntArray()

    fun setScheduled(c: Context, trigger: Long, ids: List<Int>) {
        sp(c).edit().putLong("scheduledTrigger", trigger).putString("scheduledIds", ids.joinToString(",")).commit()
    }

    /**
     * Lista de alarmas. La primera vez que se lee, convierte la alarma única de la versión
     * anterior (claves hour/minute/days/enabled) en el primer elemento de la lista.
     */
    fun alarms(c: Context): List<AlarmSpec> {
        val prefs = sp(c)
        prefs.getString("alarms", null)?.let { return AlarmSpec.decodeAll(it) }
        val migrated = if (prefs.contains("hour") || prefs.contains("enabled")) {
            listOf(
                AlarmSpec(
                    id = 1,
                    hour = prefs.getInt("hour", 7),
                    minute = prefs.getInt("minute", 0),
                    days = prefs.getInt("days", AlarmSpec.WEEKDAYS),
                    enabled = prefs.getBoolean("enabled", false),
                )
            )
        } else {
            emptyList()
        }
        setAlarms(c, migrated)
        return migrated
    }

    fun setAlarms(c: Context, alarms: List<AlarmSpec>) {
        sp(c).edit().putString("alarms", AlarmSpec.encodeAll(alarms))
            .remove("hour").remove("minute").remove("days").remove("enabled").commit()
    }

    fun upsertAlarm(c: Context, alarm: AlarmSpec) {
        setAlarms(c, alarms(c).filter { it.id != alarm.id } + alarm)
    }

    fun deleteAlarm(c: Context, id: Int) {
        setAlarms(c, alarms(c).filter { it.id != id })
        // Los ids se reutilizan (newAlarmId): una alarma nueva no debe heredar el tono de la borrada.
        sp(c).edit().remove("tone_$id").commit()
    }

    /** Tono de una alarma (valor de Tones). */
    fun tone(c: Context, id: Int): String = sp(c).getString("tone_$id", null) ?: Tones.DEFAULT

    fun setTone(c: Context, id: Int, value: String) {
        sp(c).edit().putString("tone_$id", value).commit()
    }

    /** Última vez que se activó o se guardó activada una alarma: la hora de acostarse del diario. */
    fun lastArmedAt(c: Context): Long = sp(c).getLong("lastArmedAt", 0L)

    fun setLastArmedAt(c: Context, value: Long) {
        sp(c).edit().putLong("lastArmedAt", value).commit()
    }

    /** Alarmas que están sonando ahora (vacío en la alarma de prueba). */
    fun ringingIds(c: Context): IntArray =
        (sp(c).getString("ringingIds", "") ?: "").split(",").mapNotNull { it.toIntOrNull() }.toIntArray()

    fun setRingingIds(c: Context, ids: IntArray) {
        sp(c).edit().putString("ringingIds", ids.joinToString(",")).commit()
    }

    fun newAlarmId(c: Context): Int = (alarms(c).maxOfOrNull { it.id } ?: 0) + 1

    /** Las alarmas de una sola vez se desactivan al sonar, como en el reloj del móvil. */
    fun disableOneShots(c: Context, ids: IntArray) {
        val list = alarms(c)
        if (list.none { it.id in ids && it.oneShot && it.enabled }) return
        setAlarms(c, list.map { if (it.id in ids && it.oneShot) it.copy(enabled = false) else it })
    }

    fun secret(c: Context): String = sp(c).getString("secret", "") ?: ""
    fun ringing(c: Context): Boolean = sp(c).getBoolean("ringing", false)
    fun muteUsed(c: Context): Int = sp(c).getInt("muteUsed", 0)
    fun muteUntil(c: Context): Long = sp(c).getLong("muteUntil", 0L)

    /** Hora (System.currentTimeMillis) a la que empezó a sonar la alarma actual; 0 si no suena. */
    fun ringStartedAt(c: Context): Long = sp(c).getLong("ringStartedAt", 0L)

    /** Segundos que tarda el volumen en llegar al máximo (0 a 60). */
    fun rampSeconds(c: Context): Int =
        sp(c).getInt("rampSeconds", VolumeRamp.DEFAULT_SECONDS).coerceIn(0, VolumeRamp.MAX_SECONDS)

    fun setRampSeconds(c: Context, value: Int) {
        sp(c).edit().putInt("rampSeconds", value.coerceIn(0, VolumeRamp.MAX_SECONDS)).commit()
    }

    fun setRingStartedAt(c: Context, value: Long) {
        sp(c).edit().putLong("ringStartedAt", value).commit()
    }

    fun setSecret(c: Context, value: String) {
        sp(c).edit().putString("secret", value).commit()
    }

    fun setRinging(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("ringing", value).commit()
    }

    fun resetMutes(c: Context) {
        sp(c).edit().putInt("muteUsed", 0).putLong("muteUntil", 0L).commit()
    }

    fun useMute(c: Context, until: Long) {
        sp(c).edit().putInt("muteUsed", muteUsed(c) + 1).putLong("muteUntil", until).commit()
    }

    /**
     * Idioma elegido (Locales.AUTO, ES o EN). Quien ya usaba la app antes de que hubiera inglés
     * (tiene QR guardado) sigue en español aunque el móvil esté en otro idioma.
     */
    fun language(c: Context): String {
        val prefs = sp(c)
        prefs.getString("language", null)?.let { if (it in Locales.ALL) return it }
        val initial = if (prefs.getString("secret", "").isNullOrBlank()) Locales.AUTO else Locales.ES
        prefs.edit().putString("language", initial).commit()
        return initial
    }

    fun setLanguage(c: Context, value: String) {
        sp(c).edit().putString("language", value.takeIf { it in Locales.ALL } ?: Locales.AUTO).commit()
    }

    // --- Al sonar (protegido por SettingsLock) ---

    fun maxMutes(c: Context): Int = RingConfig.mutes(sp(c).getInt("maxMutes", RingConfig.DEFAULT_MUTES))

    fun setMaxMutes(c: Context, value: Int) {
        sp(c).edit().putInt("maxMutes", RingConfig.mutes(value)).commit()
    }

    fun muteSeconds(c: Context): Int =
        RingConfig.muteSeconds(sp(c).getInt("muteSeconds", RingConfig.DEFAULT_MUTE_SECONDS))

    fun muteMs(c: Context): Long = muteSeconds(c) * 1000L

    fun setMuteSeconds(c: Context, value: Int) {
        sp(c).edit().putInt("muteSeconds", RingConfig.muteSeconds(value)).commit()
    }

    fun vibrate(c: Context): Boolean = sp(c).getBoolean("vibrate", true)

    fun setVibrate(c: Context, value: Boolean) {
        sp(c).edit().putBoolean("vibrate", value).commit()
    }

    // --- Protección de los ajustes ---

    fun lockEnabled(c: Context): Boolean = sp(c).getBoolean("lockEnabled", false)
    fun lockFrom(c: Context): Int = sp(c).getInt("lockFrom", SettingsLock.DEFAULT_FROM_MIN)
    fun lockTo(c: Context): Int = sp(c).getInt("lockTo", SettingsLock.DEFAULT_TO_MIN)

    fun setLock(c: Context, enabled: Boolean, fromMin: Int, toMin: Int) {
        if (!SettingsLock.validWindow(fromMin, toMin)) return
        sp(c).edit().putBoolean("lockEnabled", enabled).putInt("lockFrom", fromMin).putInt("lockTo", toMin).commit()
    }

    /** true si ahora se pueden cambiar los ajustes protegidos. */
    fun settingsEditable(c: Context, now: java.time.LocalTime = java.time.LocalTime.now()): Boolean =
        SettingsLock.editable(lockEnabled(c), lockFrom(c), lockTo(c), now.hour * 60 + now.minute)

    /** Última vez que se exportó una copia de seguridad (epoch ms); 0 si nunca. */
    fun lastBackupAt(c: Context): Long = sp(c).getLong("lastBackupAt", 0L)

    fun setLastBackupAt(c: Context, value: Long) {
        sp(c).edit().putLong("lastBackupAt", value).commit()
    }

    /**
     * Sustituye la configuración por la de una copia, en una sola escritura. Se borran los tonos
     * de todas las alarmas actuales: una alarma nueva no debe heredar el tono de otra.
     */
    fun restore(
        c: Context, secret: String, rampSeconds: Int, lastArmedAt: Long,
        alarms: List<AlarmSpec>, tones: Map<Int, String>,
    ) {
        val prefs = sp(c)
        val edit = prefs.edit()
        prefs.all.keys.filter { it.startsWith("tone_") }.forEach { edit.remove(it) }
        edit.putString("secret", secret)
            .putInt("rampSeconds", rampSeconds.coerceIn(0, VolumeRamp.MAX_SECONDS))
            .putLong("lastArmedAt", lastArmedAt)
            .putString("alarms", AlarmSpec.encodeAll(alarms))
            .remove("hour").remove("minute").remove("days").remove("enabled")
        alarms.forEach { a -> tones[a.id]?.let { edit.putString("tone_${a.id}", it) } }
        edit.commit()
    }

    fun clearRingState(c: Context) {
        sp(c).edit().putBoolean("ringing", false).putLong("muteUntil", 0L)
            .putLong("ringStartedAt", 0L).putString("ringingIds", "").commit()
    }
}
