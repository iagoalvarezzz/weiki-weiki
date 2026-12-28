<p align="center"><img src="docs/icon.png" width="112" alt="Icono de weiki-weiki"></p>

<h1 align="center">weiki-weiki</h1>

<p align="center">Un despertador para Android que solo se apaga escaneando un código QR que tú mismo imprimes y pegas lejos de la cama.</p>

<p align="center"><a href="README.md">English</a> · <b>Español</b></p>

<table>
  <tr>
    <td><img src="docs/screenshots/es/main.png" width="200" alt="Pantalla principal con la próxima alarma y la lista de alarmas"></td>
    <td><img src="docs/screenshots/es/ring.png" width="200" alt="Pantalla de alarma sonando, con el visor de la cámara"></td>
    <td><img src="docs/screenshots/es/sleep.png" width="200" alt="Diario de sueño con medias semanales, noches, siestas y cabezadas"></td>
    <td><img src="docs/screenshots/es/settings.png" width="200" alt="Ajustes: QR, volumen progresivo y permisos"></td>
  </tr>
</table>

<sub>Capturas generadas a partir de los layouts de la app con datos de ejemplo. En el móvil, la zona negra de la pantalla de alarma muestra la cámara.</sub>

## Qué hace

- **Para apagar la alarma tienes que levantarte.** Suena hasta que escaneas tu QR. Apagar la pantalla o salir de la app no la para, si bajas el volumen vuelve al máximo en un par de segundos y, si apagas el móvil, vuelve a sonar al encenderlo.
- **Varias alarmas**, como en el reloj del móvil: hora, días de la semana e interruptor. Si no marcas ningún día, suena una vez y se desactiva sola.
- **Cinco tonos propios** (Marimba, Campanitas, Kalimba, Piano eléctrico y Digital), pensados para ser agradables sin dejarte volver a dormir. También puedes elegir cualquier tono del móvil, o **Aleatorio** para que cada vez suene uno de varios.
- **El volumen sube poco a poco** hasta el máximo, en el tiempo que elijas de 0 a 60 segundos.
- **Silencios a tu medida:** cuántas veces se puede silenciar (de ninguna a 10) y cuánto dura cada silencio (de 10 segundos a 10 minutos). La vibración se puede quitar.
- **Ajustes protegidos:** si lo activas, solo puedes cambiar cómo suena la alarma en el horario que elijas (de 12:00 a 22:00, por ejemplo). Medio dormido no puedes ablandarla.
- **Notificación fija** con la próxima alarma: «Hay una alarma para mañana a las 07:00 · Quedan 8 horas y 15 minutos para que suene».
- **Copia de seguridad** en un archivo: si reinstalas la app o cambias de móvil, lo recuperas todo.
- **En español, gallego o inglés.** Por defecto sigue el idioma del móvil; se cambia en Ajustes.
- **Diario de sueño automático.** Apunta a qué hora pusiste la alarma, que se toma como la hora de acostarte, y a qué hora la apagaste. Distingue las siestas de las noches y te deja apuntar a mano las cabezadas involuntarias. Muestra medias de la última semana.

## Instalar

Necesitas Android 8.1 o posterior.

