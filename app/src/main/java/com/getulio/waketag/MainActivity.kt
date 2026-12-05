package com.getulio.waketag

import android.Manifest
import android.app.Activity
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.PowerManager
import android.provider.Settings
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.Switch
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID

class MainActivity : Activity() {

    private lateinit var timePicker: TimePicker
    private lateinit var dayBoxes: List<CheckBox>
    private lateinit var switchEnabled: Switch
    private lateinit var etSecret: EditText
    private lateinit var imgQr: ImageView
    private lateinit var tvStatus: TextView
    private var loading = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        timePicker = findViewById(R.id.timePicker)
        dayBoxes = listOf(
            R.id.day0, R.id.day1, R.id.day2, R.id.day3, R.id.day4, R.id.day5, R.id.day6
        ).map { findViewById<CheckBox>(it) }
        switchEnabled = findViewById(R.id.switchEnabled)
        etSecret = findViewById(R.id.etSecret)
        imgQr = findViewById(R.id.imgQr)
        tvStatus = findViewById(R.id.tvStatus)

        loading = true
        timePicker.setIs24HourView(true)
        timePicker.hour = Prefs.hour(this)
        timePicker.minute = Prefs.minute(this)
        val mask = Prefs.days(this)
        dayBoxes.forEachIndexed { i, box -> box.isChecked = ((mask shr i) and 1) == 1 }
        switchEnabled.isChecked = Prefs.enabled(this)
        val saved = Prefs.secret(this)
        etSecret.setText(if (saved.isNotBlank()) saved else "WAKETAG-" + UUID.randomUUID().toString().take(8))
        if (saved.isNotBlank()) showQr(saved)
        loading = false

        timePicker.setOnTimeChangedListener { _, h, m ->
            if (!loading) {
                Prefs.setTime(this, h, m)
                reschedule()
            }
        }
        dayBoxes.forEach { box ->
            box.setOnCheckedChangeListener { _, _ ->
                if (!loading) {
                    Prefs.setDays(this, currentMask())
                    reschedule()
                }
            }
        }
        switchEnabled.setOnCheckedChangeListener { button, checked ->
            if (loading) return@setOnCheckedChangeListener
            if (checked && Prefs.secret(this).isBlank()) {
                button.isChecked = false
                toast("Guarda primero un QR")
                return@setOnCheckedChangeListener
            }
            if (checked && currentMask() == 0) {
                button.isChecked = false
                toast("Elige al menos un día")
                return@setOnCheckedChangeListener
            }
            if (checked && !hasCamera()) {
                button.isChecked = false
                toast("Concede antes el permiso de cámara: sin él no podrías apagarla")
                return@setOnCheckedChangeListener
            }
            Prefs.setEnabled(this, checked)
            reschedule()
        }

        findViewById<Button>(R.id.btnSaveQr).setOnClickListener {
            val text = etSecret.text.toString().trim()
            val previous = Prefs.secret(this)
            if (text.length < 6) {
                toast("Mínimo 6 caracteres")
            } else {
                Prefs.setSecret(this, text)
                showQr(text)
                refreshStatus()
                if (previous.isNotBlank() && previous != text) {
                    toast("QR cambiado: el QR impreso anterior ya no apaga la alarma. Imprime el nuevo.")
                }
            }
        }
        findViewById<Button>(R.id.btnTest).setOnClickListener {
            if (Prefs.secret(this).isNotBlank() && !hasCamera()) {
                toast("Concede antes el permiso de cámara")
            } else {
                AlarmScheduler.scheduleOneShot(this, 10_000L, AlarmScheduler.RC_TEST)
                toast("Sonará en 10 s. Bloquea la pantalla para probar el flujo real.")
            }
        }
        findViewById<Button>(R.id.btnPerms).setOnClickListener {
            val perms = mutableListOf<String>()
            if (!hasCamera()) perms.add(Manifest.permission.CAMERA)
            if (Build.VERSION.SDK_INT >= 33 &&
                checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                perms.add(Manifest.permission.POST_NOTIFICATIONS)
            }
            when {
                perms.isNotEmpty() -> requestPermissions(perms.toTypedArray(), REQ_PERMS)
                Build.VERSION.SDK_INT >= 31 && !AlarmScheduler.canScheduleExact(this) -> startActivity(
                    Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                        .setData(Uri.parse("package:$packageName"))
                )
                // Android 14+: sin este permiso la pantalla del QR no aparece sobre el bloqueo.
                Build.VERSION.SDK_INT >= 34 && !nm().canUseFullScreenIntent() -> startActivity(
                    Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                        .setData(Uri.parse("package:$packageName"))
                )
                else -> toast("Permisos concedidos")
            }
        }
        findViewById<Button>(R.id.btnBattery).setOnClickListener {
            try {
                startActivity(
                    Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                        .setData(Uri.parse("package:$packageName"))
                )
            } catch (e: Exception) {
                startActivity(Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS))
            }
        }
        findViewById<Button>(R.id.btnAppSettings).setOnClickListener {
            startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                    .setData(Uri.parse("package:$packageName"))
            )
        }
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.ringing(this)) {
            startActivity(Intent(this, RingActivity::class.java))
            return
        }
        refreshStatus()
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
    }

    private fun currentMask(): Int {
        var mask = 0
        dayBoxes.forEachIndexed { i, box -> if (box.isChecked) mask = mask or (1 shl i) }
        return mask
    }

    private fun reschedule() {
        AlarmScheduler.scheduleFromPrefs(this)
        refreshStatus()
    }

    private fun showQr(text: String) {
        try {
            imgQr.setImageBitmap(BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 700, 700))
        } catch (e: Exception) {
            toast("No se pudo generar el QR")
        }
    }

    private fun refreshStatus() {
        val nm = nm()
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager

        val next = AlarmScheduler.nextTrigger(this)
        val nextText = if (next == null) "ninguna (desactivada)" else
            Instant.ofEpochMilli(next).atZone(ZoneId.systemDefault())
                .format(DateTimeFormatter.ofPattern("EEE d MMM, HH:mm", Locale.forLanguageTag("es-ES")))

        val camera = hasCamera()
        val notifications = nm.areNotificationsEnabled()
        val fullScreen = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
        val battery = pm.isIgnoringBatteryOptimizations(packageName)
        val exact = AlarmScheduler.canScheduleExact(this)

        tvStatus.text = buildString {
            appendLine("Próxima alarma: $nextText")
            appendLine("QR guardado: ${if (Prefs.secret(this@MainActivity).isBlank()) "NO" else "sí"}")
            appendLine("Cámara: ${okText(camera)}")
            appendLine("Alarmas exactas: ${okText(exact)}")
            appendLine("Notificaciones: ${okText(notifications)}")
            appendLine("Pantalla completa sobre el bloqueo: ${okText(fullScreen)}")
            append("Batería sin restricciones: ${okText(battery)}")
        }
    }

    private fun nm(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun okText(ok: Boolean): String = if (ok) "OK" else "FALTA"

    private fun hasCamera(): Boolean =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val REQ_PERMS = 5
    }
}
