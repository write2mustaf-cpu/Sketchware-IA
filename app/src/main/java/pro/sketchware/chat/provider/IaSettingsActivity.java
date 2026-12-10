package pro.sketchware.chat.provider;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.io.File;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import pro.sketchware.R;
import pro.sketchware.chat.BaseAppCompatActivity;
import pro.sketchware.chat.ChatFlowLogger;
import pro.sketchware.chat.ChatHistoryManager;
import pro.sketchware.chat.SecretStore;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import org.json.JSONArray;
import org.json.JSONObject;
import pro.sketchware.chat.port.AiProviderCatalog;
import pro.sketchware.chat.port.VoidPortSettings;

public final class IaSettingsActivity extends BaseAppCompatActivity {
    private static final int MIN_KEY_LENGTH = 16;

    private final OkHttpClient client = new OkHttpClient.Builder()
            .followRedirects(false)
            .followSslRedirects(false)
            .build();
    private SharedPreferences prefs;
    private com.google.android.material.textfield.TextInputLayout keyLayout;
    private EditText keyField;
    private Button save;
    private Button clear;
    private Button clearLogs;
    private Button deleteAll;
    private TextView status;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_SECURE);
        setContentView(R.layout.activity_ia_settings);
        androidx.appcompat.widget.Toolbar toolbar = findViewById(R.id.top_app_bar);
        toolbar.setNavigationOnClickListener(v -> finish());
        prefs = VoidPortSettings.prefs(this);
        keyLayout = findViewById(R.id.gemini_key_layout);
        keyField = findViewById(R.id.gemini_api_key);
        save = findViewById(R.id.gemini_save);
        clear = findViewById(R.id.gemini_clear);
        clearLogs = findViewById(R.id.gemini_clear_logs);
        deleteAll = findViewById(R.id.gemini_delete_all);
        status = findViewById(R.id.gemini_status);

        // Never render a saved key back into the UI. The field only accepts a replacement.
        keyField.setText("");
        String savedKey = prefs.getString(VoidPortSettings.providerPrefKey("gemini", "api_key"), "");
        boolean hasSavedKey = savedKey != null && !savedKey.trim().isEmpty();
        savedKey = null;

        int count = VoidPortSettings.getProviderModels(prefs, "gemini").size();
        if (count > 0) {
            status.setText(getResources().getQuantityString(R.plurals.gemini_saved_models, count, count));
        } else if (hasSavedKey) {
            status.setText(R.string.gemini_key_saved_on_device);
        }
        clear.setEnabled(hasSavedKey);
        clear.setOnClickListener(v -> confirmClearKey());
        clearLogs.setOnClickListener(v -> confirmClearLogs());
        deleteAll.setOnClickListener(v -> confirmDeleteAllData());
        save.setOnClickListener(v -> saveKey());

        View getKey = findViewById(R.id.gemini_get_key);
        getKey.setOnClickListener(v -> {
            try {
                startActivity(new Intent(Intent.ACTION_VIEW,
                        Uri.parse(getString(R.string.url_gemini_api_keys))));
            } catch (Exception ignored) {
                // No browser installed; the link is optional.
            }
        });

        View addProvider = findViewById(R.id.btn_add_provider);
        if (addProvider != null) addProvider.setOnClickListener(v -> showAddProviderDialog());
        renderProviders();
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderProviders();
    }

    private void renderProviders() {
        LinearLayout container = findViewById(R.id.providers_container);
        if (container == null || prefs == null) return;
        container.removeAllViews();
        JSONArray configs = VoidPortSettings.readProviderConfigs(prefs);
        if (configs.length() == 0) {
            TextView empty = new TextView(this);
            empty.setText(R.string.ia_provider_none_added);
            empty.setTextColor(getColor(R.color.chat_text_secondary));
            empty.setPadding(0, 8, 0, 8);
            container.addView(empty);
            return;
        }
        LayoutInflater inflater = getLayoutInflater();
        for (int i = 0; i < configs.length(); i++) {
            JSONObject config = configs.optJSONObject(i);
            if (config == null) continue;
            String providerId = config.optString("id", "").trim();
            if (providerId.isEmpty() || "kelivoin".equals(providerId)) continue;
            String providerName = config.optString("name", providerId).trim();
            if (providerName.isEmpty()) providerName = AiProviderCatalog.nameForId(providerId);
            View row = inflater.inflate(R.layout.item_ai_provider_row, container, false);
            TextView name = row.findViewById(R.id.provider_name);
            TextView status = row.findViewById(R.id.provider_status);
            TextView meta = row.findViewById(R.id.provider_meta);
            ImageButton edit = row.findViewById(R.id.provider_edit);
            ImageButton delete = row.findViewById(R.id.provider_delete);
            name.setText(providerName);
            List<String> models = VoidPortSettings.getProviderModels(prefs, providerId);
            boolean requiresKey = VoidPortSettings.providerRequiresApiKey(providerId, config);
            boolean hasKey = !VoidPortSettings.getProviderApiKey(prefs, providerId).isEmpty();
            boolean ready = !models.isEmpty() && (!requiresKey || hasKey);
            if (models.isEmpty()) {
                status.setText(R.string.ia_provider_status_no_models);
            } else if (requiresKey && !hasKey) {
                status.setText(R.string.ia_provider_status_needs_key);
            } else {
                status.setText(R.string.ia_provider_status_ready);
            }
            status.setSelected(ready);
            status.setTextColor(getColor(ready
                    ? R.color.provider_status_on_text
                    : R.color.provider_status_off_text));
            String baseUrl = config.optString("baseUrl", "").trim();
            String enabled = getString(config.optBoolean("enabled", true)
                    ? R.string.ia_provider_enabled : R.string.ia_provider_disabled);
            String metaText = getResources().getQuantityString(R.plurals.ia_provider_models_count, models.size(), models.size())
                    + " • " + enabled;
            if (!baseUrl.isEmpty()) metaText = baseUrl + " • " + metaText;
            meta.setText(metaText);
            String finalName = providerName;
            row.setOnClickListener(v -> openProvider(providerId, finalName));
            edit.setOnClickListener(v -> openProvider(providerId, finalName));
            delete.setOnClickListener(v -> confirmDeleteProvider(providerId, finalName));
            container.addView(row);
        }
    }

    private void openProvider(String providerId, String providerName) {
        Intent intent = new Intent(this, ProviderDetailActivity.class);
        intent.putExtra("provider_id", providerId);
        intent.putExtra("provider_name", providerName);
        intent.putExtra("provider_custom", !AiProviderCatalog.contains(providerId));
        startActivity(intent);
    }

    private void confirmDeleteProvider(String providerId, String providerName) {
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.ia_provider_delete_title)
                .setMessage(getString(R.string.ia_provider_delete_message) + "\n" + providerName)
                .setNegativeButton(R.string.common_word_cancel, null)
                .setPositiveButton(R.string.ia_delete_provider, (dialog, which) -> {
                    VoidPortSettings.removeProviderConfig(prefs, providerId);
                    VoidPortSettings.ensureValidCurrentSelection(prefs);
                    renderProviders();
                })
                .show();
    }

    private void showAddProviderDialog() {
        Set<String> existing = new HashSet<>();
        JSONArray configs = VoidPortSettings.readProviderConfigs(prefs);
        for (int i = 0; i < configs.length(); i++) {
            JSONObject config = configs.optJSONObject(i);
            if (config != null) existing.add(config.optString("id", ""));
        }
        List<AiProviderCatalog.Definition> available = new ArrayList<>();
        for (AiProviderCatalog.Definition definition : AiProviderCatalog.all()) {
            if (!existing.contains(definition.id)) available.add(definition);
        }
        if (available.isEmpty()) {
            new pro.sketchware.ui.LuxeDialogBuilder(this)
                    .setMessage(R.string.ia_provider_all_added)
                    .setPositiveButton(R.string.common_word_ok, null)
                    .show();
            return;
        }
        String[] names = new String[available.size()];
        for (int i = 0; i < available.size(); i++) {
            names[i] = available.get(i).name;
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.ia_provider_add_title)
                .setItems(names, (dialog, which) -> {
                    AiProviderCatalog.Definition definition = available.get(which);
                    JSONObject config = VoidPortSettings.defaultProviderConfig(
                            definition.id, definition.name);
                    try {
                        config.put("enabled", true);
                    } catch (Exception ignored) {
                    }
                    VoidPortSettings.saveProviderConfig(prefs, config);
                    renderProviders();
                    openProvider(definition.id, definition.name);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void saveKey() {
        String typed = keyField.getText() == null ? "" : keyField.getText().toString().trim();
        String key = typed;
        if (key.isEmpty()) {
            key = prefs.getString(VoidPortSettings.providerPrefKey("gemini", "api_key"), "").trim();
            if (key.isEmpty()) {
                keyLayout.setError(getString(R.string.gemini_key_required));
                return;
            }
        } else if (!isPlausibleKey(key)) {
            keyLayout.setError(getString(R.string.gemini_key_invalid));
            return;
        }

        keyLayout.setError(null);
        save.setEnabled(false);
        keyField.setEnabled(false);
        status.setText(R.string.gemini_loading_models);
        String requestKey = key;
        new Thread(() -> {
            if (!SecretStore.isAvailable()) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        finishRequest(getString(R.string.gemini_secure_storage_failed));
                    }
                });
                return;
            }
            try {
                HttpUrl url = HttpUrl.get(VoidPortSettings.defaultBaseForProviderType("gemini") + "/models");
                List<String> models = GeminiCatalog.fetch(client, url, requestKey);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) return;
                    try {
                        VoidPortSettings.saveGeminiCatalog(prefs, requestKey, models);
                        keyField.setText("");
                        String stored = prefs.getString(
                                VoidPortSettings.providerPrefKey("gemini", "api_key"), "");
                        if (stored == null || stored.trim().isEmpty()) {
                            finishRequest(getString(R.string.gemini_secure_storage_failed));
                            return;
                        }
                        clear.setEnabled(true);
                        finishRequest(getResources().getQuantityString(R.plurals.gemini_saved_models, models.size(), models.size()));
                    } catch (org.json.JSONException e) {
                        finishRequest(getString(R.string.gemini_save_failed));
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (!isFinishing() && !isDestroyed()) {
                        finishRequest(getString(R.string.gemini_save_failed));
                    }
                });
            }
        }, "gemini-models").start();
    }

    private static boolean isPlausibleKey(String key) {
        if (key.length() < MIN_KEY_LENGTH) {
            return false;
        }
        for (int i = 0; i < key.length(); i++) {
            if (Character.isWhitespace(key.charAt(i))) {
                return false;
            }
        }
        return true;
    }

    private void confirmDeleteAllData() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.gemini_delete_all_title)
                .setMessage(R.string.gemini_delete_all_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.gemini_delete_all_confirm, (dialog, which) -> deleteAllData())
                .show();
    }

    private void deleteAllData() {
        deleteAll.setEnabled(false);
        save.setEnabled(false);
        clear.setEnabled(false);
        clearLogs.setEnabled(false);
        keyField.setEnabled(false);
        status.setText(R.string.gemini_delete_all_running);
        new Thread(() -> {
            try {
                ChatHistoryManager history = new ChatHistoryManager(this);
                try {
                    history.deleteAllHistoryBlocking();
                } finally {
                    history.shutdown();
                }
            } catch (Exception ignored) {
            }
            deleteRecursively(new File(getFilesDir(), "chat_checkpoints"));
            ChatFlowLogger.clear(this);
            deleteRecursively(new File(getFilesDir(), "void.chatThreadStorageII.json"));
            prefs.edit().clear().apply();
            getSharedPreferences("chat_settings", MODE_PRIVATE).edit().clear().apply();
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) return;
                keyField.setText("");
                keyField.setEnabled(true);
                save.setEnabled(true);
                clear.setEnabled(false);
                clearLogs.setEnabled(true);
                deleteAll.setEnabled(true);
                status.setText(R.string.gemini_delete_all_done);
            });
        }).start();
    }

    private static void deleteRecursively(File file) {
        if (file == null || !file.exists()) return;
        if (file.isDirectory()) {
            File[] children = file.listFiles();
            if (children != null) {
                for (File child : children) deleteRecursively(child);
            }
        }
        //noinspection ResultOfMethodCallIgnored
        file.delete();
    }

    private void confirmClearLogs() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.gemini_clear_logs_title)
                .setMessage(R.string.gemini_clear_logs_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.gemini_clear_logs_confirm, (dialog, which) -> {
                    ChatFlowLogger.clear(this);
                    status.setText(R.string.gemini_clear_logs_done);
                })
                .show();
    }

    private void confirmClearKey() {
        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                .setTitle(R.string.gemini_clear_key_title)
                .setMessage(R.string.gemini_clear_key_message)
                .setNegativeButton(android.R.string.cancel, null)
                .setPositiveButton(R.string.gemini_clear_key_confirm, (dialog, which) -> {
                    VoidPortSettings.clearGeminiKey(prefs);
                    keyField.setText("");
                    keyLayout.setError(null);
                    clear.setEnabled(false);
                    status.setText(R.string.gemini_key_cleared);
                })
                .show();
    }

    private void finishRequest(String message) {
        save.setEnabled(true);
        keyField.setEnabled(true);
        status.setText(message);
    }

    @Override
    protected void onDestroy() {
        if (keyField != null) {
            keyField.setText("");
        }
        client.dispatcher().cancelAll();
        super.onDestroy();
    }
}
