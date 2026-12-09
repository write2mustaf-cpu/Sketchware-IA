package pro.sketchware.activities.web;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputType;
import android.view.Gravity;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.HorizontalScrollView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import com.besome.sketch.lib.base.BaseAppCompatActivity;
import androidx.core.view.GravityCompat;
import androidx.drawerlayout.widget.DrawerLayout;

import com.google.android.material.appbar.MaterialToolbar;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.event.SelectionChangeEvent;
import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.EditorSearcher;
import pro.sketchware.R;
import pro.sketchware.activities.web.editor.WebFileOps;
import pro.sketchware.activities.web.editor.WebFileTreeView;
import pro.sketchware.activities.web.ui.WebAppSettingsActivity;
import pro.sketchware.activities.web.ui.WebSettingsUi;
import pro.sketchware.utility.EditorUtils;

/**
 * Full screen code editor for web app projects: drawer explorer, tabs, syntax highlighting,
 * search/replace, snippets and autosave.
 */
public class WebAppEditorActivity extends BaseAppCompatActivity implements WebFileTreeView.Listener {

    private static final String EXTRA_SC_ID = "sc_id";

    private String scId;
    private WebProjectConfig config;
    private CodeEditor editor;
    private DrawerLayout drawer;
    private LinearLayout tabsContainer;
    private WebFileTreeView tree;
    private TextView statusPath;
    private TextView statusPosition;
    private View findBar;
    private EditText findInput;
    private EditText replaceInput;
    private HorizontalScrollView tabsScroll;

    private final Map<String, String> buffers = new LinkedHashMap<>();
    private final Map<String, Boolean> dirty = new LinkedHashMap<>();
    private final Map<String, Integer> cursors = new LinkedHashMap<>();
    private String activePath;
    private boolean loadingFile;
    private SharedPreferences prefs;
    private final Handler autosaveHandler = new Handler(Looper.getMainLooper());
    private final Runnable autosaveTask = this::autosave;

    public static void start(android.content.Context context, String scId) {
        Intent intent = new Intent(context, WebAppEditorActivity.class);
        intent.putExtra(EXTRA_SC_ID, scId);
        context.startActivity(intent);
    }

    @Override
    public void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        scId = getIntent().getStringExtra(EXTRA_SC_ID);
        if (scId == null) {
            finish();
            return;
        }
        setContentView(R.layout.activity_web_code_editor);
        prefs = getSharedPreferences("web_editor_" + scId, MODE_PRIVATE);
        config = WebProjectConfig.load(scId);

        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setTitle(config.settings.identity.appName.isEmpty()
                ? WebSettingsUi.t("Web project", "مشروع ويب")
                : config.settings.identity.appName);
        toolbar.setSubtitle(WebSettingsUi.t("Code editor", "محرر الأكواد"));
        toolbar.setNavigationOnClickListener(v -> finish());
        toolbar.inflateMenu(R.menu.menu_web_code_editor);
        toolbar.setOnMenuItemClickListener(this::onMenuItem);

        editor = findViewById(R.id.editor);
        drawer = findViewById(R.id.drawer);
        tabsContainer = findViewById(R.id.tabs);
        tabsScroll = findViewById(R.id.tabs_scroll);
        tree = findViewById(R.id.tree);
        statusPath = findViewById(R.id.status_path);
        statusPosition = findViewById(R.id.status_position);
        findBar = findViewById(R.id.find_bar);
        findInput = findViewById(R.id.find_input);
        replaceInput = findViewById(R.id.replace_input);

