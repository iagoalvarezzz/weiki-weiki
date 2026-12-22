# weiki-weiki (fase 1)

El despertador que te saca de la cama: solo se apaga leyendo una etiqueta física que pegas lejos (hoy un QR; más adelante, también NFC).

Por dentro la app sigue identificándose como `com.getulio.waketag` (su nombre anterior): cambiar ese identificador obligaría a desinstalarla y perder alarmas y QR.

Incluye "Silenciar 30 s" con un máximo de 3 usos por alarma.

Estado: compila con Gradle 8.7 / AGP 8.5.2 / JDK 17 sin errores (Android Lint: 0 errores) y las pruebas unitarias (`app/src/test`) pasan. **Aún no se ha probado en un móvil.** Si algo falla, pásame el log (`adb logcat -s WakeTag`).

## Instalar en el móvil

Cada push a `main` compila el APK y lo publica como Release:

1. En el navegador del móvil, con la sesión de GitHub iniciada (el repo es privado), abre `https://github.com/iagoalvarezzz/qralarm/releases/latest` (o la sección **Releases** del repo).
2. Descarga `weiki-weiki.apk` y ábrelo. La primera vez Android pedirá permitir "instalar apps desconocidas" para el navegador.
3. Para actualizar, repite lo mismo: se instala encima y conserva la configuración. Todas las versiones van firmadas con la misma clave (`app/signing/waketag.keystore`) y el número de versión sube en cada build.

Si renombras el repo, la URL cambia con él (GitHub redirige la antigua).

## Qué hace

- Varias alarmas, como en el reloj del móvil: cada una con su hora, sus días y un interruptor para activarla o desactivarla. Sin días marcados suena una sola vez y se desactiva sola. Pulsa una alarma para cambiarla o eliminarla. Usa `setAlarmClock`, exenta de Doze.
- Al sonar: servicio en primer plano + pantalla sobre el bloqueo con la cámara. Solo se apaga leyendo el QR guardado.
- Notificación fija mientras haya una alarma activada: «Hay una alarma para mañana a las 07:00» / «Quedan 8 horas y 15 minutos para que suene». El texto se pone al día cada minuto mientras la pantalla está encendida (con el móvil dormido no gasta nada). En Android 14+ se puede deslizar, pero vuelve a aparecer.
- Volumen de alarma forzado al máximo cada 2 s. Los botones de volumen no la bajan.
- Tono por alarma: cinco integrados (Marimba, Campanitas, Kalimba, Piano eléctrico, Digital; composiciones propias sintetizadas con `tools/make_tones.py`), el tono de alarma del sistema u otro tono del móvil. Se escuchan al elegirlos. Los integrados suenan siempre, incluso con el móvil recién encendido y sin desbloquear; si el tono elegido no se puede leer, suena el del sistema o la Marimba.
- Diario de sueño (botón "Diario de sueño" en la pantalla principal). Se apunta solo cada vez que apagas una alarma real con el QR:
  - Acostarse = la última vez que activaste o guardaste una alarma, si fue en las 16 h anteriores y después de la última noche apuntada. Si esa noche no tocaste ninguna alarma (una que se repite y se quedó activada), la hora de acostarse queda en blanco y esa noche no cuenta para las medias.
  - Despertar = cuando la apagaste con el QR. Una segunda alarma apagada menos de 4 h después de la primera, sin haber puesto ninguna nueva entretanto (una de respaldo), se toma como la misma mañana y no se apunta.
  - Siestas: una alarma puesta después de haberte levantado ese día y antes de las 21:00, o cualquier alarma que apagues entre las 21:00 y las 23:59, se apunta como siesta en ese mismo día, no como noche. Si ese día no hay ningún despertar apuntado (te levantaste sin alarma), solo cuenta como siesta si la pusiste desde las 12:00, porque antes no se distingue de acostarse de madrugada. Las siestas no cuentan para la hora media de acostarse ni de levantarse; tienen su propia media.
  - Cabezadas (quedarte dormido sin querer): se apuntan a mano con "+ Apuntar cabezada": día y hora en que empezó, qué estabas haciendo (sugiere las que ya usaste) y cuánto duró, más o menos (de 1 min a 2 h). Salen en la tarjeta de ese día y en el resumen semanal (cuántas, duración media y la actividad más repetida). Se guardan en `dozes.csv` (`DozeLog`, reglas en `DozePlan`).
  - Muestra la media de sueño de los últimos 7 días, la hora media de acostarse y de levantarse, y una tarjeta por día con la noche y sus siestas (mantén pulsada cualquiera para borrarla). Se guarda en `sleep_log.csv`, en el almacenamiento accesible antes de desbloquear (`SleepLog`, reglas en `SleepPlan`).
- Subida progresiva: el tono empieza bajo (-40 dB) y sube hasta el máximo en el tiempo que elijas en Ajustes, de 0 a 60 s (30 s por defecto; 0 = a tope desde el principio). Se cuenta desde que empezó a sonar, así que silenciar o reiniciar el móvil no la devuelve a bajo (`VolumeRamp`). La vibración empieza desde el primer segundo.
- Atrás no hace nada. Inicio no se puede bloquear (hasta la fase 2), pero la alarma sigue sonando aunque salgas de la pantalla.
- "Silenciar 30 s": pausa el sonido 30 s y vuelve a sonar sola. Máximo 3 por alarma (`Prefs.MAX_MUTES`, `Prefs.MUTE_MS`).
- Apagar el móvil no sirve para librarse:
  - Si se apaga con la alarma sonando, vuelve a sonar unos segundos después de encenderlo, ya en la pantalla de bloqueo y antes de meter el PIN (Direct Boot).
  - Si se apaga antes de la hora y se enciende después, la alarma que tocaba suena nada más arrancar (si no han pasado más de 6 horas: `BootPlan.MISSED_WINDOW_MS`).
