package net.kdt.pojavlaunch.fragments;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import net.kdt.pojavlaunch.R;
import net.kdt.pojavlaunch.Tools;
import net.kdt.pojavlaunch.extra.ExtraConstants;
import net.kdt.pojavlaunch.extra.ExtraCore;

import java.io.File;

/** Tela "Sua conta", como no launcher de PC: Microsoft ou só o nick, tudo na mesma tela. */
public class SelectAuthFragment extends Fragment {
    public static final String TAG = "AUTH_SELECT_FRAGMENT";

    public SelectAuthFragment(){
        super(R.layout.fragment_select_auth_method);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        EditText nick = view.findViewById(R.id.login_edit_email);
        view.findViewById(R.id.button_microsoft_authentication).setOnClickListener(v ->
                Tools.swapFragment(requireActivity(), MicrosoftLoginFragment.class, MicrosoftLoginFragment.TAG, null));
        view.findViewById(R.id.button_local_authentication).setOnClickListener(v -> loginOffline(nick));
        nick.setOnEditorActionListener((v, actionId, event) -> {
            if (actionId != EditorInfo.IME_ACTION_DONE) return false;
            loginOffline(nick);
            return true;
        });
    }

    private void loginOffline(EditText nick) {
        String name = nick.getText().toString().trim();
        if (!name.matches("[A-Za-z0-9_]{3,16}")) {
            nick.setError("Use de 3 a 16 letras, números ou _");
            return;
        }
        if (new File(Tools.DIR_ACCOUNT_NEW, name + ".json").exists()) {
            nick.setError("Essa conta já está no launcher");
            return;
        }
        ExtraCore.setValue(ExtraConstants.MOJANG_LOGIN_TODO, new String[]{name, ""});
        Tools.swapFragment(requireActivity(), MainMenuFragment.class, MainMenuFragment.TAG, null);
    }
}
