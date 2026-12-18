# Demo P2 · El reproductor como máquina de estados

Sesión 2 (04/12).

MediaPlayer con `prepareAsync()`, escuchadores de preparado, fin y error, barra de progreso sincronizada y un disco que gira solo mientras suena (ObjectAnimator).

## Qué remarcar

- Cada cambio de estado aparece en pantalla y en Logcat (`tag:P2`): INACTIVO › PREPARANDO › PREPARADO › REPRODUCIENDO…
- Llamar a un método en un estado no válido lanza `IllegalStateException`: por eso se comprueba el estado antes.
- «Cargar pista rota» abre un archivo dañado a propósito: salta `onError` y la app no se cierra.
- La barra de progreso avanza cada 200 ms y permite saltar (`seekTo`); el tiempo se muestra como `0:12 / 0:20`.
- Lista circular de tres pistas (`pista1`, `pista_rota`, `pista3`) con **Anterior / Siguiente**, texto «2/3 · Título» y paso automático en `onCompletion`.
- `pista_rota.mp3` dispara `onError`: se avisa con un Toast, se salta a la siguiente y la app no se cierra (con un contador para no hacer bucle si fallasen todas).
- Al girar la pantalla se guarda en `onSaveInstanceState` la pista, la posición y si sonaba, y se restauran tras `onPrepared`.
- La animación se pausa y reanuda con el audio: `pause()` / `resume()` del Animator.

## Niveles completados

### Nivel 1 · Barra de progreso con salto y tiempo
- La `SeekBar` avanza cada 200 ms con un `Handler` que lee `getCurrentPosition()` mientras el estado es `REPRODUCIENDO`.
- Al arrastrarla se llama a `seekTo()`, solo si `fromUser` es `true` y el estado lo permite (`PREPARADO`, `REPRODUCIENDO`, `PAUSADO` o `COMPLETADO`). Mientras se arrastra, el actualizador no mueve la barra.
- El tiempo se muestra como `0:12 / 0:20` y se actualiza también al saltar.

### Nivel 2 · Lista circular de tres pistas
- Pistas: `pista1`, `pista_rota` y `pista3`, con botones **Anterior** y **Siguiente** (índice circular con `Math.floorMod`).
- El texto «2/3 · Título» indica la pista actual.
- Paso automático: en `onCompletion` se carga y se reproduce la siguiente pista. Si estaba sonando, Anterior/Siguiente siguen sonando.

### Reto
- **Pista rota avisada y saltada:** `pista_rota.mp3` provoca `onError`. Se muestra un Toast con el nombre de la pista y se salta a la siguiente sin cerrar la app. Un contador de errores seguidos evita el bucle si fallasen todas.
- **Disco girando solo mientras suena:** el `ObjectAnimator` se inicia o reanuda en `reproducir()` y se pausa al pausar, terminar o fallar.
- **Pista mantenida al girar:** `onSaveInstanceState` guarda pista, posición y si sonaba. Tras `onPrepared` se restauran y se reanuda la reproducción si procede.

## ¿Qué pasa si `onError` devuelve `false`?

`onError` devuelve `true` cuando el error queda **gestionado**. Si devuelve `false` (o no hay listener), el reproductor **llama además a `onCompletion`**, como si la pista hubiera terminado. La app no se cierra, pero el reproductor ya está en el estado *Error* y solo sirve `reset()` / `release()`.

En esta app sería un fallo: `onCompletion` pasaría a `COMPLETADO` y, con el paso automático, saltaría a la siguiente pista **dos veces** (una por el error y otra por «fin»). Por eso `onError` devuelve `true` y, por seguridad, `onCompletion` ignora el aviso si el estado ya es `ERROR`.

## Fuentes oficiales

- [Android Developers · MediaPlayer (referencia y diagrama de estados)](https://developer.android.com/reference/android/media/MediaPlayer)
- [Android Developers · MediaPlayer overview](https://developer.android.com/media/platform/mediaplayer)
- [Android Developers · Animación de propiedades](https://developer.android.com/develop/ui/views/animations/prop-animation)