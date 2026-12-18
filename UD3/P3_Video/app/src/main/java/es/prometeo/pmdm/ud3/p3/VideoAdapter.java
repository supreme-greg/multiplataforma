package es.prometeo.pmdm.ud3.p3;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.List;

/** Lista sencilla de títulos; resalta el vídeo que se está reproduciendo. */
public class VideoAdapter extends RecyclerView.Adapter<VideoAdapter.Fila> {

    public interface OnVideoClick {
        void alPulsar(int posicion);
    }

    private final List<String> titulos;
    private final OnVideoClick escucha;
    private int seleccionado = 0;

    public VideoAdapter(List<String> titulos, OnVideoClick escucha) {
        this.titulos = titulos;
        this.escucha = escucha;
    }

    public void seleccionar(int nuevo) {
        if (nuevo == seleccionado) return;
        int anterior = seleccionado;
        seleccionado = nuevo;
        notifyItemChanged(anterior);
        notifyItemChanged(nuevo);
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View v = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_video, parent, false);
        return new Fila(v);
    }

    @Override
    public void onBindViewHolder(@NonNull Fila fila, int position) {
        fila.texto.setText(titulos.get(position));
        fila.texto.setSelected(position == seleccionado);
        fila.texto.setBackgroundColor(position == seleccionado ? 0x33E6945A : 0x00000000);
        fila.itemView.setOnClickListener(v -> {
            int pos = fila.getBindingAdapterPosition();
            if (pos != RecyclerView.NO_POSITION) escucha.alPulsar(pos);
        });
    }

    @Override
    public int getItemCount() {
        return titulos.size();
    }

    static class Fila extends RecyclerView.ViewHolder {
        final TextView texto;

        Fila(@NonNull View itemView) {
            super(itemView);
            texto = itemView.findViewById(R.id.txtItem);
        }
    }
}
