package pro.sketchware.fragments.settings.appearance;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import pro.sketchware.R;
import pro.sketchware.databinding.FragmentSettingsAppearanceBinding;
import pro.sketchware.editor.BaseEditorFragment;
import pro.sketchware.utility.theme.ThemeManager;

public class SettingsAppearanceFragment extends BaseEditorFragment {
    private FragmentSettingsAppearanceBinding binding;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSettingsAppearanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupToolbar();
        renderThemeCards();

        View content = binding.content;
        int left = content.getPaddingLeft();
        int top = content.getPaddingTop();
        int right = content.getPaddingRight();
        int bottom = content.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top, right + bars.right, bottom + bars.bottom);
            return insets;
        });
    }

    private void setupToolbar() {
        binding.toolbar.setNavigationOnClickListener(v -> {
            if (requireActivity().getSupportFragmentManager().getBackStackEntryCount() > 0) {
                requireActivity().getSupportFragmentManager().popBackStack();
            } else {
                requireActivity().getOnBackPressedDispatcher().onBackPressed();
            }
        });

        View appBar = binding.appBarLayout;
        int left = appBar.getPaddingLeft();
        int top = appBar.getPaddingTop();
        int right = appBar.getPaddingRight();
        int bottom = appBar.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(appBar, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom);
            return insets;
        });
    }

    private void renderThemeCards() {
        binding.themeContainer.removeAllViews();
        int selectedTheme = ThemeManager.getCurrentTheme(requireContext());
        for (int theme : ThemeManager.THEMES) {
            ThemePreviewCard card = new ThemePreviewCard(requireContext(), theme,
                    getString(ThemeManager.labelFor(theme)),
                    getString(ThemeManager.descriptionFor(theme)),
                    theme == selectedTheme, v -> selectTheme(theme));
            card.setSelectedState(theme == selectedTheme);
            binding.themeContainer.addView(card);
        }
    }

    private void selectTheme(int theme) {
        int previous = ThemeManager.getCurrentTheme(requireContext());
        if (previous == theme) {
            return;
        }
        boolean nightModeChanged = ThemeManager.nightModeFor(previous)
                != ThemeManager.nightModeFor(theme);
        ThemeManager.applyTheme(requireContext(), theme);
        renderThemeCards();
        Toast.makeText(requireContext(), getString(R.string.settings_theme_applied,
                getString(ThemeManager.labelFor(theme))), Toast.LENGTH_SHORT).show();
        if (!nightModeChanged) {
            requireActivity().recreate();
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
