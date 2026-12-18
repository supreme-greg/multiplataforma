# Demo P1 · Sonidos: SoundPool y MediaPlayer

Sesión 1 (01/12).

Tres efectos cortos con **SoundPool** y una pista de música en bucle con **MediaPlayer**, más control de volumen, velocidad y silencio.

## Funcionalidades

**Nivel 1 · Efectos**
- Tres botones grandes (96 dp de alto, por encima del mínimo de 80 dp): Beep, Boing y Tambor.
- Los tres usan **un único `SoundPool`** y los sonidos se solapan.

**Nivel 2 · Música**
- Botón **Play/Pausa** (uno solo que alterna) con `MediaPlayer` y `setLooping(true)`: la pista se repite sin fin.
- `SeekBar` de volumen 0–100 con el porcentaje en pantalla (`setVolume()` con valor `progreso / 100f`).

**Reto**
- `SeekBar` de **velocidad de los efectos 0,5x–2,0x** (pasos de 0,1x; empieza en 1,0x). Se pasa como último parámetro de `SoundPool.play()` (el rango válido de `rate` es 0,5–2,0). Afecta a los efectos que se pulsen a partir de ese momento.
- Interruptor **Silencio**: los efectos no suenan y el volumen de la música pasa a 0 (la música sigue avanzando). Al desactivarlo vuelve el volumen elegido en la barra.
- Los recursos de audio se **crean en `onStart()` y se liberan en `onStop()`**.

## `setMaxStreams()` explicado

Un *stream* es una reproducción en curso de un sonido. `SoundPool.Builder.setMaxStreams(n)` fija cuántos streams puede tener **sonando a la vez el pool entero** (no cada sonido).

- Cada `play()` ocupa un stream hasta que el sonido termina. Si pulsas Beep dos veces seguidas, son dos streams del mismo sonido.
- Si ya hay `n` sonando y llamas a `play()` otra vez, el pool **para el stream de menor prioridad** (a igual prioridad, el más antiguo) para hacer sitio. El sonido nuevo suena; uno anterior se corta.
- Si `n` es demasiado bajo, los efectos se cortan unos a otros al pulsar rápido. Si es demasiado alto, se consume más memoria y CPU sin necesidad.
- Aquí se usa `setMaxStreams(4)`: con 3 efectos distintos más alguna repetición, se solapan sin recortarse. Pon `1` para comprobar el contraste: cada pulsación corta la anterior.
- `play()` devuelve el `streamID` (o `0` si no pudo reproducir). Ese ID es el que se usa con `pause()`, `stop()` o `setRate()` sobre una reproducción concreta.

## Ciclo de vida: `onStart()` / `onStop()`

| Momento | Qué se hace |
|---|---|
| `onStart()` | Se crea el `SoundPool` y se cargan los 3 efectos (asíncrono); se crea el `MediaPlayer` con `create()` (ya preparado), en bucle, con el volumen actual y en la posición guardada. Arranca en pausa. |
| `onStop()` | Se guarda la posición de la música y se hace `release()` del `MediaPlayer` y del `SoundPool`. |

Así la app no retiene decodificadores ni memoria nativa mientras no es visible, y la música no sigue sonando en segundo plano. Los botones de efectos están desactivados hasta que terminan de cargar los tres sonidos.

## Cómo probarlo

1. Abrir la carpeta en Android Studio (File › Open) y ejecutar **app**.
2. Pulsar los tres efectos varias veces seguidas: se solapan (máx. 4 a la vez).
3. Mover la barra de velocidad y volver a pulsar: el tono y la duración cambian.
4. Play: suena en bucle. Mover la barra de volumen: el porcentaje cambia y el volumen también.
5. Activar **Silencio**: efectos y música callan. Desactivarlo: vuelven.
6. Enviar la app a segundo plano y volver: la música queda en pausa en el mismo punto.

## Qué remarcar

- SoundPool carga en memoria y suena al instante: ideal para efectos de menos de unos segundos.
- MediaPlayer va leyendo el archivo: ideal para música y pistas largas.
- La carga de SoundPool es asíncrona: `setOnLoadCompleteListener` avisa cuando cada efecto está listo.
- `release()` en `onStop()`: el audio usa recursos nativos que el recolector de basura no libera.
- Logcat con el filtro `tag:P1` muestra cada paso.

## Fuentes oficiales

- [Android Developers · MediaPlayer overview](https://developer.android.com/media/platform/mediaplayer)
- [Android Developers · SoundPool (referencia)](https://developer.android.com/reference/android/media/SoundPool)
- [Android Developers · AudioAttributes (referencia)](https://developer.android.com/reference/android/media/AudioAttributes)
- [Android Developers · Formatos multimedia admitidos](https://developer.android.com/media/platform/supported-formats)