1. En el móvil, abre la [última versión](https://github.com/iagoalvarezzz/weiki-weiki/releases/latest) y descarga `weiki-weiki.apk`.
2. Ábrelo. La primera vez, Android te pedirá permiso para que el navegador instale aplicaciones.
3. Para actualizar, repite lo mismo: la versión nueva se instala encima y conserva tus alarmas, tu QR y tu diario.

La app no está en Google Play.

## Primeros pasos

1. Crea tu QR: entra en **Ajustes**, revisa el texto (trae uno aleatorio) y pulsa **Guardar y mostrar QR**.
2. Imprímelo y pégalo lejos de la cama: en el baño, en la cocina... Mejor en papel que en otra pantalla. Guarda una segunda copia en otro sitio (lee [Si pierdes el QR](#si-pierdes-el-qr)).
3. Concede los permisos: pulsa **Conceder permisos** hasta que la lista muestre ✓ en cámara, alarmas exactas, notificaciones y pantalla completa. Sin QR y sin cámara la app no deja activar alarmas.
4. Quita las restricciones de batería con **Batería sin restricciones**. En Xiaomi (MIUI/HyperOS) hace falta otro paso: en **Ajustes del sistema**, activa *Inicio automático*, *Mostrar en pantalla de bloqueo* y *Ventanas emergentes en segundo plano*. En otras marcas que cierran apps en segundo plano (Samsung, Huawei, OnePlus...), busca el ajuste equivalente.
5. Pruébala: en Ajustes, pulsa **Probar alarma en 10 s**, bloquea el móvil y comprueba que suena, que aparece la cámara y que solo tu QR la apaga.

## Uso diario

**Poner una alarma.** Pulsa **+ Añadir alarma**, elige hora, días y tono, y pulsa **Guardar**. Pulsa una alarma para cambiarla o borrarla; el interruptor la activa o desactiva.

**Cuando suena.** Se abre la pantalla de la cámara, también con el móvil bloqueado. Apunta a tu QR y se apaga. Si está oscuro, **Luz** enciende el flash. **Silenciar** la calla un rato y vuelve a sonar sola, tantas veces como hayas puesto en **Ajustes → Al sonar** (3 veces de 30 segundos si no lo cambias).

**Diario de sueño.** Está en el botón **Diario de sueño** de la pantalla principal y se rellena solo:

- **Acostarte:** la última vez que activaste o guardaste una alarma. Úsala así: pon la alarma justo al irte a dormir.
- **Levantarte:** cuando la apagaste con el QR.
- **Siesta:** una alarma que pones después de haberte levantado y antes de las 21:00, o que suena entre las 21:00 y las 23:59. Aparece en el mismo día que la noche y no altera tus medias de acostarte y levantarte.
- **Volver a la cama:** si apagas la alarma y pones otra en menos de 30 minutos, que suene antes de 4 horas, no es una siesta: sigue la misma noche (o la misma siesta). Tu hora de levantarte pasa a ser la del último apagado, y el rato que estuviste despierto entre medias no cuenta como sueño.
- **Cabezadas:** si te quedas dormido sin querer, apúntalo con **+ Apuntar cabezada**: cuándo empezó, qué estabas haciendo y cuánto duró, más o menos.
- Mantén pulsada una noche, siesta o cabezada para borrarla.

Si pones dos alarmas seguidas por la mañana (una de respaldo), solo cuenta la primera que apagues.

**Copia de seguridad.** En **Ajustes → Copia de seguridad**, **Exportar datos** guarda un archivo `weiki-weiki-AAAA-MM-DD.json` donde elijas (Descargas, Drive...) con tus alarmas y sus tonos, el texto del QR, cómo suena la alarma, la protección, el diario y las cabezadas. **Importar datos** lo lee, te enseña qué contiene y, si confirmas, sustituye todo lo que haya en la app y vuelve a programar las alarmas. Guarda el archivo fuera del móvil: si lo pierdes con él, no sirve de nada. Si elegiste un tono de los archivos del móvil y en el nuevo no existe, suena uno integrado hasta que elijas otro.

**Proteger ajustes.** En **Ajustes → Proteger ajustes**, activa *Solo permitir cambios a ciertas horas* y elígelas (al menos 2 horas; pueden cruzar la medianoche). Fuera de ese horario puedes poner, cambiar y quitar alarmas, pero no cambiar los silencios, el volumen progresivo, la vibración, los tonos de las alarmas ni el QR, importar una copia ni quitar la protección. Activarla se puede siempre. Se basa en el reloj del móvil: cambiar la hora a mano, o borrar los datos de la app, se la salta.

**Idioma.** En **Ajustes → Idioma** eliges entre *Automático* (el idioma del móvil; si no es español ni gallego, la app sale en inglés), *Español*, *Galego* o *English*. Si ya usabas la app antes de que existiera esta opción, se queda en español.

## Privacidad

- **La app no tiene permiso de Internet.** No puede enviar nada a ningún sitio: ni analíticas, ni anuncios. Puedes comprobarlo en [`AndroidManifest.xml`](app/src/main/AndroidManifest.xml): no pide `android.permission.INTERNET`, y la única librería que usa tampoco lo añade.
- **Tampoco entra en la copia de seguridad de Android** (`allowBackup="false"`), así que tus datos no acaban en la nube de Google.
- Todo se guarda solo en el móvil: tus alarmas, el texto del QR, el diario y las cabezadas. Al desinstalar la app se borra todo, salvo las copias que hayas exportado.
- La copia de seguridad solo sale del móvil si tú la guardas en otro sitio, como Drive. Contiene el texto del QR, así que con ella cualquiera puede generar el QR que apaga tu alarma.
- La cámara solo se usa en la pantalla de alarma, para leer el QR. No se guardan imágenes.

## Límites conocidos

- **El botón de Inicio no se puede bloquear.** Puedes salir de la pantalla de alarma, pero el sonido sigue hasta que escanees el QR.
- **Forzar la detención** desde los ajustes de Android para la alarma y cancela las siguientes. Al abrir la app, la alarma pendiente vuelve a sonar.
- **Apagar el móvil** no se puede impedir. Mientras arranca no suena; al encenderlo, sí, antes incluso de meter el PIN. Si una alarma tocaba con el móvil apagado, suena al encenderlo, siempre que no hayan pasado más de 6 horas.
- **Algunas marcas** (sobre todo Xiaomi) bloquean las alarmas o la pantalla sobre el bloqueo si no se dan los permisos del paso 4 de [Primeros pasos](#primeros-pasos).
- **Un tono del móvil** (no uno de los integrados) puede no estar disponible justo después de encender el móvil, antes de desbloquearlo. Entonces suena uno integrado.
- **El diario** apunta cuándo pones la alarma, no cuándo te duermes. Si sigues un rato con el móvil en la cama, contará ese rato como sueño.

### Si pierdes el QR

No hay forma de apagar la alarma desde la app sin el QR: es la gracia. Para evitarlo:

- Guarda una copia impresa en otro sitio, o una foto en otro dispositivo. El texto del QR también está en tus copias de seguridad.
- Si te quedas sin ninguna, en Ajustes puedes volver a generar el mismo QR escribiendo el mismo texto. Hazlo antes de que suene.
- Último recurso, con el móvil conectado a un ordenador y la depuración USB activada. Borra todos los datos de la app:

  ```bash
  adb shell pm clear com.getulio.waketag
  ```

## Cómo funciona por dentro

| Pieza | Qué hace |
|---|---|
| `AlarmScheduler` | Programa la próxima alarma con `AlarmManager.setAlarmClock`, que Android no retrasa en reposo (Doze). |
| `AlarmReceiver`, `AlarmService` | Al llegar la hora, un servicio en primer plano reproduce el tono, sube el volumen (`VolumeRamp`) y vibra. |
| `RingActivity` | Pantalla sobre el bloqueo con el lector de QR (ZXing). Solo el texto guardado apaga la alarma. |
| `BootReceiver`, `BootPlan` | Tras reiniciar, reprograma las alarmas y hace sonar la que se perdió o la que estaba sonando. Funciona antes de desbloquear (Direct Boot). |
| `Prefs`, `SleepLog`, `DozeLog` | Datos en el almacenamiento del dispositivo accesible antes de desbloquear. |
| `Backup`, `BackupFormat` | Exporta e importa todo en un JSON. La importación valida el archivo entero antes de tocar nada. |
| `SleepPlan`, `DozePlan`, `AlarmPlan`, `AlarmText`, `BackupFormat` | Reglas, textos y formato de la copia, cubiertos por pruebas unitarias. |
| `Lang`, `Locales` | Idioma elegido. Los textos fijos están en `res/values` (inglés), `res/values-es` (español) y `res/values-gl` (gallego). |

El identificador de la app es `com.getulio.waketag`, de cuando se llamaba WakeTag. Cambiarlo obligaría a desinstalar y perder los datos.

## Compilar

Requisitos: JDK 17 y el SDK de Android 34. Versiones: AGP 8.5.2, Kotlin 1.9.24, Gradle 8.7, minSdk 27. La única dependencia es [`zxing-android-embedded`](https://github.com/journeyapps/zxing-android-embedded).

```bash
./gradlew testDebugUnitTest assembleDebug
```

El APK queda en `app/build/outputs/apk/debug/`. También puedes abrir la carpeta con Android Studio y pulsar Run.

Un APK compilado en tu ordenador se firma con tu clave de depuración, no con la del proyecto: Android no lo instalará encima de la versión descargada de Releases. Desinstala antes la otra (perderás sus datos) o usa un solo origen.

GitHub Actions (`.github/workflows/build.yml`) pasa las pruebas y compila en cada push y pull request. Los push a `main` publican una versión nueva en Releases, firmada con la clave del proyecto, que se guarda en los secretos del repositorio (`WAKETAG_KEYSTORE_B64` y `WAKETAG_KEYSTORE_PASSWORD`) y nunca en el código.

### Herramientas

- `tools/make_icon.py` genera el icono como un único trazado vectorial. Necesita `shapely` y `fonttools`.
- `tools/make_tones.py` sintetiza los cinco tonos. Necesita `numpy` y `ffmpeg` con Vorbis.
- `tools/strings_src.py` es la fuente de todos los textos en los dos idiomas: edítalo y ejecútalo para regenerar los `strings.xml`.

## Contribuir

Los issues y las pull requests son bienvenidos, en español o en inglés. Para añadir o corregir un texto de la app, cambia `tools/strings_src.py` (inglés y español) y `tools/strings_gl.py` (gallego); el script no genera nada si falta algún texto en gallego. Antes de proponer un cambio grande, abre un issue para hablarlo. Las reglas del diario y de las alarmas tienen pruebas en `app/src/test`: añade las tuyas si las tocas.

## Ideas pendientes

- Apagar la alarma con una etiqueta NFC, además del QR.
- Códigos de emergencia de un solo uso por si pierdes el QR.
- Modo kiosco para que no se pueda salir de la pantalla de alarma.

## Créditos y licencia

El código, el icono y los tonos se publican con la [licencia MIT](LICENSE).

Tipografías, con licencia SIL Open Font License 1.1:

- [Unbounded](https://github.com/googlefonts/unbounded), de The Unbounded Project Authors (`licenses/Unbounded-OFL.txt`).
- [Inter](https://github.com/rsms/inter), de Rasmus Andersson (`licenses/Inter-OFL.txt`).

Lector de QR: [ZXing Android Embedded](https://github.com/journeyapps/zxing-android-embedded), con licencia Apache 2.0.
