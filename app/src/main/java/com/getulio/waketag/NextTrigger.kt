package com.getulio.waketag

import java.time.LocalTime
import java.time.ZonedDateTime

object NextTrigger {
    /**
     * Próximo disparo estrictamente posterior a [now], en epoch millis.
     * [daysMask]: bit0 = lunes ... bit6 = domingo. Devuelve null si no hay ningún día marcado.
     */
    fun compute(hour: Int, minute: Int, daysMask: Int, now: ZonedDateTime): Long? {
        if ((daysMask and 0b1111111) == 0) return null
        for (offset in 0..7) {
            val date = now.toLocalDate().plusDays(offset.toLong())
            val bit = date.dayOfWeek.value - 1
            if (((daysMask shr bit) and 1) == 0) continue
            val candidate = ZonedDateTime.of(date, LocalTime.of(hour, minute), now.zone)
            if (candidate.isAfter(now)) return candidate.toInstant().toEpochMilli()
        }
        return null
    }
}
