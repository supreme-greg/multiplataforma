package es.prometeo.pmdm.ud3.p2;

import android.animation.ObjectAnimator;
import android.animation.ValueAnimator;
import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.widget.SeekBar;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import java.io.IOException;
import java.util.Locale;

import es.prometeo.pmdm.ud3.p2.databinding.ActivityMainBinding;

/**
 * Demo P2 · El reproductor como máquina de estados.
 * MediaPlayer con prepareAsync(), escuchadores (preparado, terminado, error),
 * barra de progreso con salto, lista circular de tres pistas con paso automático,
 * pista dañada avisada y saltada, y un disco que gira solo mientras suena.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "P2";
    private static final String KEY_INDICE = "indice";
    private static final String KEY_POSICION = "posicion";
    private static final String KEY_SONANDO = "sonando";

    private enum Estado { INACTIVO, PREPARANDO, PREPARADO, REPRODUCIENDO, PAUSADO, COMPLETADO, ERROR }

    // Lista circular: tras la última se vuelve a la primera (y al revés con «Anterior»)
    private static final int[] PISTAS = { R.raw.pista1, R.raw.pista_rota, R.raw.pista3 };
    private static final int[] TITULOS = { R.string.titulo_pista1, R.string.titulo_pista_rota, R.string.titulo_pista3 };

    private ActivityMainBinding binding;
    private MediaPlayer player;
    private ObjectAnimator giro;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Estado estado = Estado.INACTIVO;

    private int indice = 0;                  // pista actual (se conserva al girar la pantalla)
    private boolean arrastrando = false;     // la persona tiene el dedo sobre la barra
    private boolean reanudarAlVolver = false;// sonaba justo antes de onStop (p. ej. al girar)
    private int erroresSeguidos = 0;         // evita bucle infinito si todas las pistas fallan

    // Cada cambio de estado se ve en pantalla y en Logcat (filtro: P2)
    private void setEstado(Estado nuevo) {
        estado = nuevo;
        binding.txtEstado.setText(getString(R.string.estado, nuevo.name()));
        Log.d(TAG, "Estado › " + nuevo);
    }

    // Cada 200 ms se lee la posición y se mueve la barra (salvo mientras se arrastra)
    private final Runnable actualizador = new Runnable() {
        @Override
        public void run() {
            if (player != null && estado == Estado.REPRODUCIENDO && !arrastrando) {
                binding.seek.setProgress(player.getCurrentPosition());
                binding.txtTiempo.setText(tiempo(player.getCurrentPosition(), player.getDuration()));
            }
            handler.postDelayed(this, 200);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        // Animación de propiedad: rotación infinita y a velocidad constante
        giro = ObjectAnimator.ofFloat(binding.imgDisco, View.ROTATION, 0f, 360f);
        giro.setDuration(4000);
        giro.setRepeatCount(ValueAnimator.INFINITE);
        giro.setInterpolator(new LinearInterpolator());

        binding.btnPlayPausa.setOnClickListener(v -> {
            switch (estado) {
                case PREPARADO:
                case PAUSADO:
                case COMPLETADO:
                    reproducir();
                    break;
                case REPRODUCIENDO:
                    pausar();
                    break;
                default:
                    Toast.makeText(this, getString(R.string.no_disponible, estado.name()), Toast.LENGTH_SHORT).show();
            }
        });
        binding.btnSiguiente.setOnClickListener(v -> cambiarPista(+1));
        binding.btnAnterior.setOnClickListener(v -> cambiarPista(-1));

        binding.seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int progress, boolean fromUser) {
                // Solo si lo mueve la persona y el reproductor admite seekTo()
                if (fromUser && puedeSaltar()) {
                    player.seekTo(progress);
                    binding.txtTiempo.setText(tiempo(progress, player.getDuration()));
                }
            }
            @Override public void onStartTrackingTouch(SeekBar sb) { arrastrando = true; }
            @Override public void onStopTrackingTouch(SeekBar sb) { arrastrando = false; }
        });

        // Al girar la pantalla la actividad se recrea: se recupera pista, posición y si sonaba
        int posicion = 0;
        boolean sonando = false;
        if (savedInstanceState != null) {
            indice = savedInstanceState.getInt(KEY_INDICE, 0);
            posicion = savedInstanceState.getInt(KEY_POSICION, 0);
            sonando = savedInstanceState.getBoolean(KEY_SONANDO, false);
        }
        preparar(indice, sonando, posicion);
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_INDICE, indice);
        boolean hayPosicion = player != null
                && (estado == Estado.REPRODUCIENDO || estado == Estado.PAUSADO || estado == Estado.PREPARADO);
        outState.putInt(KEY_POSICION, hayPosicion ? player.getCurrentPosition() : 0);
        outState.putBoolean(KEY_SONANDO, estado == Estado.REPRODUCIENDO || reanudarAlVolver);
    }

    // Mueve el índice en la lista circular y carga la pista; si sonaba, sigue sonando
    private void cambiarPista(int paso) {
        boolean seguirSonando = estado == Estado.REPRODUCIENDO;
        erroresSeguidos = 0;
        indice = Math.floorMod(indice + paso, PISTAS.length);
        preparar(indice, seguirSonando, 0);
    }

    private void preparar(int pos, boolean autoReproducir, int posicionInicial) {
        liberar();
        indice = pos;
        actualizarTitulo();
        Uri uri = Uri.parse("android.resource://" + getPackageName() + "/" + PISTAS[pos]);
        player = new MediaPlayer();
        player.setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_MEDIA)
                .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                .build());
        player.setOnPreparedListener(mp -> {
            erroresSeguidos = 0;
            setEstado(Estado.PREPARADO);
            binding.seek.setMax(mp.getDuration());
            int inicio = Math.min(posicionInicial, mp.getDuration());
            if (inicio > 0) mp.seekTo(inicio);
            binding.seek.setProgress(inicio);
            binding.txtTiempo.setText(tiempo(inicio, mp.getDuration()));
            if (autoReproducir) reproducir();
        });
        player.setOnCompletionListener(mp -> {
            // Si onError devolviera false, Android llamaría también a este método:
            // no hay que tratar como «terminada» una pista que ya está en ERROR.
            if (estado == Estado.ERROR) return;
            setEstado(Estado.COMPLETADO);
            giro.pause();
            binding.btnPlayPausa.setText(R.string.play);
            // Paso automático a la siguiente pista (circular)
            erroresSeguidos = 0;
            handler.post(() -> {
                if (isFinishing() || isDestroyed()) return;
                indice = (indice + 1) % PISTAS.length;
                preparar(indice, true, 0);
            });
        });
        player.setOnErrorListener((mp, what, extra) -> {
            Log.e(TAG, "Error del reproductor: what=" + what + " extra=" + extra);
            errorEnPista(autoReproducir);
            return true;   // true = error gestionado (no se llama a onCompletion)
        });
        try {
            player.setDataSource(this, uri);
            setEstado(Estado.PREPARANDO);
            player.prepareAsync();            // no bloquea la interfaz: avisa en onPrepared
        } catch (IOException | RuntimeException e) {
            Log.e(TAG, "No se pudo abrir la pista", e);
            errorEnPista(autoReproducir);
        }
    }

    // Avisa de la pista dañada y salta a la siguiente sin cerrar la app
    private void errorEnPista(boolean autoReproducir) {
        setEstado(Estado.ERROR);
        giro.pause();
        erroresSeguidos++;
        if (erroresSeguidos >= PISTAS.length) {
            Toast.makeText(this, R.string.error_todas, Toast.LENGTH_LONG).show();
            return;
        }
        Toast.makeText(this, getString(R.string.error_pista, getString(TITULOS[indice])),
                Toast.LENGTH_LONG).show();
        // post(): no se libera el MediaPlayer dentro de su propio callback
        handler.post(() -> {
            if (isFinishing() || isDestroyed()) return;
            indice = (indice + 1) % PISTAS.length;
            preparar(indice, autoReproducir, 0);
        });
    }

    private void actualizarTitulo() {
        binding.txtPista.setText(getString(R.string.pista_actual,
                indice + 1, PISTAS.length, getString(TITULOS[indice])));
    }

    // seekTo() solo es válido en PREPARADO, REPRODUCIENDO, PAUSADO y COMPLETADO
    private boolean puedeSaltar() {
        return player != null && (estado == Estado.PREPARADO || estado == Estado.REPRODUCIENDO
                || estado == Estado.PAUSADO || estado == Estado.COMPLETADO);
    }

    private void reproducir() {
        player.start();
        setEstado(Estado.REPRODUCIENDO);
        binding.btnPlayPausa.setText(R.string.pausa);
        if (giro.isStarted()) giro.resume(); else giro.start();
    }

    private void pausar() {
        player.pause();
        setEstado(Estado.PAUSADO);
        binding.btnPlayPausa.setText(R.string.play);
        giro.pause();
    }

    private void liberar() {
        if (player != null) {
            player.release();
            player = null;
        }
        giro.cancel();
        binding.imgDisco.setRotation(0f);
        binding.btnPlayPausa.setText(R.string.play);
        binding.seek.setProgress(0);
        binding.txtTiempo.setText(R.string.tiempo_inicial);
        setEstado(Estado.INACTIVO);
    }

    private static String mmss(int ms) {
        return String.format(Locale.getDefault(), "%d:%02d", ms / 60000, ms / 1000 % 60);
    }

    private static String tiempo(int actualMs, int totalMs) {
        return mmss(actualMs) + " / " + mmss(totalMs);
    }

    @Override
    protected void onStart() {
        super.onStart();
        reanudarAlVolver = false;
        handler.post(actualizador);
    }

    @Override
    protected void onStop() {
        super.onStop();
        handler.removeCallbacks(actualizador);
        if (estado == Estado.REPRODUCIENDO) {
            reanudarAlVolver = true;   // onSaveInstanceState lo guarda para reanudar tras girar
            pausar();
        }
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        liberar();
        super.onDestroy();
    }
}
