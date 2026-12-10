package pro.sketchware.fragments.settings.buttons;

import android.content.Context;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.preference.ListPreference;
import androidx.preference.Preference;
import androidx.preference.PreferenceFragmentCompat;
import androidx.preference.SwitchPreferenceCompat;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import pro.sketchware.R;
import pro.sketchware.utility.theme.ButtonStyleManager;

public class ButtonSettingsFragment extends PreferenceFragmentCompat {

    @Override
    public void onCreatePreferences(@Nullable Bundle savedInstanceState, @Nullable String rootKey) {
        setPreferencesFromResource(R.xml.preferences_buttons, rootKey);

        ListPreference shape = findPreference("button_shape");
        if (shape != null) {
            shape.setValue(String.valueOf(ButtonStyleManager.getShape(requireContext())));
            shape.setSummaryProvider(ListPreference.SimpleSummaryProvider.getInstance());
            shape.setOnPreferenceChangeListener((preference, newValue) -> {
                ButtonStyleManager.setShape(requireContext(),
                        Integer.parseInt(String.valueOf(newValue)));
                Toast.makeText(requireContext(), R.string.settings_saved,
                        Toast.LENGTH_SHORT).show();
                requireActivity().recreate();
                return true;
            });
        }

        bindSwitch("buttons_enabled", ButtonStyleManager.areButtonsEnabled(requireContext()),
                ButtonStyleManager::setButtonsEnabled);
        bindSwitch("show_text_buttons", ButtonStyleManager.areTextButtonsVisible(requireContext()),
                ButtonStyleManager::setTextButtonsVisible);
        bindSwitch("show_icon_buttons", ButtonStyleManager.areIconButtonsVisible(requireContext()),
                ButtonStyleManager::setIconButtonsVisible);
        bindSwitch("show_fab_buttons", ButtonStyleManager.areFabButtonsVisible(requireContext()),
                ButtonStyleManager::setFabButtonsVisible);

        Preference preview = findPreference("buttons_preview");
        if (preview != null) {
            preview.setOnPreferenceClickListener(preference -> {
                showPreview();
                return true;
            });
        }

        Preference reset = findPreference("buttons_reset");
        if (reset != null) {
            reset.setOnPreferenceClickListener(preference -> {
                new pro.sketchware.ui.LuxeDialogBuilder(requireContext())
                        .setTitle(R.string.settings_buttons_reset_confirm_title)
                        .setMessage(R.string.settings_buttons_reset_confirm_message)
                        .setNegativeButton(R.string.common_word_cancel, null)
                        .setPositiveButton(R.string.common_word_reset, (dialog, which) -> {
                            ButtonStyleManager.reset(requireContext());
                            ButtonStyleManager.applyVisibility(requireActivity());
                            Toast.makeText(requireContext(), R.string.settings_buttons_reset_done,
                                    Toast.LENGTH_SHORT).show();
                            requireActivity().recreate();
                        })
                        .show();
                return true;
            });
        }
    }

    private void bindSwitch(String key, boolean checked, BooleanSetter setter) {
        SwitchPreferenceCompat preference = findPreference(key);
        if (preference == null) {
            return;
        }
        preference.setChecked(checked);
        preference.setOnPreferenceChangeListener((p, newValue) -> {
            setter.set(requireContext(), (Boolean) newValue);
            ButtonStyleManager.applyVisibility(requireActivity());
            return true;
        });
    }

    private void showPreview() {
        View content = getLayoutInflater().inflate(R.layout.dialog_button_preview, null);
        new pro.sketchware.ui.LuxeDialogBuilder(requireContext())
                .setTitle(R.string.settings_buttons_preview_title)
                .setView(content)
                .setPositiveButton(R.string.common_word_close, null)
                .show();
    }

    private interface BooleanSetter {
        void set(Context context, boolean value);
    }
}
