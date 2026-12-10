package com.getulio.waketag

/** Decisión pura (sin Android) de qué hacer al encender el móvil. */
object BootPlan {
    /**
     * Ventana para recuperar una alarma perdida con el móvil apagado. Más allá, se da por perdida:
     * no tiene sentido que suene por la tarde una alarma de las 7:00 porque la batería se agotó.
     */
    const val MISSED_WINDOW_MS = 6 * 60 * 60 * 1000L

    /** true si la alarma programada para [scheduled] tocaba mientras el móvil estaba apagado. */
    fun missed(scheduled: Long, now: Long, window: Long = MISSED_WINDOW_MS): Boolean =
        scheduled > 0L && scheduled <= now && now - scheduled <= window
}
