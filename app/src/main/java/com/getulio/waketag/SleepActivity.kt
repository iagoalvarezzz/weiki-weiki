package com.getulio.waketag

import android.app.Activity
import android.app.AlertDialog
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
    }

    override fun onResume() {
        super.onResume()
        render()
    }

    private fun render() {
        val zone = ZoneId.systemDefault()
        val entries = SleepLog.read(this)

        val s = SleepPlan.summary(entries, System.currentTimeMillis(), zone)
        val napLine = if (s == null || s.naps == 0) "" else
            "\n${s.naps} ${if (s.naps == 1) "siesta" else "siestas"} · ${SleepText.duration(s.avgNapMs)} de media"
        if (s == null || s.nights == 0) {
            tvAvg.text = "--"
            tvAvgDetail.text = "Sin noches completas esta semana$napLine"
        } else {
            tvAvg.text = SleepText.duration(s.avgSleepMs)
            tvAvgDetail.text = "Te acuestas a las ${SleepText.clock(s.avgBedMin)}\n" +
                "Te levantas a las ${SleepText.clock(s.avgWakeMin)}\n" +
                "${s.nights} ${if (s.nights == 1) "noche" else "noches"}$napLine"
        }

        list.removeAllViews()
        tvEmpty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        fun clock(t: Long) = SleepText.clock(SleepPlan.minuteOfDay(t, zone))

        for (day in SleepPlan.days(entries, zone)) {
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
                v.findViewById<TextView>(R.id.tvNapDuration).text = "Siesta · ${SleepText.duration(e.durationMs)}"
                v.findViewById<TextView>(R.id.tvNapTimes).text = "${clock(e.bed)} → ${clock(e.wake)}"
                v.setOnLongClickListener { confirmDelete(e, "esta siesta", zone); true }
                inner.addView(v)
            }
            list.addView(card)
        }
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
