package pro.sketchware.activities.web;

import android.graphics.Bitmap;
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
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;

/** Section 4 of the "new project" dialog: wraps a website into an installable app. */
public class CreateAppFromUrlActivity extends BaseAppCompatActivity {

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> iconPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onIconPicked);

    private TextInputLayout tilUrl;
    private TextInputLayout tilAppName;
    private TextInputEditText etUrl;
    private TextInputEditText etAppName;
    private TextInputEditText etPackage;
    private MaterialSwitch switchNavigation;
    private MaterialButton btnCreate;
    private String iconPath;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_app_from_url);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        }
        toolbar.setNavigationOnClickListener(v -> finish());

        tilUrl = findViewById(R.id.til_url);
        tilAppName = findViewById(R.id.til_app_name);
        etUrl = findViewById(R.id.et_url);
        etAppName = findViewById(R.id.et_app_name);
        etPackage = findViewById(R.id.et_package);
        switchNavigation = findViewById(R.id.switch_allow_navigation);
        btnCreate = findViewById(R.id.btn_create);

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

        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_URL;
        config.url = url;
        config.appName = appName;
        config.packageName = text(etPackage);
        config.allowNavigation = switchNavigation.isChecked();

        btnCreate.setEnabled(false);
        String selectedIcon = iconPath;
        try {
            executor.execute(() -> {
                try {
                    String scId = WebProjectStore.createProject(this, config, selectedIcon);
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        setResult(RESULT_OK);
                        WebBuildProgressDialog dialog = new WebBuildProgressDialog(this, scId, path -> finish(),
                                this::finish);
                        dialog.start();
                    });
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (isFinishing() || isDestroyed()) {
                            return;
                        }
                        btnCreate.setEnabled(true);
                        String message = e.getMessage() == null ? e.toString() : e.getMessage();
                        new com.google.android.material.dialog.MaterialAlertDialogBuilder(this)
                                .setTitle(R.string.web_build_failed_title)
                                .setMessage(getString(R.string.web_error_create_failed, message))
                                .setPositiveButton(R.string.web_done, null)
                                .show();
                    });
                }
            });
        } catch (RejectedExecutionException e) {
            btnCreate.setEnabled(true);
            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
        }
    }

    private static final long MAX_ICON_BYTES = 20L * 1024 * 1024;

    private void onIconPicked(Uri uri) {
        if (uri == null || isFinishing() || isDestroyed()) {
            return;
        }
        try {
            executor.execute(() -> {
                String path = null;
                Bitmap bitmap = null;
                try {
                    File target = new File(getCacheDir(), "web_app_icon.png");
                    try (InputStream input = getContentResolver().openInputStream(uri);
                         OutputStream output = new FileOutputStream(target)) {
                        if (input == null) {
                            throw new IllegalStateException("Cannot read image");
                        }
                        byte[] buffer = new byte[8192];
                        long total = 0;
                        int read;
                        while ((read = input.read(buffer)) != -1) {
                            total += read;
                            if (total > MAX_ICON_BYTES) {
                                throw new IOException("Icon is larger than 20 MiB");
                            }
                            output.write(buffer, 0, read);
                        }
                    }
                    bitmap = decodeBoundedIcon(target);
                    if (bitmap == null) {
                        throw new IOException("Unsupported image");
                    }
                    try (OutputStream output = new FileOutputStream(target)) {
                        if (!bitmap.compress(Bitmap.CompressFormat.PNG, 100, output)) {
                            throw new IOException("Could not normalize image");
                        }
                    }
                    path = target.getAbsolutePath();
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!isFinishing() && !isDestroyed()) {
                            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
                        }
                    });
                    return;
                }
                String finalPath = path;
                Bitmap finalBitmap = bitmap;
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        finalBitmap.recycle();
                        return;
                    }
                    iconPath = finalPath;
                    ImageView preview = findViewById(R.id.img_icon);
                    preview.setPadding(0, 0, 0, 0);
                    preview.setImageBitmap(finalBitmap);
                });
            });
        } catch (RejectedExecutionException e) {
            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
        }
    }

    private static final int MAX_ICON_PREVIEW_PX = 1024;

    private static Bitmap decodeBoundedIcon(File file) {
        BitmapFactory.Options bounds = new BitmapFactory.Options();
        bounds.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), bounds);
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            return null;
        }
        int sample = 1;
        while (bounds.outWidth / sample > MAX_ICON_PREVIEW_PX
                || bounds.outHeight / sample > MAX_ICON_PREVIEW_PX) {
            sample *= 2;
        }
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inSampleSize = sample;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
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
