package pro.sketchware.chat.provider;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;
import java.io.File;
import java.util.List;
import okhttp3.HttpUrl;
import okhttp3.OkHttpClient;
import pro.sketchware.R;
import pro.sketchware.chat.BaseAppCompatActivity;
import pro.sketchware.chat.ChatFlowLogger;
import pro.sketchware.chat.ChatHistoryManager;
import pro.sketchware.chat.SecretStore;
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
            status.setText(getString(R.string.gemini_saved_models, count));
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
                        finishRequest(getString(R.string.gemini_saved_models, models.size()));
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
