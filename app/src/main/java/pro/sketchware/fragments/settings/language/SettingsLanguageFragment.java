package pro.sketchware.fragments.settings.language;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.card.MaterialCardView;

import pro.sketchware.databinding.FragmentSettingsLanguageBinding;
import pro.sketchware.editor.BaseEditorFragment;
import pro.sketchware.utility.LanguageManager;
import pro.sketchware.utility.ThemeUtils;

public class SettingsLanguageFragment extends BaseEditorFragment {

    private FragmentSettingsLanguageBinding binding;
    private MaterialCardView[] languageCards;

    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, ViewGroup container, Bundle savedInstanceState) {
        binding = FragmentSettingsLanguageBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        setupToolbar();
        configureLanguageCards();
        showCurrentLanguage();
        setupClickListeners();

        View content = binding.content;
        int left = content.getPaddingLeft();
        int top = content.getPaddingTop();
        int right = content.getPaddingRight();
        int bottom = content.getPaddingBottom();

        ViewCompat.setOnApplyWindowInsetsListener(content, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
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
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
            v.setPadding(left + bars.left, top + bars.top, right + bars.right, bottom);
            return insets;
        });
    }

    private void configureLanguageCards() {
        languageCards = new MaterialCardView[]{
                binding.cardSystem, binding.cardEnglish, binding.cardArabic, binding.cardRussian,
                binding.cardPortugueseBrazil, binding.cardChineseSimplified, binding.cardHindi,
                binding.cardTurkish
        };
    }

    private void showCurrentLanguage() {
        String language = LanguageManager.getSavedLanguage(requireContext());
        boolean system = language.isEmpty();
        binding.radioSystem.setChecked(system);
        binding.radioEnglish.setChecked(LanguageManager.LANGUAGE_ENGLISH.equals(language));
        binding.radioArabic.setChecked(LanguageManager.LANGUAGE_ARABIC.equals(language));
        binding.radioRussian.setChecked(LanguageManager.LANGUAGE_RUSSIAN.equals(language));
        binding.radioPortugueseBrazil.setChecked(LanguageManager.LANGUAGE_PORTUGUESE_BRAZIL.equals(language));
        binding.radioChineseSimplified.setChecked(LanguageManager.LANGUAGE_CHINESE_SIMPLIFIED.equals(language));
        binding.radioHindi.setChecked(LanguageManager.LANGUAGE_HINDI.equals(language));
        binding.radioTurkish.setChecked(LanguageManager.LANGUAGE_TURKISH.equals(language));

        highlightSelectedCard(switch (language) {
            case LanguageManager.LANGUAGE_ENGLISH -> binding.cardEnglish;
            case LanguageManager.LANGUAGE_ARABIC -> binding.cardArabic;
            case LanguageManager.LANGUAGE_RUSSIAN -> binding.cardRussian;
            case LanguageManager.LANGUAGE_PORTUGUESE_BRAZIL -> binding.cardPortugueseBrazil;
            case LanguageManager.LANGUAGE_CHINESE_SIMPLIFIED -> binding.cardChineseSimplified;
            case LanguageManager.LANGUAGE_HINDI -> binding.cardHindi;
            case LanguageManager.LANGUAGE_TURKISH -> binding.cardTurkish;
            default -> binding.cardSystem;
        });
    }

    private void highlightSelectedCard(MaterialCardView selected) {
        int primary = ThemeUtils.getColor(requireContext(), androidx.appcompat.R.attr.colorPrimary);
        int strokeWidth = (int) (2 * getResources().getDisplayMetrics().density);
        for (MaterialCardView card : languageCards) {
            card.setStrokeColor(primary);
            card.setStrokeWidth(card == selected ? strokeWidth : 0);
        }
    }

    private void setupClickListeners() {
        binding.cardSystem.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_SYSTEM));
        binding.cardEnglish.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_ENGLISH));
        binding.cardArabic.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_ARABIC));
        binding.cardRussian.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_RUSSIAN));
        binding.cardPortugueseBrazil.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_PORTUGUESE_BRAZIL));
        binding.cardChineseSimplified.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_CHINESE_SIMPLIFIED));
        binding.cardHindi.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_HINDI));
        binding.cardTurkish.setOnClickListener(v -> selectLanguage(LanguageManager.LANGUAGE_TURKISH));
    }

    private void selectLanguage(String languageTag) {
        if (languageTag.equals(LanguageManager.getSavedLanguage(requireContext()))) {
            return;
        }
        LanguageManager.setLanguage(requireContext(), languageTag);
        showCurrentLanguage();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
