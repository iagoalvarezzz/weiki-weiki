package com.getulio.waketag

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.LinearGradient
import android.graphics.Shader
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.time.LocalTime
import java.time.ZonedDateTime
import java.util.UUID

class MainActivity : Activity() {

    private lateinit var alarmList: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvNext: TextView
    private lateinit var tvNextIn: TextView
    private lateinit var etSecret: EditText
    private lateinit var imgQr: ImageView
    private lateinit var tvStatus: TextView
    private val handler = Handler(Looper.getMainLooper())
    private val tick = object : Runnable {
        override fun run() {
            refreshStatus()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        alarmList = findViewById(R.id.alarmList)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvNext = findViewById(R.id.tvNext)
        tvNextIn = findViewById(R.id.tvNextIn)
        paintTitle(findViewById(R.id.tvTitle))
        etSecret = findViewById(R.id.etSecret)
        imgQr = findViewById(R.id.imgQr)
        tvStatus = findViewById(R.id.tvStatus)

        val saved = Prefs.secret(this)
        etSecret.setText(if (saved.isNotBlank()) saved else "WEIKI-" + UUID.randomUUID().toString().take(8))
        if (saved.isNotBlank()) showQr(saved)

        findViewById<Button>(R.id.btnAddAlarm).setOnClickListener { editAlarm(null) }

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
        renderAlarms()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        refreshStatus()
    }

    // --- Lista de alarmas -----------------------------------------------------------------

    private fun renderAlarms() {
        val alarms = Prefs.alarms(this).sortedWith(compareBy({ it.hour }, { it.minute }))
        alarmList.removeAllViews()
        tvEmpty.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        val now = ZonedDateTime.now()
        for ((index, alarm) in alarms.withIndex()) {
            val row = inflater.inflate(R.layout.item_alarm, alarmList, false)
            val tvTime = row.findViewById<TextView>(R.id.tvTime)
            val tvDays = row.findViewById<TextView>(R.id.tvDays)
            val sw = row.findViewById<Switch>(R.id.swEnabled)
            tvTime.text = AlarmText.hhmm(alarm.hour, alarm.minute)
            tvTime.setTextColor(getColor(TIME_COLORS[index % TIME_COLORS.size]))
            row.alpha = if (alarm.enabled) 1f else 0.45f
            tvDays.text = AlarmText.days(alarm, now)
            sw.isChecked = alarm.enabled
            sw.setOnCheckedChangeListener { button, checked ->
                if (checked && !canEnable()) {
                    button.isChecked = false
                    return@setOnCheckedChangeListener
                }
                saveAlarm(alarm.copy(enabled = checked))
            }
            row.setOnClickListener { editAlarm(alarm) }
            alarmList.addView(row)
        }
    }

    /** Diálogo para crear ([existing] null) o editar una alarma. */
    private fun editAlarm(existing: AlarmSpec?) {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_alarm, null)
        val picker = view.findViewById<TimePicker>(R.id.timePicker)
        val boxes = listOf(R.id.day0, R.id.day1, R.id.day2, R.id.day3, R.id.day4, R.id.day5, R.id.day6)
            .map { view.findViewById<CheckBox>(it) }
        picker.setIs24HourView(true)
        val now = LocalTime.now()
        picker.hour = existing?.hour ?: now.hour
        picker.minute = existing?.minute ?: now.minute
        val mask = existing?.days ?: 0
        boxes.forEachIndexed { i, box -> box.isChecked = ((mask shr i) and 1) == 1 }

        val builder = AlertDialog.Builder(this)
            .setTitle(if (existing == null) "Nueva alarma" else "Editar alarma")
            .setView(view)
            .setPositiveButton("Guardar") { _, _ ->
                var days = 0
                boxes.forEachIndexed { i, box -> if (box.isChecked) days = days or (1 shl i) }
                // Al guardar, la alarma queda activada (como en el reloj del móvil) si se puede.
                val alarm = AlarmSpec(
                    id = existing?.id ?: Prefs.newAlarmId(this),
                    hour = picker.hour,
                    minute = picker.minute,
                    days = days,
                    enabled = canEnable(),
                )
                saveAlarm(alarm)
            }
            .setNegativeButton("Cancelar", null)
        if (existing != null) {
            builder.setNeutralButton("Eliminar") { _, _ ->
                Prefs.deleteAlarm(this, existing.id)
                reschedule()
            }
        }
        builder.show()
    }

    private fun saveAlarm(alarm: AlarmSpec) {
        Prefs.upsertAlarm(this, alarm)
        reschedule()
        if (alarm.enabled) {
            val from = ZonedDateTime.now()
            alarm.nextTrigger(from)?.let { toast("Sonará dentro de ${AlarmText.until(it - from.toInstant().toEpochMilli())} ⏰") }
        }
    }

    /** Sin QR guardado o sin cámara no se podría apagar: no se deja activar ninguna alarma. */
    private fun canEnable(): Boolean {
        if (Prefs.secret(this).isBlank()) {
            toast("Guarda primero un QR")
            return false
        }
        if (!hasCamera()) {
            toast("Concede antes el permiso de cámara: sin él no podrías apagarla")
            return false
        }
        return true
    }

    /** Título con degradado rosa, amarillo y cian. */
    private fun paintTitle(tv: TextView) {
        tv.post {
            tv.paint.shader = LinearGradient(
                0f, 0f, tv.width.toFloat(), 0f,
                intArrayOf(getColor(R.color.pink), getColor(R.color.yellow), getColor(R.color.cyan)),
                null, Shader.TileMode.CLAMP
            )
            tv.invalidate()
        }
    }

    private fun reschedule() {
        AlarmScheduler.scheduleFromPrefs(this)
        renderAlarms()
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

        val next = AlarmScheduler.nextTrigger(this)?.trigger
        if (next == null) {
            tvNext.text = "Ninguna activada"
            tvNextIn.text = "Activa una alarma o crea una nueva 👇"
        } else {
            val now = ZonedDateTime.now()
            tvNext.text = AlarmText.whenText(next, now).replaceFirstChar { it.uppercase() }
            tvNextIn.text = "Dentro de ${AlarmText.until(next - now.toInstant().toEpochMilli())}"
        }

        val camera = hasCamera()
        val notifications = nm.areNotificationsEnabled()
        val fullScreen = if (Build.VERSION.SDK_INT >= 34) nm.canUseFullScreenIntent() else true
        val battery = pm.isIgnoringBatteryOptimizations(packageName)
        val exact = AlarmScheduler.canScheduleExact(this)

        tvStatus.text = buildString {
            appendLine("QR guardado: ${okText(Prefs.secret(this@MainActivity).isNotBlank())}")
            appendLine("Cámara: ${okText(camera)}")
            appendLine("Alarmas exactas: ${okText(exact)}")
            appendLine("Notificaciones: ${okText(notifications)}")
            appendLine("Pantalla completa sobre el bloqueo: ${okText(fullScreen)}")
            append("Batería sin restricciones: ${okText(battery)}")
        }
    }

    private fun nm(): NotificationManager =
        getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    private fun okText(ok: Boolean): String = if (ok) "✅" else "❌ falta"

    private fun hasCamera(): Boolean =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val REQ_PERMS = 5
        private val TIME_COLORS = listOf(R.color.pink, R.color.cyan, R.color.yellow, R.color.lime)
    }
}
