package pro.sketchware.activities.web;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.view.inputmethod.InputMethodManager;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import com.besome.sketch.lib.base.BaseAppCompatActivity;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.FileOutputStream;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import pro.sketchware.R;

/** Creates a web code project from the user's own files and opens the code editor or the build. */
public class CreateAppFromWebCodeActivity extends BaseAppCompatActivity {

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> iconPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onIconPicked);

    private TextInputLayout tilName;
    private TextInputLayout tilPackage;
    private TextInputLayout tilStartPage;
    private TextInputEditText etName;
    private TextInputEditText etPackage;
    private TextInputEditText etStartPage;
    private TextInputEditText etHtml;
    private TextInputEditText etCss;
    private TextInputEditText etJs;
    private MaterialButton btnCreate;
    private MaterialButton btnBuild;
    private com.google.android.material.progressindicator.CircularProgressIndicator createProgress;
    private String iconPath;

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_create_web_code);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> finish());

        tilName = findViewById(R.id.til_name);
        tilPackage = findViewById(R.id.til_package);
        tilStartPage = findViewById(R.id.til_start_page);
        etName = findViewById(R.id.et_name);
        etPackage = findViewById(R.id.et_package);
        etStartPage = findViewById(R.id.et_start_page);
        etHtml = findViewById(R.id.et_html);
        etCss = findViewById(R.id.et_css);
        etJs = findViewById(R.id.et_js);
        btnCreate = findViewById(R.id.btn_create);
        btnBuild = findViewById(R.id.btn_build);
        createProgress = findViewById(R.id.create_progress);

        findViewById(R.id.btn_pick_icon).setOnClickListener(v -> iconPicker.launch("image/*"));
        btnCreate.setOnClickListener(v -> create(false));
        btnBuild.setOnClickListener(v -> create(true));
    }

    private void create(boolean build) {
        hideKeyboard();
        tilName.setError(null);
        tilPackage.setError(null);
        tilStartPage.setError(null);

        String name = text(etName);
        if (name.isEmpty()) {
            tilName.setError(getString(R.string.web_error_name_required));
            return;
        }
        String packageName = text(etPackage).toLowerCase(java.util.Locale.ROOT);
        if (!packageName.isEmpty() && !PACKAGE_PATTERN.matcher(packageName).matches()) {
            tilPackage.setError(getString(R.string.web_error_package_invalid));
            return;
        }
        String startPage = text(etStartPage);
        if (startPage.isEmpty()) {
            startPage = "index.html";
        }
        startPage = startPage.replace('\\', '/');
        while (startPage.startsWith("/")) {
            startPage = startPage.substring(1);
        }
        if (startPage.isEmpty() || startPage.contains("..")
                || !(startPage.toLowerCase(java.util.Locale.ROOT).endsWith(".html")
                || startPage.toLowerCase(java.util.Locale.ROOT).endsWith(".htm"))) {
            tilStartPage.setError(getString(R.string.web_error_start_page_invalid));
            return;
        }

        WebProjectConfig config = new WebProjectConfig();
        config.mode = WebProjectConfig.MODE_CODE;
        config.appName = name;
        config.packageName = packageName;
        config.startPage = startPage;

        String html = raw(etHtml);
        String css = raw(etCss);
        String js = raw(etJs);

        setCreating(true);
        String finalStartPage = startPage;
        executor.execute(() -> {
            try {
                String scId = WebProjectStore.createProject(this, config, iconPath);
                config.appName = config.settings.identity.appName;
                config.packageName = config.settings.identity.packageName;
                WebProjectStore.writeFile(scId, finalStartPage,
                        html.trim().isEmpty() ? starterHtml(name, finalStartPage) : html);
                config.startPage = finalStartPage;
                if (!css.trim().isEmpty()) {
                    WebProjectStore.writeFile(scId, "style.css", css);
                }
                if (!js.trim().isEmpty()) {
                    WebProjectStore.writeFile(scId, "app.js", js);
                }
                config.save(scId);
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    if (build) {
                        WebBuildProgressDialog dialog =
                                new WebBuildProgressDialog(this, scId, path -> finish());
                        dialog.setOnFinished(success -> {
                            if (!success) {
                                setCreating(false);
                            }
                        });
                        dialog.start();
                    } else {
                        WebAppEditorActivity.start(this, scId);
                        finish();
                    }
                });
            } catch (Exception e) {
                runOnUiThread(() -> {
                    if (isFinishing() || isDestroyed()) {
                        return;
                    }
                    setCreating(false);
                    String message = e.getMessage() == null ? e.toString() : e.getMessage();
                    new MaterialAlertDialogBuilder(this)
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
        btnBuild.setEnabled(!creating);
        createProgress.setVisibility(creating ? android.view.View.VISIBLE : android.view.View.GONE);
        btnCreate.setText(creating ? R.string.web_editor_creating : R.string.web_editor_create_open_short);
    }

    private void onIconPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        try {
            File target = new File(getCacheDir(), "web_code_icon.png");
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
            android.widget.ImageView preview = findViewById(R.id.img_icon);
            preview.setPadding(0, 0, 0, 0);
            preview.setImageBitmap(decodeSampled(iconPath, 192));
        } catch (Exception e) {
            new MaterialAlertDialogBuilder(this)
                    .setMessage(e.getMessage() == null ? e.toString() : e.getMessage())
                    .setPositiveButton(R.string.web_done, null)
                    .show();
        }
    }

    private static Bitmap decodeSampled(String path, int maxSize) {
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
        android.view.View focus = getCurrentFocus();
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

    private static String raw(TextInputEditText editText) {
        return editText.getText() == null ? "" : editText.getText().toString();
    }

    private static String starterHtml(String appName, String startPage) {
        int depth = startPage.split("/").length - 1;
        String prefix = "../".repeat(Math.max(0, depth));
        String title = appName.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!DOCTYPE html>\n<html lang=\"en\">\n<head>\n"
                + "  <meta charset=\"utf-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "  <title>" + title + "</title>\n"
                + "  <link rel=\"stylesheet\" href=\"" + prefix + "style.css\">\n"
                + "</head>\n<body>\n"
                + "  <h1>" + title + "</h1>\n"
                + "  <script src=\"" + prefix + "app.js\"></script>\n"
                + "</body>\n</html>\n";
    }

    @Override
    public void onDestroy() {
        executor.shutdown();
        super.onDestroy();
    }
}
