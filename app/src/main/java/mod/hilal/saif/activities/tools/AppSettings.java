package mod.hilal.saif.activities.tools;

import static com.besome.sketch.editor.view.ViewEditor.shakeView;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.os.Environment;
import android.text.Editable;
import android.text.TextWatcher;
import android.util.Pair;
import android.view.View;
import android.view.ViewGroup;
import android.view.inputmethod.EditorInfo;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.besome.sketch.editor.manage.library.LibraryCategoryView;
import com.besome.sketch.editor.manage.library.LibraryItemView;
import com.besome.sketch.help.SystemSettingActivity;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import org.jetbrains.annotations.NotNull;
import org.json.JSONException;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import dev.aldi.sayuti.editor.manage.ManageLocalLibraryActivity;
import dev.pranav.filepicker.FilePickerCallback;
import dev.pranav.filepicker.FilePickerDialogFragment;
import dev.pranav.filepicker.FilePickerOptions;
import dev.pranav.filepicker.SelectionMode;
import mod.alucard.tn.apksigner.ApkSigner;
import mod.hey.studios.code.SrcCodeEditor;
import mod.hey.studios.util.Helper;
import mod.khaled.logcat.LogReaderActivity;
import pro.sketchware.BuildConfig;
import pro.sketchware.R;
import pro.sketchware.activities.about.AboutActivity;
import pro.sketchware.activities.editor.component.ManageCustomComponentActivity;
import pro.sketchware.activities.settings.ButtonSettingsActivity;
import pro.sketchware.activities.settings.SettingsActivity;
import pro.sketchware.chat.port.VoidPortSettings;
import pro.sketchware.chat.provider.IaSettingsActivity;
import pro.sketchware.databinding.ActivityAppSettingsBinding;
import pro.sketchware.databinding.DialogSelectApkToSignBinding;
import pro.sketchware.utility.AdManager;
import pro.sketchware.utility.FileUtil;
import pro.sketchware.utility.LanguageManager;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.utility.TranslationFunction;
import pro.sketchware.utility.theme.AppIconManager;
import pro.sketchware.utility.theme.AppearanceProfile;
import pro.sketchware.utility.theme.ButtonStyleManager;
import pro.sketchware.utility.theme.ThemeManager;

