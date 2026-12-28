# Fuente única de los textos de la app: (nombre, inglés, español).
# Genera app/src/main/res/values/strings.xml (inglés, idioma por defecto), values-es y values-gl
# (el gallego está en strings_gl.py; tiene que tener todos los textos).
# Uso: python3 tools/strings_src.py
S = [
# Pantalla principal
("settings", "Settings", "Ajustes"),
("next_alarm", "Next alarm", "Próxima alarma"),
("alarms", "Alarms", "Alarmas"),
("no_alarms", "No alarms yet.", "Todavía no hay alarmas."),
("add_alarm", "+ Add alarm", "+ Añadir alarma"),
("sleep_diary", "Sleep diary", "Diario de sueño"),
("enable_alarm", "Turn alarm on", "Activar alarma"),
("none_enabled", "None turned on", "Ninguna activada"),
("next_in", "%1$s · %2$s left", "%1$s · quedan %2$s"),
("setup_missing", "⚠  Still to set up: %s. Tap here to fix it.", "⚠  Falta configurar %s. Toca aquí para arreglarlo."),
("list_and", " and ", " y "),
("missing_qr", "the QR", "el QR"),
("missing_camera", "the camera", "la cámara"),
("missing_notifications", "notifications", "las notificaciones"),
("missing_exact", "exact alarms", "las alarmas exactas"),
("missing_fullscreen", "full screen", "la pantalla completa"),
("rings_in", "It will ring in %s", "Sonará dentro de %s"),
("save_qr_first", "First save your QR in Settings", "Primero guarda tu QR en Ajustes"),
("camera_first", "First allow the camera in Settings: without it you couldn't turn the alarm off", "Primero da permiso de cámara en Ajustes: sin él no podrías apagarla"),
# Diálogo de alarma y tonos
("new_alarm", "New alarm", "Nueva alarma"),
("edit_alarm", "Edit alarm", "Editar alarma"),
("save", "Save", "Guardar"),
("cancel", "Cancel", "Cancelar"),
("delete", "Delete", "Eliminar"),
("remove", "Delete", "Borrar"),
("day0", "M", "L"), ("day1", "T", "M"), ("day2", "W", "X"), ("day3", "T", "J"),
("day4", "F", "V"), ("day5", "S", "S"), ("day6", "S", "D"),
("one_shot_hint", "With no days selected, it rings once and turns itself off.", "Sin días marcados, suena una sola vez y se desactiva."),
("tone_label", "Sound: %s", "Tono: %s"),
("tone_title", "Sound", "Tono"),
("tone_marimba", "Marimba", "Marimba"),
("tone_campanitas", "Chimes", "Campanitas"),
("tone_kalimba", "Kalimba", "Kalimba"),
("tone_piano", "Electric piano", "Piano eléctrico"),
("tone_digital", "Digital", "Digital"),
("tone_system", "System alarm sound", "Tono de alarma del sistema"),
("tone_other", "Another sound on the phone…", "Otro tono del móvil…"),
("tone_phone", "Phone sound", "Tono del móvil"),
("tone_picker_title", "Alarm sound", "Tono de la alarma"),
("no_tone_picker", "This phone has no sound picker", "Este móvil no tiene selector de tonos"),
("choose", "Choose", "Elegir"),
("cannot_play_tone", "This sound can't be played", "No se puede reproducir este tono"),
# Alarma sonando
("ring_title", "WAKE UP!", "¡ARRIBA!"),
("torch", "Light", "Luz"),
("torch_off", "Light off", "Apagar luz"),
("mute_default", "Mute 30 s (3)", "Silenciar 30 s (3)"),
("mute_left", "Mute %1$s (%2$d)", "Silenciar %1$s (%2$d)"),
("muted_for", "Muted: %d s", "Silenciada: %d s"),
("allow_camera", "Allow camera", "Dar permiso de cámara"),
("stop_without_qr", "Turn off (no QR set up)", "Apagar (no hay QR configurado)"),
("wrong_qr", "That's not the right QR", "Ese QR no es el correcto"),
("no_qr_configured", "No QR set up", "No hay QR configurado"),
("camera_missing", "Camera permission missing", "Falta el permiso de cámara"),
("scan_to_stop", "Scan the QR to turn off the alarm", "Escanea el QR para apagar la alarma"),
("alarm_stopped", "Alarm off", "Alarma apagada"),
("channel_alarm", "Alarm", "Alarma"),
("channel_alarm_desc", "The alarm while it rings", "La alarma mientras suena"),
("ringing_title", "Wake up! The alarm is ringing", "¡Arriba! La alarma está sonando"),
("ringing_text", "Scan the QR to turn it off.", "Escanea el QR para apagarla."),
("ringing_text_muted", "Muted for a few seconds. Scan the QR to turn it off.", "Silenciada unos segundos. Escanea el QR para apagarla."),
("channel_next", "Next alarm", "Próxima alarma"),
("channel_next_desc", "Ongoing notice with the next alarm and the time left", "Aviso fijo con la próxima alarma y el tiempo que falta"),
# Ajustes
("back", "← Back", "← Volver"),
("your_qr", "Your QR", "Tu QR"),
("qr_text_label", "Text inside the QR that turns off the alarm", "Texto que lleva el QR que apaga la alarma"),
("save_show_qr", "Save and show QR", "Guardar y mostrar QR"),
("qr_description", "Alarm QR code", "QR de la alarma"),
("min_6", "At least 6 characters", "Mínimo 6 caracteres"),
("qr_changed", "QR changed: the old printed QR no longer turns off the alarm. Print the new one.", "QR cambiado: el QR impreso anterior ya no apaga la alarma. Imprime el nuevo."),
("qr_failed", "Couldn't generate the QR", "No se pudo generar el QR"),
("volume", "Volume", "Volumen"),
("ramp_help", "The alarm starts quiet and slowly rises to full volume. If you mute it or the phone restarts, it does not start quiet again.", "La alarma empieza baja y sube poco a poco hasta el máximo. Si la silencias o se reinicia el móvil, no vuelve a empezar desde bajo."),
("test", "Test", "Probar"),
("test_help", "Rings in 10 seconds. Lock the screen and turn it off with the QR to check that everything works.", "Suena a los 10 segundos. Bloquea la pantalla y apágala con el QR para comprobar que todo funciona."),
("test_button", "Test alarm in 10 s", "Probar alarma en 10 s"),
("camera_before", "Allow the camera first", "Concede antes el permiso de cámara"),
("test_scheduled", "It will ring in 10 s. Lock the screen to test the real flow.", "Sonará en 10 s. Bloquea la pantalla para probar el flujo real."),
("permissions", "Permissions", "Permisos"),
("grant_permissions", "Grant permissions", "Conceder permisos"),
("permissions_granted", "Permissions granted", "Permisos concedidos"),
("battery_unrestricted", "Unrestricted battery", "Batería sin restricciones"),
("system_settings", "System settings", "Ajustes del sistema"),
("status_qr", "QR saved", "QR guardado"),
("status_camera", "Camera", "Cámara"),
("status_exact", "Exact alarms", "Alarmas exactas"),
("status_notifications", "Notifications", "Notificaciones"),
("status_fullscreen", "Full screen over the lock screen", "Pantalla completa sobre el bloqueo"),
("ring_section", "When it rings", "Al sonar"),
("mutes_button", "Mutes: %s", "Silencios: %s"),
("mutes_none", "None", "Ninguno"),
("mutes_title", "How many times can you mute it?", "¿Cuántas veces se puede silenciar?"),
("mute_length_button", "Each mute: %s", "Cada silencio: %s"),
("mute_length_title", "How long does each mute last?", "¿Cuánto dura cada silencio?"),
("vibrate", "Vibrate", "Vibrar"),
("ring_help", "Each mute stops the sound for a while and then it rings again by itself. Mutes are counted per alarm.", "Cada silencio para el sonido un rato y luego vuelve a sonar sola. Los silencios se cuentan por alarma."),
("lock_section", "Protect settings", "Proteger ajustes"),
("lock_switch", "Only allow changes at certain hours", "Solo permitir cambios a ciertas horas"),
("lock_help", "Outside these hours you can still set and turn off alarms, but you can't change how they ring, the QR, import a backup or turn this protection off. So you can't make the alarm easier while half asleep.", "Fuera de este horario puedes poner y quitar alarmas, pero no cambiar cómo suenan, el QR, importar una copia ni quitar esta protección. Así no puedes ablandar la alarma medio dormido."),
("lock_from", "From %s", "Desde %s"),
("lock_to", "Until %s", "Hasta %s"),
("lock_from_title", "Changes allowed from", "Cambios permitidos desde las"),
("lock_to_title", "Changes allowed until", "Cambios permitidos hasta las"),
("lock_too_short", "The allowed hours must last at least 2 hours", "El horario permitido tiene que durar al menos 2 horas"),
("lock_banner", "🔒  Protected until %s. You can set alarms, but not change how they ring or the QR.", "🔒  Protegido hasta las %s. Puedes poner alarmas, pero no cambiar cómo suenan ni el QR."),
("lock_locked_toast", "Protected until %s", "Protegido hasta las %s"),
("lock_enable_q", "Protect settings?", "¿Proteger los ajustes?"),
("lock_enable_msg", "Outside %1$s–%2$s you won't be able to change how the alarm rings, the QR or this protection. It applies straight away.", "Fuera de %1$s–%2$s no podrás cambiar cómo suena la alarma, el QR ni esta protección. Se aplica desde ya."),
("lock_enable_ok", "Protect", "Proteger"),
("tone_random", "Random…", "Aleatorio…"),
("tone_random_name", "Random (%d tones)", "Aleatorio (%d tonos)"),
("tone_random_title", "Pick at random from", "Sortear entre"),
("tone_random_min", "Choose at least 2 tones", "Elige al menos 2 tonos"),
("language", "Language", "Idioma"),
("language_button", "Language: %s", "Idioma: %s"),
("language_auto", "Automatic (phone language)", "Automático (idioma del móvil)"),
("backup", "Backup", "Copia de seguridad"),
("backup_help", "Saves your alarms, the QR text, settings, diary and dozes to a file. If you reinstall the app or change phones, import it and get everything back.", "Guarda en un archivo tus alarmas, el texto del QR, los ajustes, el diario y las cabezadas. Si reinstalas la app o cambias de móvil, impórtalo y lo recuperas todo."),
("export_data", "Export data", "Exportar datos"),
("import_data", "Import data", "Importar datos"),
("no_file_picker", "This phone has no file picker", "Este móvil no tiene un selector de archivos"),
("backup_saved", "Backup saved. Keep it off the phone (Drive, email…) so you don't lose it with the phone.", "Copia guardada. Guárdala fuera del móvil (Drive, correo…) para no perderla con él."),
("backup_save_failed", "Couldn't save the backup", "No se pudo guardar la copia"),
("backup_read_failed", "Couldn't read the file", "No se pudo leer el archivo"),
("backup_not_backup", "This file is not a weiki-weiki backup", "El archivo no es una copia de weiki-weiki"),
("backup_newer", "This backup is from a newer version of the app: update it first", "La copia es de una versión más nueva de la app: actualízala antes"),
("backup_incomplete", "The backup is incomplete or damaged", "La copia está incompleta o dañada"),
("backup_impossible", "The backup has impossible data: it is damaged", "La copia tiene datos imposibles: está dañada"),
("backup_from", "Backup from %s", "Copia del %s"),
("backup_plain", "Backup", "Copia"),
("backup_qr", "QR text: %s", "Texto del QR: %s"),
("import_q", "Import the backup?", "¿Importar la copia?"),
("import_replaces", "It replaces everything currently in the app: alarms, QR, settings, diary and dozes.", "Sustituye todo lo que hay ahora en la app: alarmas, QR, ajustes, diario y cabezadas."),
("import_button", "Import", "Importar"),
("imported", "Backup imported.", "Copia importada."),
("imported_qr_changed", "Backup imported. The QR has changed: the one in the backup now turns off the alarm.", "Copia importada. El QR ha cambiado: el que apaga la alarma ahora es el de la copia."),
("import_failed", "Couldn't import the backup", "No se pudo importar la copia"),
("stop_alarm_first", "Turn off the alarm first", "Apaga antes la alarma"),
("last_backup", "Last backup exported: %s", "Última copia exportada: %s"),
("no_backup_yet", "You haven't exported a backup yet.", "Aún no has exportado ninguna copia."),
# Diario
("diary_title", "Diary", "Diario"),
("avg_last_7", "Average · last 7 days", "Media · últimos 7 días"),
("add_doze", "+ Log a doze", "+ Apuntar cabezada"),
("days", "Days", "Días"),
("no_nights", "No nights yet. They log themselves: when you go to bed, turn on (or save) the alarm; the next day, turn it off with the QR.", "Todavía no hay noches. Se apuntan solas: al irte a dormir, activa (o guarda) la alarma; al día siguiente, apágala con el QR."),
("diary_help", "Bedtime = the last time you turned on or saved an alarm. Wake-up = when you turned it off with the QR. It's a nap if you set the alarm after getting up and before 21:00, or if it rings between 21:00 and 23:59. If you turn off the alarm and set another one within 30 minutes (back to bed), the same night or nap goes on. Dozes (falling asleep without meaning to) are logged by hand. Long-press a night, nap or doze to delete it.", "Acostarse = la última vez que activaste o guardaste una alarma. Despertar = cuando la apagaste con el QR. Es una siesta si pones la alarma después de levantarte y antes de las 21:00, o si suena entre las 21:00 y las 23:59. Si apagas la alarma y pones otra en menos de 30 minutos (vuelves a la cama), sigue la misma noche o siesta. Las cabezadas (quedarte dormido sin querer) se apuntan a mano. Mantén pulsada una noche, siesta o cabezada para borrarla."),
("no_full_nights", "No full nights this week", "Sin noches completas esta semana"),
("bed_avg", "You go to bed at %s", "Te acuestas a las %s"),
("wake_avg", "You get up at %s", "Te levantas a las %s"),
("on_average", "%1$s · %2$s on average", "%1$s · %2$s de media"),
("top_activity", "Mostly: %s", "Sobre todo: %s"),
("no_bedtime", "No bedtime → %s", "Sin hora de acostarse → %s"),
("unknown", "?", "¿?"),
("nap_label", "Nap · %s", "Siesta · %s"),
("doze_label", "Doze · %s", "Cabezada · %s"),
("delete_night_q", "Delete this night?", "¿Borrar esta noche?"),
("delete_nap_q", "Delete this nap?", "¿Borrar esta siesta?"),
("delete_doze_q", "Delete this doze?", "¿Borrar esta cabezada?"),
("doze_title", "Doze", "Cabezada"),
("doze_when", "When it started", "Cuándo empezó"),
("today", "Today", "Hoy"),
("yesterday", "Yesterday", "Ayer"),
("other_day", "Another day…", "Otro día…"),
("doze_what", "What you were doing", "Qué estabas haciendo"),
("doze_what_hint", "In class, watching a series…", "En clase, viendo una serie…"),
("doze_how_long", "How long it lasted (roughly)", "Cuánto duró (más o menos)"),
("not_yet", "That time hasn't come yet", "Esa hora todavía no ha llegado"),
]

