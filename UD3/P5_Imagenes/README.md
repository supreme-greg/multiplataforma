# Demo P5 · Procesar y convertir imágenes

Sesión 5 (18/12).

Carga reducida (`inSampleSize`), filtros con `ColorMatrix` (gris, sepia, invertir), rotación con `Matrix` y exportación a JPEG, PNG y WebP comparando tamaño y tiempo.

## Funcionalidades

**Nivel 1**
- **Selector de fotos del sistema** (`PickVisualMedia`, sin permisos).
- **Carga reducida:** se mide con `inJustDecodeBounds` y se decodifica con `inSampleSize` (potencia de 2) hasta que el lado mayor queda **por debajo de 1080 px**. En Logcat (etiqueta `P5`) aparecen el tamaño original, el `inSampleSize` elegido y el tamaño final. También se corrige la orientación EXIF.
- **Interruptor de escala de grises** (`ColorMatrix.setSaturation(0)`).

**Nivel 2**
- **SeekBar de brillo** (−100 a +100) y **de contraste** (×0,50 a ×1,50), con su valor en pantalla.
- **Botón Rotar 90°** (acumulativo, con `Matrix.postRotate`).
- Gris, sepia, invertir, contraste y brillo se combinan en **una sola `ColorMatrix`** que se usa como filtro del `ImageView` (vista previa sin crear un bitmap en cada movimiento) y se aplica al bitmap solo al exportar. El botón *Original* lo restablece todo.

**Reto: comparar y guardar**
- *Comparar y guardar* codifica la imagen con los ajustes actuales en JPEG y WebP con calidades 100, 90, 80, 60, 40 y 20, y en PNG (y WebP sin pérdida en Android 11+), midiendo **KB y ms** de cada uno. La tabla sale en Logcat y en un diálogo.
- Al tocar una fila se guarda ese resultado en **`Pictures/UD3`** con `MediaStore` (`RELATIVE_PATH` + `IS_PENDING`), de modo que aparece en la app Galería/Fotos.
- En Android 10+ no hace falta ningún permiso. En Android 7-9 (minSdk 24) se declara `WRITE_EXTERNAL_STORAGE` con `maxSdkVersion="28"` y se pide en ejecución.

## Tabla de tamaños

Medida con la imagen de ejemplo `paisaje.jpg` (1600 × 1066 px), recodificada con Pillow/libjpeg y libwebp en un PC. Son cifras orientativas: **los KB de tu móvil y, sobre todo, los ms saldrán distintos**; ejecuta *Comparar y guardar* y copia aquí tus valores de Logcat.

| Formato | Calidad | KB | ms (en tu dispositivo) |
|---|---|---:|---|
| JPEG | 100 | 127 | |
| JPEG | 90 | 60 | |
| JPEG | 80 | 53 | |
| JPEG | 60 | 40 | |
| JPEG | 40 | 37 | |
| JPEG | 20 | 33 | |
| PNG | (sin pérdida) | 155 | |
| WebP con pérdida | 100 | 31 | |
| WebP con pérdida | 90 | 17 | |
| WebP con pérdida | 80 | 12 | |
| WebP con pérdida | 60 | 10 | |
| WebP con pérdida | 40 | 9 | |
| WebP con pérdida | 20 | 8 | |
| WebP sin pérdida | (sin pérdida) | 97 | |

Icono de 256 × 256 px con transparencia (círculo y triángulo de colores planos):

| Formato | KB | ¿Guarda transparencia? |
|---|---:|---|
| PNG | 2,1 | Sí |
| WebP sin pérdida | 0,7 | Sí |
| WebP con pérdida (q80) | 1,9 | Sí |
| JPEG (q80) | 4,5 | **No** (el fondo transparente pasa a negro) |

Ojo: `paisaje.jpg` es una imagen generada con degradados y formas suaves, así que comprime mucho mejor que una foto real; lo que importa es la proporción entre formatos, no el valor absoluto.

## Qué formato usaría

- **Galería de fotos: WebP con pérdida (calidad 80-90) o, si hay que priorizar compatibilidad, JPEG (calidad ~80-85).** Una foto tiene muchos degradados y detalle, justo donde la compresión con pérdida es casi imperceptible y ahorra mucho: en la tabla, WebP q80 (12 KB) ocupa ~4 veces menos que JPEG q80 (53 KB) y ~13 veces menos que PNG (155 KB). PNG es una mala elección para fotos (grande y sin ventaja visible). JPEG sigue siendo el más compatible fuera de Android; WebP está soportado en Android desde la 4.0 (con pérdida) y 4.2 (con transparencia).
- **Icono con transparencia: PNG, o WebP sin pérdida.** Un icono tiene bordes nítidos, colores planos y canal alfa: la compresión con pérdida mete artefactos en los bordes y JPEG ni siquiera admite transparencia. PNG es lo más compatible y ya pesa muy poco; WebP sin pérdida pesa aún menos. (Para iconos en la propia app, lo ideal es un vector, como `ic_logo.xml`.)

## Qué remarcar

- Una foto de 12 MP ocupa unos 48 MB en memoria (4 bytes por píxel): por eso se reduce al cargar.
- El selector de fotos del sistema no necesita permisos.
- PNG no tiene pérdida (ignora la calidad); JPEG y WebP sí: a menor calidad, menos KB.
- La imagen `paisaje.jpg` se ha generado para este material y es de uso libre.

## Fuentes oficiales

- [Android Developers · Cargar mapas de bits grandes de forma eficiente](https://developer.android.com/topic/performance/graphics/load-bitmap)
- [Android Developers · Selector de fotos (Photo Picker)](https://developer.android.com/training/data-storage/shared/photopicker)
- [Android Developers · ColorMatrix (referencia)](https://developer.android.com/reference/android/graphics/ColorMatrix)
- [Android Developers · Bitmap.CompressFormat (referencia)](https://developer.android.com/reference/android/graphics/Bitmap.CompressFormat)
- [Android Developers · Formatos multimedia admitidos](https://developer.android.com/media/platform/supported-formats)
