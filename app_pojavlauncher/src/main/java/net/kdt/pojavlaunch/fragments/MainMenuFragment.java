package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.openPath;
import static net.kdt.pojavlaunch.Tools.shareLog;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcVersionSpinner;

import androidx.appcompat.app.AlertDialog;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.pokedragon.PokeDragon;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import java.io.File;
import java.io.IOException;

public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";

    private mcVersionSpinner mVersionSpinner;

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        Button mNewsButton = view.findViewById(R.id.news_button);
        Button mDiscordButton = view.findViewById(R.id.discord_button);
        Button mCustomControlButton = view.findViewById(R.id.custom_control_button);
        Button mInstallJarButton = view.findViewById(R.id.install_jar_button);
        Button mShareLogsButton = view.findViewById(R.id.share_logs_button);
        Button mOpenDirectoryButton = view.findViewById(R.id.open_files_button);

        ImageButton mEditProfileButton = view.findViewById(R.id.edit_profile_button);
        Button mPlayButton = view.findViewById(R.id.play_button);
        mVersionSpinner = view.findViewById(R.id.mc_version_spinner);

        mNewsButton.setText("Site");
        mNewsButton.setOnClickListener(v -> Tools.openURL(requireActivity(), PokeDragon.WEBSITE_URL));
        mDiscordButton.setOnClickListener(v -> Tools.openURL(requireActivity(), PokeDragon.DISCORD_URL));
        Button mModpackButton = view.findViewById(R.id.modpack_button);
        updateModpackLabel(mModpackButton);
        mModpackButton.setOnClickListener(v -> chooseModpack(mModpackButton));
        mCustomControlButton.setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        mInstallJarButton.setOnClickListener(v -> runInstallerWithConfirmation(false));
        mInstallJarButton.setOnLongClickListener(v->{
            runInstallerWithConfirmation(true);
            return true;
        });
        mEditProfileButton.setOnClickListener(v -> mVersionSpinner.openProfileEditor(requireActivity()));

        // Jogar sempre prepara o modpack do servidor antes de abrir
        mPlayButton.setOnClickListener(v -> {
            if (ProgressKeeper.getTaskCount() > 0) {
                Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
                return;
            }
            String modpack = PokeDragon.selectedModpack();
            PojavApplication.sExecutorService.execute(() -> {
                try {
                    PokeDragon.prepare(modpack);
                    Tools.runOnUiThread(() -> {
                        mVersionSpinner.reloadProfiles();
                        ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
                    });
                } catch (IOException e) {
                    Tools.showErrorRemote(e);
                }
            });
        });

        mShareLogsButton.setOnClickListener((v) -> shareLog(requireContext()));

        mOpenDirectoryButton.setOnClickListener((v)-> openPath(v.getContext(), getCurrentProfileDirectory(), false));


        mNewsButton.setOnLongClickListener((v)->{
            Tools.swapFragment(requireActivity(), GamepadMapperFragment.class, GamepadMapperFragment.TAG, null);
            return true;
        });
    }

    private File getCurrentProfileDirectory() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null);
        if(!Tools.isValidString(currentProfile)) return new File(Tools.DIR_GAME_NEW);
        LauncherProfiles.load();
        MinecraftProfile profileObject = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if(profileObject == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObject);
    }

    private static final String[] MODPACK_KEYS = {"lite", "normal"};
    private static final String[] MODPACK_NAMES = {"Mobile (recomendado)", "Normal (celular forte)"};

    private void updateModpackLabel(Button button) {
        int i = "normal".equals(PokeDragon.selectedModpack()) ? 1 : 0;
        button.setText("Modpack: " + MODPACK_NAMES[i]);
    }

    private void chooseModpack(Button button) {
        int current = "normal".equals(PokeDragon.selectedModpack()) ? 1 : 0;
        new AlertDialog.Builder(requireContext())
                .setTitle("Escolha o modpack")
                .setSingleChoiceItems(MODPACK_NAMES, current, (dialog, which) -> {
                    LauncherPreferences.DEFAULT_PREF.edit().putString(PokeDragon.PREF_MODPACK, MODPACK_KEYS[which]).apply();
                    updateModpackLabel(button);
                    dialog.dismiss();
                })
                .show();
    }

    @Override
    public void onResume() {
        super.onResume();
        mVersionSpinner.reloadProfiles();
    }

    private void runInstallerWithConfirmation(boolean isCustomArgs) {
        if (ProgressKeeper.getTaskCount() == 0)
            Tools.installMod(requireActivity(), isCustomArgs);
        else
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
    }
}
