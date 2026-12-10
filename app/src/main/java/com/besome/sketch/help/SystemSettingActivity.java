package com.besome.sketch.help;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.BaseTransientBottomBar;
import com.google.android.material.snackbar.Snackbar;

import mod.hey.studios.util.Helper;
import pro.sketchware.R;
import pro.sketchware.diagnostics.DiagnosticsActivity;
import pro.sketchware.databinding.PreferenceActivityBinding;
import pro.sketchware.utility.TranslationFunction;

public class SystemSettingActivity extends BaseAppCompatActivity {
    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        var binding = PreferenceActivityBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        binding.topAppBar.setTitle(Helper.getResString(R.string.main_drawer_title_system_settings));
        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        getSupportFragmentManager().beginTransaction()
                .replace(binding.fragmentContainer.getId(), new PreferenceFragment())
                .commit();

        {
            View view1 = binding.appBarLayout;
            int left = view1.getPaddingLeft();
            int top = view1.getPaddingTop();
            int right = view1.getPaddingRight();
            int bottom = view1.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view1, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(left + insets.left, top + insets.top, right + insets.right, bottom);
                return i;
            });
        }

        {
            View view1 = binding.fragmentContainer;
            int left = view1.getPaddingLeft();
            int top = view1.getPaddingTop();
            int right = view1.getPaddingRight();
            int bottom = view1.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view1, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(left + insets.left, top, right + insets.right, bottom + insets.bottom);
                return i;
            });
        }
    }

    public static class PreferenceFragment extends PreferenceFragmentCompat {
        @Override
        public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
            getPreferenceManager().setSharedPreferencesName("P12");
            setPreferencesFromResource(R.xml.preferences_system_settings, rootKey);
            Preference diagnostics = findPreference("diagnostics_open");
            if (diagnostics != null) {
                diagnostics.setOnPreferenceClickListener(preference -> {
                    startActivity(new Intent(requireContext(), DiagnosticsActivity.class));
                    return true;
                });
            }

            for (String key : new String[]{"P12I0", "P12I2"}) {
                SwitchPreferenceCompat switchPreference = findPreference(key);
                if (switchPreference != null) {
                    switchPreference.setOnPreferenceChangeListener((preference, newValue) -> {
                        Snackbar.make(requireView(), R.string.settings_saved,
                                BaseTransientBottomBar.LENGTH_SHORT).show();
                        return true;
                    });
                }
            }

            Preference reset = findPreference("reset-system-settings");
            if (reset != null) {
                reset.setOnPreferenceClickListener(preference -> {
                    new pro.sketchware.ui.LuxeDialogBuilder(requireContext())
                            .setTitle(R.string.settings_reset_system_settings)
                            .setMessage(R.string.settings_reset_system_settings_description)
                            .setNegativeButton(R.string.common_word_cancel, null)
                            .setPositiveButton(R.string.settings_reset_system_settings, (dialog, which) -> {
                                getPreferenceManager().getSharedPreferences().edit().clear().apply();
                                Toast.makeText(requireContext(), R.string.settings_system_reset_done,
                                        Toast.LENGTH_SHORT).show();
                                requireActivity().recreate();
                            })
                            .show();
                    return true;
                });
            }
        }
    }
}
