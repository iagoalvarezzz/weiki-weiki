package com.getulio.waketag

import android.app.AlertDialog
import android.content.Intent
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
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
class MainActivity : LocalizedActivity() {

    private lateinit var alarmList: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvNextTime: TextView
    private lateinit var tvNextIn: TextView
    private lateinit var tvWarning: TextView
    private val handler = Handler(Looper.getMainLooper())
    private var preview: MediaPlayer? = null
    /** Qué hacer con el tono que devuelva el selector del sistema (diálogo de alarma abierto). */
    private var onSystemTonePicked: ((String) -> Unit)? = null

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
        findViewById<Button>(R.id.btnSleep).setOnClickListener {
            startActivity(Intent(this, SleepActivity::class.java))
        }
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
            tvDays.text = AlarmText.days(alarm, now, lang)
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

        var tone = existing?.let { Prefs.tone(this, it.id) } ?: Tones.DEFAULT
        val btnTone = view.findViewById<Button>(R.id.btnTone)
        btnTone.text = getString(R.string.tone_label, Tones.name(this, tone))
        // Con los ajustes protegidos no se puede cambiar el tono (uno suave ablandaría la alarma).
        if (!Prefs.settingsEditable(this)) {
            btnTone.isEnabled = false
            btnTone.alpha = 0.4f
        }
        btnTone.setOnClickListener {
            if (!Prefs.settingsEditable(this)) return@setOnClickListener
            chooseTone(tone) { picked ->
                tone = picked
                btnTone.text = getString(R.string.tone_label, Tones.name(this, picked))
            }
        }

