package net.kdt.pojavlaunch.fragments;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.SeekBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.Architecture;
import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.prefs.screens.LauncherPreferenceFragment;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.function.IntConsumer;

/** Configurações fáceis (engrenagem), como no launcher de PC. Grava nas mesmas chaves do Pojav. */
public class PokeDragonSettingsFragment extends Fragment {
    public static final String TAG = "POKEDRAGON_SETTINGS";
    private static final int RAM_STEP = 128;
    private static final int[] RAM_PRESETS_GB = {1, 2, 3, 4, 6, 8};

    public PokeDragonSettingsFragment() {
        super(R.layout.fragment_pokedragon_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        // Mesmo limite da tela do Pojav: sobra memória para o celular respirar
        int deviceRam = Tools.getTotalDeviceMemory(requireContext());
        int maxRam = Architecture.is32BitsDevice() || deviceRam < 2048
                ? Math.min(1024, deviceRam)
                : deviceRam - (deviceRam < 3064 ? 800 : 1024);
        ((TextView) view.findViewById(R.id.ram_note)).setText(String.format(Locale.ROOT,
                "Seu celular tem %.1f GB · até %.1f GB podem ir para o jogo", deviceRam / 1024f, maxRam / 1024f));

        TextView ramValue = view.findViewById(R.id.ram_value);
        LinearLayout presets = view.findViewById(R.id.ram_presets);
        List<Button> presetButtons = new ArrayList<>();
        SeekBar ramSeek = bindSeek(view.findViewById(R.id.ram_seek), RAM_STEP, maxRam, RAM_STEP,
                LauncherPreferences.PREF_RAM_ALLOCATION, "allocation", mb -> {
                    ramValue.setText(String.format(Locale.ROOT, "%.1f GB", mb / 1024f));
                    for (Button b : presetButtons) b.setSelected((int) b.getTag() == mb);
                });
        for (int gb : RAM_PRESETS_GB) {
            if (gb * 1024 > maxRam) break;
            Button b = new Button(requireContext(), null, 0, R.style.PokeDragon_Chip);
            b.setText(gb + " GB");
            b.setTag(gb * 1024);
            b.setSelected(gb * 1024 == LauncherPreferences.PREF_RAM_ALLOCATION);
            b.setOnClickListener(v -> ramSeek.setProgress((gb * 1024 - RAM_STEP) / RAM_STEP));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1);
            if (!presetButtons.isEmpty()) lp.setMarginStart(dp(6));
            presets.addView(b, lp);
            presetButtons.add(b);
        }

        TextView resValue = view.findViewById(R.id.res_value);
        bindSeek(view.findViewById(R.id.res_seek), 25, 100, 5,
                Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100), "resolutionRatio",
                pct -> resValue.setText(pct + "%"));

        TextView buttonsValue = view.findViewById(R.id.buttons_value);
        bindSeek(view.findViewById(R.id.buttons_seek), 80, 250, 5,
                Math.round(LauncherPreferences.PREF_BUTTONSIZE), "buttonscale",
                pct -> buttonsValue.setText(pct + "%"));

        view.findViewById(R.id.edit_controls_button).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        view.findViewById(R.id.advanced_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), LauncherPreferenceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null));
    }

    /** SeekBar de min a max em passos; grava a preferência a cada mudança e avisa a tela. */
    private SeekBar bindSeek(SeekBar seek, int min, int max, int step, int value, String key, IntConsumer onValue) {
        seek.setMax((max - min) / step);
        int clamped = Math.max(min, Math.min(max, value));
        seek.setProgress((clamped - min) / step);
        onValue.accept(clamped); // mostra o valor salvo de verdade, mesmo fora do passo da barra
        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar s, int progress, boolean fromUser) {
                int v = min + progress * step;
                onValue.accept(v);
                LauncherPreferences.DEFAULT_PREF.edit().putInt(key, v).apply();
                LauncherPreferences.loadPreferences(requireContext());
            }
            @Override public void onStartTrackingTouch(SeekBar s) {}
            @Override public void onStopTrackingTouch(SeekBar s) {}
        });
        return seek;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }
}
