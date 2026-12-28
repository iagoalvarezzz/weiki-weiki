package com.getulio.waketag

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.media.AudioAttributes
import android.media.AudioManager
import android.media.MediaPlayer
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.IBinder
import android.os.Looper
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.Vibrator
import android.util.Log

/**
 * Mantiene la alarma sonando hasta que RingActivity envíe ACTION_STOP tras leer el QR correcto.
 * El estado "sonando" vive en Prefs, así que un reinicio del servicio o del móvil lo retoma.
 */
class AlarmService : Service() {

    companion object {
        const val ACTION_START = "com.getulio.waketag.START"
        const val ACTION_RESUME = "com.getulio.waketag.RESUME"
        const val ACTION_MUTE = "com.getulio.waketag.MUTE"
        const val ACTION_STOP = "com.getulio.waketag.STOP"
        private const val CHANNEL_ID = "alarm_ring"
        private const val NOTIF_ID = 42
        private const val TAG = "WakeTag"
    }

    private val alarmAttributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ALARM)
        .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
        .build()

    /** true mientras esta instancia del servicio gestiona una alarma (sonando o en silencio temporal). */
    private var active = false
    private var player: MediaPlayer? = null
    private var vibrator: Vibrator? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private val handler = Handler(Looper.getMainLooper())

    private val resumeRunnable = Runnable { resumeAfterMute() }

    // Subida progresiva: cada 100 ms ajusta la ganancia del reproductor hasta llegar al máximo.
    // Se cuenta desde que empezó a sonar la alarma (guardado en Prefs), así que ni silenciarla
    // ni reiniciar el móvil vuelven a empezar la subida desde bajo.
    private val rampRunnable = object : Runnable {
        override fun run() {
            val mp = player ?: return
            val elapsed = System.currentTimeMillis() - Prefs.ringStartedAt(this@AlarmService)
            val seconds = Prefs.rampSeconds(this@AlarmService)
            val g = VolumeRamp.gain(elapsed, seconds)
            try {
                mp.setVolume(g, g)
            } catch (e: IllegalStateException) {
                return
            }
            if (!VolumeRamp.done(elapsed, seconds)) handler.postDelayed(this, 100L)
        }
    }

    // Cada 2 s: devuelve el volumen de alarma al máximo (los botones de volumen no la bajan) y,
    // si la alarma ya se apagó con el QR pero la orden de parar no llegó, detiene el sonido.
    private val volumeRunnable = object : Runnable {
        override fun run() {
            if (!Prefs.ringing(this@AlarmService)) {
                if (active) stopRinging()
                return
            }
            if (!isMuted()) forceMaxVolume()
            handler.postDelayed(this, 2_000L)
        }
    }

    override fun onBind(intent: Intent?): IBinder? = null

    // Textos de la notificación en el idioma elegido en Ajustes.
    override fun attachBaseContext(newBase: Context) {
        super.attachBaseContext(Locales.wrap(newBase))
    }

    override fun onCreate() {
        super.onCreate()
        val channel = NotificationChannel(CHANNEL_ID, getString(R.string.channel_alarm), NotificationManager.IMPORTANCE_HIGH).apply {
            description = getString(R.string.channel_alarm_desc)
            setSound(null, null)
            enableVibration(false)
            lockscreenVisibility = Notification.VISIBILITY_PUBLIC
        }
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager).createNotificationChannel(channel)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopRinging()
                return START_NOT_STICKY
            }
            ACTION_START -> beginRinging(
                newAlarm = true,
                ids = intent.getIntArrayExtra(AlarmReceiver.EXTRA_ALARM_IDS) ?: IntArray(0)
            )
            else -> {
                // ACTION_MUTE, ACTION_RESUME o reinicio del servicio por el sistema (intent nulo):
                // solo tienen sentido si hay una alarma sin apagar.
                if (!Prefs.ringing(this)) {
                    if (!active) stopSelf()
                    return START_NOT_STICKY
                }
                beginRinging(newAlarm = false)
                if (intent?.action == ACTION_MUTE) muteNow()
            }
        }
        return START_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        // Algunos Android (MIUI) matan el proceso al quitar la app de recientes: se pide un relanzamiento.
        if (Prefs.ringing(this)) AlarmScheduler.scheduleOneShot(this, 1_500L, AlarmScheduler.RC_RESUME)
        super.onTaskRemoved(rootIntent)
    }

    override fun onDestroy() {
        // Si el servicio muere con la alarma aún sin apagar, se pide un relanzamiento.
        if (Prefs.ringing(this)) AlarmScheduler.scheduleOneShot(this, 1_500L, AlarmScheduler.RC_RESUME)
        active = false
        handler.removeCallbacksAndMessages(null)
        stopSound()
        releaseWakeLock()
        super.onDestroy()
    }

    // --- Ciclo de la alarma -------------------------------------------------------------

    private fun beginRinging(newAlarm: Boolean, ids: IntArray = IntArray(0)) {
        if (newAlarm && !Prefs.ringing(this)) {
            Prefs.resetMutes(this)
            Prefs.setRingStartedAt(this, System.currentTimeMillis())
            Prefs.setRingingIds(this, ids)
        }
        Prefs.setRinging(this, true)
        if (active) return // Ya sonando o en silencio temporal: no se reinicia el sonido.
        active = true
        goForeground()
        acquireWakeLock()
        handler.removeCallbacks(volumeRunnable)
        handler.post(volumeRunnable)
        handler.removeCallbacks(resumeRunnable)

        val remaining = Prefs.muteUntil(this) - System.currentTimeMillis()
        if (remaining > 0) {
            handler.postDelayed(resumeRunnable, remaining)
        } else {
            startSound()
        }
    }

    private fun muteNow() {
        val now = System.currentTimeMillis()
        if (Prefs.muteUntil(this) > now) return
        if (Prefs.muteUsed(this) >= Prefs.maxMutes(this)) return
        Prefs.useMute(this, now + Prefs.muteMs(this))
        stopSound()
        handler.removeCallbacks(resumeRunnable)
        handler.postDelayed(resumeRunnable, Prefs.muteMs(this))
        updateNotification()
    }

    private fun resumeAfterMute() {
        if (!Prefs.ringing(this)) return
        startSound()
        updateNotification()
    }

    private fun stopRinging() {
        Prefs.clearRingState(this)
        AlarmScheduler.cancelResume(this)
        active = false
        handler.removeCallbacksAndMessages(null)
        stopSound()
        releaseWakeLock()
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    private fun isMuted(): Boolean = Prefs.muteUntil(this) > System.currentTimeMillis()

    // --- Sonido y vibración -------------------------------------------------------------

    private fun startSound() {
        stopSound()
        forceMaxVolume()
        // Primero, el tono de la alarma que suena (si coinciden varias, el de la primera; la de
        // prueba no tiene id y usa el tono por defecto). Si no se puede leer (p. ej., un tono del
        // móvil antes de desbloquear tras reiniciar), los del sistema y, al final, dos que van
        // dentro del APK y siempre se pueden leer.
        val ids = Prefs.ringingIds(this)
        val tone = Tones.resolve(if (ids.isEmpty()) Tones.DEFAULT else Prefs.tone(this, ids[0]), Prefs.ringStartedAt(this))
        val candidates = listOfNotNull(
            Tones.uri(this, tone),
            RingtoneManager.getActualDefaultRingtoneUri(this, RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM),
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE),
            Tones.uri(this, Tones.DEFAULT),
            Uri.parse("android.resource://$packageName/${R.raw.fallback_alarm}")
        )
        for (uri in candidates) {
            val mp = MediaPlayer()
            try {
                mp.setAudioAttributes(alarmAttributes)
                mp.setDataSource(this, uri)
                mp.isLooping = true
                mp.prepare()
                // La ganancia inicial se pone antes de start() para que no haya un golpe a tope.
                val g = VolumeRamp.gain(
                    System.currentTimeMillis() - Prefs.ringStartedAt(this), Prefs.rampSeconds(this)
                )
                mp.setVolume(g, g)
                mp.start()
                player = mp
                handler.removeCallbacks(rampRunnable)
                handler.postDelayed(rampRunnable, 100L)
                break
            } catch (e: Exception) {
                Log.w(TAG, "Tono no válido: $uri", e)
                mp.release()
            }
        }
        if (player == null) Log.e(TAG, "Ningún tono se pudo reproducir; solo queda la vibración")
        startVibration()
    }

    private fun stopSound() {
        handler.removeCallbacks(rampRunnable)
        player?.let {
            try {
                it.stop()
            } catch (e: Exception) {
                Log.w(TAG, "stop() del reproductor", e)
            }
            it.release()
        }
        player = null
        vibrator?.cancel()
        vibrator = null
    }

    @Suppress("DEPRECATION")
    private fun startVibration() {
        if (!Prefs.vibrate(this)) return
        val v = getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator ?: return
        vibrator = v
        // Con atributos de alarma, la vibración no se suprime en modo silencio.
        v.vibrate(VibrationEffect.createWaveform(longArrayOf(0L, 700L, 500L), 0), alarmAttributes)
    }

    private fun forceMaxVolume() {
        try {
            val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
            val max = am.getStreamMaxVolume(AudioManager.STREAM_ALARM)
            if (am.getStreamVolume(AudioManager.STREAM_ALARM) != max) {
                am.setStreamVolume(AudioManager.STREAM_ALARM, max, 0)
            }
        } catch (e: Exception) {
            Log.w(TAG, "No se pudo subir el volumen", e)
        }
    }

    // --- Wake lock y notificación -------------------------------------------------------

    private fun acquireWakeLock() {
        if (wakeLock?.isHeld == true) return
        val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
        wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "waketag:ring").apply {
            setReferenceCounted(false)
            acquire(60 * 60 * 1000L)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock?.isHeld == true) wakeLock?.release()
        wakeLock = null
    }

    private fun goForeground() {
        try {
            val notification = buildNotification()
            if (Build.VERSION.SDK_INT >= 29) {
                startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
            } else {
                startForeground(NOTIF_ID, notification)
            }
        } catch (e: Exception) {
            Log.e(TAG, "No se pudo pasar a primer plano", e)
        }
    }

    private fun updateNotification() {
        (getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager)
            .notify(NOTIF_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val open = PendingIntent.getActivity(
            this, 10,
            Intent(this, RingActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val text = getString(if (isMuted()) R.string.ringing_text_muted else R.string.ringing_text)
        return Notification.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_alarm)
            .setColor(getColor(R.color.ink))
            .setContentTitle(getString(R.string.ringing_title))
            .setContentText(text)
            .setCategory(Notification.CATEGORY_ALARM)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .setFullScreenIntent(open, true)
            .setContentIntent(open)
            .build()
    }
}
