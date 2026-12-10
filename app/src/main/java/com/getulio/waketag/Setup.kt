package com.getulio.waketag

import android.Manifest
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.PowerManager

/** Qué está configurado y qué falta para que la alarma pueda sonar y apagarse. */
object Setup {
    fun hasQr(c: Context): Boolean = Prefs.secret(c).isNotBlank()

    fun hasCamera(c: Context): Boolean =
        c.checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    fun notificationsOk(c: Context): Boolean = nm(c).areNotificationsEnabled()

    /** Android 14+: sin esto la pantalla del QR no aparece sobre el bloqueo. */
    fun fullScreenOk(c: Context): Boolean =
        if (Build.VERSION.SDK_INT >= 34) nm(c).canUseFullScreenIntent() else true

    fun exactOk(c: Context): Boolean = AlarmScheduler.canScheduleExact(c)

    fun batteryOk(c: Context): Boolean =
        (c.getSystemService(Context.POWER_SERVICE) as PowerManager).isIgnoringBatteryOptimizations(c.packageName)

    /** Lo imprescindible que falta, para el aviso de la pantalla principal. */
    fun missing(c: Context): List<String> = buildList {
        if (!hasQr(c)) add("el QR")
        if (!hasCamera(c)) add("la cámara")
        if (!notificationsOk(c)) add("las notificaciones")
        if (!exactOk(c)) add("las alarmas exactas")
        if (!fullScreenOk(c)) add("la pantalla completa")
    }

    private fun nm(c: Context): NotificationManager =
        c.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
}
