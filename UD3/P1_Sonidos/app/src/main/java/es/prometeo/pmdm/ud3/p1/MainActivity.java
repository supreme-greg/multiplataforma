package es.prometeo.pmdm.ud3.p1;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.media.SoundPool;
import android.os.Bundle;
import android.util.Log;
import android.widget.SeekBar;

import androidx.appcompat.app.AppCompatActivity;

import es.prometeo.pmdm.ud3.p1.databinding.ActivityMainBinding;

/**
 * Demo P1 · Dos formas de hacer sonar audio en Android.
 *  - SoundPool: efectos cortos que se cargan una vez en memoria y suenan al instante.
 *  - MediaPlayer: pistas largas (música) que se leen poco a poco desde el archivo.
 *
 * Ciclo de vida: los recursos de audio se CREAN en onStart() y se LIBERAN en onStop(),
 * de modo que la app solo los retiene mientras es visible.
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "P1";
    private static final String KEY_POSICION = "posicion_musica";

    // Velocidad de los efectos: SeekBar 0..15 -> 0,5x .. 2,0x (pasos de 0,1)
    private static final float VELOCIDAD_MIN = 0.5f;
    private static final float VELOCIDAD_PASO = 0.1f;

    private ActivityMainBinding binding;

    // ---- SoundPool (efectos) ----
    private SoundPool soundPool;
    private int idBeep, idBoing, idTambor;
    private int efectosListos = 0;

    // ---- MediaPlayer (música) ----
    private MediaPlayer musica;
    private int posicionGuardada = 0;   // posición (ms) que se recupera al recrear el reproductor

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {
            posicionGuardada = savedInstanceState.getInt(KEY_POSICION, 0);
        }

        // Los tres efectos usan el MISMO SoundPool; la velocidad y el silencio se leen al pulsar
        binding.btnBeep.setOnClickListener(v -> sonar(idBeep));
        binding.btnBoing.setOnClickListener(v -> sonar(idBoing));
        binding.btnTambor.setOnClickListener(v -> sonar(idTambor));

        // Música: un único botón alterna Play/Pausa
        binding.btnPlayPausa.setOnClickListener(v -> alternarMusica());

        // Volumen de la música 0–100 con porcentaje
        binding.seekVolumen.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                binding.txtVolumen.setText(getString(R.string.volumen_porcentaje, progress));
                aplicarVolumenMusica();
            }
        });

        // Reto: velocidad de los efectos 0,5x–2,0x
        binding.seekVelocidad.setOnSeekBarChangeListener(new SimpleSeekListener() {
            @Override
            public void onProgressChanged(SeekBar seekBar, int progress, boolean fromUser) {
                binding.txtVelocidad.setText(getString(R.string.velocidad_valor, velocidadActual()));
            }
        });

        // Reto: interruptor Silencio (afecta a efectos y a música)
        binding.switchSilencio.setOnCheckedChangeListener((b, activo) -> {
            Log.d(TAG, "Silencio › " + activo);
            aplicarVolumenMusica();
        });

        // Texto inicial (los listeners también lo actualizan si el sistema restaura los controles)
        binding.txtVolumen.setText(getString(R.string.volumen_porcentaje, binding.seekVolumen.getProgress()));
        binding.txtVelocidad.setText(getString(R.string.velocidad_valor, velocidadActual()));
    }

    // ------------------------------------------------------------------------------------
    // Ciclo de vida: crear en onStart(), liberar en onStop()
    // ------------------------------------------------------------------------------------

    @Override
    protected void onStart() {
        super.onStart();
        crearSoundPool();
        crearMusica();
    }

    @Override
    protected void onStop() {
        // Se guarda dónde íbamos y se libera todo: nada de audio nativo mientras la app no se ve
        if (musica != null) {
            posicionGuardada = musica.getCurrentPosition();
        }
        liberarMusica();
        liberarSoundPool();
        super.onStop();
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        super.onSaveInstanceState(outState);
        // Antes de API 28 se llama antes que onStop(): si el reproductor existe, se lee de él
        if (musica != null) posicionGuardada = musica.getCurrentPosition();
        outState.putInt(KEY_POSICION, posicionGuardada);
    }

    // ------------------------------------------------------------------------------------
    // SoundPool
    // ------------------------------------------------------------------------------------

    private void crearSoundPool() {
        // Se describe QUÉ tipo de sonido es (juego, efecto) con AudioAttributes
        AudioAttributes atributos = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        soundPool = new SoundPool.Builder()
                // Nº máximo de streams (reproducciones) SIMULTÁNEOS del pool. Con 3 botones y
                // 4 streams, pulsar varios a la vez o repetir uno se solapa sin cortar a otro.
                .setMaxStreams(4)
                .setAudioAttributes(atributos)
                .build();

        efectosListos = 0;
        setEfectosHabilitados(false);
        binding.txtEfectos.setText(R.string.efectos_cargando);

        // La carga es asíncrona: hay que esperar a que termine antes de reproducir
        soundPool.setOnLoadCompleteListener((pool, sampleId, status) -> {
            Log.d(TAG, "Efecto " + sampleId + " cargado (status=" + status + ")");
            if (status == 0) efectosListos++;
            binding.txtEfectos.setText(getString(R.string.efectos_listos, efectosListos));
            if (efectosListos == 3) setEfectosHabilitados(true);
        });
        idBeep = soundPool.load(this, R.raw.efecto_beep, 1);
        idBoing = soundPool.load(this, R.raw.efecto_boing, 1);
        idTambor = soundPool.load(this, R.raw.efecto_tambor, 1);
    }

    private void liberarSoundPool() {
        if (soundPool != null) {
            soundPool.release();
            soundPool = null;
        }
    }

    private void setEfectosHabilitados(boolean habilitados) {
        binding.btnBeep.setEnabled(habilitados);
        binding.btnBoing.setEnabled(habilitados);
        binding.btnTambor.setEnabled(habilitados);
    }

    /** play(id, volIzq, volDer, prioridad, repeticiones, velocidad) */
    private void sonar(int idEfecto) {
        if (soundPool == null) return;
        if (binding.switchSilencio.isChecked()) {
            Log.d(TAG, "Efecto omitido (silencio)");
            return;
        }
        soundPool.play(idEfecto, 1f, 1f, 1, 0, velocidadActual());
    }

    /** Convierte el progreso de la SeekBar (0..15) en velocidad (0,5..2,0). */
    private float velocidadActual() {
        return VELOCIDAD_MIN + binding.seekVelocidad.getProgress() * VELOCIDAD_PASO;
    }

    // ------------------------------------------------------------------------------------
    // MediaPlayer
    // ------------------------------------------------------------------------------------

    private void crearMusica() {
        // create() ya devuelve el reproductor PREPARADO
        musica = MediaPlayer.create(this, R.raw.pista1);
        if (musica == null) {
            Log.e(TAG, "No se pudo crear el MediaPlayer");
            binding.btnPlayPausa.setEnabled(false);
            return;
        }
        binding.btnPlayPausa.setEnabled(true);
        musica.setLooping(true);                 // música en bucle
        if (posicionGuardada > 0) musica.seekTo(posicionGuardada);
        aplicarVolumenMusica();
        mostrarMusica(false);                    // tras recrearlo siempre arranca en pausa
    }

    private void liberarMusica() {
        if (musica != null) {
            musica.release();     // libera el decodificador y la memoria nativa
            musica = null;
        }
    }

    private void alternarMusica() {
        if (musica == null) return;
        if (musica.isPlaying()) {
            musica.pause();
            mostrarMusica(false);
        } else {
            musica.start();
            mostrarMusica(true);
        }
    }

    private void aplicarVolumenMusica() {
        if (musica == null) return;
        float v = binding.switchSilencio.isChecked()
                ? 0f
                : binding.seekVolumen.getProgress() / 100f;
        musica.setVolume(v, v);
    }

    private void mostrarMusica(boolean sonando) {
        binding.btnPlayPausa.setText(sonando ? R.string.pausa : R.string.play);
        binding.txtMusica.setText(getString(R.string.musica_estado,
                getString(sonando ? R.string.estado_sonando : R.string.estado_en_pausa)));
        Log.d(TAG, "Música › " + (sonando ? "sonando" : "en pausa"));
    }

    @Override
    protected void onDestroy() {
        // Los recursos ya se liberaron en onStop(); aquí solo se suelta el binding
        binding = null;
        super.onDestroy();
    }

    /** SeekBar listener que solo obliga a implementar onProgressChanged. */
    private abstract static class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        @Override
        public void onStartTrackingTouch(SeekBar seekBar) { }

        @Override
        public void onStopTrackingTouch(SeekBar seekBar) { }
    }
}