        val builder = AlertDialog.Builder(this)
            .setTitle(if (existing == null) R.string.new_alarm else R.string.edit_alarm)
            .setView(view)
            .setPositiveButton(R.string.save) { _, _ ->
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
                if (existing == null || Prefs.settingsEditable(this)) Prefs.setTone(this, alarm.id, tone)
                saveAlarm(alarm)
            }
            .setNegativeButton(R.string.cancel, null)
        if (existing != null) {
            builder.setNeutralButton(R.string.delete) { _, _ ->
                Prefs.deleteAlarm(this, existing.id)
                reschedule()
            }
        }
        builder.show()
    }

    // --- Tonos -----------------------------------------------------------------------------

    /** Lista de tonos con escucha previa al tocar cada uno. [done] recibe el valor elegido. */
    private fun chooseTone(current: String, done: (String) -> Unit) {
        val values = Tones.BUILT_IN.map { Tones.builtIn(it.key) } + Tones.SYSTEM
        val randomIndex = values.size + 1
        val labels = Tones.BUILT_IN.map { getString(it.nameRes) } + getString(R.string.tone_system) +
            getString(R.string.tone_other) + getString(R.string.tone_random)
        var selected = when {
            Tones.isRandom(current) -> randomIndex
            else -> values.indexOf(current)
        }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.tone_title)
            .setSingleChoiceItems(labels.toTypedArray(), selected) { d, which ->
                if (which == randomIndex) {
                    d.dismiss()
                    chooseRandomTones(values, current, done)
                    return@setSingleChoiceItems
                }
                if (which == values.size) {
                    // Selector del sistema: devuelve el tono en onActivityResult.
                    d.dismiss()
                    onSystemTonePicked = done
                    val i = Intent(RingtoneManager.ACTION_RINGTONE_PICKER)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TYPE, RingtoneManager.TYPE_ALARM)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_SILENT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_SHOW_DEFAULT, false)
                        .putExtra(RingtoneManager.EXTRA_RINGTONE_TITLE, getString(R.string.tone_picker_title))
                    if (current.startsWith("uri:")) {
                        i.putExtra(RingtoneManager.EXTRA_RINGTONE_EXISTING_URI, Uri.parse(current.removePrefix("uri:")))
                    }
                    try {
                        startActivityForResult(i, RC_PICK_TONE)
                    } catch (e: Exception) {
                        toast(getString(R.string.no_tone_picker))
                    }
                    return@setSingleChoiceItems
                }
                selected = which
                playPreview(values[which])
            }
            .setPositiveButton(R.string.choose) { _, _ -> if (selected in values.indices) done(values[selected]) }
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnDismissListener { stopPreview() }
        dialog.show()
    }

    /** Elegir entre qué tonos se sortea. Hacen falta al menos dos. */
    private fun chooseRandomTones(values: List<String>, current: String, done: (String) -> Unit) {
        val labels = Tones.BUILT_IN.map { getString(it.nameRes) } + getString(R.string.tone_system)
        val previous = Tones.randomOptions(current)
        val checked = BooleanArray(values.size) { values[it] in previous || (previous.isEmpty() && it < values.size - 1) }
        val dialog = AlertDialog.Builder(this)
            .setTitle(R.string.tone_random_title)
            .setMultiChoiceItems(labels.toTypedArray(), checked) { _, which, isChecked ->
                checked[which] = isChecked
                if (isChecked) playPreview(values[which]) else stopPreview()
            }
            .setPositiveButton(R.string.choose, null)
            .setNegativeButton(R.string.cancel, null)
            .create()
        dialog.setOnShowListener {
            // Se comprueba aquí para no cerrar el diálogo si hay menos de dos marcados.
            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val picked = values.filterIndexed { i, _ -> checked[i] }
                if (picked.size < 2) return@setOnClickListener toast(getString(R.string.tone_random_min))
                done(Tones.random(picked))
                dialog.dismiss()
            }
        }
        dialog.setOnDismissListener { stopPreview() }
        dialog.show()
    }

    /** Un ciclo del tono, a volumen moderado (para elegirlo de noche sin sobresaltos). */
    private fun playPreview(value: String) {
        stopPreview()
        val uri = Tones.uri(this, value) ?: return
        val mp = MediaPlayer()
        try {
            mp.setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ALARM)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .build()
            )
            mp.setDataSource(this, uri)
            mp.setVolume(0.35f, 0.35f)
            mp.prepare()
            mp.start()
            preview = mp
        } catch (e: Exception) {
            mp.release()
            toast(getString(R.string.cannot_play_tone))
        }
    }

    private fun stopPreview() {
        preview?.let {
            try {
                it.stop()
            } catch (_: Exception) {
            }
            it.release()
        }
        preview = null
    }

    @Deprecated("Activity sin AndroidX: se usa la API clásica")
    @Suppress("DEPRECATION")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode != RC_PICK_TONE) return
        val callback = onSystemTonePicked
        onSystemTonePicked = null
        if (resultCode != RESULT_OK) return
        val uri = data?.getParcelableExtra<Uri>(RingtoneManager.EXTRA_RINGTONE_PICKED_URI) ?: return
        callback?.invoke(Tones.fromUri(uri))
    }

    override fun onStop() {
        super.onStop()
        stopPreview()
    }

    private fun saveAlarm(alarm: AlarmSpec) {
        Prefs.upsertAlarm(this, alarm)
        // Activar o guardar una alarma es lo que se hace al irse a dormir: hora de acostarse del diario.
        if (alarm.enabled) Prefs.setLastArmedAt(this, System.currentTimeMillis())
        reschedule()
        if (alarm.enabled) {
            val from = ZonedDateTime.now()
            alarm.nextTrigger(from)?.let {
                toast(getString(R.string.rings_in, AlarmText.until(it - from.toInstant().toEpochMilli())))
            }
        }
    }

    /** Sin QR guardado o sin cámara no se podría apagar: no se deja activar ninguna alarma. */
    private fun canEnable(): Boolean {
        if (!Setup.hasQr(this)) {
            toast(getString(R.string.save_qr_first))
            return false
        }
        if (!Setup.hasCamera(this)) {
            toast(getString(R.string.camera_first))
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
            tvNextIn.text = getString(R.string.none_enabled)
        } else {
            val now = ZonedDateTime.now()
            val t = java.time.Instant.ofEpochMilli(next).atZone(now.zone)
            tvNextTime.text = AlarmText.hhmm(t.hour, t.minute)
            tvNextIn.text = getString(
                R.string.next_in,
                AlarmText.dayWord(next, now, lang).replaceFirstChar { it.uppercase() },
                AlarmText.until(next - now.toInstant().toEpochMilli()),
            )
        }
    }

    private fun refreshWarning() {
        val missing = Setup.missing(this)
        tvWarning.visibility = if (missing.isEmpty()) View.GONE else View.VISIBLE
        if (missing.isNotEmpty()) {
            val list = if (missing.size == 1) missing[0]
            else missing.dropLast(1).joinToString(", ") + getString(R.string.list_and) + missing.last()
            tvWarning.text = getString(R.string.setup_missing, list)
        }
    }

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val RC_PICK_TONE = 21
    }
}
