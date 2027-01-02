package net.kdt.pojavlaunch.pokedragon;

import android.os.SystemClock;
import android.view.View;
import android.widget.TextView;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;

import java.io.File;
import java.io.IOException;

/** Enquanto os mods carregam o jogo ainda não desenha nada: sem aviso, a tela preta parece travada. */
public final class Carregando {
    private Carregando() {}

    /** Mostra a etapa e o tempo até a primeira imagem do jogo. O latestlog.txt já tem de ter sido recomeçado (Logger.begin). */
    public static void mostrar(TextView aviso, File log) {
        long inicio = SystemClock.elapsedRealtime();
        aviso.setVisibility(View.VISIBLE);
        aviso.post(new Runnable() {
            @Override
            public void run() {
                int etapa = aviso.isAttachedToWindow() && !desenhou() ? etapa(log) : 0;
                if (etapa == 0) {
                    aviso.setVisibility(View.GONE);
                    return;
                }
                long s = (SystemClock.elapsedRealtime() - inicio) / 1000;
                aviso.setText(aviso.getContext().getString(R.string.pokedragon_carregando,
                        aviso.getContext().getString(etapa), s / 60, s % 60));
                aviso.postDelayed(this, 1000);
            }
        });
    }

    /** Está em egl_bridge.c. */
    private static native boolean desenhou();

    /** 0 = o registro não pode ser lido: o aviso sai. */
    private static int etapa(File log) {
        try {
            String texto = Tools.read(log);
            if (texto.contains("Backend library: LWJGL")) return R.string.pokedragon_etapa_abrindo;
            if (texto.contains("Launching Cobblemon")) return R.string.pokedragon_etapa_cobblemon;
            if (texto.contains("Vanilla bootstrap took")) return R.string.pokedragon_etapa_minecraft;
            return R.string.pokedragon_etapa_mods;
        } catch (IOException e) {
            return 0;
        }
    }
}
