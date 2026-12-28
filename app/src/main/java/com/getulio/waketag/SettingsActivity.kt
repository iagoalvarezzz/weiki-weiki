package com.getulio.waketag

import android.Manifest
import android.app.Activity
import android.app.AlertDialog
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.SeekBar
import android.widget.Switch
import android.widget.TextView
import android.widget.Toast
import com.google.zxing.BarcodeFormat
import com.journeyapps.barcodescanner.BarcodeEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.util.UUID

/** QR, volumen, prueba, permisos, idioma y copia de seguridad: lo que se configura una vez. */
class SettingsActivity : LocalizedActivity() {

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
            // Cambiar el QR también ablanda la alarma (otro QR a mano): protegido si ya hay uno.
            if (Setup.hasQr(this) && !allowProtectedChange()) return@setOnClickListener
            val text = etSecret.text.toString().trim()
            val previous = Prefs.secret(this)
            if (text.length < 6) {
                toast(getString(R.string.min_6))
            } else {
                Prefs.setSecret(this, text)
                showQr(text)
                refreshStatus()
                if (previous.isNotBlank() && previous != text) {
                    toast(getString(R.string.qr_changed))
                }
            }
        }
        val tvRamp = findViewById<TextView>(R.id.tvRamp)
        val sbRamp = findViewById<SeekBar>(R.id.sbRamp)
        sbRamp.progress = Prefs.rampSeconds(this)
        tvRamp.text = VolumeRamp.label(sbRamp.progress, lang)
        sbRamp.setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(bar: SeekBar, value: Int, fromUser: Boolean) {
                tvRamp.text = VolumeRamp.label(value, lang)
                if (!fromUser) return
                if (Prefs.settingsEditable(this@SettingsActivity)) {
                    Prefs.setRampSeconds(this@SettingsActivity, value)
                } else {
                    bar.progress = Prefs.rampSeconds(this@SettingsActivity)
                }
            }

            override fun onStartTrackingTouch(bar: SeekBar) {}
            override fun onStopTrackingTouch(bar: SeekBar) {}
        })

        setUpRingOptions()
        setUpLock()

        findViewById<Button>(R.id.btnTest).setOnClickListener {
            if (Setup.hasQr(this) && !Setup.hasCamera(this)) {
                toast(getString(R.string.camera_before))
            } else {
                AlarmScheduler.scheduleOneShot(this, 10_000L, AlarmScheduler.RC_TEST)
                toast(getString(R.string.test_scheduled))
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
        findViewById<Button>(R.id.btnLanguage).setOnClickListener { chooseLanguage() }
        findViewById<Button>(R.id.btnExport).setOnClickListener { startExport() }
        findViewById<Button>(R.id.btnImport).setOnClickListener { startImport() }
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
        refreshBackup()
        refreshLanguage()
        refreshRingOptions()
        refreshLock()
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
            else -> toast(getString(R.string.permissions_granted))
        }
    }

    private fun showQr(text: String) {
        try {
            imgQr.setImageBitmap(BarcodeEncoder().encodeBitmap(text, BarcodeFormat.QR_CODE, 700, 700))
        } catch (e: Exception) {
            toast(getString(R.string.qr_failed))
        }
    }

    private fun refreshStatus() {
        tvStatus.text = buildString {
            val c = this@SettingsActivity
            appendLine("${mark(Setup.hasQr(c))}  ${getString(R.string.status_qr)}")
            appendLine("${mark(Setup.hasCamera(c))}  ${getString(R.string.status_camera)}")
            appendLine("${mark(Setup.exactOk(c))}  ${getString(R.string.status_exact)}")
            appendLine("${mark(Setup.notificationsOk(c))}  ${getString(R.string.status_notifications)}")
            appendLine("${mark(Setup.fullScreenOk(c))}  ${getString(R.string.status_fullscreen)}")
            append("${mark(Setup.batteryOk(c))}  ${getString(R.string.battery_unrestricted)}")
        }
    }

    // --- Copia de seguridad. El usuario elige dónde guardarla (Descargas, Drive...): la app sigue
    // sin permiso de Internet y no necesita permisos de almacenamiento.

    private fun startExport() {
        val intent = Intent(Intent.ACTION_CREATE_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType(BackupFormat.MIME)
            .putExtra(Intent.EXTRA_TITLE, BackupFormat.fileName(LocalDate.now()))
        openPicker(intent, RC_EXPORT)
    }

    private fun startImport() {
        if (Prefs.ringing(this)) return toast(getString(R.string.stop_alarm_first))
        // Una copia trae otros ajustes y otro QR: protegido.
        if (!allowProtectedChange()) return
        // */*: según dónde se guardó, el mismo archivo llega como JSON, texto o binario.
        val intent = Intent(Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*")
        openPicker(intent, RC_IMPORT)
    }

    private fun openPicker(intent: Intent, requestCode: Int) {
        try {
            startActivityForResult(intent, requestCode)
        } catch (e: Exception) {
            toast(getString(R.string.no_file_picker))
        }
    }

    @Deprecated("Activity sin AndroidX: no hay Activity Result API")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        val uri = data?.data
        if (resultCode != RESULT_OK || uri == null) return
        when (requestCode) {
            RC_EXPORT -> export(uri)
            RC_IMPORT -> confirmImport(uri)
        }
    }

    private fun export(uri: Uri) {
        try {
            val now = System.currentTimeMillis()
            Backup.write(this, uri, Backup.collect(this, now))
            Prefs.setLastBackupAt(this, now)
            refreshBackup()
            toast(getString(R.string.backup_saved))
        } catch (e: Exception) {
            toast(getString(R.string.backup_save_failed))
        }
    }

    private fun confirmImport(uri: Uri) {
        val backup = try {
            Backup.read(this, uri)
        } catch (e: BackupFormat.Invalid) {
            return toast(getString(problemText(e.problem)))
        } catch (e: Exception) {
            return toast(getString(R.string.backup_read_failed))
        }
        val made = if (backup.exportedAt > 0) getString(R.string.backup_from, dateOf(backup.exportedAt))
        else getString(R.string.backup_plain)
        val qr = if (backup.qrText.isNotBlank()) "\n\n" + getString(R.string.backup_qr, backup.qrText) else ""
        AlertDialog.Builder(this)
            .setTitle(R.string.import_q)
            .setMessage("$made: ${summary(backup)}.$qr\n\n" + getString(R.string.import_replaces))
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.import_button) { _, _ -> import(backup) }
            .show()
    }

    private fun import(backup: BackupData) {
        if (Prefs.ringing(this)) return toast(getString(R.string.stop_alarm_first))
        if (!allowProtectedChange()) return
        try {
            val previousQr = Prefs.secret(this)
            Backup.restore(this, backup)
            etSecret.setText(backup.qrText)
            if (backup.qrText.isNotBlank()) showQr(backup.qrText) else imgQr.setImageDrawable(null)
            findViewById<SeekBar>(R.id.sbRamp).progress = backup.rampSeconds
            refreshStatus()
            refreshRingOptions()
            refreshLock()
            val qrChanged = previousQr.isNotBlank() && previousQr != backup.qrText
            toast(getString(if (qrChanged) R.string.imported_qr_changed else R.string.imported))
        } catch (e: Exception) {
            toast(getString(R.string.import_failed))
        }
    }

    private fun refreshBackup() {
        val last = Prefs.lastBackupAt(this)
        findViewById<TextView>(R.id.tvBackup).text =
            if (last > 0) getString(R.string.last_backup, dateOf(last)) else getString(R.string.no_backup_yet)
    }

    private fun dateOf(ms: Long): String {
        val t = Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault())
        return "${SleepText.date(t.toLocalDate(), lang)} ${t.year}, ${AlarmText.hhmm(t.hour, t.minute)}"
    }

    private fun problemText(p: BackupFormat.Problem): Int = when (p) {
        BackupFormat.Problem.NOT_BACKUP -> R.string.backup_not_backup
        BackupFormat.Problem.NEWER -> R.string.backup_newer
        BackupFormat.Problem.INCOMPLETE -> R.string.backup_incomplete
        BackupFormat.Problem.IMPOSSIBLE -> R.string.backup_impossible
    }

    /** "2 alarmas · 31 noches y siestas · 4 cabezadas". */
    private fun summary(d: BackupData): String = listOf(
        resources.getQuantityString(R.plurals.alarms_count, d.alarms.size, d.alarms.size),
        resources.getQuantityString(R.plurals.entries_count, d.sleep.size, d.sleep.size),
        resources.getQuantityString(R.plurals.dozes_count, d.dozes.size, d.dozes.size),
    ).joinToString(" · ")

    // --- Al sonar -------------------------------------------------------------------------

    private fun setUpRingOptions() {
        findViewById<Button>(R.id.btnMutes).setOnClickListener {
            if (!allowProtectedChange()) return@setOnClickListener
            val values = (0..RingConfig.MAX_MUTES).toList()
            AlertDialog.Builder(this)
                .setTitle(R.string.mutes_title)
                .setSingleChoiceItems(values.map { mutesLabel(it) }.toTypedArray(), values.indexOf(Prefs.maxMutes(this))) { d, which ->
                    d.dismiss()
                    if (!allowProtectedChange()) return@setSingleChoiceItems
                    Prefs.setMaxMutes(this, values[which])
                    refreshRingOptions()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        findViewById<Button>(R.id.btnMuteLength).setOnClickListener {
            if (!allowProtectedChange()) return@setOnClickListener
            val values = RingConfig.MUTE_SECONDS
            AlertDialog.Builder(this)
                .setTitle(R.string.mute_length_title)
                .setSingleChoiceItems(values.map { RingConfig.durationLabel(it) }.toTypedArray(), values.indexOf(Prefs.muteSeconds(this))) { d, which ->
                    d.dismiss()
                    if (!allowProtectedChange()) return@setSingleChoiceItems
                    Prefs.setMuteSeconds(this, values[which])
                    refreshRingOptions()
                }
                .setNegativeButton(R.string.cancel, null)
                .show()
        }
        findViewById<Switch>(R.id.swVibrate).setOnCheckedChangeListener { sw, checked ->
            if (checked == Prefs.vibrate(this)) return@setOnCheckedChangeListener
            if (allowProtectedChange()) Prefs.setVibrate(this, checked) else sw.isChecked = !checked
        }
    }

    private fun mutesLabel(n: Int): String = if (n == 0) getString(R.string.mutes_none) else n.toString()

    private fun refreshRingOptions() {
        findViewById<Button>(R.id.btnMutes).text = getString(R.string.mutes_button, mutesLabel(Prefs.maxMutes(this)))
        findViewById<Button>(R.id.btnMuteLength).apply {
            text = getString(R.string.mute_length_button, RingConfig.durationLabel(Prefs.muteSeconds(this@SettingsActivity)))
            visibility = if (Prefs.maxMutes(this@SettingsActivity) == 0) View.GONE else View.VISIBLE
        }
        findViewById<Switch>(R.id.swVibrate).isChecked = Prefs.vibrate(this)
    }

    // --- Protección de los ajustes ---------------------------------------------------------

    /** Comprueba en el momento de cambiar algo protegido; si está bloqueado, avisa y refresca la pantalla. */
    private fun allowProtectedChange(): Boolean {
        if (Prefs.settingsEditable(this)) return true
        toast(getString(R.string.lock_locked_toast, clockOf(Prefs.lockFrom(this))))
        refreshLock()
        return false
    }

    private fun clockOf(minuteOfDay: Int) = AlarmText.hhmm(minuteOfDay / 60, minuteOfDay % 60)

    private fun setUpLock() {
        val sw = findViewById<Switch>(R.id.swLock)
        sw.setOnCheckedChangeListener { _, checked ->
            if (checked == Prefs.lockEnabled(this)) return@setOnCheckedChangeListener
            if (checked) {
                // Activarla siempre se puede (endurece); se confirma porque fuera del horario no se podrá quitar.
                AlertDialog.Builder(this)
                    .setTitle(R.string.lock_enable_q)
                    .setMessage(getString(R.string.lock_enable_msg, clockOf(Prefs.lockFrom(this)), clockOf(Prefs.lockTo(this))))
                    .setPositiveButton(R.string.lock_enable_ok) { _, _ ->
                        Prefs.setLock(this, true, Prefs.lockFrom(this), Prefs.lockTo(this))
                        refreshLock()
                    }
                    .setNegativeButton(R.string.cancel, null)
                    .setOnDismissListener { refreshLock() }
                    .show()
            } else if (allowProtectedChange()) {
                Prefs.setLock(this, false, Prefs.lockFrom(this), Prefs.lockTo(this))
                refreshLock()
            } else {
                refreshLock()
            }
        }
        findViewById<Button>(R.id.btnLockFrom).setOnClickListener { chooseLockHour(from = true) }
        findViewById<Button>(R.id.btnLockTo).setOnClickListener { chooseLockHour(from = false) }
    }

    private fun chooseLockHour(from: Boolean) {
        if (!allowProtectedChange()) return
        val hours = (0 until 24).map { it * 60 }
        val current = if (from) Prefs.lockFrom(this) else Prefs.lockTo(this)
        AlertDialog.Builder(this)
            .setTitle(if (from) R.string.lock_from_title else R.string.lock_to_title)
            .setSingleChoiceItems(hours.map { clockOf(it) }.toTypedArray(), hours.indexOf(current)) { d, which ->
                d.dismiss()
                if (!allowProtectedChange()) return@setSingleChoiceItems
                val newFrom = if (from) hours[which] else Prefs.lockFrom(this)
                val newTo = if (from) Prefs.lockTo(this) else hours[which]
                if (!SettingsLock.validWindow(newFrom, newTo)) return@setSingleChoiceItems toast(getString(R.string.lock_too_short))
                Prefs.setLock(this, Prefs.lockEnabled(this), newFrom, newTo)
                refreshLock()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    /** Muestra el aviso y desactiva lo protegido mientras esté bloqueado. */
    private fun refreshLock() {
        val enabled = Prefs.lockEnabled(this)
        val editable = Prefs.settingsEditable(this)
        findViewById<Switch>(R.id.swLock).isChecked = enabled
        findViewById<Button>(R.id.btnLockFrom).text = getString(R.string.lock_from, clockOf(Prefs.lockFrom(this)))
        findViewById<Button>(R.id.btnLockTo).text = getString(R.string.lock_to, clockOf(Prefs.lockTo(this)))
        findViewById<TextView>(R.id.tvLocked).apply {
            visibility = if (editable) View.GONE else View.VISIBLE
            text = getString(R.string.lock_banner, clockOf(Prefs.lockFrom(this@SettingsActivity)))
        }
        val qrLocked = !editable && Setup.hasQr(this)
        listOf<View>(etSecret, findViewById(R.id.btnSaveQr)).forEach { setUsable(it, !qrLocked) }
        listOf<View>(
            findViewById(R.id.sbRamp), findViewById(R.id.btnMutes), findViewById(R.id.btnMuteLength),
            findViewById(R.id.swVibrate), findViewById(R.id.btnImport),
            findViewById(R.id.btnLockFrom), findViewById(R.id.btnLockTo),
        ).forEach { setUsable(it, editable) }
        // Con la protección activa y fuera de horario, el interruptor no se puede apagar.
        setUsable(findViewById(R.id.swLock), editable || !enabled)
    }

    private fun setUsable(v: View, usable: Boolean) {
        v.isEnabled = usable
        v.alpha = if (usable) 1f else 0.4f
    }

    // --- Idioma ---------------------------------------------------------------------------

    /** Nombre de cada opción: los idiomas, en su propio idioma, para encontrarlos aunque no entiendas el otro. */
    private fun languageName(value: String): String = when (value) {
        Locales.ES -> "Español"
        Locales.EN -> "English"
        Locales.GL -> "Galego"
        else -> getString(R.string.language_auto)
    }

    private fun refreshLanguage() {
        findViewById<Button>(R.id.btnLanguage).text =
            getString(R.string.language_button, languageName(Prefs.language(this)))
    }

    private fun chooseLanguage() {
        val values = Locales.ALL
        AlertDialog.Builder(this)
            .setTitle(R.string.language)
            .setSingleChoiceItems(
                values.map { languageName(it) }.toTypedArray(), values.indexOf(Prefs.language(this))
            ) { d, which ->
                d.dismiss()
                if (values[which] == Prefs.language(this)) return@setSingleChoiceItems
                Prefs.setLanguage(this, values[which])
                // La notificación de la próxima alarma se rehace ya en el idioma nuevo.
                AlarmScheduler.scheduleFromPrefs(this)
                recreate()
            }
            .setNegativeButton(R.string.cancel, null)
            .show()
    }

    private fun mark(ok: Boolean): String = if (ok) "✓" else "✗"

    private fun toast(message: String) {
        Toast.makeText(this, message, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val REQ_PERMS = 5
        private const val RC_EXPORT = 31
        private const val RC_IMPORT = 32
    }
}
