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
 *  - "random:<a>;<b>;...": cada vez que suena, uno de esos (de los anteriores) al azar.
 * Si el elegido no se puede leer, AlarmService prueba el del sistema y, en último caso, un pitido.
 */
object Tones {
    data class BuiltIn(val key: String, val nameRes: Int, val res: Int)

    val BUILT_IN = listOf(
        BuiltIn("marimba", R.string.tone_marimba, R.raw.tone_marimba),
        BuiltIn("campanitas", R.string.tone_campanitas, R.raw.tone_campanitas),
        BuiltIn("kalimba", R.string.tone_kalimba, R.raw.tone_kalimba),
        BuiltIn("piano", R.string.tone_piano, R.raw.tone_piano),
        BuiltIn("digital", R.string.tone_digital, R.raw.tone_digital),
    )

    const val SYSTEM = "system"
    val DEFAULT = "builtin:" + BUILT_IN[0].key

    fun builtIn(key: String): String = "builtin:$key"

    private const val RANDOM = "random:"

    fun isRandom(value: String): Boolean = value.startsWith(RANDOM)

    /** Tono aleatorio entre [options] (al menos dos, sin repetir ni anidar). */
    fun random(options: List<String>): String {
        val clean = options.filter { it.isNotBlank() && !isRandom(it) && ';' !in it }.distinct()
        return if (clean.size < 2) clean.firstOrNull() ?: DEFAULT else RANDOM + clean.joinToString(";")
    }

    fun randomOptions(value: String): List<String> =
        if (isRandom(value)) value.removePrefix(RANDOM).split(";").filter { it.isNotBlank() && !isRandom(it) } else emptyList()

    /**
     * El tono concreto que suena. Para uno aleatorio, [seed] (la hora en que empezó a sonar) hace
     * que sea el mismo durante toda la alarma, también tras un silencio o reiniciar el móvil.
     */
    fun resolve(value: String, seed: Long): String {
        if (!isRandom(value)) return value
        val options = randomOptions(value)
        if (options.isEmpty()) return DEFAULT
        return options[java.util.Random(seed).nextInt(options.size)]
    }
    fun fromUri(uri: Uri): String = "uri:$uri"

    fun uri(c: Context, value: String): Uri? = when {
        value.startsWith("builtin:") -> BUILT_IN.firstOrNull { "builtin:" + it.key == value }
            ?.let { Uri.parse("android.resource://${c.packageName}/${it.res}") }
        value.startsWith("uri:") -> Uri.parse(value.removePrefix("uri:"))
        else -> RingtoneManager.getActualDefaultRingtoneUri(c, RingtoneManager.TYPE_ALARM)
    }

    fun name(c: Context, value: String): String = when {
        value.startsWith("builtin:") ->
            c.getString((BUILT_IN.firstOrNull { "builtin:" + it.key == value } ?: BUILT_IN[0]).nameRes)
        value.startsWith("uri:") -> try {
            RingtoneManager.getRingtone(c, Uri.parse(value.removePrefix("uri:")))?.getTitle(c)
                ?: c.getString(R.string.tone_phone)
        } catch (e: Exception) {
            c.getString(R.string.tone_phone)
        }
        isRandom(value) -> c.getString(R.string.tone_random_name, randomOptions(value).size)
        else -> c.getString(R.string.tone_system)
    }
}
