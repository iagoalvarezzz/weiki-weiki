package com.getulio.waketag

import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView
import android.widget.TimePicker
import android.widget.Toast
import java.time.LocalTime
import java.time.ZonedDateTime

/** Pantalla principal: próxima alarma y lista de alarmas. QR y permisos van en SettingsActivity. */
class MainActivity : Activity() {

    private lateinit var alarmList: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvNextTime: TextView
    private lateinit var tvNextIn: TextView
    private lateinit var tvWarning: TextView
    private val handler = Handler(Looper.getMainLooper())

    // Mantiene al día la cuenta atrás de la tarjeta mientras la pantalla está abierta.
    private val tick = object : Runnable {
        override fun run() {
            refreshNext()
            handler.postDelayed(this, 30_000L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)

        alarmList = findViewById(R.id.alarmList)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvNextTime = findViewById(R.id.tvNextTime)
        tvNextIn = findViewById(R.id.tvNextIn)
        tvWarning = findViewById(R.id.tvWarning)

        val openSettings = View.OnClickListener { startActivity(Intent(this, SettingsActivity::class.java)) }
        findViewById<Button>(R.id.btnSettings).setOnClickListener(openSettings)
        tvWarning.setOnClickListener(openSettings)
        findViewById<Button>(R.id.btnAddAlarm).setOnClickListener { editAlarm(null) }
    }

    override fun onResume() {
        super.onResume()
        if (Prefs.ringing(this)) {
            startActivity(Intent(this, RingActivity::class.java))
            return
        }
        // Por si una alarma de una vez se desactivó al sonar, o cambió algún permiso.
        AlarmScheduler.scheduleFromPrefs(this)
        renderAlarms()
        refreshWarning()
        handler.removeCallbacks(tick)
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        handler.removeCallbacks(tick)
    }

    // --- Lista de alarmas -----------------------------------------------------------------

    private fun renderAlarms() {
        val alarms = Prefs.alarms(this).sortedWith(compareBy({ it.hour }, { it.minute }))
        alarmList.removeAllViews()
        tvEmpty.visibility = if (alarms.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        val now = ZonedDateTime.now()
        for (alarm in alarms) {
            val row = inflater.inflate(R.layout.item_alarm, alarmList, false)
            val tvTime = row.findViewById<TextView>(R.id.tvTime)
            val tvDays = row.findViewById<TextView>(R.id.tvDays)
            val sw = row.findViewById<Switch>(R.id.swEnabled)

            // Activadas: bloque negro con texto amarillo. Desactivadas: solo el borde, texto negro.
            row.setBackgroundResource(if (alarm.enabled) R.drawable.bg_round else R.drawable.bg_outline)
            val fg = getColor(if (alarm.enabled) R.color.yellow else R.color.ink)
            tvTime.setTextColor(fg)
            tvDays.setTextColor(fg)
            tvTime.alpha = if (alarm.enabled) 1f else 0.45f
            tvDays.alpha = tvTime.alpha

            tvTime.text = AlarmText.hhmm(alarm.hour, alarm.minute)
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
            alarm.nextTrigger(from)?.let {
                toast("Sonará dentro de ${AlarmText.until(it - from.toInstant().toEpochMilli())}")
            }
        }
    }

    /** Sin QR guardado o sin cámara no se podría apagar: no se deja activar ninguna alarma. */
    private fun canEnable(): Boolean {
        if (!Setup.hasQr(this)) {
            toast("Primero guarda tu QR en Ajustes")
            return false
        }
        if (!Setup.hasCamera(this)) {
            toast("Primero da permiso de cámara en Ajustes: sin él no podrías apagarla")
            return false
        }
        return true
    }

    private fun reschedule() {
        AlarmScheduler.scheduleFromPrefs(this)
        renderAlarms()
        refreshNext()
    }

    // --- Cabecera -------------------------------------------------------------------------

    private fun refreshNext() {
        val next = AlarmScheduler.nextTrigger(this)?.trigger
        if (next == null) {
            tvNextTime.text = "--:--"
            tvNextIn.text = "Ninguna activada"
        } else {
            val now = ZonedDateTime.now()
            val t = java.time.Instant.ofEpochMilli(next).atZone(now.zone)
            tvNextTime.text = AlarmText.hhmm(t.hour, t.minute)
            tvNextIn.text = AlarmText.dayWord(next, now).replaceFirstChar { it.uppercase() } +
                " · quedan " + AlarmText.until(next - now.toInstant().toEpochMilli())
        }
    }

    private fun refreshWarning() {
        val missing = Setup.missing(this)
        tvWarning.visibility = if (missing.isEmpty()) View.GONE else View.VISIBLE
        if (missing.isNotEmpty()) {
            val list = if (missing.size == 1) missing[0]
            else missing.dropLast(1).joinToString(", ") + " y " + missing.last()
            tvWarning.text = "⚠  Falta configurar $list. Toca aquí para arreglarlo."
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }
}
