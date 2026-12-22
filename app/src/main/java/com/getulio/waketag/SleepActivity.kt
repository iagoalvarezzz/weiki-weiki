package com.getulio.waketag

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
class SleepActivity : LocalizedActivity() {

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
        val napLine = if (s == null || s.naps == 0) "" else "\n" + getString(
            R.string.on_average, resources.getQuantityString(R.plurals.naps_count, s.naps, s.naps),
            SleepText.duration(s.avgNapMs),
        )
        val d = DozePlan.summary(dozes, System.currentTimeMillis())
        val dozeLine = if (d == null) "" else "\n" + getString(
            R.string.on_average, resources.getQuantityString(R.plurals.dozes_count, d.count, d.count),
            DozePlan.durationLabel(d.avgMinutes),
        ) + (d.topActivity?.let { "\n" + getString(R.string.top_activity, it.lowercase()) } ?: "")
        if (s == null || s.nights == 0) {
            tvAvg.text = "--"
            tvAvgDetail.text = getString(R.string.no_full_nights) + napLine + dozeLine
        } else {
            tvAvg.text = SleepText.duration(s.avgSleepMs)
            tvAvgDetail.text = getString(R.string.bed_avg, SleepText.clock(s.avgBedMin)) + "\n" +
                getString(R.string.wake_avg, SleepText.clock(s.avgWakeMin)) + "\n" +
                resources.getQuantityString(R.plurals.nights_count, s.nights, s.nights) + napLine + dozeLine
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
            card.findViewById<TextView>(R.id.tvDate).text = SleepText.date(day.date, lang)
            val inner = card.findViewById<LinearLayout>(R.id.entryList)

            for (e in day.nights) {
                val v = inflater.inflate(R.layout.item_night_block, inner, false)
                if (e.bedKnown) {
                    v.findViewById<TextView>(R.id.tvDuration).text = SleepText.duration(e.durationMs)
                    v.findViewById<TextView>(R.id.tvTimes).text = "${clock(e.bed)} → ${clock(e.wake)}"
                } else {
                    v.findViewById<TextView>(R.id.tvDuration).text = getString(R.string.unknown)
                    v.findViewById<TextView>(R.id.tvTimes).text = getString(R.string.no_bedtime, clock(e.wake))
                }
                v.setOnLongClickListener { confirmDelete(e, R.string.delete_night_q, zone); true }
                inner.addView(v)
            }
            for (e in day.naps) {
                val v = inflater.inflate(R.layout.item_nap, inner, false)
                v.findViewById<TextView>(R.id.tvNapDuration).text =
                    getString(R.string.nap_label, if (e.bedKnown) SleepText.duration(e.durationMs) else getString(R.string.unknown))
                v.findViewById<TextView>(R.id.tvNapTimes).text =
                    (if (e.bedKnown) clock(e.bed) else getString(R.string.unknown)) + " → " + clock(e.wake)
                v.setOnLongClickListener { confirmDelete(e, R.string.delete_nap_q, zone); true }
                inner.addView(v)
            }
            for (dz in dozesByDay[date].orEmpty()) {
                val v = inflater.inflate(R.layout.item_doze, inner, false)
                v.findViewById<TextView>(R.id.tvDozeDuration).text = getString(R.string.doze_label, DozePlan.durationLabel(dz.minutes))
                v.findViewById<TextView>(R.id.tvDozeTime).text = clock(dz.start)
                v.findViewById<TextView>(R.id.tvDozeActivity).apply {
                    text = dz.activity
                    visibility = if (dz.activity.isBlank()) View.GONE else View.VISIBLE
                }
                v.setOnLongClickListener {
                    AlertDialog.Builder(this)
                        .setTitle(R.string.delete_doze_q)
                        .setMessage("${SleepText.date(date, lang)} · ${clock(dz.start)}")
                        .setPositiveButton(R.string.remove) { _, _ ->
                            DozeLog.delete(this, dz)
                            render()
                        }
                        .setNegativeButton(R.string.cancel, null)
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
                rbOther.text = SleepText.date(otherDate, lang)
            }, otherDate.year, otherDate.monthValue - 1, otherDate.dayOfMonth).apply {
                datePicker.maxDate = System.currentTimeMillis()
            }.show()
        }

        val suggestions = DozePlan.suggestions(DozeLog.read(this), lang)
        etActivity.setAdapter(ArrayAdapter(this, android.R.layout.simple_dropdown_item_1line, suggestions))
        etActivity.setOnClickListener { etActivity.showDropDown() }

        np.minValue = 0
        np.maxValue = DozePlan.DURATIONS.size - 1
        np.displayedValues = DozePlan.DURATIONS.map { DozePlan.durationLabel(it) }.toTypedArray()
        np.value = DozePlan.DURATIONS.indexOf(15)
        np.wrapSelectorWheel = false

        AlertDialog.Builder(this)
            .setTitle(R.string.doze_title)
            .setView(view)
            .setPositiveButton(R.string.save) { _, _ ->
                val date = when {
                    rbOther.isChecked -> otherDate
                    rbYesterday.isChecked -> LocalDate.now().minusDays(1)
                    else -> LocalDate.now()
                }
                val start = date.atTime(tp.hour, tp.minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()
                if (start > System.currentTimeMillis()) {
                    Toast.makeText(this, R.string.not_yet, Toast.LENGTH_LONG).show()
                    return@setPositiveButton
                }
                DozeLog.add(this, Doze(start, DozePlan.DURATIONS[np.value], etActivity.text.toString().trim()))
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun confirmDelete(e: SleepEntry, title: Int, zone: ZoneId) {
        AlertDialog.Builder(this)
            .setTitle(title)
            .setMessage(SleepText.morning(e.wake, zone, lang))
            .setPositiveButton(R.string.remove) { _, _ ->
                SleepLog.delete(this, e)
                render()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }
}
