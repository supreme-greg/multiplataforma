package es.prometeo.pmdm.ud3.p4;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.MediaPlayer;
import android.media.MediaRecorder;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.provider.Settings;
import android.util.Log;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.camera.core.CameraSelector;
import androidx.camera.core.ImageCapture;
import androidx.camera.core.ImageCaptureException;
import androidx.camera.core.Preview;
import androidx.camera.lifecycle.ProcessCameraProvider;
import androidx.core.app.ActivityCompat;
import androidx.core.content.ContextCompat;

import com.google.common.util.concurrent.ListenableFuture;

import java.io.File;
import java.io.IOException;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

import es.prometeo.pmdm.ud3.p4.databinding.ActivityMainBinding;

/**
 * Demo P4 · Captura con CameraX.
 * 1) Permiso de cámara en tiempo de ejecución.  2) Vista previa (Preview).
 * 3) Foto (ImageCapture) guardada en el almacenamiento propio de la app.
 * 4) Notas de voz con MediaRecorder (MPEG_4 + AAC), permiso RECORD_AUDIO,
 *    cronómetro, medidor de nivel cada 100 ms y reproducción con MediaPlayer.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "P4";

    private ActivityMainBinding binding;
    private ImageCapture imageCapture;

    // ---- Audio ----
    private static final long MIN_DURACION_MS = 1000;   // menos de 1 s se descarta
    private static final long PERIODO_MEDIDOR_MS = 100; // medidor de nivel y cronómetro

    private MediaRecorder grabador;
    private MediaPlayer reproductor;
    private File archivoGrabando;   // nota en curso
    private File ultimaNota;        // última nota válida
    private long inicioGrabacion;
    private boolean grabando = false;
    private final Handler handler = new Handler(Looper.getMainLooper());

    // Cada 100 ms: lee la amplitud, actualiza la barra y el cronómetro
    private final Runnable medidor = new Runnable() {
        @Override
        public void run() {
            if (!grabando || grabador == null) return;
            try {
                binding.barNivel.setProgress(grabador.getMaxAmplitude());
            } catch (RuntimeException e) {
                Log.w(TAG, "No se pudo leer la amplitud", e);
            }
            binding.txtCrono.setText(formatearTiempo(SystemClock.elapsedRealtime() - inicioGrabacion));
            handler.postDelayed(this, PERIODO_MEDIDOR_MS);
        }
    };

    private final ActivityResultLauncher<String> pedirPermisoAudio =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                Log.d(TAG, "Permiso de micrófono concedido: " + concedido);
                if (concedido) {
                    empezarGrabacion();
                } else {
                    // Sin cerrar la app: solo informamos; la cámara sigue funcionando
                    binding.txtNota.setText(R.string.sin_permiso_audio);
                    if (!ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
                        // "No volver a preguntar": solo se arregla desde Ajustes
                        mostrarDialogoPermiso(R.string.permiso_explicacion_ajustes, true);
                    }
                }
            });

    // Contrato moderno para pedir un permiso: el resultado llega a esta lambda
    private final ActivityResultLauncher<String> pedirPermiso =
            registerForActivityResult(new ActivityResultContracts.RequestPermission(), concedido -> {
                Log.d(TAG, "Permiso de cámara concedido: " + concedido);
                if (concedido) iniciarCamara();
                else binding.txtEstado.setText(R.string.sin_permiso);
            });

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.btnFoto.setOnClickListener(v -> hacerFoto());
        binding.btnGrabar.setOnClickListener(v -> alPulsarGrabar());
        binding.btnEscuchar.setOnClickListener(v -> alPulsarEscuchar());

        if (ContextCompat.checkSelfPermission(this, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED) {
            iniciarCamara();
        } else {
            pedirPermiso.launch(Manifest.permission.CAMERA);
        }
    }

    private void iniciarCamara() {
        ListenableFuture<ProcessCameraProvider> futuro = ProcessCameraProvider.getInstance(this);
        futuro.addListener(() -> {
            try {
                ProcessCameraProvider proveedor = futuro.get();

                // Caso de uso 1: lo que ve la cámara, en la PreviewView
                Preview preview = new Preview.Builder().build();
                preview.setSurfaceProvider(binding.viewFinder.getSurfaceProvider());

                // Caso de uso 2: hacer fotos
                imageCapture = new ImageCapture.Builder()
                        .setCaptureMode(ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY)
                        .build();

                proveedor.unbindAll();
                // CameraX abre y cierra la cámara siguiendo el ciclo de vida de la actividad
                proveedor.bindToLifecycle(this, CameraSelector.DEFAULT_BACK_CAMERA, preview, imageCapture);
                binding.txtEstado.setText(R.string.camara_lista);
            } catch (Exception e) {
                Log.e(TAG, "No se pudo abrir la cámara", e);
                binding.txtEstado.setText(R.string.camara_error);
            }
        }, ContextCompat.getMainExecutor(this));
    }

    private void hacerFoto() {
        if (imageCapture == null) return;
        // Carpeta propia de la app: no necesita permiso de almacenamiento
        File carpeta = getExternalFilesDir(Environment.DIRECTORY_PICTURES);
        String nombre = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        File archivo = new File(carpeta, "UD3_" + nombre + ".jpg");
        ImageCapture.OutputFileOptions opciones = new ImageCapture.OutputFileOptions.Builder(archivo).build();

        imageCapture.takePicture(opciones, ContextCompat.getMainExecutor(this),
                new ImageCapture.OnImageSavedCallback() {
                    @Override
                    public void onImageSaved(@NonNull ImageCapture.OutputFileResults resultado) {
                        long kb = archivo.length() / 1024;
                        binding.imgMiniatura.setImageURI(Uri.fromFile(archivo));
                        binding.txtEstado.setText(getString(R.string.foto_guardada, archivo.getName(), kb));
                        Log.d(TAG, "Foto en " + archivo.getAbsolutePath() + " (" + kb + " KB)");
                    }

                    @Override
                    public void onError(@NonNull ImageCaptureException e) {
                        Log.e(TAG, "Error al capturar (código " + e.getImageCaptureError() + ")", e);
                        Toast.makeText(MainActivity.this, R.string.foto_error, Toast.LENGTH_SHORT).show();
                    }
                });
    }

    // =====================================================================
    //  AUDIO
    // =====================================================================

    private void alPulsarGrabar() {
        if (grabando) {
            pararGrabacion();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            empezarGrabacion();
        } else if (ActivityCompat.shouldShowRequestPermissionRationale(this, Manifest.permission.RECORD_AUDIO)) {
            // Ya se denegó antes: explicamos para qué lo necesitamos y luego volvemos a pedir
            mostrarDialogoPermiso(R.string.permiso_explicacion, false);
        } else {
            pedirPermisoAudio.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void mostrarDialogoPermiso(int mensaje, boolean irAAjustes) {
        new AlertDialog.Builder(this)
                .setTitle(R.string.permiso_titulo)
                .setMessage(mensaje)
                .setPositiveButton(irAAjustes ? R.string.ajustes : R.string.continuar, (d, w) -> {
                    if (irAAjustes) {
                        startActivity(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                Uri.fromParts("package", getPackageName(), null)));
                    } else {
                        pedirPermisoAudio.launch(Manifest.permission.RECORD_AUDIO);
                    }
                })
                .setNegativeButton(R.string.cancelar, (d, w) ->
                        binding.txtNota.setText(R.string.sin_permiso_audio))
                .show();
    }

    private File carpetaAudio() {
        File carpeta = getExternalFilesDir(Environment.DIRECTORY_MUSIC);
        return carpeta != null ? carpeta : getFilesDir();
    }

    private void empezarGrabacion() {
        detenerReproduccion();
        String nombre = new SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(new Date());
        archivoGrabando = new File(carpetaAudio(), "nota_" + nombre + ".m4a");

        // El constructor con Context existe desde API 31; el vacío está obsoleto pero vale en minSdk 24
        @SuppressWarnings("deprecation")
        MediaRecorder r = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                ? new MediaRecorder(this) : new MediaRecorder();
        try {
            r.setAudioSource(MediaRecorder.AudioSource.MIC);
            r.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            r.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            r.setAudioEncodingBitRate(128_000);
            r.setAudioSamplingRate(44_100);
            r.setOutputFile(archivoGrabando.getAbsolutePath());
            r.prepare();
            r.start();
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo iniciar la grabación", e);
            r.release();
            archivoGrabando.delete();
            archivoGrabando = null;
            binding.txtNota.setText(R.string.nota_error);
            return;
        }
        grabador = r;
        grabando = true;
        inicioGrabacion = SystemClock.elapsedRealtime();
        binding.btnGrabar.setText(R.string.parar);
        binding.btnEscuchar.setEnabled(false);
        binding.txtNota.setText(R.string.audio_grabando);
        binding.txtCrono.setText(formatearTiempo(0));
        handler.post(medidor);
    }

    private void pararGrabacion() {
        if (!grabando) return;
        grabando = false;
        handler.removeCallbacks(medidor);
        long duracion = SystemClock.elapsedRealtime() - inicioGrabacion;

        boolean valida = duracion >= MIN_DURACION_MS;
        try {
            grabador.stop();
        } catch (RuntimeException e) {
            // stop() lanza excepción si apenas hay datos grabados
            Log.w(TAG, "stop() falló: grabación demasiado corta", e);
            valida = false;
        }
        grabador.release();
        grabador = null;

        binding.btnGrabar.setText(R.string.grabar);
        binding.barNivel.setProgress(0);
        binding.txtCrono.setText(formatearTiempo(duracion));

        File archivo = archivoGrabando;
        archivoGrabando = null;
        if (!valida) {
            if (archivo != null && archivo.exists()) archivo.delete();
            binding.txtNota.setText(R.string.nota_descartada);
            Toast.makeText(this, R.string.nota_descartada, Toast.LENGTH_SHORT).show();
            Log.d(TAG, "Grabación descartada (" + duracion + " ms)");
        } else {
            ultimaNota = archivo;
            long kb = archivo.length() / 1024;
            binding.txtNota.setText(getString(R.string.nota_guardada, archivo.getName(), kb));
            Log.d(TAG, "Nota en " + archivo.getAbsolutePath() + " (" + kb + " KB)");
        }
        binding.btnEscuchar.setEnabled(ultimaNota != null && ultimaNota.exists());
    }

    private void alPulsarEscuchar() {
        if (reproductor != null) {
            detenerReproduccion();
            return;
        }
        if (ultimaNota == null || !ultimaNota.exists()) return;
        try {
            reproductor = new MediaPlayer();
            reproductor.setDataSource(ultimaNota.getAbsolutePath());
            reproductor.setOnCompletionListener(mp -> detenerReproduccion());
            reproductor.prepare();
            reproductor.start();
            binding.btnEscuchar.setText(R.string.detener_audio);
            binding.btnGrabar.setEnabled(false);
            binding.txtNota.setText(getString(R.string.reproduciendo, ultimaNota.getName()));
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo reproducir", e);
            detenerReproduccion();
            Toast.makeText(this, R.string.reproduccion_error, Toast.LENGTH_SHORT).show();
        }
    }

    private void detenerReproduccion() {
        if (reproductor != null) {
            try {
                reproductor.stop();
            } catch (IllegalStateException ignorada) { }
            reproductor.release();
            reproductor = null;
        }
        binding.btnEscuchar.setText(R.string.escuchar);
        binding.btnGrabar.setEnabled(true);
        if (ultimaNota != null && ultimaNota.exists()) {
            binding.txtNota.setText(getString(R.string.nota_guardada,
                    ultimaNota.getName(), ultimaNota.length() / 1024));
        }
    }

    private static String formatearTiempo(long ms) {
        long s = ms / 1000;
        return String.format(Locale.US, "%02d:%02d", s / 60, s % 60);
    }

    /** Al pasar a segundo plano: parar la grabación (y guardarla si dura >= 1 s) y la reproducción. */
    @Override
    protected void onStop() {
        super.onStop();
        if (grabando) pararGrabacion();
        detenerReproduccion();
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(medidor);
        if (grabador != null) {
            grabador.release();
            grabador = null;
        }
    }
}