- Si el servicio muere o quitas la app de recientes con la alarma sonando, se pide un relanzamiento a los 1,5 s.
- Salvaguarda: si no hay QR guardado, la alarma no puede activarse. Si aun así sonara sin QR, aparece un botón para apagarla.

## Compilar

**GitHub Actions:** `.github/workflows/build.yml` pasa las pruebas, compila y, desde `main`, publica la Release. El APK también queda como artefacto `weiki-weiki-apk` en la ejecución.

**Android Studio:** abre la carpeta, espera al sync de Gradle y pulsa Run con el móvil conectado (depuración USB).

**Terminal:** `./gradlew testDebugUnitTest assembleDebug` (en Windows, `gradlew.bat`). El APK queda en `app/build/outputs/apk/debug/`.

Requisitos: JDK 17. Versiones: AGP 8.5.2, Kotlin 1.9.24, Gradle 8.7, compileSdk 34, minSdk 27. Única dependencia: `zxing-android-embedded:4.3.0`.

## Primer uso

1. Abre la app y entra en **Ajustes** (arriba a la derecha). Revisa el texto del QR (hay uno aleatorio por defecto) y pulsa **Guardar y mostrar QR**.
2. Imprime ese QR (o haz una captura y la imprimes). Pégalo en el baño, en papel, no en otra pantalla.
3. Pulsa **Conceder permisos** hasta que el panel de estado muestre OK en cámara, alarmas exactas, notificaciones y pantalla completa. La app no deja activar ninguna alarma sin QR y sin permiso de cámara. Si falta algo imprescindible, la pantalla principal muestra un aviso que lleva a Ajustes.
4. Pulsa **Batería sin restricciones** y concede la exención.
5. En **Ajustes del sistema** (MIUI/HyperOS): activa *Inicio automático*, *Mostrar en pantalla de bloqueo* y *Ventanas emergentes en segundo plano*. Sin esto, la pantalla del QR puede no aparecer sobre el bloqueo (el sonido sí suena siempre).
6. Bloquea la app en Recientes (mantén pulsada su tarjeta y elige el candado).
7. Pulsa **+ Añadir alarma**, elige la hora (y los días si quieres que se repita) y pulsa **Guardar**. Queda activada; el interruptor de cada alarma la activa o desactiva.
8. En Ajustes, pulsa **Probar alarma en 10 s**, bloquea la pantalla y comprueba: suena, aparece la cámara, el QR incorrecto no apaga, el correcto sí, el silencio de 30 s funciona.

La sección Permisos de Ajustes indica qué falta (✓ / ✗).

## Límites conocidos (fase 1)

- **Forzar cierre** (Ajustes, Apps, Forzar detención) detiene el servicio y cancela las alarmas futuras. La alarma queda "pendiente": al abrir la app vuelve a sonar. Se evita del todo en la fase 2 (modo kiosco).
- **Apagado del móvil**: no se puede impedir en la fase 1 (hace falta el modo kiosco). Mientras está apagado y arrancando (unos 30-60 s) no suena; al encender, vuelve a sonar. Si el móvil sigue apagado, se queda sin batería o entra en modo recovery, ninguna app puede hacer nada.
- **Primer arranque tras actualizar desde una versión anterior a la de Direct Boot**: la primera vez que se reinicia sin haber abierto la app desde la actualización, espera al desbloqueo (los datos aún están en el almacenamiento cifrado). Abrir la app una vez lo resuelve.
- **MIUI/HyperOS**: sin *Inicio automático* activado, el sistema puede no avisar a la app de que el móvil se ha encendido.
- **Si pierdes el QR**: la alarma no se apaga. Guarda una copia del QR (mismo texto, vuelve a generarlo) en otro sitio. Salida de emergencia desde el PC con la depuración USB activa (borra los datos de la app y cancela sus alarmas; tendrás que volver a configurarla):

      adb shell pm clear com.getulio.waketag

- Si Android o MIUI deniegan arrancar el servicio en segundo plano, el sonido no arranca. El log está en `adb logcat -s WakeTag`.
- Sin permiso de alarmas exactas, la app programa una alarma inexacta, que puede retrasarse y que Android 12+ puede no dejar sonar en segundo plano. Mantén ese permiso en OK.
- Si el tono de alarma del sistema no se puede leer, suena un pitido incluido en la app (`res/raw/fallback_alarm.wav`).

## Créditos

Tipografías con licencia SIL Open Font License 1.1: Unbounded (titulares, horas y botones; The Unbounded Project Authors, `licenses/Unbounded-OFL.txt`) e Inter (texto corrido; Rasmus Andersson y colaboradores, `licenses/Inter-OFL.txt`).

## Siguiente

- NFC como alternativa al QR (lectura por UID de la etiqueta, mismo flujo de apagado).
- Fase 2: device owner + lock task para quitar el menú de apagado y bloquear Ajustes.
