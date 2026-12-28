package com.getulio.waketag

import kotlin.math.pow

/**
 * Subida progresiva del volumen de la alarma. Sin dependencias de Android para poder probarlo.
 *
 * El volumen del sistema para alarmas sigue al máximo; lo que sube es la ganancia del
 * reproductor (MediaPlayer.setVolume, escala lineal de amplitud de 0 a 1). Para que el oído
 * perciba una subida pareja, la ganancia sube en decibelios, no en línea recta.
 */
object VolumeRamp {
    const val MAX_SECONDS = 60
    const val DEFAULT_SECONDS = 30

    /** Ganancia al empezar: -40 dB, un 1 % de la amplitud máxima. Bajo, pero no silencio. */
    private const val START_DB = -40.0

    /** Ganancia (0 a 1) cuando han pasado [elapsedMs] desde que empezó a sonar la alarma. */
    fun gain(elapsedMs: Long, rampSeconds: Int): Float {
        val seconds = rampSeconds.coerceIn(0, MAX_SECONDS)
        // Sin subida, o reloj del sistema atrasado (tiempo negativo): mejor sonar fuerte que quedarse bajo.
        if (seconds == 0 || elapsedMs < 0) return 1f
        val t = elapsedMs.toDouble() / (seconds * 1000.0)
        if (t >= 1.0) return 1f
        return 10.0.pow(START_DB * (1 - t) / 20.0).toFloat()
    }

    /** true cuando ya no hace falta seguir ajustando la ganancia. */
    fun done(elapsedMs: Long, rampSeconds: Int): Boolean = gain(elapsedMs, rampSeconds) >= 1f

    /** Texto del ajuste, p. ej. "Llega al máximo en 30 s". */
    fun label(rampSeconds: Int, lang: Lang): String = when (lang) {
        Lang.ES -> if (rampSeconds <= 0) "Al máximo desde el primer segundo" else "Llega al máximo en $rampSeconds s"
        Lang.EN -> if (rampSeconds <= 0) "Full volume from the first second" else "Reaches full volume in $rampSeconds s"
        Lang.GL -> if (rampSeconds <= 0) "Ao máximo desde o primeiro segundo" else "Chega ao máximo en $rampSeconds s"
    }
}
