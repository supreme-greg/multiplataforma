# Demo P4 · Captura con CameraX y notas de voz

Sesión 4 (15/12).

Permiso de cámara en tiempo de ejecución, vista previa y foto guardada en la carpeta propia de la app.

## Qué remarcar

- Permiso «peligroso»: se declara en el manifiesto **y** se pide en tiempo de ejecución.
- CameraX trabaja con casos de uso (`Preview`, `ImageCapture`, `VideoCapture`, `ImageAnalysis`) ligados al ciclo de vida.
- `getExternalFilesDir()` no necesita permiso de almacenamiento; se borra al desinstalar la app.
- En el emulador la cámara trasera es una escena virtual: sirve para probar.
- Ver la foto: View › Tool Windows › Device Explorer › `/sdcard/Android/data/es.prometeo.pmdm.ud3.p4/files/Pictures`.

## Notas de voz (audio)

- `RECORD_AUDIO` declarado en el manifiesto y pedido en tiempo de ejecución **al pulsar Grabar**. Si el usuario ya lo denegó antes se muestra un diálogo explicando para qué se usa y se vuelve a pedir; si se deniega, la app **no se cierra** (se avisa y la cámara sigue funcionando). Si queda bloqueado («no volver a preguntar») se ofrece abrir los Ajustes de la app.
- Grabación con `MediaRecorder` (`OutputFormat.MPEG_4` + `AudioEncoder.AAC`) en `nota_AAAAMMDD_HHMMSS.m4a`. Tras parar se muestra el nombre y el tamaño en KB, y el botón **Escuchar última nota** la reproduce con `MediaPlayer`.
- Reto:
  - Cronómetro `mm:ss` mientras se graba.
  - Medidor de nivel (`getMaxAmplitude()`) refrescado cada 100 ms con un `Handler`.
  - Las grabaciones de menos de 1 s se descartan (el archivo se borra y se avisa).
  - Al pasar a segundo plano (`onStop`) la grabación se detiene y se guarda (si dura ≥ 1 s) y se libera el `MediaRecorder`/`MediaPlayer`.

### Ruta del archivo en el Device Explorer

View › Tool Windows › Device Explorer › `/sdcard/Android/data/es.prometeo.pmdm.ud3.p4/files/Music`

Ahí aparecen las notas, p. ej. `nota_20261218_110700.m4a` (se guardan con `getExternalFilesDir(Environment.DIRECTORY_MUSIC)`, sin permiso de almacenamiento). Las fotos siguen en `.../files/Pictures`.

## Niveles completados

| Nivel | Estado | Qué se ha hecho |
|---|---|---|
| Nivel 1 · Permiso | ✅ Completado | `RECORD_AUDIO` en el manifiesto; permiso pedido al pulsar **Grabar**; diálogo explicativo si se denegó antes; si se deniega, la app no se cierra. |
| Nivel 2 · Grabar y escuchar | ✅ Completado | Archivo `nota_AAAAMMDD_HHMMSS.m4a` (MPEG_4 + AAC); se muestra nombre y tamaño en KB; botón para escuchar la última nota. |
| Reto | ✅ Completado | Cronómetro, medidor de nivel cada 100 ms, descarte de grabaciones de menos de 1 s y parada al pasar a segundo plano. |

### Nivel 1 · Permiso de micrófono

1. `AndroidManifest.xml` declara `RECORD_AUDIO` (y el micrófono como `uses-feature` no obligatorio).
2. El permiso **no** se pide al abrir la app, sino al pulsar **Grabar**.
3. Flujo al pulsar Grabar:
  - Ya concedido → empieza a grabar.
  - Denegado antes (`shouldShowRequestPermissionRationale`) → diálogo que explica para qué se necesita y, al continuar, se vuelve a pedir.
  - Primera vez → se pide directamente.
4. Si se deniega, la app **no se cierra**: se muestra un aviso y la cámara y las fotos siguen funcionando. Si queda bloqueado («no volver a preguntar»), el diálogo ofrece abrir los Ajustes de la app.

### Nivel 2 · Grabar y escuchar

- `MediaRecorder` con `AudioSource.MIC`, `OutputFormat.MPEG_4` y `AudioEncoder.AAC`.
- Nombre: `nota_AAAAMMDD_HHMMSS.m4a`, en `getExternalFilesDir(Environment.DIRECTORY_MUSIC)`.
- Al parar se muestra «Nota: nombre (X KB)».
- **Escuchar última nota** usa `MediaPlayer`; mientras suena, el botón pasa a «Detener reproducción» y Grabar se desactiva.

### Reto

- **Cronómetro**: tiempo `mm:ss` visible durante la grabación.
- **Medidor de nivel**: `getMaxAmplitude()` leído cada 100 ms con un `Handler` y mostrado en una barra de progreso.
- **Grabaciones cortas**: si duran menos de 1 s se borra el archivo y se avisa («descartada»).
- **Segundo plano**: en `onStop()` se detiene la grabación (se guarda si dura ≥ 1 s), se libera el `MediaRecorder` y se detiene el `MediaPlayer`.

## Fuentes oficiales

- [Android Developers · CameraX (visión general)](https://developer.android.com/media/camera/camerax)
- [Android Developers · Codelab: primeros pasos con CameraX](https://developer.android.com/codelabs/camerax-getting-started)
- [Android Developers · CameraX: captura de imágenes](https://developer.android.com/media/camera/camerax/take-photo)
- [Android Developers · Solicitar permisos en tiempo de ejecución](https://developer.android.com/training/permissions/requesting)
- [Android Developers · MediaRecorder (visión general)](https://developer.android.com/media/platform/mediarecorder)
- [Android Developers · Almacenamiento específico de la app](https://developer.android.com/training/data-storage/app-specific)