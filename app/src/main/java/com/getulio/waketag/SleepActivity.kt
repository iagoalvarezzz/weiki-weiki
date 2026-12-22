package com.getulio.waketag

import android.app.Activity
import android.app.AlertDialog
import android.app.DatePickerDialog
import android.widget.ArrayAdapter
import android.widget.AutoCompleteTextView
import android.widget.NumberPicker
import android.widget.RadioButton
import android.widget.TimePicker
import android.widget.Toast
import java.time.LocalDate
import java.time.LocalTime
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.widget.Button
import android.widget.LinearLayout
import android.widget.TextView
import java.time.ZoneId

/** Diario de sueño: media de la última semana y lista de noches, de la más reciente a la más antigua. */
class SleepActivity : Activity() {

    private lateinit var list: LinearLayout
    private lateinit var tvEmpty: TextView
    private lateinit var tvAvg: TextView
    private lateinit var tvAvgDetail: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_sleep)
        list = findViewById(R.id.nightList)
        tvEmpty = findViewById(R.id.tvEmpty)
        tvAvg = findViewById(R.id.tvAvg)
        tvAvgDetail = findViewById(R.id.tvAvgDetail)
        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }
        findViewById<Button>(R.id.btnDoze).setOnClickListener { addDoze() }
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val zone = ZoneId.systemDefault()
        val entries = SleepLog.read(this)
        val dozes = DozeLog.read(this)
        val dozesByDay = DozePlan.byDay(dozes, zone)

        val s = SleepPlan.summary(entries, System.currentTimeMillis(), zone)
        val napLine = if (s == null || s.naps == 0) "" else
            "\n${s.naps} ${if (s.naps == 1) "siesta" else "siestas"} · ${SleepText.duration(s.avgNapMs)} de media"
        val d = DozePlan.summary(dozes, System.currentTimeMillis())
        val dozeLine = if (d == null) "" else
            "\n${d.count} ${if (d.count == 1) "cabezada" else "cabezadas"} · ${DozePlan.durationLabel(d.avgMinutes)} de media" +
                (d.topActivity?.let { "\nSobre todo: ${it.lowercase()}" } ?: "")
        if (s == null || s.nights == 0) {
            tvAvg.text = "--"
            tvAvgDetail.text = "Sin noches completas esta semana$napLine$dozeLine"
        } else {
            tvAvg.text = SleepText.duration(s.avgSleepMs)
            tvAvgDetail.text = "Te acuestas a las ${SleepText.clock(s.avgBedMin)}\n" +
                "Te levantas a las ${SleepText.clock(s.avgWakeMin)}\n" +
                "${s.nights} ${if (s.nights == 1) "noche" else "noches"}$napLine$dozeLine"
        }

        list.removeAllViews()
        tvEmpty.visibility = if (entries.isEmpty() && dozes.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        fun clock(t: Long) = SleepText.clock(SleepPlan.minuteOfDay(t, zone))

        val sleepDays = SleepPlan.days(entries, zone).associateBy { it.date }
        val allDates = (sleepDays.keys + dozesByDay.keys).sortedDescending()
        for (date in allDates) {
            val day = sleepDays[date] ?: SleepPlan.Day(date, emptyList(), emptyList())
            val card = inflater.inflate(R.layout.item_day, list, false)
            card.findViewById<TextView>(R.id.tvDate).text = SleepText.date(day.date)
            val inner = card.findViewById<LinearLayout>(R.id.entryList)

            for (e in day.nights) {
                val v = inflater.inflate(R.layout.item_night_block, inner, false)
                if (e.bedKnown) {
                    v.findViewById<TextView>(R.id.tvDuration).text = SleepText.duration(e.durationMs)
                    v.findViewById<TextView>(R.id.tvTimes).text = "${clock(e.bed)} → ${clock(e.wake)}"
                } else {
                    v.findViewById<TextView>(R.id.tvDuration).text = "¿?"
                    v.findViewById<TextView>(R.id.tvTimes).text = "Sin hora de acostarse → ${clock(e.wake)}"
                }
                v.setOnLongClickListener { confirmDelete(e, "esta noche", zone); true }
                inner.addView(v)
            }
            for (e in day.naps) {
                val v = inflater.inflate(R.layout.item_nap, inner, false)
                v.findViewById<TextView>(R.id.tvNapDuration).text =
                    "Siesta · " + if (e.bedKnown) SleepText.duration(e.durationMs) else "¿?"
                v.findViewById<TextView>(R.id.tvNapTimes).text =
                    (if (e.bedKnown) clock(e.bed) else "¿?") + " → " + clock(e.wake)
                v.setOnLongClickListener { confirmDelete(e, "esta siesta", zone); true }
                inner.addView(v)
            }
            for (dz in dozesByDay[date].orEmpty()) {
                val v = inflater.inflate(R.layout.item_doze, inner, false)
                v.findViewById<TextView>(R.id.tvDozeDuration).text = "Cabezada · ${DozePlan.durationLabel(dz.minutes)}"
                v.findViewById<TextView>(R.id.tvDozeTime).text = clock(dz.start)
                v.findViewById<TextView>(R.id.tvDozeActivity).apply {
                    text = dz.activity
                    visibility = if (dz.activity.isBlank()) View.GONE else View.VISIBLE
                }
                v.setOnLongClickListener {
                    AlertDialog.Builder(this)
                        .setTitle("¿Borrar esta cabezada?")
                        .setMessage("${SleepText.date(date)} · ${clock(dz.start)}")
                        .setPositiveButton("Borrar") { _, _ ->
                            DozeLog.delete(this, dz)
                            render()
                        }
                        .setNegativeButton("Cancelar", null)
                        .show()
                    true
                }
                inner.addView(v)
            }
            list.addView(card)
        }
    }

    /** Diálogo para apuntar una cabezada: día y hora de inicio, actividad y duración aproximada. */
    private fun addDoze() {
        val view = LayoutInflater.from(this).inflate(R.layout.dialog_doze, null)
        val tp = view.findViewById<TimePicker>(R.id.tpStart)
        val rbOther = view.findViewById<RadioButton>(R.id.rbOther)
        val rbYesterday = view.findViewById<RadioButton>(R.id.rbYesterday)
        val etActivity = view.findViewById<AutoCompleteTextView>(R.id.etActivity)
        val np = view.findViewById<NumberPicker>(R.id.npMinutes)

        tp.setIs24HourView(true)
        // Por defecto, hace media hora: se suele apuntar al despertarse de la cabezada.
        val guess = LocalTime.now().minusMinutes(30)
        tp.hour = guess.hour
        tp.minute = guess.minute

        var otherDate: LocalDate = LocalDate.now()
        rbOther.setOnClickListener {
            DatePickerDialog(this, { _, y, m, d ->
                otherDate = LocalDate.of(y, m + 1, d)
                rbOther.text = SleepText.date(otherDate)
            }, otherDate.year, otherDate.monthValue - 1, otherDate.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }

        val suggestions = DozePlan.suggestions(DozeLog.read(this))
        etActivity.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, suggestions))
        etActivity.setOnClickListener { etActivity.showDropDown() }

        np.minValue = 0
        np.maxValue = DozePlan.DURATIONS.size - 1
        np.displayedValues = DozePlan.DURATIONS.map { DozePlan.durationLabel(it) }.toTypedArray()
        np.value = DozePlan.DURATIONS.indexOf(15)
        np.wrapSelectorWheel = false

        AlertDialog.Builder(this)
            .setTitle("Cabezada")
            .setView(view)
            .setPositiveButton("Guardar") { _, _ ->
                val date = when {
                    rbOther.isChecked -> otherDate
                    rbYesterday.isChecked -> LocalDate.now().minusDays(1)
                    else -> LocalDate.now()
                }
                val start = date.atTime(tp.hour, tp.minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (start > System.currentTimeMillis()) {
                    Toast.makeText(this, "Esa hora todavía no ha llegado", Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                DozeLog.add(this, Doze(start, DozePlan.DURATIONS[np.value], etActivity.text.toString().trim()))
                render()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun confirmDelete(e: SleepEntry, what: String, zone: ZoneId) {
        AlertDialog.Builder(this)
            .setTitle("¿Borrar $what?")
            .setMessage(SleepText.morning(e.wake, zone))
            .setPositiveButton("Borrar") { _, _ ->
                SleepLog.delete(this, e)
                render()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }
}