        registerImportLaunchers();
        setupEditor();
        setupDrawer();
        setupFindBar();
        restoreSession();
    }

    // ------------------------------------------------------------------
    // Editor
    // ------------------------------------------------------------------

    private void setupEditor() {
        editor.setTypefaceText(EditorUtils.getTypeface(this));
        editor.setTextSize(prefs.getInt("font_size", 13));
        editor.setWordwrap(prefs.getBoolean("word_wrap", false));
        editor.getProps().symbolPairAutoCompletion = true;
        editor.getProps().autoIndent = true;
        editor.setTabWidth(4);
        editor.setHighlightCurrentLine(true);
        editor.setHighlightBracketPair(true);

        editor.subscribeEvent(ContentChangeEvent.class, (event, unsubscribe) -> {
            if (!loadingFile && activePath != null) {
                dirty.put(activePath, true);
                updateTabs();
                scheduleAutosave();
            }
        });
        editor.subscribeEvent(SelectionChangeEvent.class, (event, unsubscribe) -> updateStatus());
        updateStatus();
    }

    private void updateStatus() {
        if (editor == null) {
            return;
        }
        statusPath.setText(activePath == null ? WebSettingsUi.t("No file open", "لا يوجد ملف مفتوح")
                : activePath);
        int line = editor.getCursor().getLeftLine() + 1;
        int column = editor.getCursor().getLeftColumn() + 1;
        statusPosition.setText(line + ":" + column);
    }

    private boolean onMenuItem(MenuItem item) {
        int id = item.getItemId();
        if (id == R.id.action_save) {
            saveAll(true);
        } else if (id == R.id.action_undo) {
            editor.undo();
        } else if (id == R.id.action_redo) {
            editor.redo();
        } else if (id == R.id.action_find) {
            toggleFindBar();
        } else if (id == R.id.action_goto) {
            goToLine();
        } else if (id == R.id.action_wrap) {
            boolean wrap = !editor.isWordwrap();
            editor.setWordwrap(wrap);
            prefs.edit().putBoolean("word_wrap", wrap).apply();
        } else if (id == R.id.action_font) {
            changeFontSize();
        } else if (id == R.id.action_snippets) {
            showSnippets();
        } else if (id == R.id.action_search_project) {
            searchProject();
        } else if (id == R.id.action_export_zip) {
            exportZip();
        } else if (id == R.id.action_app_settings) {
            saveAll(false);
            WebAppSettingsActivity.start(this, scId);
        } else if (id == R.id.action_preview) {
            saveAll(false);
            WebPreviewActivity.start(this, scId);
        } else if (id == R.id.action_validate) {
            validateProject();
        } else if (id == R.id.action_build) {
            saveAll(false);
            new WebBuildProgressDialog(this, scId, apkPath -> {
            }).start();
        }
        return true;
    }

    private void changeFontSize() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(prefs.getInt("font_size", 13)));
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Font size", "حجم الخط"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Apply", "تطبيق"), (d, w) -> {
                    try {
                        int size = Integer.parseInt(input.getText().toString().trim());
                        size = Math.max(8, Math.min(32, size));
                        editor.setTextSize(size);
                        prefs.edit().putInt("font_size", size).apply();
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void goToLine() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Go to line", "الانتقال إلى سطر"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Go", "انتقال"), (d, w) -> {
                    try {
                        int line = Integer.parseInt(input.getText().toString().trim()) - 1;
                        int total = editor.getText().getLineCount();
                        line = Math.max(0, Math.min(total - 1, line));
                        int index = editor.getText().getCharIndex(line, 0);
                        editor.setSelection(index, index);
                        editor.ensureSelectionVisible();
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void showSnippets() {
        final String[][] snippets = {
                {"HTML5 page", "<!DOCTYPE html>\n<html lang=\"ar\">\n<head>\n"
                        + "  <meta charset=\"utf-8\">\n"
                        + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                        + "  <title></title>\n</head>\n<body>\n  \n</body>\n</html>\n"},
                {"<div> block", "<div class=\"\">\n  \n</div>\n"},
                {"<a> link", "<a href=\"\"></a>\n"},
                {"<img>", "<img src=\"\" alt=\"\">\n"},
                {"<script>", "<script>\n  \n</script>\n"},
                {"<style>", "<style>\n  \n</style>\n"},
                {"JS function", "function name() {\n  \n}\n"},
                {"JS addEventListener", "document.addEventListener('DOMContentLoaded', () => {\n  \n});\n"},
                {"CSS rule", ".selector {\n  \n}\n"},
                {"CSS flex center", "display: flex;\nalign-items: center;\njustify-content: center;\n"},
                {"fetch JSON", "fetch('url')\n  .then(r => r.json())\n  .then(data => console.log(data));\n"},
        };
        String[] labels = new String[snippets.length];
        for (int i = 0; i < snippets.length; i++) {
            labels[i] = snippets[i][0];
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Insert snippet", "إدراج مقطع"))
                .setItems(labels, (d, which) -> editor.commitText(snippets[which][1]))
                .show();
    }

    private void searchProject() {
        EditText input = new EditText(this);
        input.setHint(WebSettingsUi.t("Text to find", "النص المطلوب"));
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Search project", "البحث داخل المشروع"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Search", "بحث"), (d, w) -> {
                    String query = input.getText().toString();
                    if (query.isEmpty()) {
                        return;
                    }
                    List<String> results = searchInFiles(query);
                    if (results.isEmpty()) {
                        Toast.makeText(this, WebSettingsUi.t("No matches", "لا توجد نتائج"),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(WebSettingsUi.t(results.size() + " matches",
                                    results.size() + " نتيجة"))
                            .setItems(results.toArray(new String[0]), (d2, which) -> {
                                String[] parts = results.get(which).split(":", 2);
                                openFile(parts[0]);
                                if (parts.length > 1) {
                                    try {
                                        String lineText = parts[1].trim().split("\\s+", 2)[0];
                                        int line = Integer.parseInt(lineText) - 1;
                                        int index = editor.getText().getCharIndex(
                                                Math.min(line, editor.getText().getLineCount() - 1), 0);
                                        editor.setSelection(index, index);
                                        editor.ensureSelectionVisible();
                                    } catch (Exception ignored) {
                                    }
                                }
                            })
                            .show();
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private List<String> searchInFiles(String query) {
        List<String> results = new ArrayList<>();
        for (String file : WebFileOps.search(scId, "")) {
            if (!WebFileOps.isText(file)) {
                continue;
            }
            try {
                String content = WebFileOps.read(scId, file);
                int lineNumber = 0;
                for (String line : content.split("\n", -1)) {
                    lineNumber++;
                    if (line.contains(query)) {
                        results.add(file + ":" + lineNumber + "  " + trim(line));
                        if (results.size() >= 200) {
                            return results;
                        }
                    }
                }
            } catch (Exception ignored) {
            }
        }
        return results;
    }

    private String trim(String line) {
        String trimmed = line.trim();
        return trimmed.length() > 80 ? trimmed.substring(0, 80) + "…" : trimmed;
    }

    private void exportZip() {
        saveAll(false);
        try {
            String path = WebFileOps.exportZip(scId);
            Toast.makeText(this, WebSettingsUi.t("Exported to " + path, "تم التصدير إلى " + path),
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void validateProject() {
        saveAll(false);
        List<String> fatal = WebProjectValidator.fatal(scId, config);
        List<String> warnings = WebProjectValidator.warnings(scId, config);
        if (fatal.isEmpty() && warnings.isEmpty()) {
            Toast.makeText(this, R.string.web_validate_ok, Toast.LENGTH_SHORT).show();
            return;
        }
        StringBuilder message = new StringBuilder();
        for (String error : fatal) {
            message.append("• ").append(error).append('\n');
        }
        for (String warning : warnings) {
            message.append("• ").append(warning).append('\n');
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.web_validate_issues)
                .setMessage(message.toString().trim())
                .setPositiveButton(R.string.web_done, null)
                .show();
    }

    // ------------------------------------------------------------------
    // Find bar
    // ------------------------------------------------------------------

    private void setupFindBar() {
        findViewById(R.id.find_next).setOnClickListener(v -> {
            applySearch();
            editor.getSearcher().gotoNext();
        });
        findViewById(R.id.find_prev).setOnClickListener(v -> {
            applySearch();
            editor.getSearcher().gotoPrevious();
        });
        findViewById(R.id.find_close).setOnClickListener(v -> {
            findBar.setVisibility(View.GONE);
            editor.getSearcher().stopSearch();
        });
        findViewById(R.id.replace_one).setOnClickListener(v -> {
            applySearch();
            editor.getSearcher().replaceCurrentMatch(replaceInput.getText().toString());
            editor.getSearcher().gotoNext();
        });
        findViewById(R.id.replace_all).setOnClickListener(v -> {
            applySearch();
            editor.getSearcher().replaceAll(replaceInput.getText().toString());
            Toast.makeText(this, WebSettingsUi.t("Replaced all matches", "تم استبدال كل النتائج"),
                    Toast.LENGTH_SHORT).show();
        });
        findInput.setOnEditorActionListener((v, actionId, event) -> {
            applySearch();
            editor.getSearcher().gotoNext();
            return true;
        });
    }

    private void applySearch() {
        String query = findInput.getText().toString();
        if (query.isEmpty()) {
            editor.getSearcher().stopSearch();
            return;
        }
        editor.getSearcher().search(query, new EditorSearcher.SearchOptions(false, false));
    }

    private String selectedText() {
        try {
            io.github.rosemoe.sora.text.Cursor cursor = editor.getCursor();
            int start = editor.getText().getCharIndex(cursor.getLeftLine(), cursor.getLeftColumn());
            int end = editor.getText().getCharIndex(cursor.getRightLine(), cursor.getRightColumn());
            if (end <= start) {
                return "";
            }
            String text = editor.getText().toString();
            return text.substring(start, end);
        } catch (Exception e) {
            return "";
        }
    }

    private int cursorIndex() {
        io.github.rosemoe.sora.text.Cursor cursor = editor.getCursor();
        return editor.getText().getCharIndex(cursor.getLeftLine(), cursor.getLeftColumn());
    }

    private void toggleFindBar() {
        boolean show = findBar.getVisibility() != View.VISIBLE;
        findBar.setVisibility(show ? View.VISIBLE : View.GONE);
        if (show) {
            findInput.requestFocus();
            String selection = selectedText();
            if (selection != null && !selection.isEmpty() && !selection.contains("\n")) {
                findInput.setText(selection);
            }
        } else {
            editor.getSearcher().stopSearch();
        }
    }

    // ------------------------------------------------------------------
    // Drawer and tabs
    // ------------------------------------------------------------------

    private void setupDrawer() {
        tree.setListener(this);
        tree.load(scId);
        ((TextView) findViewById(R.id.drawer_title)).setText(config.settings.identity.appName.isEmpty()
                ? WebSettingsUi.t("Web project", "مشروع ويب") : config.settings.identity.appName);
        ((TextView) findViewById(R.id.drawer_subtitle)).setText(
                WebFileOps.list(scId, "", WebFileOps.SORT_NAME).size() + " "
                        + WebSettingsUi.t("items · ", "عنصر · ")
                        + WebFileTreeView.humanSize(WebFileOps.totalSize(scId)));

        EditText search = findViewById(R.id.file_search);
        search.addTextChangedListener(new android.text.TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                tree.setHighlight(s == null ? "" : s.toString());
            }

            @Override
            public void afterTextChanged(android.text.Editable s) {
            }
        });

        findViewById(R.id.btn_new_file).setOnClickListener(v -> promptCreate(false));
        findViewById(R.id.btn_new_folder).setOnClickListener(v -> promptCreate(true));
        findViewById(R.id.btn_import).setOnClickListener(v -> showImportOptions());

        toolbarNavigationOpensDrawer();
    }

    private void toolbarNavigationOpensDrawer() {
        MaterialToolbar toolbar = findViewById(R.id.toolbar);
        toolbar.setNavigationOnClickListener(v -> drawer.openDrawer(GravityCompat.START));
    }

    @Override
    public void onFileClicked(String relativePath) {
        drawer.closeDrawer(GravityCompat.START);
        openFile(relativePath);
    }

    @Override
    public void onNodeLongPressed(String relativePath, boolean directory) {
        String[] actions = directory
                ? new String[]{WebSettingsUi.t("Rename", "إعادة تسمية"),
                WebSettingsUi.t("Delete", "حذف"),
                WebSettingsUi.t("Copy path", "نسخ المسار"),
                WebSettingsUi.t("New file here", "ملف جديد هنا"),
                WebSettingsUi.t("New folder here", "مجلد جديد هنا")}
                : new String[]{WebSettingsUi.t("Open", "فتح"),
                WebSettingsUi.t("Rename", "إعادة تسمية"),
                WebSettingsUi.t("Delete", "حذف"),
                WebSettingsUi.t("Duplicate", "نسخ"),
                WebSettingsUi.t("Copy path", "نسخ المسار")};
        new MaterialAlertDialogBuilder(this)
                .setTitle(relativePath)
                .setItems(actions, (d, which) -> {
                    if (directory) {
                        handleFolderAction(relativePath, which);
                    } else {
                        handleFileAction(relativePath, which);
                    }
                })
                .show();
    }

    private void handleFolderAction(String path, int which) {
        switch (which) {
            case 0 -> promptRename(path);
            case 1 -> confirmDelete(path);
            case 2 -> copyPath(path);
            case 3 -> promptCreateIn(path, false);
            case 4 -> promptCreateIn(path, true);
            default -> {
            }
        }
    }

    private void handleFileAction(String path, int which) {
        switch (which) {
            case 0 -> openFile(path);
            case 1 -> promptRename(path);
            case 2 -> confirmDelete(path);
            case 3 -> duplicate(path);
            case 4 -> copyPath(path);
            default -> {
            }
        }
    }

    private void copyPath(String path) {
        android.content.ClipboardManager clipboard =
                (android.content.ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("path", path));
            Toast.makeText(this, WebSettingsUi.t("Path copied", "تم نسخ المسار"),
                    Toast.LENGTH_SHORT).show();
        }
    }

    private void duplicate(String path) {
        try {
            String name = new File(path).getName();
            String target = WebFileOps.uniqueName(scId, parentOf(path), name);
            WebFileOps.copy(scId, path, parentOf(path).isEmpty() ? target : parentOf(path) + "/" + target);
            refreshTree();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private String parentOf(String path) {
        int slash = path.lastIndexOf('/');
        return slash > 0 ? path.substring(0, slash) : "";
    }

    private void promptRename(String path) {
        EditText input = new EditText(this);
        input.setText(new File(path).getName());
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Rename", "إعادة تسمية"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d, w) -> {
                    try {
                        String oldName = new File(path).getName();
                        String newName = input.getText().toString().trim();
                        WebFileOps.rename(scId, path, newName);
                        if (oldName.equals(activePath) || path.equals(activePath)) {
                            String renamed = parentOf(path).isEmpty() ? newName : parentOf(path) + "/" + newName;
                            closeTab(path);
                            openFile(renamed);
                        }
                        refreshTree();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void confirmDelete(String path) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Delete", "حذف"))
                .setMessage(path)
                .setPositiveButton(WebSettingsUi.t("Delete", "حذف"), (d, w) -> {
                    try {
                        WebFileOps.delete(scId, path);
                        closeTab(path);
                        refreshTree();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void promptCreate(boolean directory) {
        promptCreateIn("", directory);
    }

    private void promptCreateIn(String dir, boolean directory) {
        EditText input = new EditText(this);
        input.setHint(directory ? "folder-name" : "page.html");
        new MaterialAlertDialogBuilder(this)
                .setTitle(directory ? WebSettingsUi.t("New folder", "مجلد جديد")
                        : WebSettingsUi.t("New file", "ملف جديد"))
                .setView(input)
                .setPositiveButton(WebSettingsUi.t("Create", "إنشاء"), (d, w) -> {
                    String name = input.getText().toString().trim();
                    String path = dir.isEmpty() ? name : dir + "/" + name;
                    try {
                        if (directory) {
                            WebFileOps.createFolder(scId, path);
                        } else {
                            WebFileOps.createFile(scId, path);
                        }
                        refreshTree();
                        if (!directory) {
                            openFile(path);
                        }
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                .show();
    }

    private void showImportOptions() {
        String[] options = {WebSettingsUi.t("Import files", "استيراد ملفات"),
                WebSettingsUi.t("Import ZIP project", "استيراد مشروع ZIP")};
        new MaterialAlertDialogBuilder(this)
                .setTitle(WebSettingsUi.t("Import", "استيراد"))
                .setItems(options, (d, which) -> {
                    if (which == 0) {
                        importFilesLauncher.launch(new String[]{"*/*"});
                    } else {
                        importZipLauncher.launch(new String[]{"application/zip", "application/x-zip-compressed"});
                    }
                })
                .show();
    }

    private androidx.activity.result.ActivityResultLauncher<String[]> importFilesLauncher;
    private androidx.activity.result.ActivityResultLauncher<String[]> importZipLauncher;

    private void registerImportLaunchers() {
        importFilesLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.OpenMultipleDocuments(),
                uris -> {
                        if (uris == null) {
                            return;
                        }
                        for (Uri uri : uris) {
                            try {
                                WebFileOps.importUri(this, scId, uri, displayName(uri), "");
                            } catch (Exception e) {
                                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                            }
                        }
                        refreshTree();
                });
        importZipLauncher = registerForActivityResult(
                new androidx.activity.result.contract.ActivityResultContracts.OpenDocument(),
                uri -> {
                        if (uri == null) {
                            return;
                        }
                        try {
                            WebFileOps.importZip(this, scId, uri, "");
                            refreshTree();
                        } catch (Exception e) {
                            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                });
    }

    private String displayName(Uri uri) {
        String name = uri.getLastPathSegment();
        if (name == null) {
            return "imported";
        }
        int slash = name.lastIndexOf('/');
        return slash >= 0 ? name.substring(slash + 1) : name;
    }

    private void refreshTree() {
        tree.refresh();
        ((TextView) findViewById(R.id.drawer_subtitle)).setText(
                WebFileOps.list(scId, "", WebFileOps.SORT_NAME).size() + " "
                        + WebSettingsUi.t("items · ", "عنصر · ")
                        + WebFileTreeView.humanSize(WebFileOps.totalSize(scId)));
    }

    // ------------------------------------------------------------------
    // Buffers and tabs
    // ------------------------------------------------------------------

    private void openFile(String path) {
        if (path == null || path.isEmpty()) {
            return;
        }
        if (path.equals(activePath)) {
            return;
        }
        if (!WebFileOps.isText(path)) {
            Toast.makeText(this, R.string.web_editor_preview_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        storeActiveBuffer();
        try {
            if (!buffers.containsKey(path)) {
                buffers.put(path, WebFileOps.read(scId, path));
                dirty.put(path, false);
            }
            activePath = path;
            loadingFile = true;
            editor.setText(buffers.get(path));
            loadingFile = false;
            EditorUtils.loadWebConfig(editor, path);
            Integer cursor = cursors.get(path);
            if (cursor != null && cursor > 0 && cursor < editor.getText().length()) {
                editor.setSelection(cursor, cursor);
            } else {
                editor.setSelection(0, 0);
            }
            editor.ensureSelectionVisible();
            tree.setActivePath(path);
            updateTabs();
            updateStatus();
            scrollTabIntoView();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void scrollTabIntoView() {
        tabsScroll.post(() -> {
            View active = tabsContainer.findViewWithTag(activePath);
            if (active != null) {
                tabsScroll.smoothScrollTo(Math.max(0, active.getLeft() - 24), 0);
            }
        });
    }

    private void storeActiveBuffer() {
        if (activePath != null && editor != null) {
            buffers.put(activePath, editor.getText().toString());
            cursors.put(activePath, cursorIndex());
        }
    }

    private void updateTabs() {
        tabsContainer.removeAllViews();
        for (String path : buffers.keySet()) {
            tabsContainer.addView(buildTab(path));
        }
    }

    private View buildTab(String path) {
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setGravity(Gravity.CENTER_VERTICAL);
        tab.setTag(path);
        tab.setPadding(WebSettingsUi.dp(this, 12), 0, WebSettingsUi.dp(this, 6), 0);
        boolean active = path.equals(activePath);
        android.graphics.drawable.GradientDrawable background =
                new android.graphics.drawable.GradientDrawable();
        background.setCornerRadius(WebSettingsUi.dp(this, 10));
        background.setColor(active ? 0x1F1F6FEB : 0x00000000);
        tab.setBackground(background);

        TextView name = new TextView(this);
        String fileName = new File(path).getName();
        name.setText(Boolean.TRUE.equals(dirty.get(path)) ? "● " + fileName : fileName);
        name.setTextSize(12.5f);
        name.setTextColor(active ? 0xFF1F6FEB : 0xFF6B7280);
        name.setSingleLine(true);
        tab.addView(name);

        TextView close = new TextView(this);
        close.setText("✕");
        close.setTextSize(11f);
        close.setTextColor(0xFF9CA3AF);
        close.setPadding(WebSettingsUi.dp(this, 8), WebSettingsUi.dp(this, 4),
                WebSettingsUi.dp(this, 4), WebSettingsUi.dp(this, 4));
        tab.addView(close);

        tab.setOnClickListener(v -> openFile(path));
        close.setOnClickListener(v -> closeTab(path));
        return tab;
    }

    private void closeTab(String path) {
        boolean wasDirty = Boolean.TRUE.equals(dirty.get(path));
        if (wasDirty) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(WebSettingsUi.t("Unsaved changes", "تغييرات غير محفوظة"))
                    .setMessage(WebSettingsUi.t("Save before closing?", "حفظ قبل الإغلاق؟"))
                    .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d, w) -> {
                        save(path);
                        doCloseTab(path);
                    })
                    .setNegativeButton(WebSettingsUi.t("Discard", "تجاهل"), (d, w) -> doCloseTab(path))
                    .setNeutralButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                    .show();
            return;
        }
        doCloseTab(path);
    }

    private void doCloseTab(String path) {
        buffers.remove(path);
        dirty.remove(path);
        cursors.remove(path);
        if (path.equals(activePath)) {
            activePath = null;
            String next = buffers.isEmpty() ? null : buffers.keySet().iterator().next();
            loadingFile = true;
            editor.setText("");
            loadingFile = false;
            if (next != null) {
                activePath = null;
                openFile(next);
            }
        }
        updateTabs();
        updateStatus();
        tree.setActivePath(activePath);
        persistSession();
    }

    private void save(String path) {
        try {
            String content = path.equals(activePath) ? editor.getText().toString() : buffers.get(path);
            if (content == null) {
                return;
            }
            WebFileOps.write(scId, path, content);
            buffers.put(path, content);
            dirty.put(path, false);
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void saveAll(boolean showToast) {
        storeActiveBuffer();
        for (String path : new ArrayList<>(buffers.keySet())) {
            if (Boolean.TRUE.equals(dirty.get(path))) {
                save(path);
            }
        }
        updateTabs();
        persistSession();
        if (showToast) {
            Toast.makeText(this, WebSettingsUi.t("Saved", "تم الحفظ"), Toast.LENGTH_SHORT).show();
        }
    }

    private void scheduleAutosave() {
        autosaveHandler.removeCallbacks(autosaveTask);
        autosaveHandler.postDelayed(autosaveTask, 2500);
    }

    private void autosave() {
        if (!prefs.getBoolean("autosave", true)) {
            return;
        }
        storeActiveBuffer();
        for (String path : new ArrayList<>(buffers.keySet())) {
            if (Boolean.TRUE.equals(dirty.get(path))) {
                save(path);
            }
        }
        updateTabs();
        persistSession();
    }

    // ------------------------------------------------------------------
    // Session
    // ------------------------------------------------------------------

    private void persistSession() {
        StringBuilder open = new StringBuilder();
        for (String path : buffers.keySet()) {
            if (open.length() > 0) {
                open.append('\n');
            }
            open.append(path);
        }
        prefs.edit()
                .putString("open_files", open.toString())
                .putString("active_file", activePath == null ? "" : activePath)
                .putInt("cursor", activePath == null ? 0 : cursorIndex())
                .apply();
    }

    private void restoreSession() {
        String open = prefs.getString("open_files", "");
        String active = prefs.getString("active_file", "");
        int cursor = prefs.getInt("cursor", 0);
        List<String> files = new ArrayList<>();
        for (String line : open.split("\n")) {
            if (!line.trim().isEmpty()) {
                files.add(line.trim());
            }
        }
        if (files.isEmpty()) {
            String start = WebProjectStore.startPageOrDefault(scId, config);
            files.add(start);
            active = start;
        }
        for (String file : files) {
            if (!new File(WebProjectConfig.wwwDir(scId), file).isFile()) {
                continue;
            }
            try {
                buffers.put(file, WebFileOps.read(scId, file));
                dirty.put(file, false);
            } catch (Exception ignored) {
            }
        }
        if (buffers.isEmpty()) {
            updateTabs();
            return;
        }
        String target = buffers.containsKey(active) ? active : buffers.keySet().iterator().next();
        activePath = null;
        openFile(target);
        if (cursor > 0) {
            cursors.put(target, cursor);
            editor.setSelection(cursor, cursor);
        }
    }

    // ------------------------------------------------------------------
    // Lifecycle
    // ------------------------------------------------------------------

    @Override
    public void onPause() {
        super.onPause();
        storeActiveBuffer();
        saveAll(false);
        persistSession();
    }

    @Override
    public void onBackPressed() {
        if (drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
            return;
        }
        boolean hasDirty = dirty.containsValue(true);
        if (hasDirty) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(WebSettingsUi.t("Unsaved changes", "تغييرات غير محفوظة"))
                    .setMessage(WebSettingsUi.t("Save before leaving?", "حفظ قبل المغادرة؟"))
                    .setPositiveButton(WebSettingsUi.t("Save", "حفظ"), (d, w) -> {
                        saveAll(false);
                        finish();
                    })
                    .setNegativeButton(WebSettingsUi.t("Discard", "تجاهل"), (d, w) -> finish())
                    .setNeutralButton(WebSettingsUi.t("Cancel", "إلغاء"), null)
                    .show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onDestroy() {
        autosaveHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
