package pro.sketchware.activities.web;

import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.net.Uri;
import android.os.Bundle;
import android.provider.OpenableColumns;
import android.view.inputmethod.InputMethodManager;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.documentfile.provider.DocumentFile;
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
import pro.sketchware.ui.LuxeUi;

/** Creates a web code project from the user's own files and opens the code editor or the build. */
public class CreateAppFromWebCodeActivity extends BaseAppCompatActivity {

    private static final Pattern PACKAGE_PATTERN =
            Pattern.compile("^[a-z][a-z0-9_]*(\\.[a-z][a-z0-9_]*)+$");

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String> iconPicker =
            registerForActivityResult(new ActivityResultContracts.GetContent(), this::onIconPicked);
    private final ActivityResultLauncher<String[]> zipPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocument(), this::onZipPicked);
    private final ActivityResultLauncher<Uri> folderPicker =
            registerForActivityResult(new ActivityResultContracts.OpenDocumentTree(), this::onFolderPicked);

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
    private MaterialButton btnImportZip;
    private MaterialButton btnImportFolder;
    private MaterialButton btnPreviewCode;
    private com.google.android.material.progressindicator.CircularProgressIndicator createProgress;
    private TextView tvZipName;
    private Uri zipUri;
    private Uri folderUri;
    private volatile String iconPath;
    private boolean creating;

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
        btnImportZip = findViewById(R.id.btn_import_zip);
        btnImportFolder = findViewById(R.id.btn_import_folder);
        btnPreviewCode = findViewById(R.id.btn_preview_code);
        createProgress = findViewById(R.id.create_progress);
        tvZipName = findViewById(R.id.tv_zip_name);

        findViewById(R.id.btn_pick_icon).setOnClickListener(v -> iconPicker.launch("image/*"));
        btnImportZip.setOnClickListener(v -> zipPicker.launch(
                new String[]{"application/zip", "application/x-zip-compressed", "application/octet-stream"}));
        btnImportFolder.setOnClickListener(v -> folderPicker.launch(null));
        btnPreviewCode.setOnClickListener(v -> previewCode());
        tvZipName.setOnClickListener(v -> clearSource());
        btnCreate.setOnClickListener(v -> create(false));
        btnBuild.setOnClickListener(v -> create(true));
    }

    private void onZipPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        folderUri = null;
        zipUri = uri;
        showSource(displayName(uri));
    }

    private void onFolderPicked(Uri uri) {
        if (uri == null) {
            return;
        }
        zipUri = null;
        folderUri = uri;
        String name = displayName(uri);
        try {
            DocumentFile folder = DocumentFile.fromTreeUri(this, uri);
            if (folder != null && folder.getName() != null && !folder.getName().trim().isEmpty()) {
                name = folder.getName();
            }
        } catch (RuntimeException ignored) {
        }
        showSource(name);
    }

    private void showSource(String name) {
        tvZipName.setText(getString(R.string.web_code_import_zip_selected, name));
        tvZipName.setVisibility(android.view.View.VISIBLE);
        setCodeFieldsEnabled(false);
        btnPreviewCode.setEnabled(false);
    }

    private void clearSource() {
        if (creating) {
            return;
        }
        zipUri = null;
        folderUri = null;
        tvZipName.setText("");
        tvZipName.setVisibility(android.view.View.GONE);
        setCodeFieldsEnabled(true);
        btnPreviewCode.setEnabled(true);
    }

    private boolean hasSource() {
        return zipUri != null || folderUri != null;
    }

    private void setCodeFieldsEnabled(boolean enabled) {
        etHtml.setEnabled(enabled);
        etCss.setEnabled(enabled);
        etJs.setEnabled(enabled);
    }

    private String displayName(Uri uri) {
        try (Cursor cursor = getContentResolver().query(uri, null, null, null, null)) {
            if (cursor != null && cursor.moveToFirst()) {
                int index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (index >= 0) {
                    String name = cursor.getString(index);
                    if (name != null && !name.trim().isEmpty()) {
                        return name;
                    }
                }
            }
        } catch (Exception ignored) {
        }
        String last = uri.getLastPathSegment();
        return last == null || last.trim().isEmpty() ? "project.zip" : last;
    }

    private void previewCode() {
        if (hasSource()) {
            return;
        }
        String name = text(etName);
        String html = raw(etHtml);
        if (html.trim().isEmpty()) {
            html = previewStarterHtml(name.isEmpty()
                    ? getString(R.string.web_preview_title) : name);
        }
        String preview = injectPreviewAssets(html, raw(etCss), raw(etJs));
        try {
            File target = new File(getCacheDir(), "web_code_preview.html");
            try (java.io.FileWriter writer = new java.io.FileWriter(target, false)) {
                writer.write(preview);
            }
            WebPreviewActivity.startUrl(this, Uri.fromFile(target).toString(), name);
        } catch (Exception e) {
            new pro.sketchware.ui.LuxeDialogBuilder(this)
                    .setMessage(e.getMessage() == null ? e.toString() : e.getMessage())
                    .setPositiveButton(R.string.web_done, null)
                    .show();
        }
    }

    private static String previewStarterHtml(String title) {
        String safe = title.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return "<!DOCTYPE html>\n<html lang=\"ar\">\n<head>\n"
                + "  <meta charset=\"utf-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "  <title>" + safe + "</title>\n"
                + "</head>\n<body>\n  <h1>" + safe + "</h1>\n</body>\n</html>\n";
    }

    private static String injectPreviewAssets(String html, String css, String js) {
        String result = html;
        if (!css.trim().isEmpty()) {
            String style = "<style>" + css + "</style>";
            int head = result.toLowerCase(java.util.Locale.ROOT).indexOf("</head>");
            result = head >= 0
                    ? result.substring(0, head) + style + result.substring(head)
                    : style + result;
        }
        if (!js.trim().isEmpty()) {
            String script = "<script>" + js + "</script>";
            int body = result.toLowerCase(java.util.Locale.ROOT).lastIndexOf("</body>");
            result = body >= 0
                    ? result.substring(0, body) + script + result.substring(body)
                    : result + script;
        }
        return result;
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

        String html = !hasSource() ? raw(etHtml) : "";
        String css = !hasSource() ? raw(etCss) : "";
        String js = !hasSource() ? raw(etJs) : "";
        Uri selectedZip = zipUri;
        Uri selectedFolder = folderUri;

        setCreating(true);
        String finalStartPage = startPage;
        executor.execute(() -> {
            try {
                if (selectedZip != null && !WebProjectStore.zipContainsHtml(this, selectedZip)) {
                    throw new IllegalStateException(getString(R.string.web_code_import_zip_empty));
                }
                if (selectedFolder != null
                        && !WebProjectStore.folderContainsHtml(this, selectedFolder)) {
                    throw new IllegalStateException(getString(R.string.web_code_import_folder_empty));
                }
                String scId = WebProjectStore.createProject(this, config, iconPath);
                config.appName = config.settings.identity.appName;
                config.packageName = config.settings.identity.packageName;
                if (selectedZip != null || selectedFolder != null) {
                    WebProjectStore.deleteFile(scId, "index.html");
                    WebProjectStore.deleteFile(scId, "style.css");
                    WebProjectStore.deleteFile(scId, "app.js");
                    if (selectedZip != null) {
                        WebProjectStore.importZip(this, scId, selectedZip);
                    } else {
                        WebProjectStore.importFolder(this, scId, selectedFolder);
                    }
                    String firstPage = WebProjectStore.firstHtmlPage(scId);
                    if (firstPage == null) {
                        throw new IllegalStateException(selectedZip != null
                                ? getString(R.string.web_code_import_zip_empty)
                                : getString(R.string.web_code_import_folder_empty));
                    }
                    config.startPage = new File(WebProjectConfig.wwwDir(scId), finalStartPage).isFile()
                            ? finalStartPage : firstPage;
                } else {
                    WebProjectStore.writeFile(scId, finalStartPage,
                            html.trim().isEmpty() ? starterHtml(name, finalStartPage) : html);
                    config.startPage = finalStartPage;
                    if (!css.trim().isEmpty()) {
                        WebProjectStore.writeFile(scId, "style.css", css);
                    }
                    if (!js.trim().isEmpty()) {
                        WebProjectStore.writeFile(scId, "app.js", js);
                    }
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
                    new pro.sketchware.ui.LuxeDialogBuilder(this)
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
        btnCreate.setEnabled(!creating);
        btnBuild.setEnabled(!creating);
        btnImportZip.setEnabled(!creating);
        btnImportFolder.setEnabled(!creating);
        btnPreviewCode.setEnabled(!creating && !hasSource());
        tvZipName.setEnabled(!creating);
        createProgress.setVisibility(creating ? android.view.View.VISIBLE : android.view.View.GONE);
        btnCreate.setText(creating ? R.string.web_editor_creating : R.string.web_editor_create_open_short);
        if (creating) {
            LuxeUi.showLoading(btnCreate);
            LuxeUi.showLoading(btnBuild);
        } else {
            LuxeUi.hideLoading(btnCreate);
            LuxeUi.hideLoading(btnBuild);
        }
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
            new pro.sketchware.ui.LuxeDialogBuilder(this)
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
