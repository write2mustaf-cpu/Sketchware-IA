package pro.sketchware.activities.web;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.InputType;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ListView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;

import java.io.File;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.RejectedExecutionException;

import io.github.rosemoe.sora.lang.EmptyLanguage;
import io.github.rosemoe.sora.widget.CodeEditor;
import pro.sketchware.R;
import pro.sketchware.utility.EditorUtils;
import pro.sketchware.utility.SketchwareUtil;
import pro.sketchware.workspace.RecentProjectsRegistry;

/**
 * Section 5 of the "new project" dialog: an editor for projects made of HTML/CSS/JS files,
 * with a live preview and the same on-device APK build used by the rest of the IDE.
 */
public class WebAppEditorActivity extends BaseAppCompatActivity {

    private static final String EXTRA_SC_ID = "sc_id";

    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final ActivityResultLauncher<String[]> importer =
            registerForActivityResult(new ActivityResultContracts.OpenMultipleDocuments(), this::onFilesPicked);

    private String scId;
    private WebProjectConfig config;
    private CodeEditor editor;
    private WebView preview;
    private ListView fileList;
    private final List<String> files = new ArrayList<>();
    private ArrayAdapter<String> filesAdapter;
    private WebBuildProgressDialog buildDialog;
    private String currentFile;
    private boolean modified;
    private boolean previewVisible;
    private volatile boolean destroyed;

    @Override
    public void onCreate(Bundle savedInstanceState) {
        enableEdgeToEdgeNoContrast();
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_web_app_editor);

        scId = getIntent().getStringExtra(EXTRA_SC_ID);
        if (scId == null) {
            promptCreateProject();
            return;
        }
        config = WebProjectConfig.load(scId);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        setSupportActionBar(toolbar);
        if (getSupportActionBar() != null) {
            getSupportActionBar().setDisplayHomeAsUpEnabled(true);
            getSupportActionBar().setTitle(String.valueOf(RecentProjectsRegistry.b(scId).get("my_ws_name")));
        }
        toolbar.setNavigationOnClickListener(v -> handleBack());

        editor = findViewById(R.id.editor);
        preview = findViewById(R.id.preview);
        fileList = findViewById(R.id.file_list);

        editor.setTypefaceText(EditorUtils.getTypeface(this));
        editor.setTextSize(14);

        filesAdapter = new ArrayAdapter<>(this, R.layout.item_web_file, R.id.file_name, files);
        fileList.setAdapter(filesAdapter);
        fileList.setOnItemClickListener((parent, view, position, id) -> openFile(files.get(position)));
        fileList.setOnItemLongClickListener((parent, view, position, id) -> {
            confirmDelete(files.get(position));
            return true;
        });

