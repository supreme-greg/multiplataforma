package es.prometeo.pmdm.ud3.p3;

import android.net.Uri;
import android.os.Bundle;
import android.util.Log;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.media3.common.C;
import androidx.media3.common.MediaItem;
import androidx.media3.common.MediaMetadata;
import androidx.media3.common.MimeTypes;
import androidx.media3.common.PlaybackException;
import androidx.media3.common.Player;
import androidx.media3.exoplayer.ExoPlayer;
import androidx.recyclerview.widget.LinearLayoutManager;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import es.prometeo.pmdm.ud3.p3.databinding.ActivityMainBinding;

/**
 * P3 · Vídeo con Media3 ExoPlayer.
 * - Nivel 1: PlayerView que reproduce video_prueba.mp4 (res/raw) nada más abrir la app.
 * - Nivel 2: lista con vídeo local y en red, botones Anterior/Siguiente y estado en español.
 * - Reto: subtítulos VTT, error comprensible con botón Reintentar y posición conservada al girar.
 * El reproductor se crea en onStart() y se libera en onStop().
 */
public class MainActivity extends AppCompatActivity {

    private static final String TAG = "P3";
    private static final String URL_RED = "https://storage.googleapis.com/exoplayer-test-media-0/BigBuckBunny_320x180.mp4";

    private static final String KEY_INDICE = "indice";
    private static final String KEY_POSICION = "posicion";
    private static final String KEY_REPRODUCIENDO = "reproduciendo";

    private ActivityMainBinding binding;
    private ExoPlayer player;
    private VideoAdapter adaptador;

    // Lo que hay que recordar para continuar donde se quedó (también al girar la pantalla)
    private int indice = 0;
    private long posicion = 0L;
    private boolean reproducirAlVolver = true;

