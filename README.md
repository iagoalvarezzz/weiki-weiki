<p align="center"><img src="docs/icon.png" width="112" alt="weiki-weiki icon"></p>

<h1 align="center">weiki-weiki</h1>

<p align="center">An Android alarm clock that only turns off when you scan a QR code you print yourself and stick far from your bed.</p>

<p align="center"><b>English</b> · <a href="README.es.md">Español</a></p>

<table>
  <tr>
    <td><img src="docs/screenshots/en/main.png" width="200" alt="Main screen with the next alarm and the list of alarms"></td>
    <td><img src="docs/screenshots/en/ring.png" width="200" alt="Ringing screen with the camera viewfinder"></td>
    <td><img src="docs/screenshots/en/sleep.png" width="200" alt="Sleep diary with weekly averages, nights, naps and dozes"></td>
    <td><img src="docs/screenshots/en/settings.png" width="200" alt="Settings: QR, volume ramp and permissions"></td>
  </tr>
</table>

<sub>Screenshots rendered from the app's layouts with sample data. On the phone, the black area of the ringing screen shows the camera.</sub>

## What it does

- **You have to get up to turn it off.** It rings until you scan your QR. Switching off the screen or leaving the app doesn't stop it, turning the volume down only lasts a couple of seconds, and if you switch the phone off it rings again when you switch it back on.
- **Several alarms**, like the phone's clock app: time, days of the week and an on/off switch. With no days selected, it rings once and turns itself off.
- **Five built-in sounds** (Marimba, Chimes, Kalimba, Electric piano and Digital), meant to be pleasant without letting you drift back to sleep. You can also pick any sound on the phone, or **Random** to pick one of several each time it rings.
- **The volume rises gradually** to full, over a time you choose from 0 to 60 seconds.
- **Mutes you choose:** how many times you can mute it (none to 10) and how long each mute lasts (10 seconds to 10 minutes). Vibration can be turned off.
- **Protected settings:** if you turn it on, you can only change how the alarm rings during the hours you choose (12:00 to 22:00, for example). Half asleep, you can't make it easier.
- **Ongoing notification** with the next alarm: "Alarm set for tomorrow at 07:00 · 8 hours and 15 minutes until it rings".
- **Backup** to a file: if you reinstall the app or change phones, you get everything back.
- **In English, Spanish or Galician.** By default it follows the phone's language; you can change it in Settings.
- **Automatic sleep diary.** It records when you set the alarm, taken as your bedtime, and when you turned it off. It tells naps apart from nights and lets you log involuntary dozes by hand. It shows averages for the last week.

## Install

You need Android 8.1 or later.