public class AppSettings extends BaseAppCompatActivity {
    private final List<LibraryCategoryView> settingsCategories = new ArrayList<>();
    private View settingsAdSlot;
    private TextView settingsEmptyView;
    private LibraryItemView languagePreference;
    private LibraryItemView appearancePreference;
    private LibraryItemView appIconPreference;
    private LibraryItemView buttonsPreference;
    private LibraryItemView aiLanguagePreference;
    private LibraryItemView voiceLanguagePreference;
    private LibraryItemView chatModePreference;
    private LibraryItemView permissionModePreference;
    private LibraryItemView webSearchPreference;
    private ActivityResultLauncher<String> backupAppearanceLauncher;
    private ActivityResultLauncher<String[]> restoreAppearanceLauncher;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        var binding = ActivityAppSettingsBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        {
            View view = binding.appBarLayout;
            int left = view.getPaddingLeft();
            int top = view.getPaddingTop();
            int right = view.getPaddingRight();
            int bottom = view.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars() | WindowInsetsCompat.Type.displayCutout());
                v.setPadding(left + insets.left, top + insets.top, right + insets.right, bottom + insets.bottom);
                return i;
            });
        }

        {
            View view = binding.contentScroll;
            int left = view.getPaddingLeft();
            int top = view.getPaddingTop();
            int right = view.getPaddingRight();
            int bottom = view.getPaddingBottom();

            ViewCompat.setOnApplyWindowInsetsListener(view, (v, i) -> {
                Insets insets = i.getInsets(WindowInsetsCompat.Type.systemBars());
                v.setPadding(left, top, right, bottom + insets.bottom);
                return i;
            });
        }

        binding.topAppBar.setNavigationOnClickListener(Helper.getBackPressedClickListener(this));
        backupAppearanceLauncher = registerForActivityResult(
                new ActivityResultContracts.CreateDocument("application/json"),
                this::writeAppearanceBackup);
        restoreAppearanceLauncher = registerForActivityResult(
                new ActivityResultContracts.OpenDocument(),
                this::restoreAppearanceBackup);
        setupPreferences(binding.content);
    }

    private void setupPreferences(ViewGroup content) {
        content.addView(createSearchField());

        LibraryCategoryView customizeCategory = new LibraryCategoryView(this);
        customizeCategory.setTitle(Helper.getResString(R.string.settings_category_customize));

        appearancePreference = createPreference(R.drawable.ic_mtrl_palette,
                Helper.getResString(R.string.settings_appearance), appearanceSummary(),
                openSettingsActivity(SettingsActivity.SETTINGS_APPEARANCE_FRAGMENT));
        customizeCategory.addLibraryItem(appearancePreference, true);
        appIconPreference = createPreference(R.drawable.ic_mtrl_android,
                Helper.getResString(R.string.settings_app_icon), appIconSummary(),
                openSettingsActivity(SettingsActivity.SETTINGS_ICONS_FRAGMENT));
        customizeCategory.addLibraryItem(appIconPreference, true);
        buttonsPreference = createPreference(R.drawable.ic_mtrl_smart_button,
                Helper.getResString(R.string.settings_buttons), buttonsSummary(),
                new ActivityLauncher(new Intent(getApplicationContext(), ButtonSettingsActivity.class)));
        customizeCategory.addLibraryItem(buttonsPreference, true);
        customizeCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_save,
                Helper.getResString(R.string.settings_backup_appearance),
                Helper.getResString(R.string.settings_backup_appearance_description),
                v -> backupAppearanceLauncher.launch(backupFileName())), true);
        customizeCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_upload,
                Helper.getResString(R.string.settings_restore_appearance),
                Helper.getResString(R.string.settings_restore_appearance_description),
                v -> restoreAppearanceLauncher.launch(new String[]{
                        "application/json", "text/plain", "application/octet-stream"
                })), true);
        customizeCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_refresh,
                Helper.getResString(R.string.settings_reset_appearance),
                Helper.getResString(R.string.settings_reset_appearance_description),
                v -> confirmResetAppearance()), false);
        languagePreference = createPreference(R.drawable.ic_mtrl_language,
                Helper.getResString(R.string.settings_language), languageSummary(),
                openSettingsActivity(SettingsActivity.SETTINGS_LANGUAGE_FRAGMENT));
        customizeCategory.addLibraryItem(languagePreference, false);

        LibraryCategoryView assistantCategory = new LibraryCategoryView(this);
        assistantCategory.setTitle(Helper.getResString(R.string.settings_category_assistant));

        assistantCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_auto_awesome,
                Helper.getResString(R.string.ia_settings_title),
                Helper.getResString(R.string.ia_settings_subtitle),
                new ActivityLauncher(new Intent(getApplicationContext(), IaSettingsActivity.class))), true);
        aiLanguagePreference = createPreference(R.drawable.ic_mtrl_chat,
                Helper.getResString(R.string.settings_ai_response_language), aiResponseLanguageSummary());
        aiLanguagePreference.setOnClickListener(v -> showAiResponseLanguageDialog(aiLanguagePreference));
        assistantCategory.addLibraryItem(aiLanguagePreference, true);
        voiceLanguagePreference = createPreference(R.drawable.ic_mtrl_volume_up,
                Helper.getResString(R.string.settings_voice_language), voiceLanguageSummary());
        voiceLanguagePreference.setOnClickListener(v -> showVoiceLanguageDialog(voiceLanguagePreference));
        assistantCategory.addLibraryItem(voiceLanguagePreference, true);
        chatModePreference = createPreference(R.drawable.ic_mtrl_tune,
                Helper.getResString(R.string.settings_chat_mode), chatModeSummary());
        chatModePreference.setOnClickListener(v -> showChatModeDialog(chatModePreference));
        assistantCategory.addLibraryItem(chatModePreference, true);
        permissionModePreference = createPreference(R.drawable.ic_mtrl_shield_check,
                Helper.getResString(R.string.settings_permission_mode), permissionModeSummary());
        permissionModePreference.setOnClickListener(v -> showPermissionModeDialog(permissionModePreference));
        assistantCategory.addLibraryItem(permissionModePreference, true);
        webSearchPreference = createPreference(R.drawable.ic_mtrl_search,
                Helper.getResString(R.string.settings_web_search), webSearchSummary());
        webSearchPreference.setOnClickListener(v -> showWebSearchDialog(webSearchPreference));
        assistantCategory.addLibraryItem(webSearchPreference, false);

        LibraryCategoryView toolsCategory = new LibraryCategoryView(this);
        toolsCategory.setTitle(Helper.getResString(R.string.settings_category_tools));

        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_settings_applications,
                Helper.getResString(R.string.settings_app_settings),
                Helper.getResString(R.string.settings_app_settings_description),
                new ActivityLauncher(new Intent(getApplicationContext(), ConfigActivity.class))), true);
        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_settings,
                Helper.getResString(R.string.main_drawer_title_system_settings),
                Helper.getResString(R.string.settings_system_settings_description),
                new ActivityLauncher(new Intent(getApplicationContext(), SystemSettingActivity.class))), true);
        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_folder,
                Helper.getResString(R.string.settings_open_working_directory),
                Helper.getResString(R.string.settings_open_working_directory_description),
                v -> openWorkingDirectory()), true);
        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_info,
                Helper.getResString(R.string.about_title),
                Helper.getResString(R.string.about_version_subtitle, BuildConfig.VERSION_NAME),
                new ActivityLauncher(new Intent(getApplicationContext(), AboutActivity.class))), true);
        toolsCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_apk_document,
                Helper.getResString(R.string.settings_sign_apk_testkey),
                Helper.getResString(R.string.settings_sign_apk_testkey_description),
                v -> signApkFileDialog()), false);

        LibraryCategoryView managersCategory = new LibraryCategoryView(this);
        managersCategory.setTitle(Helper.getResString(R.string.settings_category_managers));

        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_block, Helper.getResString(R.string.settings_block_manager), Helper.getResString(R.string.settings_block_manager_description), new ActivityLauncher(new Intent(getApplicationContext(), BlocksManager.class))), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_pull_down, Helper.getResString(R.string.settings_block_selector_manager), Helper.getResString(R.string.settings_block_selector_manager_description), openSettingsActivity(SettingsActivity.BLOCK_SELECTOR_MANAGER_FRAGMENT)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_component, Helper.getResString(R.string.settings_component_manager), Helper.getResString(R.string.settings_component_manager_description), new ActivityLauncher(new Intent(getApplicationContext(), ManageCustomComponentActivity.class))), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_list, Helper.getResString(R.string.settings_event_manager), Helper.getResString(R.string.settings_event_manager_description), openSettingsActivity(SettingsActivity.EVENTS_MANAGER_FRAGMENT)), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_box, Helper.getResString(R.string.settings_local_library_manager), Helper.getResString(R.string.settings_local_library_manager_description), new ActivityLauncher(new Intent(getApplicationContext(), ManageLocalLibraryActivity.class), new Pair<>("sc_id", "system"))), true);
        managersCategory.addLibraryItem(createPreference(R.drawable.ic_mtrl_article, Helper.getResString(R.string.design_drawer_menu_title_logcat_reader), Helper.getResString(R.string.design_drawer_menu_subtitle_logcat_reader), new ActivityLauncher(new Intent(getApplicationContext(), LogReaderActivity.class))), false);

        settingsCategories.add(customizeCategory);
        settingsCategories.add(assistantCategory);
        settingsCategories.add(toolsCategory);
        settingsCategories.add(managersCategory);

        content.addView(customizeCategory);
        content.addView(assistantCategory);
        content.addView(toolsCategory);
        content.addView(managersCategory);
        settingsAdSlot = createAdSlot();
        content.addView(settingsAdSlot);
        settingsEmptyView = createEmptySearchView();
        content.addView(settingsEmptyView);
    }

    @Override
    public void onResume() {
        super.onResume();
        refreshPreferenceSummaries();
    }

    private void refreshPreferenceSummaries() {
        if (appearancePreference != null) {
            appearancePreference.description.setText(appearanceSummary());
        }
        if (appIconPreference != null) {
            appIconPreference.description.setText(appIconSummary());
        }
        if (buttonsPreference != null) {
            buttonsPreference.description.setText(buttonsSummary());
        }
        if (languagePreference != null) {
            languagePreference.description.setText(languageSummary());
        }
        if (aiLanguagePreference != null) {
            aiLanguagePreference.description.setText(aiResponseLanguageSummary());
        }
        if (voiceLanguagePreference != null) {
            voiceLanguagePreference.description.setText(voiceLanguageSummary());
        }
        if (chatModePreference != null) {
            chatModePreference.description.setText(chatModeSummary());
        }
        if (permissionModePreference != null) {
            permissionModePreference.description.setText(permissionModeSummary());
        }
        if (webSearchPreference != null) {
            webSearchPreference.description.setText(webSearchSummary());
        }
    }

    private String languageSummary() {
        String language = LanguageManager.getSavedLanguage(this);
        int label = switch (language) {
            case LanguageManager.LANGUAGE_ENGLISH -> R.string.settings_language_english;
            case LanguageManager.LANGUAGE_ARABIC -> R.string.settings_language_arabic;
            case LanguageManager.LANGUAGE_RUSSIAN -> R.string.settings_language_russian;
            case LanguageManager.LANGUAGE_PORTUGUESE_BRAZIL -> R.string.settings_language_portuguese_brazil;
            case LanguageManager.LANGUAGE_CHINESE_SIMPLIFIED -> R.string.settings_language_chinese_simplified;
            case LanguageManager.LANGUAGE_HINDI -> R.string.settings_language_hindi;
            case LanguageManager.LANGUAGE_TURKISH -> R.string.settings_language_turkish;
            default -> R.string.settings_language_system;
        };
        return getString(R.string.settings_current_value, getString(label));
    }

    private String appearanceSummary() {
        int theme = ThemeManager.getCurrentTheme(this);
        return getString(R.string.settings_current_value, getString(ThemeManager.labelFor(theme)));
    }

    private String appIconSummary() {
        int icon = AppIconManager.getSelected(this);
        return getString(R.string.settings_current_value, getString(AppIconManager.nameRes(icon)));
    }

    private String buttonsSummary() {
        return ButtonStyleManager.summary(this);
    }

    private String chatModeSummary() {
        String mode = VoidPortSettings.getChatMode(VoidPortSettings.prefs(this));
        int label = switch (mode) {
            case "normal" -> R.string.settings_chat_mode_normal;
            case "gather" -> R.string.settings_chat_mode_gather;
            default -> R.string.settings_chat_mode_agent;
        };
        return getString(R.string.settings_current_value, getString(label));
    }

    private String permissionModeSummary() {
        String mode = VoidPortSettings.getPermissionMode(VoidPortSettings.prefs(this));
        int label = switch (mode) {
            case VoidPortSettings.PERMISSION_MODE_READ -> R.string.settings_permission_read;
            case VoidPortSettings.PERMISSION_MODE_FULL -> R.string.settings_permission_full;
            default -> R.string.settings_permission_ask;
        };
        return getString(R.string.settings_current_value, getString(label));
    }

    private String webSearchSummary() {
        boolean enabled = VoidPortSettings.isChatWebSearchEnabled(VoidPortSettings.prefs(this));
        return getString(R.string.settings_current_value,
                getString(enabled ? R.string.common_word_on : R.string.common_word_off));
    }

    private View createSearchField() {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(Helper.getResString(R.string.settings_search_hint));
        layout.setStartIconDrawable(R.drawable.ic_mtrl_search);
        layout.setEndIconMode(TextInputLayout.END_ICON_CLEAR_TEXT);
        layout.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        LinearLayout.LayoutParams layoutParams = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int horizontal = (int) (16 * getResources().getDisplayMetrics().density);
        int top = (int) (8 * getResources().getDisplayMetrics().density);
        layoutParams.setMargins(horizontal, top, horizontal, 0);
        layout.setLayoutParams(layoutParams);

        TextInputEditText input = new TextInputEditText(this);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        input.setLayoutParams(new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        input.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                filterSettings(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        layout.addView(input);
        return layout;
    }

    private void filterSettings(String query) {
        String normalized = query == null ? "" : query.trim();
        boolean hasResults = false;
        for (LibraryCategoryView category : settingsCategories) {
            if (category.applySearchQuery(normalized)) {
                hasResults = true;
            }
        }
        if (settingsAdSlot != null) {
            settingsAdSlot.setVisibility(normalized.isEmpty() ? View.VISIBLE : View.GONE);
        }
        if (settingsEmptyView != null) {
            settingsEmptyView.setVisibility(!normalized.isEmpty() && !hasResults ? View.VISIBLE : View.GONE);
        }
    }

    private TextView createEmptySearchView() {
        TextView empty = new TextView(this);
        empty.setText(R.string.settings_search_no_results);
        empty.setGravity(android.view.Gravity.CENTER);
        int padding = (int) (32 * getResources().getDisplayMetrics().density);
        empty.setPadding(0, padding, 0, padding);
        empty.setVisibility(View.GONE);
        return empty;
    }

    private View createAdSlot() {
        LinearLayout adContainer = new LinearLayout(this);
        adContainer.setOrientation(LinearLayout.VERTICAL);
        adContainer.setGravity(android.view.Gravity.CENTER);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        int marginVertical = (int) (8 * getResources().getDisplayMetrics().density);
        params.topMargin = marginVertical;
        params.bottomMargin = marginVertical;
        adContainer.setLayoutParams(params);

        AdManager.loadBanner(this, adContainer);
        return adContainer;
    }

    private View.OnClickListener openSettingsActivity(String fragmentTag) {
        return v -> {
            Intent intent = new Intent(v.getContext(), SettingsActivity.class);
            intent.putExtra(SettingsActivity.FRAGMENT_TAG_EXTRA, fragmentTag);
            v.getContext().startActivity(intent);
        };
    }

    private LibraryItemView createPreference(int icon, String title, String desc) {
        return createPreference(icon, title, desc, null);
    }

    private LibraryItemView createPreference(int icon, String title, String desc, View.OnClickListener listener) {
        LibraryItemView preference = new LibraryItemView(this);
        preference.enabled.setVisibility(View.GONE);
        preference.icon.setImageResource(icon);
        preference.title.setText(title);
        preference.description.setText(desc);
        if (listener != null) {
            preference.setOnClickListener(listener);
        }
        return preference;
    }

    private String aiResponseLanguageSummary() {
        String mode = VoidPortSettings.getAiResponseLanguage(this);
        int label = switch (mode) {
            case VoidPortSettings.AI_LANGUAGE_ARABIC -> R.string.ai_language_arabic;
            case VoidPortSettings.AI_LANGUAGE_ENGLISH -> R.string.ai_language_english;
            default -> R.string.ai_language_auto;
        };
        return getString(R.string.settings_current_value, getString(label));
    }

    private String voiceLanguageSummary() {
        String mode = VoidPortSettings.getAiVoiceLanguage(this);
        int label = switch (mode) {
            case VoidPortSettings.AI_LANGUAGE_ARABIC -> R.string.ai_language_arabic;
            case VoidPortSettings.AI_LANGUAGE_ENGLISH -> R.string.ai_language_english;
            default -> R.string.ai_language_auto;
        };
        return getString(R.string.settings_current_value, getString(label));
    }

    private void showAiResponseLanguageDialog(LibraryItemView preference) {
        String current = VoidPortSettings.getAiResponseLanguage(this);
        String[] values = {
                VoidPortSettings.AI_LANGUAGE_AUTO,
                VoidPortSettings.AI_LANGUAGE_ARABIC,
                VoidPortSettings.AI_LANGUAGE_ENGLISH
        };
        String[] labels = {
                getString(R.string.ai_language_auto),
                getString(R.string.ai_language_arabic),
                getString(R.string.ai_language_english)
        };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_ai_response_language)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    VoidPortSettings.setAiResponseLanguage(this, values[which]);
                    preference.description.setText(aiResponseLanguageSummary());
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showVoiceLanguageDialog(LibraryItemView preference) {
        String current = VoidPortSettings.getAiVoiceLanguage(this);
        String[] values = {
                VoidPortSettings.AI_LANGUAGE_AUTO,
                VoidPortSettings.AI_LANGUAGE_ARABIC,
                VoidPortSettings.AI_LANGUAGE_ENGLISH
        };
        String[] labels = {
                getString(R.string.ai_language_auto),
                getString(R.string.ai_language_arabic),
                getString(R.string.ai_language_english)
        };
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_voice_language)
                .setMessage(R.string.settings_voice_language_description)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    VoidPortSettings.setAiVoiceLanguage(this, values[which]);
                    preference.description.setText(voiceLanguageSummary());
                    dialog.dismiss();
                    showSavedToast();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showChatModeDialog(LibraryItemView preference) {
        String[] values = {"normal", "gather", "agent"};
        String[] labels = {
                getString(R.string.settings_chat_mode_normal),
                getString(R.string.settings_chat_mode_gather),
                getString(R.string.settings_chat_mode_agent)
        };
        String current = VoidPortSettings.getChatMode(VoidPortSettings.prefs(this));
        int checked = 2;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_chat_mode)
                .setMessage(R.string.settings_chat_mode_description)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    VoidPortSettings.setChatMode(VoidPortSettings.prefs(this), values[which]);
                    preference.description.setText(chatModeSummary());
                    dialog.dismiss();
                    showSavedToast();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void showPermissionModeDialog(LibraryItemView preference) {
        String[] values = {
                VoidPortSettings.PERMISSION_MODE_ASK,
                VoidPortSettings.PERMISSION_MODE_READ,
                VoidPortSettings.PERMISSION_MODE_FULL
        };
        String[] labels = {
                getString(R.string.settings_permission_ask),
                getString(R.string.settings_permission_read),
                getString(R.string.settings_permission_full)
        };
        String current = VoidPortSettings.getPermissionMode(VoidPortSettings.prefs(this));
        int checked = 0;
        for (int i = 0; i < values.length; i++) {
            if (values[i].equals(current)) {
                checked = i;
                break;
            }
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_permission_mode)
                .setSingleChoiceItems(labels, checked, (dialog, which) -> {
                    dialog.dismiss();
                    if (VoidPortSettings.PERMISSION_MODE_FULL.equals(values[which])) {
                        confirmFullAccess(preference);
                    } else {
                        applyPermissionMode(preference, values[which]);
                    }
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void confirmFullAccess(LibraryItemView preference) {
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_permission_full)
                .setMessage(R.string.settings_permission_full_warning)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_continue, (dialog, which) ->
                        applyPermissionMode(preference, VoidPortSettings.PERMISSION_MODE_FULL))
                .show();
    }

    private void applyPermissionMode(LibraryItemView preference, String mode) {
        VoidPortSettings.setPermissionMode(VoidPortSettings.prefs(this), mode);
        preference.description.setText(permissionModeSummary());
        showSavedToast();
    }

    private void showWebSearchDialog(LibraryItemView preference) {
        boolean enabled = VoidPortSettings.isChatWebSearchEnabled(VoidPortSettings.prefs(this));
        String[] labels = {
                getString(R.string.common_word_on),
                getString(R.string.common_word_off)
        };
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_web_search)
                .setMessage(R.string.settings_web_search_description)
                .setSingleChoiceItems(labels, enabled ? 0 : 1, (dialog, which) -> {
                    VoidPortSettings.setChatWebSearchEnabled(VoidPortSettings.prefs(this), which == 0);
                    preference.description.setText(webSearchSummary());
                    dialog.dismiss();
                    showSavedToast();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private String backupFileName() {
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmm", Locale.US).format(new Date());
        return "sketchware-appearance-" + stamp + ".json";
    }

    private void writeAppearanceBackup(Uri uri) {
        if (uri == null) {
            return;
        }
        try (OutputStream output = getContentResolver().openOutputStream(uri)) {
            if (output == null) {
                throw new IOException("No output stream");
            }
            output.write(AppearanceProfile.snapshot(this).toString(2)
                    .getBytes(StandardCharsets.UTF_8));
            Toast.makeText(this, R.string.settings_appearance_backup_saved, Toast.LENGTH_LONG).show();
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.settings_appearance_backup_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void restoreAppearanceBackup(Uri uri) {
        if (uri == null) {
            return;
        }
        int previousTheme = ThemeManager.getCurrentTheme(this);
        try (InputStream input = getContentResolver().openInputStream(uri)) {
            if (input == null) {
                throw new IOException("No input stream");
            }
            boolean iconApplied = AppearanceProfile.restore(this, readText(input));
            Toast.makeText(this, iconApplied
                            ? R.string.settings_appearance_restored
                            : R.string.settings_app_icon_failed,
                    Toast.LENGTH_LONG).show();
            recreateIfNightModeUnchanged(previousTheme);
        } catch (IOException | JSONException e) {
            Toast.makeText(this, R.string.settings_appearance_restore_failed, Toast.LENGTH_LONG).show();
        }
    }

    private void confirmResetAppearance() {
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.settings_reset_appearance)
                .setMessage(R.string.settings_reset_appearance_confirm_message)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.common_word_reset, (dialog, which) -> {
                    int previousTheme = ThemeManager.getCurrentTheme(this);
                    AppearanceProfile.reset(this);
                    Toast.makeText(this, R.string.settings_appearance_reset, Toast.LENGTH_SHORT).show();
                    recreateIfNightModeUnchanged(previousTheme);
                })
                .show();
    }

    private void recreateIfNightModeUnchanged(int previousTheme) {
        int currentTheme = ThemeManager.getCurrentTheme(this);
        if (ThemeManager.nightModeFor(previousTheme) == ThemeManager.nightModeFor(currentTheme)) {
            recreate();
        }
    }

    private String readText(InputStream input) throws IOException {
        ByteArrayOutputStream output = new ByteArrayOutputStream();
        byte[] buffer = new byte[4096];
        int read;
        while ((read = input.read(buffer)) != -1) {
            output.write(buffer, 0, read);
        }
        return output.toString(StandardCharsets.UTF_8.name());
    }

    private void showSavedToast() {
        Toast.makeText(this, R.string.settings_saved, Toast.LENGTH_SHORT).show();
    }

    private void openWorkingDirectory() {
        FilePickerOptions options = new FilePickerOptions();
        options.setSelectionMode(SelectionMode.BOTH);
        options.setMultipleSelection(true);
        options.setTitle(Helper.getResString(R.string.settings_select_entry_to_modify));
        options.setInitialDirectory(getFilesDir().getParentFile().getAbsolutePath());

        FilePickerCallback callback = new FilePickerCallback() {
            @Override
            public void onFilesSelected(@NotNull List<? extends File> files) {
                boolean isDirectory = files.get(0).isDirectory();
                if (files.size() > 1 || isDirectory) {
                    new pro.sketchware.ui.LuxeDialogBuilder(AppSettings.this)
                            .setTitle(Helper.getResString(R.string.settings_select_action))
                            .setSingleChoiceItems(new String[]{Helper.getResString(R.string.common_word_delete)}, -1, (actionDialog, which) -> {
                                new pro.sketchware.ui.LuxeDialogBuilder(AppSettings.this)
                                        .setTitle(isDirectory ? R.string.settings_delete_folder_title : R.string.settings_delete_file_title)
                                        .setMessage(isDirectory ? R.string.settings_delete_folder_message : R.string.settings_delete_file_message)
                                        .setPositiveButton(R.string.common_word_delete, (deleteConfirmationDialog, pressedButton) -> {
                                            for (File file : files) {
                                                FileUtil.deleteFile(file.getAbsolutePath());
                                                deleteConfirmationDialog.dismiss();
                                            }
                                        })
                                        .setNegativeButton(R.string.common_word_cancel, null)
                                        .show();
                                actionDialog.dismiss();
                            })
                            .show();
                } else {
                    new pro.sketchware.ui.LuxeDialogBuilder(AppSettings.this)
                            .setTitle(Helper.getResString(R.string.settings_select_action))
                            .setSingleChoiceItems(new String[]{Helper.getResString(R.string.settings_edit), Helper.getResString(R.string.common_word_delete)}, -1, (actionDialog, which) -> {
                                switch (which) {
                                    case 0 -> {
                                        Intent intent = new Intent(getApplicationContext(), SrcCodeEditor.class);
                                        intent.putExtra("title", Uri.fromFile(files.get(0)).getLastPathSegment());
                                        intent.putExtra("content", files.get(0).getAbsolutePath());
                                        intent.putExtra("xml", "");
                                        startActivity(intent);
                                    }
                                    case 1 -> new pro.sketchware.ui.LuxeDialogBuilder(AppSettings.this)
                                            .setTitle(Helper.getResString(R.string.settings_delete_file_title))
                                            .setMessage(R.string.settings_delete_file_message)
                                            .setPositiveButton(R.string.common_word_delete, (deleteDialog, pressedButton) ->
                                                    FileUtil.deleteFile(files.get(0).getAbsolutePath()))
                                            .setNegativeButton(R.string.common_word_cancel, null)
                                            .show();
                                }
                                actionDialog.dismiss();
                            })
                            .show();
                }
            }
        };

        new FilePickerDialogFragment(options, callback).show(getSupportFragmentManager(), "file_picker");
    }

    private void signApkFileDialog() {
        boolean[] isAPKSelected = {false};
        MaterialAlertDialogBuilder apkPathDialog = new pro.sketchware.ui.LuxeDialogBuilder(this);
        apkPathDialog.setTitle(Helper.getResString(R.string.settings_sign_apk_title));

        DialogSelectApkToSignBinding binding = DialogSelectApkToSignBinding.inflate(getLayoutInflater());
        View testkey_root = binding.getRoot();
        TextView apk_path_txt = binding.apkPathTxt;

        binding.selectFile.setOnClickListener(v -> {
            FilePickerOptions options = new FilePickerOptions();
            options.setExtensions(new String[]{"apk"});
            FilePickerCallback callback = new FilePickerCallback() {
                @Override
                public void onFileSelected(File file) {
                    isAPKSelected[0] = true;
                    apk_path_txt.setText(file.getAbsolutePath());
                }
            };
            FilePickerDialogFragment dialog = new FilePickerDialogFragment(options, callback);
            dialog.show(getSupportFragmentManager(), "file_picker");
        });

        apkPathDialog.setPositiveButton(Helper.getResString(R.string.settings_continue), (v, which) -> {
            if (!isAPKSelected[0]) {
                SketchwareUtil.toast(Helper.getResString(R.string.settings_select_apk_to_sign), Toast.LENGTH_SHORT);
                shakeView(binding.selectFile);
                return;
            }
            String input_apk_path = Helper.getText(apk_path_txt);
            String output_apk_file_name = Uri.fromFile(new File(input_apk_path)).getLastPathSegment();
            String output_apk_path = new File(Environment.getExternalStorageDirectory(),
                    "sketchware/signed_apk/" + output_apk_file_name).getAbsolutePath();

            if (new File(output_apk_path).exists()) {
                MaterialAlertDialogBuilder confirmOverwrite = new pro.sketchware.ui.LuxeDialogBuilder(this);
                confirmOverwrite.setIcon(R.drawable.color_save_as_new_96);
                confirmOverwrite.setTitle(Helper.getResString(R.string.settings_file_exists));
                confirmOverwrite.setMessage(getString(R.string.settings_file_exists_message, output_apk_file_name));

                confirmOverwrite.setNegativeButton(Helper.getResString(R.string.common_word_cancel), null);
                confirmOverwrite.setPositiveButton(Helper.getResString(R.string.settings_overwrite), (view, which1) -> {
                    v.dismiss();
                    signApkFileWithDialog(input_apk_path, output_apk_path, true,
                            null, null, null, null);
                });
                confirmOverwrite.show();
            } else {
                signApkFileWithDialog(input_apk_path, output_apk_path, true,
                        null, null, null, null);
            }
        });

        apkPathDialog.setNegativeButton(Helper.getResString(R.string.common_word_cancel), null);

        apkPathDialog.setView(testkey_root);
        apkPathDialog.setCancelable(false);
        apkPathDialog.show();
    }

    private void signApkFileWithDialog(String inputApkPath, String outputApkPath, boolean useTestkey, String keyStorePath, String keyStorePassword, String keyStoreKeyAlias, String keyPassword) {
        View building_root = getLayoutInflater().inflate(R.layout.build_progress_msg_box, null, false);
        LinearLayout layout_quiz = building_root.findViewById(R.id.layout_quiz);
        TextView tv_progress = building_root.findViewById(R.id.tv_progress);

        ScrollView scroll_view = new ScrollView(this);
        TextView tv_log = new TextView(this);
        scroll_view.addView(tv_log);
        layout_quiz.addView(scroll_view);

        tv_progress.setText(R.string.settings_signing_apk);

        AlertDialog building_dialog = new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setView(building_root)
                .create();

        ApkSigner signer = new ApkSigner();
        new Thread() {
            @Override
            public void run() {
                super.run();

                ApkSigner.LogCallback callback = line -> runOnUiThread(() ->
                        tv_log.setText(Helper.getText(tv_log) + line));

                if (useTestkey) {
                    signer.signWithTestKey(inputApkPath, outputApkPath, callback);
                } else {
                    signer.signWithKeyStore(inputApkPath, outputApkPath,
                            keyStorePath, keyStorePassword, keyStoreKeyAlias, keyPassword, callback);
                }

                runOnUiThread(() -> {
                    if (ApkSigner.LogCallback.errorCount.get() == 0) {
                        building_dialog.dismiss();
                        SketchwareUtil.toast(getString(R.string.settings_signing_success,
                                        Uri.fromFile(new File(outputApkPath)).getLastPathSegment()),
                                Toast.LENGTH_LONG);
                    } else {
                        tv_progress.setText(R.string.settings_signing_error);
                    }
                });
            }
        }.start();

        building_dialog.show();
    }

    private class ActivityLauncher implements View.OnClickListener {
        private final Intent launchIntent;
        private Pair<String, String> optionalExtra;

        ActivityLauncher(Intent launchIntent) {
            this.launchIntent = launchIntent;
        }

        ActivityLauncher(Intent launchIntent, Pair<String, String> optionalExtra) {
            this(launchIntent);
            this.optionalExtra = optionalExtra;
        }

        @Override
        public void onClick(View v) {
            if (optionalExtra != null) {
                launchIntent.putExtra(optionalExtra.first, optionalExtra.second);
            }
            startActivity(launchIntent);
        }
    }
}
