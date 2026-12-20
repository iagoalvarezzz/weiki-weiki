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
        if (s == null) {
            tvAvg.text = "--"
            tvAvgDetail.text = "Sin noches completas esta semana"
        } else {
            tvAvg.text = SleepText.duration(s.avgSleepMs)
            tvAvgDetail.text = "Te acuestas a las ${SleepText.clock(s.avgBedMin)}\n" +
                "Te levantas a las ${SleepText.clock(s.avgWakeMin)}\n" +
                "${s.nights} ${if (s.nights == 1) "noche" else "noches"}"
        }

        list.removeAllViews()
        tvEmpty.visibility = if (entries.isEmpty()) View.VISIBLE else View.GONE
        val inflater = LayoutInflater.from(this)
        for (e in entries.asReversed()) {
            val row = inflater.inflate(R.layout.item_night, list, false)
            row.findViewById<TextView>(R.id.tvDate).text = SleepText.morning(e.wake, zone)
            val wake = SleepText.clock(SleepPlan.minuteOfDay(e.wake, zone))
            if (e.bedKnown) {
                row.findViewById<TextView>(R.id.tvDuration).text = SleepText.duration(e.durationMs)
                row.findViewById<TextView>(R.id.tvTimes).text =
                    "${SleepText.clock(SleepPlan.minuteOfDay(e.bed, zone))} → $wake"
            } else {
                row.findViewById<TextView>(R.id.tvDuration).text = "¿?"
                row.findViewById<TextView>(R.id.tvTimes).text = "Sin hora de acostarse → $wake"
            }
            row.setOnLongClickListener {
                AlertDialog.Builder(this)
                    .setTitle("¿Borrar esta noche?")
                    .setMessage(SleepText.morning(e.wake, zone))
                    .setPositiveButton("Borrar") { _, _ ->
                        SleepLog.delete(this, e)
                        render()
                    }
                    .setNegativeButton("Cancelar", null)
                    .show()
                true
            }
            list.addView(row)
        }
    }
}
