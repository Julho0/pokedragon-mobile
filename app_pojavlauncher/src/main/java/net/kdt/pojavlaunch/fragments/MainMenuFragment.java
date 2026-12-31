package net.kdt.pojavlaunch.fragments;

import static net.kdt.pojavlaunch.Tools.openPath;
import static net.kdt.pojavlaunch.Tools.shareLog;

import android.content.Intent;
import android.graphics.ImageDecoder;
import android.graphics.drawable.AnimatedImageDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.widget.SwitchCompat;
import androidx.fragment.app.Fragment;

import com.kdt.mcgui.mcAccountSpinner;

import net.kdt.pojavlaunch.CustomControlsActivity;
import net.kdt.pojavlaunch.PojavApplication;
import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;
import net.kdt.pojavlaunch.pokedragon.PokeDragon;
import net.kdt.pojavlaunch.pokedragon.ServerPing;
import net.kdt.pojavlaunch.prefs.LauncherPreferences;
import net.kdt.pojavlaunch.progresskeeper.ProgressKeeper;
import net.kdt.pojavlaunch.value.launcherprofiles.LauncherProfiles;
import net.kdt.pojavlaunch.value.launcherprofiles.MinecraftProfile;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.IOException;

/** Tela inicial do PokeDragon: modo Mobile fixo, e Jogar instala tudo o que falta antes de abrir o jogo. */
public class MainMenuFragment extends Fragment {
    public static final String TAG = "MainMenuFragment";
    private static final String NAME_PATTERN = "[A-Za-z0-9_]{3,16}";

    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private Button mPlayButton;
    private TextView mPlayTitle;
    private TextView mPlayInfo;
    private SwitchCompat mLeveSwitch;
    private String mModpackVersion;

    public MainMenuFragment(){
        super(R.layout.fragment_launcher);
    }

    /** O olho do dragão na logo se mexe do Android 9 para cima; antes disso (ou se falhar) fica a logo parada do layout. */
    private void animateLogo(ImageView logo) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return;
        try {
            Drawable viva = ImageDecoder.decodeDrawable(ImageDecoder.createSource(getResources(), R.drawable.pokedragon_logo_viva));
            logo.setImageDrawable(viva);
            if (viva instanceof AnimatedImageDrawable) ((AnimatedImageDrawable) viva).start();
        } catch (IOException e) {
            logo.setImageResource(R.drawable.pokedragon_logo);
        }
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        animateLogo(view.findViewById(R.id.pokedragon_logo));
        mPlayButton = view.findViewById(R.id.play_button);
        mPlayTitle = view.findViewById(R.id.play_title);
        mPlayInfo = view.findViewById(R.id.play_info);
        mLeveSwitch = view.findViewById(R.id.leve_switch);
        PokeDragon.leveDeFabrica(requireContext());
        mLeveSwitch.setChecked(PokeDragon.leve());
        mLeveSwitch.setOnCheckedChangeListener((b, on) -> {
            PokeDragon.setLeve(requireContext(), on);
            showPlayInfo();
        });

        view.findViewById(R.id.news_button).setOnClickListener(v -> Tools.openURL(requireActivity(), PokeDragon.WEBSITE_URL));
        view.findViewById(R.id.discord_button).setOnClickListener(v -> Tools.openURL(requireActivity(), PokeDragon.DISCORD_URL));
        view.findViewById(R.id.custom_control_button).setOnClickListener(v -> startActivity(new Intent(requireContext(), CustomControlsActivity.class)));
        view.findViewById(R.id.share_logs_button).setOnClickListener(v -> shareLog(requireContext()));
        view.findViewById(R.id.open_files_button).setOnClickListener(v -> openPath(v.getContext(), getCurrentProfileDirectory(), false));
        mPlayButton.setOnClickListener(v -> onPlay());

