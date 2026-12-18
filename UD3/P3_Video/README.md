# Demo P3 · Vídeo con Media3 ExoPlayer

Sesión 3 (11/12).

Lista con un vídeo local (`res/raw`) y otro en red. `Player.Listener` muestra los estados y los errores. El reproductor se crea en `onStart()` y se libera en `onStop()`.

## Qué remarcar

- `PlayerView` ya trae controles, indicador de carga y capa de subtítulos.
- Estados: IDLE › BUFFERING › READY › ENDED. Tras un error vuelve a IDLE y hay que llamar otra vez a `prepare()`.
- Prueba en clase: activar el modo avión y pasar al vídeo en red › `ERROR_CODE_IO_NETWORK_CONNECTION_FAILED`.
- Se guarda índice y posición al parar y se recuperan al volver.
- El vídeo local se generó para este material (MP4: H.264 + AAC). El de red es el de prueba de la app de demostración de Media3.

## Niveles completados

### Nivel 1 · PlayerView con `video_prueba.mp4` — completado

- `activity_main.xml` incluye un `androidx.media3.ui.PlayerView` (con controles, indicador de carga e interfaz de subtítulos).
- En `onStart()` se crea el `ExoPlayer`, se enlaza con `binding.playerView.setPlayer(player)` y se llama a `prepare()` con `setPlayWhenReady(true)`.
- El primer elemento de la lista es `android.resource://<paquete>/<R.raw.video_prueba>`, así que el vídeo se reproduce solo al abrir la app.
- En `onStop()` se libera el reproductor (`release()`) para no retener decodificadores.

### Nivel 2 · Lista, Anterior/Siguiente y estado en español — completado

- **Lista:** un `RecyclerView` (`VideoAdapter`) con dos vídeos, el local (`res/raw`) y el de red (HTTPS). Al pulsar uno se hace `seekTo(posición, 0)`, y el vídeo en reproducción aparece resaltado.
- **Anterior / Siguiente:** `seekToPreviousMediaItem()` y `seekToNextMediaItem()`. Los botones se desactivan cuando no hay vídeo anterior o siguiente (`hasPreviousMediaItem()` / `hasNextMediaItem()`).
- **Estado en español**, a partir de `onPlaybackStateChanged`:

| Estado de Media3 | Texto en pantalla |
|---|---|
| `STATE_IDLE` | Inactivo |
| `STATE_BUFFERING` | Cargando… |
| `STATE_READY` | Listo |
| `STATE_ENDED` | Terminado |

- El título del vídeo actual se actualiza en `onMediaItemTransition`.

### Reto — completado

- **Subtítulos VTT:** `res/raw/subtitulos_es.vtt` se añade al vídeo local con `MediaItem.SubtitleConfiguration` (`MimeTypes.TEXT_VTT`, idioma `es`, marcado como predeterminado). El `PlayerView` los dibuja y muestra el botón CC (`show_subtitle_button`).
- **Error comprensible + Reintentar:** `onPlayerError` traduce el código de Media3 a un mensaje en español (sin conexión, servidor no accesible, formato no admitido o error genérico) y muestra un panel con el botón **Reintentar**. Ese botón oculta el panel y llama de nuevo a `prepare()` y `play()`, porque tras un error el reproductor queda en `IDLE`.
- **Posición conservada al girar:** índice del vídeo, posición y play/pausa se guardan en `onSaveInstanceState` (y en `onStop`) y se restauran en `onCreate`. Además hay un `layout-land` para la orientación horizontal.

## Funcionalidades añadidas

| Nivel | Qué hace | Dónde |
|---|---|---|
| 1 | `PlayerView` que reproduce `video_prueba.mp4` (`res/raw`) automáticamente al abrir la app | `MainActivity.iniciarReproductor()` |
| 2 | Lista (`RecyclerView`) con vídeo local y vídeo en red; botones **Anterior** / **Siguiente**; estado en español: «Cargando…», «Listo», «Terminado» | `VideoAdapter`, `MainActivity` |
| Reto | Subtítulos WebVTT (`res/raw/subtitulos_es.vtt`) en el vídeo local, con botón CC en el reproductor | `SubtitleConfiguration` |
| Reto | Mensaje de error comprensible (sin red, servidor, formato…) y botón **Reintentar** (`prepare()` + `play()`) | `mensajeDeError()`, `reintentar()` |
| Reto | Posición, vídeo y estado play/pausa se conservan al girar (`onSaveInstanceState`); layout propio en horizontal (`layout-land`) | `guardarEstado()` |

## Secuencia de estados en Logcat

Filtro: etiqueta `P3` (`adb logcat -s P3`). Cada cambio de estado de `Player.Listener.onPlaybackStateChanged` se registra como `Estado › <ESTADO> (<texto en español>)`.

**Arranque normal (vídeo local, hasta el final):**

```
D/P3: Estado › BUFFERING (Cargando…)
D/P3: Estado › READY (Listo)
D/P3: ¿Reproduciendo? true
D/P3: ¿Reproduciendo? false
D/P3: Estado › ENDED (Terminado)
```

Resumen: `IDLE › BUFFERING › READY › ENDED`. El `IDLE` inicial no se imprime porque el listener se añade antes de `prepare()` y el reproductor ya nace en ese estado; solo aparece tras un error o un `stop()`.

**Pulsar Siguiente (vídeo en red):** `BUFFERING (Cargando…) › READY (Listo)` y, al acabar, `ENDED (Terminado)`.

**Modo avión en el vídeo en red + Reintentar:**

```
D/P3: Estado › BUFFERING (Cargando…)
E/P3: Error de reproducción: ERROR_CODE_IO_NETWORK_CONNECTION_FAILED
D/P3: Estado › IDLE (Inactivo)
        … se desactiva el modo avión y se pulsa «Reintentar» …
D/P3: Estado › BUFFERING (Cargando…)
D/P3: Estado › READY (Listo)
```

**Girar la pantalla:** la actividad se recrea, el reproductor se libera y se vuelve a crear con la posición guardada: `BUFFERING (Cargando…) › READY (Listo)` y continúa donde estaba.

> Nota: esta secuencia es la esperada según el ciclo de vida de Media3; conviene comprobarla en el emulador y pegar aquí vuestra captura real de Logcat.

## Fuentes oficiales

- [Android Developers · Media3 ExoPlayer: primeros pasos](https://developer.android.com/media/media3/exoplayer/hello-world)
- [Android Developers · Media3 ExoPlayer: eventos del reproductor](https://developer.android.com/media/media3/exoplayer/listening-to-player-events)
- [Android Developers · Media3 ExoPlayer: listas de reproducción](https://developer.android.com/media/media3/exoplayer/playlists)
- [Android Developers · Media3 ExoPlayer: formatos admitidos](https://developer.android.com/media/media3/exoplayer/supported-formats)
- [Android Developers · Versiones de Media3](https://developer.android.com/jetpack/androidx/releases/media3)