    private final Player.Listener escucha = new Player.Listener() {
        @Override
        public void onPlaybackStateChanged(int playbackState) {
            switch (playbackState) {
                case Player.STATE_IDLE:
                    mostrarEstado(R.string.estado_inactivo, "IDLE");
                    break;
                case Player.STATE_BUFFERING:
                    ocultarError();
                    mostrarEstado(R.string.estado_cargando, "BUFFERING");
                    break;
                case Player.STATE_READY:
                    ocultarError();
                    mostrarEstado(R.string.estado_listo, "READY");
                    break;
                case Player.STATE_ENDED:
                    mostrarEstado(R.string.estado_terminado, "ENDED");
                    break;
                default:
                    break;
            }
            actualizarBotones();
        }

        @Override
        public void onIsPlayingChanged(boolean isPlaying) {
            Log.d(TAG, "¿Reproduciendo? " + isPlaying);
        }

        @Override
        public void onMediaItemTransition(@Nullable MediaItem mediaItem, int reason) {
            binding.txtTitulo.setText(mediaItem != null ? mediaItem.mediaMetadata.title : "");
            if (player != null) adaptador.seleccionar(player.getCurrentMediaItemIndex());
            actualizarBotones();
        }

        @Override
        public void onPlayerError(@NonNull PlaybackException error) {
            Log.e(TAG, "Error de reproducción: " + error.getErrorCodeName(), error);
            binding.txtError.setText(mensajeDeError(error));
            binding.panelError.setVisibility(View.VISIBLE);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        if (savedInstanceState != null) {   // la actividad se recreó (p. ej. al girar)
            indice = savedInstanceState.getInt(KEY_INDICE, 0);
            posicion = savedInstanceState.getLong(KEY_POSICION, 0L);
            reproducirAlVolver = savedInstanceState.getBoolean(KEY_REPRODUCIENDO, true);
        }

        List<String> titulos = new ArrayList<>(Arrays.asList(
                getString(R.string.titulo_local), getString(R.string.titulo_red)));
        adaptador = new VideoAdapter(titulos, pos -> {
            if (player != null) player.seekTo(pos, 0L);
        });
        adaptador.seleccionar(indice);
        binding.listaVideos.setLayoutManager(new LinearLayoutManager(this));
        binding.listaVideos.setAdapter(adaptador);

        binding.btnAnterior.setOnClickListener(v -> { if (player != null) player.seekToPreviousMediaItem(); });
        binding.btnSiguiente.setOnClickListener(v -> { if (player != null) player.seekToNextMediaItem(); });
        binding.btnReintentar.setOnClickListener(v -> reintentar());
    }

    @Override
    protected void onStart() {
        super.onStart();
        iniciarReproductor();
    }

    @Override
    protected void onStop() {
        super.onStop();
        liberarReproductor();
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        guardarEstado();   // antes de API 28 se llama antes de onStop(), con el reproductor vivo
        outState.putInt(KEY_INDICE, indice);
        outState.putLong(KEY_POSICION, posicion);
        outState.putBoolean(KEY_REPRODUCIENDO, reproducirAlVolver);
    }

    private void iniciarReproductor() {
        String paquete = "android.resource://" + getPackageName() + "/";

        // Subtítulos VTT que acompañan al vídeo local (res/raw/subtitulos_es.vtt)
        MediaItem.SubtitleConfiguration subtitulos = new MediaItem.SubtitleConfiguration
                .Builder(Uri.parse(paquete + R.raw.subtitulos_es))
                .setMimeType(MimeTypes.TEXT_VTT)
                .setLanguage("es")
                .setLabel("Español")
                .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                .build();

        MediaItem local = new MediaItem.Builder()
                .setUri(paquete + R.raw.video_prueba)
                .setSubtitleConfigurations(Arrays.asList(subtitulos))
                .setMediaMetadata(new MediaMetadata.Builder().setTitle(getString(R.string.titulo_local)).build())
                .build();
        MediaItem red = new MediaItem.Builder()
                .setUri(URL_RED)
                .setMediaMetadata(new MediaMetadata.Builder().setTitle(getString(R.string.titulo_red)).build())
                .build();

        player = new ExoPlayer.Builder(this).build();
        binding.playerView.setPlayer(player);
        player.addListener(escucha);
        player.setMediaItems(Arrays.asList(local, red), indice, posicion);
        player.setPlayWhenReady(reproducirAlVolver);
        player.prepare();                               // IDLE › BUFFERING › READY
        binding.txtTitulo.setText(indice == 0 ? R.string.titulo_local : R.string.titulo_red);
        adaptador.seleccionar(indice);
        actualizarBotones();
    }

    private void liberarReproductor() {
        guardarEstado();
        if (player != null) {
            player.removeListener(escucha);
            player.release();                           // libera decodificadores: ¡imprescindible!
            player = null;
        }
        binding.playerView.setPlayer(null);
    }

    private void guardarEstado() {
        if (player != null) {
            indice = player.getCurrentMediaItemIndex();
            posicion = player.getCurrentPosition();
            reproducirAlVolver = player.getPlayWhenReady();
        }
    }

    /** Tras un error el reproductor queda en IDLE: basta con volver a llamar a prepare(). */
    private void reintentar() {
        if (player == null) return;
        ocultarError();
        player.prepare();
        player.play();
    }

    private void mostrarEstado(int textoRes, String nombreLog) {
        binding.txtEstado.setText(getString(R.string.estado, getString(textoRes)));
        Log.d(TAG, "Estado › " + nombreLog + " (" + getString(textoRes) + ")");
    }

    private void ocultarError() {
        binding.panelError.setVisibility(View.GONE);
    }

    private void actualizarBotones() {
        boolean hayPlayer = player != null;
        binding.btnAnterior.setEnabled(hayPlayer && player.hasPreviousMediaItem());
        binding.btnSiguiente.setEnabled(hayPlayer && player.hasNextMediaItem());
    }

    private String mensajeDeError(PlaybackException error) {
        switch (error.errorCode) {
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED:
            case PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT:
                return getString(R.string.error_red);
            case PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS:
            case PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND:
            case PlaybackException.ERROR_CODE_IO_INVALID_HTTP_CONTENT_TYPE:
                return getString(R.string.error_servidor);
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_MALFORMED:
            case PlaybackException.ERROR_CODE_PARSING_CONTAINER_UNSUPPORTED:
            case PlaybackException.ERROR_CODE_DECODER_INIT_FAILED:
            case PlaybackException.ERROR_CODE_DECODING_FORMAT_UNSUPPORTED:
                return getString(R.string.error_formato);
            default:
                return getString(R.string.error_generico);
        }
    }
}