        loadManifestInfo(view);
    }

    private void onPlay() {
        if (ProgressKeeper.getTaskCount() > 0) {
            Toast.makeText(requireContext(), R.string.tasks_ongoing, Toast.LENGTH_LONG).show();
            return;
        }
        if (accountSpinner().getSelectedAccount() == null) askPlayerName();
        else prepareAndLaunch();
    }

    /** Primeira vez: só o nome do jogador (conta offline, como no launcher de PC). */
    private void askPlayerName() {
        EditText input = new EditText(requireContext());
        input.setHint("Seu nick no Minecraft");
        input.setSingleLine(true);
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(16)});
        LinearLayout box = new LinearLayout(requireContext());
        int pad = (int) (20 * getResources().getDisplayMetrics().density);
        box.setPadding(pad, pad / 2, pad, 0);
        box.addView(input, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        AlertDialog dialog = new AlertDialog.Builder(requireContext())
                .setTitle("Como você quer ser chamado?")
                .setMessage("De 3 a 16 letras, números ou _")
                .setView(box)
                .setPositiveButton("Jogar", null)
                .setNegativeButton(android.R.string.cancel, null)
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            String name = input.getText().toString().trim();
            if (!name.matches(NAME_PATTERN)) {
                input.setError("Use de 3 a 16 letras, números ou _");
                return;
            }
            dialog.dismiss();
            ExtraCore.setValue(ExtraConstants.MOJANG_LOGIN_TODO, new String[]{name, ""});
            prepareAndLaunch();
        }));
        dialog.show();
    }

    private void prepareAndLaunch() {
        setBusy(true, "Preparando o modpack…");
        PojavApplication.sExecutorService.execute(() -> {
            try {
                PokeDragon.prepare();
                mHandler.post(() -> launchWhenAccountReady(25));
            } catch (IOException e) {
                mHandler.post(() -> setBusy(false, null));
                Tools.showErrorRemote(e);
            }
        });
    }

    /** A conta nova é salva em outra thread; espera até ~5 s por ela antes de abrir o jogo. */
    private void launchWhenAccountReady(int triesLeft) {
        if (!isAdded()) return;
        if (accountSpinner().getSelectedAccount() == null && triesLeft > 0) {
            mHandler.postDelayed(() -> launchWhenAccountReady(triesLeft - 1), 200);
            return;
        }
        setBusy(false, null);
        // Daqui o Pojav baixa Minecraft, bibliotecas e Java 21 se faltar, e abre o jogo
        ExtraCore.setValue(ExtraConstants.LAUNCH_GAME, true);
    }

    private void setBusy(boolean busy, @Nullable String title) {
        mPlayButton.setEnabled(!busy);
        mLeveSwitch.setEnabled(!busy);
        mPlayTitle.setText(busy ? title : "Pronto para jogar");
    }

    private mcAccountSpinner accountSpinner() {
        return requireActivity().findViewById(R.id.account_spinner);
    }

    private void loadManifestInfo(View view) {
        PojavApplication.sExecutorService.execute(() -> {
            try {
                JSONObject m = PokeDragon.fetchManifest();
                String host = m.optString("serverHost");
                int port = m.optInt("serverPort", 25565);
                mHandler.post(() -> { if (isAdded()) showManifest(view, m); });
                int online = host.isEmpty() ? -1 : ServerPing.onlinePlayers(host, port);
                mHandler.post(() -> { if (isAdded()) showServer(view, online); });
            } catch (Exception e) {
                mHandler.post(() -> {
                    if (!isAdded()) return;
                    ((TextView) view.findViewById(R.id.server_status)).setText("Sem internet");
                    addText(view.findViewById(R.id.news_list), "Não deu para carregar as novidades.", 13, 0xFF4b5a53, false);
                });
            }
        });
    }

    private void showServer(View view, int online) {
        TextView status = view.findViewById(R.id.server_status);
        status.setText(online < 0 ? "Servidor offline"
                : "Servidor online · " + online + (online == 1 ? " jogador" : " jogadores"));
        GradientDrawable dot = (GradientDrawable) view.findViewById(R.id.server_dot).getBackground().mutate();
        dot.setColor(online < 0 ? 0xFFc9372c : 0xFF3fbf7f);
    }

    private void showPlayInfo() {
        if (mModpackVersion == null) return; // o manifesto ainda não chegou
        mPlayInfo.setText(String.format(java.util.Locale.ROOT, "%s v%s · %.1f GB · tela %d%%",
                "normal".equals(PokeDragon.modpack()) ? "Normal" : "Mobile", mModpackVersion,
                LauncherPreferences.PREF_RAM_ALLOCATION / 1024f, Math.round(LauncherPreferences.PREF_SCALE_FACTOR * 100)));
    }

    private void showManifest(View view, JSONObject m) {
        mModpackVersion = m.optString("modpackVersion");
        showPlayInfo();

        LinearLayout list = view.findViewById(R.id.news_list);
        JSONArray news = m.optJSONArray("news");
        for (int i = 0; news != null && i < news.length(); i++) {
            JSONObject n = news.optJSONObject(i);
            if (n == null) continue;
            TextView meta = addText(list, n.optString("tag") + "  " + n.optString("date"), 11, 0xFF66736c, false);
            meta.setTypeface(android.graphics.Typeface.MONOSPACE);
            if (i > 0) ((LinearLayout.LayoutParams) meta.getLayoutParams()).topMargin = dp(14);
            addText(list, n.optString("title"), 15, 0xFF18241f, true);
            addText(list, n.optString("summary"), 13, 0xFF4b5a53, false);
            String image = n.optString("image");
            if (image.startsWith("https://")) addImage(list, image);
        }
    }

    /** Imagem da novidade (vem do repositório do modpack no GitHub), igual ao launcher de PC. */
    private void addImage(LinearLayout parent, String url) {
        ImageView img = new ImageView(requireContext());
        img.setAdjustViewBounds(true);
        img.setScaleType(ImageView.ScaleType.FIT_CENTER);
        img.setBackgroundResource(R.drawable.pd_news_image);
        img.setClipToOutline(true);
        img.setVisibility(View.GONE);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(10);
        parent.addView(img, lp);
        PojavApplication.sExecutorService.execute(() -> {
            try (java.io.InputStream in = new java.net.URL(url).openStream()) {
                android.graphics.Bitmap bitmap = android.graphics.BitmapFactory.decodeStream(in);
                if (bitmap != null) mHandler.post(() -> { img.setImageBitmap(bitmap); img.setVisibility(View.VISIBLE); });
            } catch (IOException e) {
                // sem internet ou imagem fora do ar: a novidade fica só com o texto
            }
        });
    }

    private TextView addText(LinearLayout parent, String text, int sp, int color, boolean bold) {
        TextView t = new TextView(requireContext());
        t.setText(text);
        t.setTextSize(sp);
        t.setTextColor(color);
        if (bold) t.setTypeface(t.getTypeface(), android.graphics.Typeface.BOLD);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT);
        lp.topMargin = dp(2);
        parent.addView(t, lp);
        return t;
    }

    private int dp(int v) {
        return (int) (v * getResources().getDisplayMetrics().density);
    }

    private File getCurrentProfileDirectory() {
        String currentProfile = LauncherPreferences.DEFAULT_PREF.getString(LauncherPreferences.PREF_KEY_CURRENT_PROFILE, null);
        if(!Tools.isValidString(currentProfile)) return new File(Tools.DIR_GAME_NEW);
        LauncherProfiles.load();
        MinecraftProfile profileObject = LauncherProfiles.mainProfileJson.profiles.get(currentProfile);
        if(profileObject == null) return new File(Tools.DIR_GAME_NEW);
        return Tools.getGameDirPath(profileObject);
    }
}
