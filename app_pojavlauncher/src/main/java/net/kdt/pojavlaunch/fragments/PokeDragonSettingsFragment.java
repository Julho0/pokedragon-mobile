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
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.LauncherActivity;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.pokedragon.PokeDragon;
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
    private static final int[] RAM_PRESETS_GB = {1, 2, 3, 4, 6, 8, 12};

    public PokeDragonSettingsFragment() {
        super(R.layout.fragment_pokedragon_settings);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        int deviceRam = Tools.getTotalDeviceMemory(requireContext());
        int freeRam = Tools.getFreeDeviceMemory(requireContext());
        int maxRam = PokeDragon.maxRamMb(requireContext());
        int minRam = Math.min(maxRam, PokeDragon.minRamMb(requireContext()) / RAM_STEP * RAM_STEP);
        ((TextView) view.findViewById(R.id.ram_note)).setText(String.format(Locale.ROOT,
                "Seu celular tem %.1f GB · livre agora %.1f GB · máximo %.1f GB",
                deviceRam / 1024f, freeRam / 1024f, maxRam / 1024f));

        int bestRam = Math.min(maxRam, LauncherPreferences.findBestRAMAllocation(requireContext())) / RAM_STEP * RAM_STEP;

        TextView ramValue = view.findViewById(R.id.ram_value);
        TextView ramWarning = view.findViewById(R.id.ram_warning);
        LinearLayout presets = view.findViewById(R.id.ram_presets);
        List<Button> presetButtons = new ArrayList<>();
        SeekBar ramSeek = bindSeek(view.findViewById(R.id.ram_seek), minRam, maxRam, RAM_STEP,
                LauncherPreferences.PREF_RAM_ALLOCATION, "allocation", mb -> {
                    ramValue.setText(String.format(Locale.ROOT, "%.1f GB", mb / 1024f));
                    ramWarning.setVisibility(mb > freeRam && mb > bestRam ? View.VISIBLE : View.GONE);
                    for (Button b : presetButtons) b.setSelected((int) b.getTag() == mb);
                });
        int topMb = minRam + ramSeek.getMax() * RAM_STEP; // o maior valor que a barra alcança
        addPreset(presets, presetButtons, "Ideal", bestRam, minRam, ramSeek);
        for (int gb : RAM_PRESETS_GB) {
            if (gb * 1024 >= topMb) break;
            if (gb * 1024 >= minRam && gb * 1024 != bestRam) addPreset(presets, presetButtons, gb + " GB", gb * 1024, minRam, ramSeek);
        }
        addPreset(presets, presetButtons, "Máximo", topMb, minRam, ramSeek);

        TextView resValue = view.findViewById(R.id.res_value);
        bindSeek(view.findViewById(R.id.res_seek), 25, 100, 5,
                Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100), "resolutionRatio",
                pct -> resValue.setText(pct + "%"));

        TextView buttonsValue = view.findViewById(R.id.buttons_value);
        bindSeek(view.findViewById(R.id.buttons_seek), 80, 250, 5,
                Math.round(LauncherPreferences.PREF_BUTTONSIZE), "buttonscale",
                pct -> buttonsValue.setText(pct + "%"));

        SwitchCompat autoJoin = view.findViewById(R.id.auto_join_switch);
        autoJoin.setChecked(LauncherPreferences.DEFAULT_PREF.getBoolean(PokeDragon.PREF_AUTO_JOIN, false));
        autoJoin.setOnCheckedChangeListener((b, on) ->
                LauncherPreferences.DEFAULT_PREF.edit().putBoolean(PokeDragon.PREF_AUTO_JOIN, on).apply());

        SwitchCompat normalPack = view.findViewById(R.id.modpack_normal_switch);
        normalPack.setChecked(LauncherPreferences.DEFAULT_PREF.getBoolean(PokeDragon.PREF_MODPACK_NORMAL, false));
        normalPack.setOnCheckedChangeListener((b, on) -> {
            LauncherPreferences.DEFAULT_PREF.edit().putBoolean(PokeDragon.PREF_MODPACK_NORMAL, on).apply();
            LauncherPreferences.loadPreferences(requireContext()); // cada modpack tem sua memória padrão
        });

        view.findViewById(R.id.edit_controls_button).setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        view.findViewById(R.id.advanced_button).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), LauncherPreferenceFragment.class, LauncherActivity.SETTING_FRAGMENT_TAG, null));
    }

    private void addPreset(LinearLayout row, List<Button> buttons, String label, int mb, int min, SeekBar seek) {
        Button b = new Button(requireContext(), null, 0, R.style.PokeDragon_Chip);
        b.setText(label);
        b.setTag(mb);
        b.setSelected(mb == LauncherPreferences.PREF_RAM_ALLOCATION);
        b.setOnClickListener(v -> seek.setProgress((mb - min) / RAM_STEP));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(40), 1);
        if (!buttons.isEmpty()) lp.setMarginStart(dp(6));
        row.addView(b, lp);
        buttons.add(b);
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
