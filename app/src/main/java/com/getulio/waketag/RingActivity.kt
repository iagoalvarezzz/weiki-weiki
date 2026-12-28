package com.getulio.waketag

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.util.Log
import android.view.KeyEvent
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeCallback
import com.journeyapps.barcodescanner.BarcodeResult
import com.journeyapps.barcodescanner.DecoratedBarcodeView
import com.journeyapps.barcodescanner.DefaultDecoderFactory

/** Pantalla que se muestra sobre el bloqueo mientras suena la alarma. Solo se cierra al leer el QR correcto. */
class RingActivity : LocalizedActivity() {

    private lateinit var barcodeView: DecoratedBarcodeView
    private lateinit var tvStatus: TextView
    private lateinit var btnTorch: Button
    private lateinit var btnMute: Button
    private lateinit var btnCameraPerm: Button
    private lateinit var btnManualOff: Button

    private var torchOn = false
    private var done = false
    private var askedCamera = false
    private var lastWrongAt = 0L
    private val handler = Handler(Looper.getMainLooper())

    private val tick = object : Runnable {
        override fun run() {
            refreshUi()
            handler.postDelayed(this, 500L)
        }
    }

    // possibleResultPoints es un método por defecto de la interfaz: no hace falta implementarlo.
    private val callback = BarcodeCallback { result: BarcodeResult? ->
        val text = result?.text
        if (text != null && !done) {
            if (text == Prefs.secret(this@RingActivity)) {
                success()
            } else {
                lastWrongAt = System.currentTimeMillis()
                tvStatus.text = getString(R.string.wrong_qr)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setShowWhenLocked(true)
        setTurnScreenOn(true)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        volumeControlStream = AudioManager.STREAM_ALARM
        setContentView(R.layout.activity_ring)

        barcodeView = findViewById(R.id.barcodeView)
        tvStatus = findViewById(R.id.tvRingStatus)
        btnTorch = findViewById(R.id.btnTorch)
        btnMute = findViewById(R.id.btnMute)
        btnCameraPerm = findViewById(R.id.btnCameraPerm)
        btnManualOff = findViewById(R.id.btnManualOff)

        barcodeView.barcodeView.decoderFactory = DefaultDecoderFactory(listOf(BarcodeFormat.QR_CODE))
        barcodeView.setStatusText("")
        barcodeView.decodeContinuous(callback)

        btnTorch.setOnClickListener {
            torchOn = !torchOn
            if (torchOn) barcodeView.setTorchOn() else barcodeView.setTorchOff()
            btnTorch.setText(if (torchOn) R.string.torch_off else R.string.torch)
        }

        btnMute.setOnClickListener {
            sendToService(AlarmService.ACTION_MUTE)
            handler.postDelayed({ refreshUi() }, 250L)
        }

        // Si el permiso de cámara se denegó con "no volver a preguntar", solo queda abrir los ajustes.
        btnCameraPerm.setOnClickListener {
            if (shouldShowRequestPermissionRationale(Manifest.permission.CAMERA) || !askedCamera) {
                askedCamera = true
                requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
            } else {
                startActivity(
                    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
                        .setData(Uri.parse("package:$packageName"))
                )
            }
        }

        // Salvaguarda: sin QR configurado la alarma no podría apagarse nunca.
        btnManualOff.setOnClickListener { success() }
    }

    override fun onResume() {
        super.onResume()
        if (!Prefs.ringing(this)) {
            done = true
            finish()
            return
        }
        // Si el servicio murió (cierre forzado, actualización...), esta pantalla lo vuelve a poner en marcha.
        sendToService(AlarmService.ACTION_RESUME)
        if (hasCamera()) {
            barcodeView.resume()
        } else if (!askedCamera) {
            askedCamera = true
            requestPermissions(arrayOf(Manifest.permission.CAMERA), REQ_CAMERA)
        }
        handler.post(tick)
    }

    override fun onPause() {
        super.onPause()
        barcodeView.pause()
        handler.removeCallbacks(tick)
    }

    override fun onRequestPermissionsResult(requestCode: Int, permissions: Array<out String>, grantResults: IntArray) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults)
        if (requestCode == REQ_CAMERA && grantResults.isNotEmpty() &&
            grantResults[0] == PackageManager.PERMISSION_GRANTED
        ) {
            barcodeView.resume()
        }
    }

    // El botón Atrás no hace nada. (Inicio no se puede bloquear sin modo kiosco: la alarma sigue sonando igualmente.)
    @Suppress("OVERRIDE_DEPRECATION")
    override fun onBackPressed() {
    }

    // Los botones de volumen no hacen nada en esta pantalla.
    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        return when (event.keyCode) {
            KeyEvent.KEYCODE_VOLUME_UP, KeyEvent.KEYCODE_VOLUME_DOWN, KeyEvent.KEYCODE_VOLUME_MUTE -> true
            else -> super.dispatchKeyEvent(event)
        }
    }

    private fun hasCamera(): Boolean =
        checkSelfPermission(Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED

    private fun sendToService(action: String) {
        try {
            startService(Intent(this, AlarmService::class.java).setAction(action))
        } catch (e: Exception) {
            Log.e("WakeTag", "No se pudo enviar $action al servicio", e)
        }
    }

    private fun refreshUi() {
        if (done) return
        if (!Prefs.ringing(this)) {
            done = true
            finish()
            return
        }
        val now = System.currentTimeMillis()
        val until = Prefs.muteUntil(this)
        val maxMutes = Prefs.maxMutes(this)
        val left = maxOf(maxMutes - Prefs.muteUsed(this), 0)
        btnMute.visibility = if (maxMutes == 0) View.GONE else View.VISIBLE
        if (until > now) {
            btnMute.isEnabled = false
            btnMute.text = getString(R.string.muted_for, (until - now + 999L) / 1000L)
        } else {
            btnMute.isEnabled = left > 0
            btnMute.text = getString(R.string.mute_left, RingConfig.durationLabel(Prefs.muteSeconds(this)), left)
        }
        val noSecret = Prefs.secret(this).isBlank()
        val camera = hasCamera()
        btnManualOff.visibility = if (noSecret) View.VISIBLE else View.GONE
        btnCameraPerm.visibility = if (camera) View.GONE else View.VISIBLE
        if (now - lastWrongAt > 2_500L) {
            tvStatus.text = when {
                noSecret -> getString(R.string.no_qr_configured)
                !camera -> getString(R.string.camera_missing)
                else -> getString(R.string.scan_to_stop)
            }
        }
    }

    private fun success() {
        if (done) return
        done = true
        barcodeView.pause()
        // Diario de sueño: solo las alarmas reales (la de prueba no tiene id).
        if (Prefs.ringingIds(this).isNotEmpty()) {
            try {
                SleepLog.recordWake(this, System.currentTimeMillis())
            } catch (e: Exception) {
                android.util.Log.w("WakeTag", "No se pudo apuntar la noche", e)
            }
        }
        // El estado se limpia aquí, de forma síncrona, para que MainActivity no reabra esta pantalla al volver.
        Prefs.clearRingState(this)
        sendToService(AlarmService.ACTION_STOP)
        Toast.makeText(this, R.string.alarm_stopped, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        private const val REQ_CAMERA = 7
    }
}