        WebSettings settings = preview.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setSafeBrowsingEnabled(true);
        settings.setMediaPlaybackRequiresUserGesture(true);
        settings.setLoadWithOverviewMode(true);
        settings.setUseWideViewPort(true);
        if (config.isUrlMode()) {
            // A remote page has no reason to read the device filesystem.
            settings.setAllowFileAccess(false);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccessFromFileURLs(false);
            settings.setAllowUniversalAccessFromFileURLs(false);
        } else {
            // Local projects need relative file:// assets; keep universal
            // access limited to code mode so their fetch/XHR calls still work.
            settings.setAllowFileAccess(true);
            settings.setAllowContentAccess(false);
            settings.setAllowFileAccessFromFileURLs(true);
            settings.setAllowUniversalAccessFromFileURLs(true);
        }
        preview.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                if (request == null || request.getUrl() == null) {
                    return false;
                }
                String scheme = request.getUrl().getScheme();
                if ("mailto".equalsIgnoreCase(scheme) || "tel".equalsIgnoreCase(scheme)) {
                    try {
                        startActivity(new Intent(Intent.ACTION_VIEW, request.getUrl()));
                    } catch (Exception ignored) {
                    }
                    return true;
                }
                if (!config.isUrlMode()) {
                    return false;
                }
                if ("http".equalsIgnoreCase(scheme) || "https".equalsIgnoreCase(scheme)) {
                    return false;
                }
                return true;
            }
        });

        if (config.isUrlMode()) {
            showUrlPanel();
        } else {
            showCodePanel();
        }
    }

    private void promptCreateProject() {
        View view = getLayoutInflater().inflate(R.layout.dialog_web_new_project, null);
        TextInputEditText name = view.findViewById(R.id.et_app_name);
        TextInputEditText pkg = view.findViewById(R.id.et_package);
        var dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.project_type_web_code)
                .setView(view)
                .setCancelable(false)
                .setPositiveButton(R.string.common_word_create, null)
                .setNegativeButton(R.string.common_word_cancel, (d, which) -> finish())
                .create();
        dialog.setOnShowListener(d -> dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String appName = name.getText() == null ? "" : name.getText().toString().trim();
                    if (appName.isEmpty()) {
                        name.setError(getString(R.string.web_error_name_required));
                        return;
                    }
                    dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(false);
                    WebProjectConfig config = new WebProjectConfig();
                    config.mode = WebProjectConfig.MODE_CODE;
                    config.appName = appName;
                    config.packageName = pkg.getText() == null ? "" : pkg.getText().toString().trim();
                    submitBackground(() -> {
                        try {
                            String newId = WebProjectStore.createProject(this, config, null);
                            runOnUiThread(() -> {
                                if (destroyed) {
                                    return;
                                }
                                dialog.dismiss();
                                setResult(RESULT_OK);
                                startActivity(new Intent(this, WebAppEditorActivity.class)
                                        .putExtra(EXTRA_SC_ID, newId));
                                finish();
                            });
                        } catch (Exception e) {
                            runOnUiThread(() -> {
                                if (destroyed) {
                                    return;
                                }
                                dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                                String message = e.getMessage() == null ? e.toString() : e.getMessage();
                                SketchwareUtil.toastError(getString(R.string.web_error_create_failed, message));
                            });
                        }
                    });
                }));
        dialog.show();
    }

    private void showUrlPanel() {
        findViewById(R.id.code_panel).setVisibility(View.GONE);
        View panel = findViewById(R.id.url_panel);
        panel.setVisibility(View.VISIBLE);
        TextInputEditText url = findViewById(R.id.et_url);
        url.setText(config.url);
        findViewById(R.id.btn_save_url).setOnClickListener(v -> {
            try {
                config.url = WebProjectStore.normalizeUrl(url.getText() == null ? "" : url.getText().toString());
                config.save(scId);
                SketchwareUtil.toast(getString(R.string.web_editor_url_saved));
            } catch (Exception e) {
                SketchwareUtil.toastError(getString(R.string.web_error_url_required));
            }
        });
    }

    private void showCodePanel() {
        findViewById(R.id.url_panel).setVisibility(View.GONE);
        findViewById(R.id.code_panel).setVisibility(View.VISIBLE);
        loadFiles();
        String start = WebProjectStore.startPageOrDefault(scId, config);
        if (files.contains(start)) {
            openFile(start);
        } else if (!files.isEmpty()) {
            openFile(files.get(0));
        }
    }

    private void loadFiles() {
        files.clear();
        files.addAll(WebProjectStore.listFiles(scId));
        if (filesAdapter != null) {
            filesAdapter.notifyDataSetChanged();
        }
    }

    private void openFile(String name) {
        saveCurrentFile();
        if (!WebProjectStore.isTextFile(name)) {
            SketchwareUtil.toast(getString(R.string.web_editor_preview_unavailable));
            return;
        }
        currentFile = name;
        modified = false;
        editor.setText(WebProjectStore.readFile(scId, name));
        applyLanguage(name);
    }

    private void applyLanguage(String name) {
        String ext = WebProjectStore.extensionOf(name);
        switch (ext) {
            case "xml", "html", "htm", "svg" -> EditorUtils.loadXmlConfig(editor);
            case "java" -> EditorUtils.loadJavaConfig(editor);
            default -> {
                editor.setEditorLanguage(new EmptyLanguage());
                editor.setColorScheme(EditorUtils.getMaterialStyledScheme(editor));
                editor.setPinLineNumber(true);
            }
        }
    }

    private void saveCurrentFile() {
        if (currentFile == null) {
            return;
        }
        String text = editor.getText().toString();
        if (text.equals(WebProjectStore.readFile(scId, currentFile))) {
            modified = false;
            return;
        }
        WebProjectStore.writeFile(scId, currentFile, text);
        modified = false;
    }

    private void confirmDelete(String name) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.web_editor_delete_file)
                .setMessage(name)
                .setPositiveButton(R.string.common_word_delete, (dialog, which) -> {
                    saveCurrentFile();
                    WebProjectStore.deleteFile(scId, name);
                    if (name.equals(currentFile)) {
                        currentFile = null;
                        editor.setText("");
                    }
                    loadFiles();
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void addFile() {
        EditText input = new EditText(this);
        input.setHint(R.string.web_editor_new_file_hint);
        input.setInputType(InputType.TYPE_CLASS_TEXT);
        FrameLayout container = new FrameLayout(this);
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        container.setPadding(padding, padding / 2, padding, 0);
        container.addView(input);
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.web_editor_new_file_title)
                .setView(container)
                .setPositiveButton(R.string.common_word_add, (dialog, which) -> {
                    String name = input.getText().toString().trim().replace('\\', '/');
                    while (name.startsWith("/")) {
                        name = name.substring(1);
                    }
                    if (!WebProjectStore.isValidNewFilePath(name)) {
                        SketchwareUtil.toastError(getString(R.string.web_editor_invalid_file_name));
                        return;
                    }
                    try {
                        WebProjectStore.createFile(scId, name);
                    } catch (IllegalArgumentException e) {
                        SketchwareUtil.toastError(getString(R.string.web_editor_file_exists));
                        return;
                    }
                    loadFiles();
                    openFile(name);
                })
                .setNegativeButton(R.string.common_word_cancel, null)
                .show();
    }

    private void submitBackground(Runnable task) {
        try {
            executor.execute(task);
        } catch (RejectedExecutionException e) {
            if (!destroyed) {
                SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
            }
        }
    }

    private void onFilesPicked(List<Uri> uris) {
        if (uris == null || uris.isEmpty()) {
            return;
        }
        submitBackground(() -> {
            for (Uri uri : uris) {
                try {
                    String name = SketchwareUtil.getSafDocumentDisplayName(uri).orElse("imported");
                    WebProjectStore.importUri(this, scId, uri, name);
                } catch (Exception e) {
                    runOnUiThread(() -> {
                        if (!destroyed) {
                            SketchwareUtil.toastError(getString(R.string.common_error_an_error_occurred));
                        }
                    });
                }
            }
            if (!destroyed) {
                runOnUiThread(() -> {
                    if (!destroyed) {
                        loadFiles();
                    }
                });
            }
        });
    }

    private void togglePreview() {
        if (config.isUrlMode()) {
            if (!previewVisible) {
                TextInputEditText urlField = findViewById(R.id.et_url);
                String raw = urlField.getText() == null ? "" : urlField.getText().toString().trim();
                urlField.setError(null);
                try {
                    config.url = WebProjectStore.normalizeUrl(raw);
                    config.save(scId);
                } catch (Exception e) {
                    urlField.setError(getString(R.string.web_error_url_required));
                    return;
                }
            }
            previewVisible = !previewVisible;
            if (previewVisible) {
                preview.setVisibility(View.VISIBLE);
                preview.loadUrl(config.url);
            } else {
                preview.setVisibility(View.GONE);
            }
            return;
        }
        saveCurrentFile();
        previewVisible = !previewVisible;
        if (previewVisible) {
            if (currentFile != null && (currentFile.endsWith(".html") || currentFile.endsWith(".htm"))) {
                config.startPage = currentFile;
                config.save(scId);
            }
            String page = WebProjectStore.startPageOrDefault(scId, config);
            File file = WebProjectStore.resolveInside(new File(WebProjectConfig.wwwDir(scId)), page);
            if (file == null || !file.isFile()) {
                previewVisible = false;
                SketchwareUtil.toast(getString(R.string.web_editor_preview_unavailable));
                return;
            }
            preview.setVisibility(View.VISIBLE);
            editor.setVisibility(View.GONE);
            preview.loadUrl(Uri.fromFile(file).toString());
        } else {
            preview.setVisibility(View.GONE);
            editor.setVisibility(View.VISIBLE);
        }
    }

    private void build() {
        if (buildDialog != null && buildDialog.isRunning()) {
            return;
        }
        if (config.isUrlMode()) {
            TextInputEditText urlField = findViewById(R.id.et_url);
            String raw = urlField.getText() == null ? "" : urlField.getText().toString().trim();
            urlField.setError(null);
            try {
                config.url = WebProjectStore.normalizeUrl(raw);
            } catch (Exception e) {
                urlField.setError(getString(R.string.web_error_url_required));
                return;
            }
        } else {
            saveCurrentFile();
            if (currentFile != null && (currentFile.endsWith(".html") || currentFile.endsWith(".htm"))) {
                config.startPage = currentFile;
            }
        }
        config.save(scId);
        buildDialog = new WebBuildProgressDialog(this, scId, path -> {
        });
        buildDialog.start();
    }

    private void handleBack() {
        if (previewVisible) {
            togglePreview();
            return;
        }
        saveCurrentFile();
        finish();
    }

    @Override
    public void onBackPressed() {
        if (previewVisible) {
            togglePreview();
            return;
        }
        saveCurrentFile();
        super.onBackPressed();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        if (config == null) {
            return false;
        }
        if (!config.isUrlMode()) {
            menu.add(Menu.NONE, 0, 0, R.string.web_editor_add_file)
                    .setIcon(R.drawable.ic_mtrl_add)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
            menu.add(Menu.NONE, 1, 1, R.string.web_editor_import)
                    .setIcon(R.drawable.ic_mtrl_file_picked)
                    .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        }
        menu.add(Menu.NONE, 2, 2, R.string.web_editor_preview)
                .setIcon(R.drawable.ic_mtrl_visibility)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        menu.add(Menu.NONE, 3, 3, R.string.web_editor_build)
                .setIcon(R.drawable.ic_kelivo_hammer)
                .setShowAsAction(MenuItem.SHOW_AS_ACTION_IF_ROOM);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(MenuItem item) {
        if (config == null) {
            return super.onOptionsItemSelected(item);
        }
        switch (item.getItemId()) {
            case 0 -> {
                addFile();
                return true;
            }
            case 1 -> {
                importer.launch(new String[]{"*/*"});
                return true;
            }
            case 2 -> {
                togglePreview();
                return true;
            }
            case 3 -> {
                build();
                return true;
            }
            default -> {
                return super.onOptionsItemSelected(item);
            }
        }
    }

    @Override
    public void onPause() {
        super.onPause();
        saveCurrentFile();
    }

    @Override
    public void onDestroy() {
        destroyed = true;
        WebView webView = preview;
        preview = null;
        if (webView != null) {
            ViewParent parent = webView.getParent();
            if (parent instanceof ViewGroup) {
                ((ViewGroup) parent).removeView(webView);
            }
            webView.stopLoading();
            webView.loadUrl("about:blank");
            webView.clearHistory();
            webView.removeAllViews();
            webView.destroy();
        }
        if (buildDialog != null) {
            buildDialog.cancel();
            buildDialog = null;
        }
        executor.shutdownNow();
        super.onDestroy();
    }
}
