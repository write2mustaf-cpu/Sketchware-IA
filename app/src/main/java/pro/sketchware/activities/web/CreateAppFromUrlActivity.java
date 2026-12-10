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
import pro.sketchware.ui.LuxeUi;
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
    private MaterialButton btnPreview;
    private MaterialButton btnDetect;
    private com.google.android.material.progressindicator.CircularProgressIndicator createProgress;
    private com.google.android.material.progressindicator.CircularProgressIndicator detectProgress;
    private volatile String iconPath;
    private boolean creating;
    private boolean metadataBusy;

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
        btnPreview = findViewById(R.id.btn_preview);
        btnDetect = findViewById(R.id.btn_detect);
        createProgress = findViewById(R.id.create_progress);
        detectProgress = findViewById(R.id.detect_progress);

        findViewById(R.id.btn_pick_icon).setOnClickListener(v -> iconPicker.launch("image/*"));
        btnCreate.setOnClickListener(v -> createProject());
        btnPreview.setOnClickListener(v -> previewSite());
        btnDetect.setOnClickListener(v -> detectSite());

        etUrl.setOnFocusChangeListener((v, hasFocus) -> {
            if (!hasFocus && etAppName.getText() != null && etAppName.getText().toString().trim().isEmpty()) {
                String host = hostOf(etUrl.getText() == null ? "" : etUrl.getText().toString());
                if (!host.isEmpty()) {
                    etAppName.setText(host);
                }
            }
        });
    }

    private void previewSite() {
        String url = normalizedUrl();
        if (url == null) {
            return;
        }
        WebPreviewActivity.startUrl(this, url, text(etAppName));
    }

    private void detectSite() {
        String url = normalizedUrl();
        if (url == null || metadataBusy) {
            return;
        }
        setMetadataBusy(true);
        executor.execute(() -> {
            String title = "";
            String downloadedIcon = null;
            String error = null;
            try {
                WebMetadataFetcher.Metadata metadata = WebMetadataFetcher.fetch(url);
                title = metadata.title;
                if (iconPath == null && !metadata.iconUrl.isEmpty()) {
                    File target = new File(getCacheDir(), "web_app_icon_auto.png");
                    try {
                        WebMetadataFetcher.download(metadata.iconUrl, target);
                        if (BitmapFactory.decodeFile(target.getAbsolutePath()) != null) {
                            downloadedIcon = target.getAbsolutePath();
                        }
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception e) {
                error = e.getMessage() == null ? e.toString() : e.getMessage();
            }
            String finalTitle = title;
            String finalIcon = downloadedIcon;
            String finalError = error;
            runOnUiThread(() -> {
                if (isFinishing() || isDestroyed()) {
                    return;
                }
                setMetadataBusy(false);
                if (finalError != null) {
                    SketchwareUtil.toastError(getString(R.string.web_metadata_failed, finalError));
                    return;
                }
                String currentName = text(etAppName);
                if (!finalTitle.isEmpty()
                        && (currentName.isEmpty() || currentName.equalsIgnoreCase(hostOf(url)))) {
                    etAppName.setText(finalTitle);
                }
                if (finalIcon != null && iconPath == null) {
                    iconPath = finalIcon;
                    showIcon(finalIcon);
                }
                if (finalTitle.isEmpty() && finalIcon == null) {
                    SketchwareUtil.toast(getString(R.string.web_metadata_not_found));
                } else {
                    SketchwareUtil.toast(getString(R.string.web_metadata_found));
                }
            });
        });
    }

    private String normalizedUrl() {
        tilUrl.setError(null);
        try {
            return WebProjectStore.normalizeUrl(text(etUrl));
        } catch (Exception e) {
            tilUrl.setError(getString(R.string.web_error_url_required));
            return null;
        }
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
        this.creating = creating;
        btnCreate.setEnabled(!creating && !metadataBusy);
        btnPreview.setEnabled(!creating && !metadataBusy);
        btnDetect.setEnabled(!creating && !metadataBusy);
        createProgress.setVisibility(creating ? View.VISIBLE : View.GONE);
        btnCreate.setText(creating ? R.string.web_editor_creating : R.string.web_create_and_build);
        if (creating) {
            LuxeUi.showLoading(btnCreate);
        } else {
            LuxeUi.hideLoading(btnCreate);
        }
    }

    private void setMetadataBusy(boolean busy) {
        metadataBusy = busy;
        btnDetect.setEnabled(!busy && !creating);
        btnPreview.setEnabled(!busy && !creating);
        btnCreate.setEnabled(!busy && !creating);
        detectProgress.setVisibility(busy ? View.VISIBLE : View.GONE);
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
            showIcon(iconPath);
        } catch (Exception e) {
            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
        }
    }

    private void showIcon(String path) {
        ImageView preview = findViewById(R.id.img_icon);
        preview.setPadding(0, 0, 0, 0);
        preview.setImageBitmap(decodeSampled(path, 192));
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
