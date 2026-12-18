package es.prometeo.pmdm.ud3.p5;

import android.Manifest;
import android.content.ContentResolver;
import android.content.ContentValues;
import android.content.pm.PackageManager;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.ColorMatrix;
import android.graphics.ColorMatrixColorFilter;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.media.ExifInterface;
import android.media.MediaScannerConnection;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.SystemClock;
import android.provider.MediaStore;
import android.util.Log;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.PickVisualMediaRequest;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import es.prometeo.pmdm.ud3.p5.databinding.ActivityMainBinding;

/**
 * Demo P5 · Procesar y convertir imágenes.
 * - Nivel 1: selector de fotos del sistema, carga reducida (lado mayor &lt; 1080 px) y gris con interruptor.
 * - Nivel 2: brillo y contraste con SeekBar y rotación de 90°.
 * - Reto: comparar KB y ms de JPEG, PNG y WebP según la calidad y guardar en Pictures/UD3 con MediaStore.
 *
 * Los ajustes de color no modifican el bitmap en cada cambio: se combinan en una sola ColorMatrix que
 * se aplica como filtro de la vista (vista previa barata) y se "hornea" en un bitmap solo al exportar.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "P5";
    private static final int LADO_MAX = 1080;
    private static final String CARPETA_GALERIA = "UD3"; // Pictures/UD3

    // Cada fila calcula un canal (R, G, B, A) a partir de R, G, B, A y un desplazamiento
    private static final ColorMatrix SEPIA = new ColorMatrix(new float[]{
            0.393f, 0.769f, 0.189f, 0f, 0f,
            0.349f, 0.686f, 0.168f, 0f, 0f,
            0.272f, 0.534f, 0.131f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f});
    private static final ColorMatrix INVERTIR = new ColorMatrix(new float[]{
            -1f, 0f, 0f, 0f, 255f,
            0f, -1f, 0f, 0f, 255f,
            0f, 0f, -1f, 0f, 255f,
            0f, 0f, 0f, 1f, 0f});

    private enum Efecto {NINGUNO, SEPIA, INVERTIR}

    /** Resultado de codificar el bitmap con un formato y una calidad concretos. */
    private static class Resultado {
        final String formato;
        final int calidad;          // -1 si el formato no usa calidad (PNG, WebP sin pérdida)
        final String mime;
        final String extension;
        final byte[] datos;
        final long ms;

        Resultado(String formato, int calidad, String mime, String extension, byte[] datos, long ms) {
            this.formato = formato;
            this.calidad = calidad;
            this.mime = mime;
            this.extension = extension;
            this.datos = datos;
            this.ms = ms;
        }

        String etiqueta() {
            return formato + (calidad >= 0 ? " q" + calidad : "");
        }
    }

    private ActivityMainBinding binding;
    private Bitmap original;   // tal como se cargó (sin rotar ni filtrar)
    private Bitmap base;       // original + rotaciones acumuladas
    private Efecto efecto = Efecto.NINGUNO;
    private boolean ajustandoUi;   // evita que los listeners reaccionen a cambios hechos por código

    private final ExecutorService hilo = Executors.newSingleThreadExecutor();
    private Resultado pendienteLegacy;   // guardado en espera del permiso (solo Android 8.1 o anterior)

    // Selector de fotos del sistema: no necesita ningún permiso de almacenamiento
    private final ActivityResultLauncher<PickVisualMediaRequest> elegirFoto =
            registerForActivityResult(new ActivityResultContracts.PickVisualMedia(), uri -> {
                if (uri != null) cargarDesdeUri(uri); else Log.d(TAG, "No se eligió ninguna foto");
            });

    // Solo hace falta en API 24-28; desde Android 10 MediaStore escribe sin permisos
    private final ActivityResultLauncher<String> pedirPermisoEscritura =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                Resultado r = pendienteLegacy;
                pendienteLegacy = null;
                if (concedido && r != null) guardarEnGaleria(r);
                else toast(R.string.sin_permiso);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Imagen de ejemplo incluida en res/drawable-nodpi (no se escala por densidad)
        mostrarNueva(BitmapFactory.decodeResource(getResources(), R.drawable.paisaje));

        binding.btnElegir.setOnClickListener(v -> elegirFoto.launch(new PickVisualMediaRequest.Builder()
                .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly.INSTANCE)
                .build()));
        binding.btnOriginal.setOnClickListener(v -> restablecer());
        binding.swGris.setOnCheckedChangeListener((b, marcado) -> {
            if (!ajustandoUi) actualizarVista();
        });
        binding.btnSepia.setOnClickListener(v -> alternarEfecto(Efecto.SEPIA));
        binding.btnInvertir.setOnClickListener(v -> alternarEfecto(Efecto.INVERTIR));
        binding.btnRotar.setOnClickListener(v -> {
            base = rotar(base, 90f);
            actualizarVista();
        });

        SeekBar.OnSeekBarChangeListener alMover = new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progreso, boolean delUsuario) {
                if (!ajustandoUi) actualizarVista();
            }
            @Override public void onStartTrackingTouch(SeekBar s) { }
            @Override public void onStopTrackingTouch(SeekBar s) { }
        };
        binding.seekBrillo.setOnSeekBarChangeListener(alMover);
        binding.seekContraste.setOnSeekBarChangeListener(alMover);

        binding.btnComparar.setOnClickListener(v -> comparar());
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        hilo.shutdownNow();
    }

    // ---- 1. Cargar sin agotar la memoria: primero se mide, luego se decodifica reducida ----
    private void cargarDesdeUri(Uri uri) {
        BitmapFactory.Options opciones = new BitmapFactory.Options();
        opciones.inJustDecodeBounds = true;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            BitmapFactory.decodeStream(in, null, opciones);
        } catch (IOException e) {
            Log.e(TAG, "No se pudo leer la foto", e);
            return;
        }
        Log.d(TAG, "Original: " + opciones.outWidth + "x" + opciones.outHeight + " " + opciones.outMimeType);

        opciones.inSampleSize = muestreo(opciones.outWidth, opciones.outHeight, LADO_MAX);
        opciones.inJustDecodeBounds = false;
        Log.d(TAG, "inSampleSize = " + opciones.inSampleSize + " -> aprox. "
                + opciones.outWidth / opciones.inSampleSize + "x" + opciones.outHeight / opciones.inSampleSize);

        Bitmap bmp;
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            bmp = BitmapFactory.decodeStream(in, null, opciones);
        } catch (IOException e) {
            Log.e(TAG, "No se pudo decodificar la foto", e);
            return;
        }
        if (bmp == null) return;
        Log.d(TAG, "Cargada: " + bmp.getWidth() + "x" + bmp.getHeight() + " (" + bmp.getByteCount() / 1024 + " KB en memoria)");

        // BitmapFactory ignora la orientación EXIF: las fotos de cámara saldrían tumbadas
        int grados = orientacionExif(uri);
        if (grados != 0) bmp = rotar(bmp, grados);
        mostrarNueva(bmp);
    }

    /** Menor potencia de 2 que deja el lado mayor estrictamente por debajo de max píxeles. */
    static int muestreo(int ancho, int alto, int max) {
        int n = 1;
        while (Math.max(ancho, alto) / n >= max) n *= 2;
        return n;
    }

    private int orientacionExif(Uri uri) {
        try (InputStream in = getContentResolver().openInputStream(uri)) {
            if (in == null) return 0;
            int o = new ExifInterface(in).getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL);
            switch (o) {
                case ExifInterface.ORIENTATION_ROTATE_90: return 90;
                case ExifInterface.ORIENTATION_ROTATE_180: return 180;
                case ExifInterface.ORIENTATION_ROTATE_270: return 270;
                default: return 0;
            }
        } catch (IOException e) {
            return 0;
        }
    }

    // ---- 2. Procesar: ajustes de color combinados en una sola ColorMatrix + rotación ----
    private void alternarEfecto(Efecto nuevo) {
        efecto = (efecto == nuevo) ? Efecto.NINGUNO : nuevo;
        actualizarVista();
    }

    /** Brillo: desplazamiento de -100 a +100 (sobre 255). El SeekBar va de 0 a 200 con el 100 en el centro. */
    private float brillo() {
        return binding.seekBrillo.getProgress() - 100;
    }

    /** Contraste: factor de 0,5 a 1,5 (el 1,0 no cambia nada). El SeekBar va de 0 a 200. */
    private float contraste() {
        return 0.5f + binding.seekContraste.getProgress() / 200f;
    }

    /** Efecto -> gris -> contraste -> brillo, concatenados en el orden en que se aplican. */
    private ColorMatrix matrizActual() {
        ColorMatrix m = new ColorMatrix();
        if (efecto == Efecto.SEPIA) m.postConcat(SEPIA);
        if (efecto == Efecto.INVERTIR) m.postConcat(INVERTIR);
        if (binding.swGris.isChecked()) {
            ColorMatrix gris = new ColorMatrix();
            gris.setSaturation(0f);
            m.postConcat(gris);
        }
        float c = contraste();
        float t = 128f * (1f - c);          // el contraste pivota alrededor del gris medio
        m.postConcat(new ColorMatrix(new float[]{
                c, 0f, 0f, 0f, t,
                0f, c, 0f, 0f, t,
                0f, 0f, c, 0f, t,
                0f, 0f, 0f, 1f, 0f}));
        float b = brillo();
        m.postConcat(new ColorMatrix(new float[]{
                1f, 0f, 0f, 0f, b,
                0f, 1f, 0f, 0f, b,
                0f, 0f, 1f, 0f, b,
                0f, 0f, 0f, 1f, 0f}));
        return m;
    }

    private static Bitmap filtro(Bitmap src, ColorMatrix matriz) {
        Bitmap salida = Bitmap.createBitmap(src.getWidth(), src.getHeight(), Bitmap.Config.ARGB_8888);
        Paint pincel = new Paint();
        pincel.setColorFilter(new ColorMatrixColorFilter(matriz));
        new Canvas(salida).drawBitmap(src, 0f, 0f, pincel);
        return salida;
    }

    private static Bitmap rotar(Bitmap src, float grados) {
        Matrix m = new Matrix();
        m.postRotate(grados);
        return Bitmap.createBitmap(src, 0, 0, src.getWidth(), src.getHeight(), m, true);
    }

    private void restablecer() {
        base = original;
        efecto = Efecto.NINGUNO;
        ajustandoUi = true;
        binding.swGris.setChecked(false);
        binding.seekBrillo.setProgress(100);
        binding.seekContraste.setProgress(100);
        ajustandoUi = false;
        actualizarVista();
    }

    private void mostrarNueva(Bitmap bmp) {
        original = bmp;
        restablecer();
    }

    /** Vista previa: el bitmap no se toca, solo se pone el filtro en el ImageView. */
    private void actualizarVista() {
        binding.txtBrillo.setText(getString(R.string.brillo, (int) brillo()));
        binding.txtContraste.setText(getString(R.string.contraste, contraste()));
        binding.img.setImageBitmap(base);
        binding.img.setColorFilter(new ColorMatrixColorFilter(matrizActual()));
        binding.txtInfo.setText(getString(R.string.info, base.getWidth(), base.getHeight(), base.getByteCount() / 1024));
    }

    // ---- 3. Reto: comparar formatos y calidades, y guardar en la galería ----
    @SuppressWarnings("deprecation")
    private void comparar() {
        final Bitmap origen = base;
        final ColorMatrix matriz = matrizActual();
        binding.btnComparar.setEnabled(false);
        binding.txtInfo.setText(R.string.comparando);

        hilo.execute(() -> {
            Bitmap bmp = filtro(origen, matriz);   // con los ajustes "horneados"
            boolean api30 = Build.VERSION.SDK_INT >= Build.VERSION_CODES.R;
            List<Resultado> lista = new ArrayList<>();
            int[] calidades = {100, 90, 80, 60, 40, 20};

            for (int q : calidades) {
                lista.add(codificar(bmp, "JPEG", Bitmap.CompressFormat.JPEG, q, "image/jpeg", "jpg"));
            }
            lista.add(codificar(bmp, "PNG", Bitmap.CompressFormat.PNG, 100, "image/png", "png"));
            for (int q : calidades) {
                lista.add(codificar(bmp, "WebP", api30 ? Bitmap.CompressFormat.WEBP_LOSSY : Bitmap.CompressFormat.WEBP,
                        q, "image/webp", "webp"));
            }
            if (api30) {
                lista.add(codificar(bmp, "WebP sin pérdida", Bitmap.CompressFormat.WEBP_LOSSLESS, 100, "image/webp", "webp"));
            }

            StringBuilder tabla = new StringBuilder("Comparativa " + bmp.getWidth() + "x" + bmp.getHeight() + " (formato | KB | ms)\n");
            for (Resultado r : lista) {
                tabla.append(String.format(Locale.getDefault(), "%-18s %6d KB %5d ms%n", r.etiqueta(), r.datos.length / 1024, r.ms));
            }
            Log.d(TAG, tabla.toString());

            runOnUiThread(() -> {
                binding.btnComparar.setEnabled(true);
                binding.txtInfo.setText(getString(R.string.info, origen.getWidth(), origen.getHeight(), origen.getByteCount() / 1024));
                mostrarComparativa(lista);
            });
        });
    }

    private static Resultado codificar(Bitmap bmp, String nombre, Bitmap.CompressFormat formato,
                                       int calidad, String mime, String extension) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        long t0 = SystemClock.elapsedRealtime();
        bmp.compress(formato, calidad, out);          // PNG y WebP sin pérdida ignoran la calidad
        long ms = SystemClock.elapsedRealtime() - t0;
        boolean sinCalidad = formato == Bitmap.CompressFormat.PNG || "WebP sin pérdida".equals(nombre);
        return new Resultado(nombre, sinCalidad ? -1 : calidad, mime, extension, out.toByteArray(), ms);
    }

    private void mostrarComparativa(List<Resultado> lista) {
        String[] filas = new String[lista.size()];
        for (int i = 0; i < filas.length; i++) {
            Resultado r = lista.get(i);
            filas[i] = String.format(Locale.getDefault(), "%s  ·  %d KB  ·  %d ms", r.etiqueta(), r.datos.length / 1024, r.ms);
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.titulo_comparativa)
                .setItems(filas, (d, i) -> pedirGuardado(lista.get(i)))
                .setNegativeButton(R.string.cerrar, null)
                .show();
    }

    private void pedirGuardado(Resultado r) {
        // Hasta Android 9 (API 28) escribir en la galería exige WRITE_EXTERNAL_STORAGE
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q
                && ContextCompat.checkSelfPermission(this, Manifest.permission.WRITE_EXTERNAL_STORAGE)
                != PackageManager.PERMISSION_GRANTED) {
            pendienteLegacy = r;
            pedirPermisoEscritura.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE);
            return;
        }
        guardarEnGaleria(r);
    }

    /** Guarda los bytes ya codificados en Pictures/UD3 para que aparezcan en la app Galería/Fotos. */
    private void guardarEnGaleria(Resultado r) {
        String nombre = "P5_" + System.currentTimeMillis() + (r.calidad >= 0 ? "_q" + r.calidad : "") + "." + r.extension;
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ContentResolver cr = getContentResolver();
                ContentValues valores = new ContentValues();
                valores.put(MediaStore.Images.Media.DISPLAY_NAME, nombre);
                valores.put(MediaStore.Images.Media.MIME_TYPE, r.mime);
                valores.put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/" + CARPETA_GALERIA);
                valores.put(MediaStore.Images.Media.IS_PENDING, 1);   // oculta el archivo hasta terminar de escribirlo

                Uri uri = cr.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, valores);
                if (uri == null) throw new IOException("MediaStore no creó el elemento");
                try (OutputStream out = cr.openOutputStream(uri)) {
                    if (out == null) throw new IOException("No se pudo abrir " + uri);
                    out.write(r.datos);
                } catch (IOException e) {
                    cr.delete(uri, null, null);   // no dejar un elemento vacío en la galería
                    throw e;
                }
                valores.clear();
                valores.put(MediaStore.Images.Media.IS_PENDING, 0);
                cr.update(uri, valores, null, null);
                Log.d(TAG, "Guardado " + uri);
            } else {
                File carpeta = new File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES), CARPETA_GALERIA);
                if (!carpeta.exists() && !carpeta.mkdirs()) throw new IOException("No se pudo crear " + carpeta);
                File archivo = new File(carpeta, nombre);
                try (FileOutputStream out = new FileOutputStream(archivo)) {
                    out.write(r.datos);
                }
                MediaScannerConnection.scanFile(this, new String[]{archivo.getAbsolutePath()}, new String[]{r.mime}, null);
            }
            Toast.makeText(this, getString(R.string.guardado, "Pictures/" + CARPETA_GALERIA + "/" + nombre), Toast.LENGTH_LONG).show();
        } catch (IOException e) {
            Log.e(TAG, "No se pudo guardar en la galería", e);
            toast(R.string.error_guardar);
        }
    }

    private void toast(int recurso) {
        Toast.makeText(this, recurso, Toast.LENGTH_SHORT).show();
    }
}
