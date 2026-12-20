package com.getulio.waketag

import android.content.Context
import android.media.RingtoneManager
import android.net.Uri

/**
 * Tonos de alarma. Cada alarma guarda uno de estos valores (Prefs.tone):
 *  - "builtin:<clave>": uno de los tonos de la app (res/raw, generados con tools/make_tones.py).
 *    Funcionan siempre, también con el móvil recién encendido y aún sin desbloquear.
 *  - "system": el tono de alarma elegido en los ajustes del móvil.
 *  - "uri:<content://...>": un tono concreto del móvil, elegido con el selector del sistema.
 * Si el elegido no se puede leer, AlarmService prueba el del sistema y, en último caso, un pitido.
 */
object Tones {
    data class BuiltIn(val key: String, val name: String, val res: Int)

    val BUILT_IN = listOf(
        BuiltIn("marimba", "Marimba", R.raw.tone_marimba),
        BuiltIn("campanitas", "Campanitas", R.raw.tone_campanitas),
        BuiltIn("kalimba", "Kalimba", R.raw.tone_kalimba),
        BuiltIn("piano", "Piano eléctrico", R.raw.tone_piano),
        BuiltIn("digital", "Digital", R.raw.tone_digital),
    )

    const val SYSTEM = "system"
    val DEFAULT = "builtin:" + BUILT_IN[0].key

    fun builtIn(key: String): String = "builtin:$key"
    fun fromUri(uri: Uri): String = "uri:$uri"

    fun uri(c: Context, value: String): Uri? = when {
        value.startsWith("builtin:") -> BUILT_IN.firstOrNull { "builtin:" + it.key == value }
            ?.let { Uri.parse("android.resource://${c.packageName}/${it.res}") }
        value.startsWith("uri:") -> Uri.parse(value.removePrefix("uri:"))
        else -> RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM)
    }

    fun name(c: Context, value: String): String = when {
        value.startsWith("builtin:") -> BUILT_IN.firstOrNull { "builtin:" + it.key == value }?.name ?: "Marimba"
        value.startsWith("uri:") -> try {
            RingtoneManager.getRingtone(c, Uri.parse(value.removePrefix("uri:")))?.getTitle(c) ?: "Tono del móvil"
        } catch (e: Exception) {
            "Tono del móvil"
        }
        else -> "Tono de alarma del sistema"
    }
}
