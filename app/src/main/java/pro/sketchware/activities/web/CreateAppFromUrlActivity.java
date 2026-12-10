package pro.sketchware.activities.web;

import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.ImageView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.materialswitch.MaterialSwitch;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;

/** Section 4 of the "new project" dialog: wraps a website into an installable app. */
public class CreateAppFromUrlActivity extends BaseAppCompatActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> iconPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onIconPicked);

    private TextInputLayout tilUrl;
    private TextInputLayout tilAppName;
    private TextInputLayout tilPackage;
    private TextInputEditText etUrl;
    private TextInputEditText etAppName;
    private TextInputEditText etPackage;
    private MaterialSwitch switchNavigation;
    private MaterialButton btnCreate;
    private com.google.android.material.progressindicator.CircularProgressIndicator createProgress;
    private String iconPath;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_app_from_url);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tilUrl = findViewById(R.id.til_url);
        tilAppName = findViewById(R.id.til_app_name);
        tilPackage = findViewById(R.id.til_package);
        etUrl = findViewById(R.id.et_url);
        etAppName = findViewById(R.id.et_app_name);
        etPackage = findViewById(R.id.et_package);
        switchNavigation = findViewById(R.id.switch_allow_navigation);
        btnCreate = findViewById(R.id.btn_create);
        createProgress = findViewById(R.id.create_progress);

        findViewById(R.id.btn_pick_icon).setOnClickListener(v -> iconPicker.launch("image/*"));
        btnCreate.setOnClickListener(v -> createProject());

        etUrl.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && etAppName.getText() != null && etAppName.getText().toString().trim().isEmpty()) {
                String host = hostOf(etUrl.getText() == null ? "" : etUrl.getText().toString());
                if (!host.isEmpty()) {
                    etAppName.setText(host);
                }
            }
        });
    }

    private void createProject() {
        hideKeyboard();
        tilUrl.setError(null);
        tilAppName.setError(null);
        tilPackage.setError(null);
        String url;
        try {
            url = WebProjectStore.normalizeUrl(text(etUrl));
        } catch (Exception e) {
            tilUrl.setError(getString(R.string.web_error_url_required));
            return;
        }
        String appName = text(etAppName);
        if (appName.isEmpty()) {
            tilAppName.setError(getString(R.string.web_error_name_required));
            return;
        }

        String packageName = text(etPackage).toLowerCase(java.util.Locale.ROOT);
        if (!packageName.isEmpty() && !packageName.matches("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$")) {
            tilPackage.setError(getString(R.string.web_error_package_invalid));
            return;
        }

        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_URL;
        config.url = url;
        config.appName = appName;
        config.packageName = packageName;
        config.allowNavigation = switchNavigation.isChecked();

        setCreating(true);
        executor.execute(() -> {
            try {
                String scId = WebProjectStore.createProject(this, config, iconPath);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setResult(RESULT_OK);
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.web_app_ready_title)
                            .setMessage(R.string.web_app_ready_message)
                            .setPositiveButton(R.string.web_open_settings, (d, w) -> {
                                pro.sketchware.activities.web.ui.WebAppSettingsActivity.start(this, scId);
                                finish();
                            })
                            .setNegativeButton(R.string.web_create_and_build, (d, w) -> {
                                WebBuildProgressDialog dialog =
                                        new WebBuildProgressDialog(this, scId, path -> finish());
                                dialog.setOnFinished(success -> {
                                    if (!success) {
                                        setCreating(false);
                                    }
                                });
                                dialog.start();
                            })
                            .setNeutralButton(R.string.web_done, (d, w) -> finish())
                            .show();
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    setCreating(false);
                    String message = e.getMessage() == null ? e.toString() : e.getMessage();
                    new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.web_build_failed_title)
                            .setMessage(getString(R.string.web_error_create_failed, message))
                            .setPositiveButton(R.string.web_done, null)
                            .show();
                });
            }
        });
    }

    private void setCreating(boolean creating) {
        btnCreate.setEnabled(!creating);
        createProgress.setVisibility(creating ? View.VISIBLE : View.GONE);
        btnCreate.setText(creating ? R.string.web_editor_creating : R.string.web_create_and_build);
    }

    private void onIconPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            File target = new File(getCacheDir(), "web_app_icon.png");
            try (InputStream input = getContentResolver().openInputStream(uri);
                 OutputStream output = new FileOutputStream(target)) {
                if (input == null) {
                    throw new IllegalStateException("Cannot read image");
                }
                byte[] buffer = new byte[8192];
                int read;
                while ((read = input.read(buffer)) != -1) {
                    output.write(buffer, 0, read);
                }
            }
            iconPath = target.getAbsolutePath();
            ImageView preview = findViewById(R.id.img_icon);
            preview.setPadding(0, 0, 0, 0);
            preview.setImageBitmap(decodeSampled(iconPath, 192));
        } catch (Exception e) {
            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
        }
    }

    private static android.graphics.Bitmap decodeSampled(String path, int maxSize) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(path, options);
        int sample = 1;
        int largest = Math.max(options.outWidth, options.outHeight);
        while (largest / sample > maxSize * 2) {
            sample *= 2;
        }
        options.inJustDecodeBounds = false;
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(path, options);
    }

    private void hideKeyboard() {
        View focus = getCurrentFocus();
        if (focus == null) {
            return;
        }
        InputMethodManager manager = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (manager != null) {
            manager.hideSoftInputFromWindow(focus.getWindowToken(), 0);
        }
    }

    private static String text(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString().trim();
    }

    private static String hostOf(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) {
            return "";
        }
        if (!value.contains("://")) {
            value = "https://" + value;
        }
        try {
            String host = Uri.parse(value).getHost();
            if (host == null) {
                return "";
            }
            if (host.startsWith("www.")) {
                host = host.substring(4);
            }
            return host;
        } catch (Exception e) {
            return "";
        }
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        executor.shutdown();
    }
}
