package com.getulio.waketag

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.util.UUID

/** QR, prueba de alarma y permisos: lo que se configura una vez y no hace falta ver a diario. */
class SettingsActivity : Activity() {

    private lateinit var etSecret: EditText
    private lateinit var imgQr: ImageView
    private lateinit var tvStatus: TextView

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)

        etSecret = findViewById(R.id.etSecret)
        imgQr = findViewById(R.id.imgQr)
        tvStatus = findViewById(R.id.tvStatus)

        findViewById<Button>(R.id.btnBack).setOnClickListener { finish() }

        val saved = Prefs.secret(this)
        etSecret.setText(if (saved.isNotBlank()) saved else "WEIKI-" + UUID.randomUUID().toString().take(8))
        if (saved.isNotBlank()) showQr(saved)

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
        val tvRamp = findViewById<TextView>(R.id.tvRamp)
        val sbRamp = findViewById<SeekBar>(R.id.sbRamp)
        sbRamp.progress = Prefs.rampSeconds(this)
        tvRamp.text = VolumeRamp.label(sbRamp.progress)
        sbRamp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                tvRamp.text = VolumeRamp.label(value)
                if (fromUser) Prefs.setRampSeconds(this@SettingsActivity, value)
            }

            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            if (Setup.hasQr(this) && !Setup.hasCamera(this)) {
                toast("Concede antes el permiso de cámara")
            } else {
                AlarmScheduler.scheduleOneShot(this, 10_000L, AlarmScheduler.RC_TEST)
                toast("Sonará en 10 s. Bloquea la pantalla para probar el flujo real.")
            }
        }
        findViewById<Button>(R.id.btnPerms).setOnClickListener { requestNextPermission() }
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
        // Las notificaciones ya pueden mostrarse: se pone la de la próxima alarma.
        AlarmScheduler.scheduleFromPrefs(this)
    }

    /** Pide el siguiente permiso que falte; cada pulsación avanza uno. */
    private fun requestNextPermission() {
        val perms = mutableListOf<String>()
        if (!Setup.hasCamera(this)) perms.add(Manifest.permission.CAMERA)
        if (Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            perms.add(Manifest.permission.POST_NOTIFICATIONS)
        }
        when {
            perms.isNotEmpty() -> requestPermissions(perms.toTypedArray(), REQ_PERMS)
            Build.VERSION.SDK_INT >= 31 && !Setup.exactOk(this) -> startActivity(
                Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM)
                    .setData(Uri.parse("package:$packageName"))
            )
            Build.VERSION.SDK_INT >= 34 && !Setup.fullScreenOk(this) -> startActivity(
                Intent(Settings.ACTION_MANAGE_APP_USE_FULL_SCREEN_INTENT)
                    .setData(Uri.parse("package:$packageName"))
            )
            else -> toast("Permisos concedidos")
        }
    }

    private fun showQr(text: String) {
        try {
            imgQr.setImageBitmap(BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 700, 700))
        } catch (e: Exception) {
            toast("No se pudo generar el QR")
        }
    }

    private fun refreshStatus() {
        tvStatus.text = buildString {
            appendLine("${mark(Setup.hasQr(this@SettingsActivity))}  QR guardado")
            appendLine("${mark(Setup.hasCamera(this@SettingsActivity))}  Cámara")
            appendLine("${mark(Setup.exactOk(this@SettingsActivity))}  Alarmas exactas")
            appendLine("${mark(Setup.notificationsOk(this@SettingsActivity))}  Notificaciones")
            appendLine("${mark(Setup.fullScreenOk(this@SettingsActivity))}  Pantalla completa sobre el bloqueo")
            append("${mark(Setup.batteryOk(this@SettingsActivity))}  Batería sin restricciones")
        }
    }

    private fun mark(ok: Boolean): String = if (ok) "✓" else "✗"

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val REQ_PERMS = 5
    }
}