1. On the phone, open the [latest release](https://github.com/iagoalvarezzz/weiki-weiki/releases/latest) and download `weiki-weiki.apk`.
2. Open it. The first time, Android will ask you to allow the browser to install apps.
3. To update, do the same again: the new version installs over the old one and keeps your alarms, QR and diary.

The app is not on Google Play.

## Getting started

1. Create your QR: go to **Settings**, check the text (it comes with a random one) and tap **Save and show QR**.
2. Print it and stick it far from your bed: in the bathroom, the kitchen... Paper works better than another screen. Keep a second copy somewhere else (see [If you lose the QR](#if-you-lose-the-qr)).
3. Grant the permissions: tap **Grant permissions** until the list shows ✓ for camera, exact alarms, notifications and full screen. Without a QR and the camera, the app won't let you turn alarms on.
4. Remove battery restrictions with **Unrestricted battery**. On Xiaomi (MIUI/HyperOS) there's one more step: in **System settings**, turn on *Autostart*, *Show on lock screen* and *Display pop-up windows while running in the background*. On other brands that close apps in the background (Samsung, Huawei, OnePlus...), look for the equivalent setting.
5. Test it: in Settings, tap **Test alarm in 10 s**, lock the phone and check that it rings, that the camera opens and that only your QR turns it off.

## Everyday use

**Setting an alarm.** Tap **+ Add alarm**, choose the time, days and sound, and tap **Save**. Tap an alarm to change or delete it; the switch turns it on or off.

**When it rings.** The camera screen opens, even with the phone locked. Point it at your QR and the alarm stops. If it's dark, **Light** turns on the flash. **Mute** silences it for a while and it starts again by itself, as many times as you set in **Settings → When it rings** (3 times of 30 seconds unless you change it).

**Sleep diary.** It's behind the **Sleep diary** button on the main screen and fills itself in:

- **Bedtime:** the last time you turned on or saved an alarm. Use it that way: set the alarm right when you go to bed.
- **Wake-up:** when you turned it off with the QR.
- **Nap:** an alarm you set after getting up and before 21:00, or one that rings between 21:00 and 23:59. It appears on the same day as the night and doesn't affect your average bedtime and wake-up time.
- **Back to bed:** if you turn off the alarm and set another one within 30 minutes, ringing less than 4 hours later, it isn't a nap: the same night (or nap) goes on. Your wake-up time becomes the last one, and the time you were awake in between doesn't count as sleep.
- **Dozes:** if you fall asleep without meaning to, log it with **+ Log a doze**: when it started, what you were doing and roughly how long it lasted.
- Long-press a night, nap or doze to delete it.

If you set two alarms in a row in the morning (a backup one), only the first one you turn off counts.

**Backup.** In **Settings → Backup**, **Export data** saves a `weiki-weiki-YYYY-MM-DD.json` file wherever you choose (Downloads, Drive...) with your alarms and their sounds, the QR text, how the alarm rings, the protection, the diary and the dozes. **Import data** reads it, shows you what's inside and, if you confirm, replaces everything in the app and reschedules the alarms. Keep the file off the phone: if you lose it along with the phone, it's no use. If you picked a sound from the phone's files and the new phone doesn't have it, a built-in sound plays until you choose another.

**Protect settings.** In **Settings → Protect settings**, turn on *Only allow changes at certain hours* and choose them (at least 2 hours, and they can cross midnight). Outside them you can still set, change and turn off alarms, but you can't change the mutes, the volume ramp, vibration, alarm sounds or the QR, import a backup or turn the protection off. Turning it on is always allowed. It relies on the phone's clock: changing the time by hand, or clearing the app's data, gets round it.

**Language.** In **Settings → Language** you choose *Automatic* (the phone's language; if it isn't Spanish or Galician, the app is in English), *Español*, *Galego* or *English*.

## Privacy

- **The app has no Internet permission.** It can't send anything anywhere: no analytics, no ads. You can check it in [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml): it doesn't request `android.permission.INTERNET`, and the only library it uses doesn't add it either.
- **It's also excluded from Android's backup** (`allowBackup="false"`), so your data doesn't end up in Google's cloud.
- Everything is stored only on the phone: your alarms, the QR text, the diary and the dozes. Uninstalling the app deletes it all, except the backups you exported.
- A backup only leaves the phone if you save it somewhere else, such as Drive. It contains the QR text, so anyone who has it can generate the QR that turns off your alarm.
- The camera is only used on the ringing screen, to read the QR. No images are saved.

## Known limitations

- **The Home button can't be blocked.** You can leave the ringing screen, but the sound continues until you scan the QR.
- **Force stop** from Android's settings stops the alarm and cancels the next ones. When you open the app, the pending alarm rings again.
- **Switching the phone off** can't be prevented. It doesn't ring while booting; once it's on, it does, even before you enter the PIN. If an alarm was due while the phone was off, it rings when you switch it on, as long as no more than 6 hours have passed.
- **Some brands** (Xiaomi above all) block alarms or the screen over the lock screen unless you grant the permissions in step 4 of [Getting started](#getting-started).
- **A phone sound** (not a built-in one) may be unavailable right after switching the phone on, before unlocking it. A built-in sound plays instead.
- **The diary** records when you set the alarm, not when you fall asleep. If you stay on your phone in bed for a while, that time counts as sleep.

### If you lose the QR

There's no way to turn off the alarm from the app without the QR: that's the point. To avoid trouble:

- Keep a printed copy somewhere else, or a photo on another device. The QR text is also in your backups.
- If you have none left, you can generate the same QR again in Settings by typing the same text. Do it before the alarm rings.
- Last resort, with the phone connected to a computer and USB debugging on. It deletes all the app's data:

  ```bash
  adb shell pm clear com.getulio.waketag
  ```

## How it works

| Part | What it does |
|---|---|
| `AlarmScheduler` | Schedules the next alarm with `AlarmManager.setAlarmClock`, which Android doesn't delay in idle mode (Doze). |
| `AlarmReceiver`, `AlarmService` | When the time comes, a foreground service plays the sound, raises the volume (`VolumeRamp`) and vibrates. |
| `RingActivity` | Screen over the lock screen with the QR reader (ZXing). Only the saved text turns off the alarm. |
| `BootReceiver`, `BootPlan` | After a restart, reschedules the alarms and rings the one that was missed or was ringing. Works before unlocking (Direct Boot). |
| `Prefs`, `SleepLog`, `DozeLog` | Data in device-protected storage, readable before unlocking. |
| `Backup`, `BackupFormat` | Exports and imports everything as JSON. Import validates the whole file before touching anything. |
| `SleepPlan`, `DozePlan`, `AlarmPlan`, `AlarmText`, `BackupFormat` | Rules, texts and backup format, covered by unit tests. |
| `Lang`, `Locales` | The chosen language. Fixed texts live in `res/values` (English), `res/values-es` (Spanish) and `res/values-gl` (Galician). |

The app ID is `com.getulio.waketag`, from when it was called WakeTag. Changing it would force users to uninstall and lose their data.

## Build

Requirements: JDK 17 and Android SDK 34. Versions: AGP 8.5.2, Kotlin 1.9.24, Gradle 8.7, minSdk 27. The only dependency is [`zxing-android-embedded`](https://github.com/journeyapps/zxing-android-embedded).

```bash
./gradlew testDebugUnitTest assembleDebug
```

The APK ends up in `app/build/outputs/apk/debug/`. You can also open the folder in Android Studio and press Run.

An APK built on your computer is signed with your debug key, not the project's: Android won't install it over the version downloaded from Releases. Uninstall that one first (you'll lose its data) or stick to one source.

GitHub Actions (`.github/workflows/build.yml`) runs the tests and builds on every push and pull request. Pushes to `main` publish a new release, signed with the project key, which is kept in the repository secrets (`WAKETAG_KEYSTORE_B64` and `WAKETAG_KEYSTORE_PASSWORD`) and never in the code.

### Tools

- `tools/make_icon.py` generates the icon as a single vector path. Needs `shapely` and `fonttools`.
- `tools/make_tones.py` synthesizes the five sounds. Needs `numpy` and `ffmpeg` with Vorbis.
- `tools/strings_src.py` is the source of every app text in both languages: edit it and run it to regenerate the `strings.xml` files.

## Contributing

Issues and pull requests are welcome, in English or Spanish. To add or fix an app text, change `tools/strings_src.py` (English and Spanish) and `tools/strings_gl.py` (Galician); the script refuses to run if a Galician text is missing. Before proposing a big change, open an issue to discuss it. The diary and alarm rules have tests in `app/src/test`: add yours if you change them.

## Ideas

- Turning off the alarm with an NFC tag, as well as the QR.
- One-time emergency codes in case you lose the QR.
- Kiosk mode so you can't leave the ringing screen.

## Credits and license

The code, icon and sounds are released under the [MIT license](LICENSE).

Fonts, under the SIL Open Font License 1.1:

- [Unbounded](https://github.com/googlefonts/unbounded), by The Unbounded Project Authors (`licenses/Unbounded-OFL.txt`).
- [Inter](https://github.com/rsms/inter), by Rasmus Andersson (`licenses/Inter-OFL.txt`).

QR reader: [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded), under the Apache 2.0 license.