P = [
("nights_count", ("%d night", "%d nights"), ("%d noche", "%d noches")),
("naps_count", ("%d nap", "%d naps"), ("%d siesta", "%d siestas")),
("dozes_count", ("%d doze", "%d dozes"), ("%d cabezada", "%d cabezadas")),
("alarms_count", ("%d alarm", "%d alarms"), ("%d alarma", "%d alarmas")),
("entries_count", ("%d night or nap", "%d nights and naps"), ("%d noche o siesta", "%d noches y siestas")),
]

def esc(s):
    s = s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    s = s.replace("\\", "\\\\").replace("'", "\\'").replace('"', '\\"')
    if s[:1] in "@?":
        s = "\\" + s
    return s

def write(path, col, texts=None, plurals=None):
    import os
    os.makedirs(os.path.dirname(path), exist_ok=True)
    out = ['<?xml version="1.0" encoding="utf-8"?>',
           '<!-- Generado por tools/strings_src.py: edita allí, no aquí. -->',
           '<resources>']
    for row in S:
        text = texts[row[0]] if texts else row[col]
        out.append(f'    <string name="{row[0]}">{esc(text)}</string>')
    for name, en, es in P:
        one, other = plurals[name] if plurals else (en, es)[col - 1]
        out.append(f'    <plurals name="{name}">')
        out.append(f'        <item quantity="one">{esc(one)}</item>')
        if col == 2:  # el español tiene además "many" (p. ej. 1.000.000), igual que "other"
            out.append(f'        <item quantity="many">{esc(other)}</item>')
        out.append(f'        <item quantity="other">{esc(other)}</item>')
        out.append('    </plurals>')
    out.append('</resources>')
    open(path, "w").write("\n".join(out) + "\n")

if __name__ == "__main__":
    import os
    root = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "app", "src", "main", "res")
    names = [r[0] for r in S]
    assert len(names) == len(set(names)), "nombres repetidos"
    write(os.path.join(root, "values", "strings.xml"), 1)
    write(os.path.join(root, "values-es", "strings.xml"), 2)
    import sys
    sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
    from strings_gl import GL, GL_PLURALS
    missing = set(names) - set(GL)
    extra = set(GL) - set(names)
    assert not missing and not extra, f"galego: faltan {sorted(missing)}, sobran {sorted(extra)}"
    assert set(GL_PLURALS) == {p[0] for p in P}, "galego: plurales distintos"
    write(os.path.join(root, "values-gl", "strings.xml"), 3, GL, GL_PLURALS)
    print(len(S), "textos,", len(P), "plurales")
