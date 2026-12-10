package pro.sketchware.activities.web;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.core.view.GravityCompat;
import androidx.core.widget.NestedScrollView;
import androidx.drawerlayout.widget.DrawerLayout;

import com.besome.sketch.lib.base.BaseAppCompatActivity;
import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.color.MaterialColors;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.io.File;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import io.github.rosemoe.sora.event.ContentChangeEvent;
import io.github.rosemoe.sora.event.SelectionChangeEvent;
import io.github.rosemoe.sora.widget.CodeEditor;
import io.github.rosemoe.sora.widget.EditorSearcher;
import pro.sketchware.R;
import pro.sketchware.activities.web.editor.WebEditorUi;
import pro.sketchware.activities.web.editor.WebFileOps;
import pro.sketchware.activities.web.editor.WebFileTreeView;
import pro.sketchware.activities.web.ui.WebAppSettingsActivity;
import pro.sketchware.utility.EditorUtils;

/**
 * Full screen web code editor with a Material 3 toolbar, file panel, tabs, syntax highlighting,
 * search/replace, snippets, symbol keys and build/preview actions.
 */
public class WebAppEditorActivity extends BaseAppCompatActivity implements WebFileTreeView.Listener {

    private static final String EXTRA_SC_ID = "sc_id";
    private static final int BUILD_IDLE = 0;
    private static final int BUILD_LOADING = 1;
    private static final int BUILD_SUCCESS = 2;
    private static final int BUILD_FAILURE = 3;

    private String scId;
    private WebProjectConfig config;
    private CodeEditor editor;
    private DrawerLayout drawer;
    private LinearLayout tabsContainer;
    private WebFileTreeView tree;
    private TextView toolbarTitle;
    private TextView statusName;
    private TextView statusType;
    private TextView statusPosition;
    private View dirtyDot;
    private View findBar;
    private EditText findInput;
    private EditText replaceInput;
    private HorizontalScrollView tabsScroll;
    private MaterialButton btnUndo;
    private MaterialButton btnRedo;
    private MaterialButton btnSave;
    private MaterialButton btnPreview;
    private MaterialButton btnBuild;
    private CircularProgressIndicator buildSpinner;

    private final Map<String, String> buffers = new LinkedHashMap<>();
    private final Map<String, Boolean> dirty = new LinkedHashMap<>();
    private final Map<String, Integer> cursors = new LinkedHashMap<>();
    private String activePath;
    private boolean loadingFile;
    private boolean buildRunning;
    private BottomSheetDialog activeSheet;
    private SharedPreferences prefs;
    private final Handler autosaveHandler = new Handler(Looper.getMainLooper());
    private final Handler uiHandler = new Handler(Looper.getMainLooper());
    private final Runnable autosaveTask = this::autosave;
    private final Runnable resetBuildState = () -> {
        if (!buildRunning) {
            setBuildState(BUILD_IDLE);
        }
    };
    private final Runnable resetSaveState = () -> {
        if (btnSave != null) {
            btnSave.setIconResource(R.drawable.ic_mtrl_save);
            btnSave.setIconTint(ColorStateList.valueOf(
                    MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0)));
            btnSave.setContentDescription(getString(R.string.web_editor_save));
            updateTitleState();
        }
    };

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

        editor = findViewById(R.id.editor);
        drawer = findViewById(R.id.drawer);
        tabsContainer = findViewById(R.id.tabs);
        tabsScroll = findViewById(R.id.tabs_scroll);
        tree = findViewById(R.id.tree);
        toolbarTitle = findViewById(R.id.toolbar_title);
        dirtyDot = findViewById(R.id.toolbar_dirty);
        statusName = findViewById(R.id.status_name);
        statusType = findViewById(R.id.status_type);
        statusPosition = findViewById(R.id.status_position);
        findBar = findViewById(R.id.find_bar);
        findInput = findViewById(R.id.find_input);
        replaceInput = findViewById(R.id.replace_input);
        btnUndo = findViewById(R.id.btn_undo);
        btnRedo = findViewById(R.id.btn_redo);
        btnSave = findViewById(R.id.btn_save);
        btnPreview = findViewById(R.id.btn_preview);
        btnBuild = findViewById(R.id.btn_build);
        buildSpinner = findViewById(R.id.build_spinner);

        setupTopBar();
        registerImportLaunchers();
        setupEditor();
        setupDrawer();
        setupFindBar();
        setupSymbolBar();
        restoreSession();
        updateTitleState();
    }

    private void setupTopBar() {
        toolbarTitle.setText(projectName());
        findViewById(R.id.btn_back).setOnClickListener(v -> onBackPressed());
        findViewById(R.id.btn_more).setOnClickListener(v -> showEditorMenu());
        btnUndo.setOnClickListener(v -> performAction(R.id.action_undo));
        btnRedo.setOnClickListener(v -> performAction(R.id.action_redo));
        btnSave.setOnClickListener(v -> {
            boolean saved = saveAll(true);
            showSaveState(saved);
        });
        btnPreview.setOnClickListener(v -> openPreview());
        btnBuild.setOnClickListener(v -> buildApk());
    }

    private String projectName() {
        if (config == null || config.settings == null
                || config.settings.identity.appName.isEmpty()) {
            return getString(R.string.web_editor_project_fallback);
        }
        return config.settings.identity.appName;
    }

    // ------------------------------------------------------------------
    // Editor
    // ------------------------------------------------------------------

    private void setupEditor() {
        editor.setTypefaceText(EditorUtils.getTypeface(this));
        editor.setTypefaceLineNumber(EditorUtils.getTypeface(this));
        editor.setTextSize(prefs.getInt("font_size", 13));
        editor.setWordwrap(prefs.getBoolean("word_wrap", false));
        editor.getProps().symbolPairAutoCompletion = true;
        editor.getProps().autoIndent = true;
        editor.setTabWidth(4);
        editor.setLineNumberEnabled(true);
        editor.setPinLineNumber(true);
        editor.setFirstLineNumberAlwaysVisible(true);
        editor.setLineNumberAlign(Paint.Align.RIGHT);
        editor.setLineNumberMarginLeft(dp(8));
        editor.setDividerMargin(dp(8));
        editor.setHighlightCurrentLine(true);
        editor.setHighlightBracketPair(true);
        editor.setTextDirection(View.TEXT_DIRECTION_LTR);
        editor.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);

        editor.subscribeEvent(ContentChangeEvent.class, (event, unsubscribe) -> {
            if (!loadingFile && activePath != null) {
                dirty.put(activePath, true);
                updateTitleState();
                refreshDirtyDots();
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
        if (activePath == null) {
            statusName.setText(R.string.web_editor_no_file);
            statusType.setVisibility(View.GONE);
        } else {
            statusName.setText(WebEditorUi.fileName(activePath));
            statusType.setText(WebEditorUi.fileTypeLabel(this, activePath));
            statusType.setVisibility(View.VISIBLE);
        }
        int line = editor.getCursor().getLeftLine() + 1;
        int column = editor.getCursor().getLeftColumn() + 1;
        statusPosition.setText(getString(R.string.web_editor_line_column, line, column));
    }

    private void updateTitleState() {
        if (toolbarTitle == null || editor == null) {
            return;
        }
        toolbarTitle.setText(projectName());
        dirtyDot.setVisibility(dirty.containsValue(true) ? View.VISIBLE : View.GONE);
        boolean canUndo = editor.canUndo();
        boolean canRedo = editor.canRedo();
        boolean canSave = dirty.containsValue(true);
        btnUndo.setEnabled(canUndo);
        btnRedo.setEnabled(canRedo);
        btnSave.setEnabled(canSave);
        btnUndo.setAlpha(canUndo ? 1f : 0.38f);
        btnRedo.setAlpha(canRedo ? 1f : 0.38f);
        btnSave.setAlpha(canSave ? 1f : 0.38f);
    }

    private void performAction(int id) {
        if (id == R.id.action_save) {
            showSaveState(saveAll(true));
        } else if (id == R.id.action_undo) {
            editor.undo();
            updateTitleState();
        } else if (id == R.id.action_redo) {
            editor.redo();
            updateTitleState();
        } else if (id == R.id.action_find) {
            toggleFindBar();
        } else if (id == R.id.action_goto) {
            goToLine();
        } else if (id == R.id.action_wrap) {
            toggleWordWrap();
        } else if (id == R.id.action_font) {
            changeFontSize();
        } else if (id == R.id.action_snippets) {
            showSnippets();
        } else if (id == R.id.action_search_project) {
            searchProject();
        } else if (id == R.id.action_export_zip) {
            exportZip();
        } else if (id == R.id.action_app_settings) {
            if (!saveAll(false)) {
                Toast.makeText(this, R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
                return;
            }
            WebAppSettingsActivity.start(this, scId);
        } else if (id == R.id.action_preview) {
            openPreview();
        } else if (id == R.id.action_validate) {
            validateProject();
        } else if (id == R.id.action_build) {
            buildApk();
        } else if (id == R.id.action_files) {
            drawer.openDrawer(GravityCompat.START);
        }
    }

    private void toggleWordWrap() {
        boolean wrap = !editor.isWordwrap();
        editor.setWordwrap(wrap);
        prefs.edit().putBoolean("word_wrap", wrap).apply();
        Toast.makeText(this, wrap ? R.string.web_editor_state_on : R.string.web_editor_state_off,
                Toast.LENGTH_SHORT).show();
    }

    private void openPreview() {
        if (activePath == null && buffers.isEmpty()) {
            Toast.makeText(this, R.string.web_editor_no_file, Toast.LENGTH_SHORT).show();
            return;
        }
        if (!saveAll(false)) {
            Toast.makeText(this, R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        btnPreview.setEnabled(false);
        btnPreview.setAlpha(0.7f);
        btnPreview.setText(R.string.web_editor_loading);
        WebPreviewActivity.start(this, scId);
        uiHandler.postDelayed(() -> {
            if (btnPreview != null) {
                btnPreview.setEnabled(true);
                btnPreview.setAlpha(1f);
                btnPreview.setText(R.string.web_editor_preview);
            }
        }, 500);
    }

    private void buildApk() {
        if (buildRunning) {
            return;
        }
        if (!saveAll(false)) {
            Toast.makeText(this, R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
        buildRunning = true;
        setBuildState(BUILD_LOADING);
        WebBuildProgressDialog dialog = new WebBuildProgressDialog(this, scId, apkPath -> {
        });
        dialog.setOnFinished(success -> {
            buildRunning = false;
            setBuildState(success ? BUILD_SUCCESS : BUILD_FAILURE);
        });
        dialog.start();
    }

    private void setBuildState(int state) {
        if (btnBuild == null) {
            return;
        }
        uiHandler.removeCallbacks(resetBuildState);
        int primary = MaterialColors.getColor(this, R.attr.colorPrimary, 0);
        int onPrimary = MaterialColors.getColor(this, R.attr.colorOnPrimary, 0);
        int green = MaterialColors.getColor(this, R.attr.colorGreen, primary);
        int onGreen = MaterialColors.getColor(this, R.attr.colorOnGreen, onPrimary);
        int error = MaterialColors.getColor(this, R.attr.colorError, primary);
        int onError = MaterialColors.getColor(this, R.attr.colorOnError, onPrimary);
        switch (state) {
            case BUILD_LOADING -> {
                btnBuild.setEnabled(false);
                btnBuild.setAlpha(0.85f);
                btnBuild.setText(R.string.web_editor_building);
                btnBuild.setIconResource(R.drawable.ic_mtrl_downloading);
                btnBuild.setIconTint(ColorStateList.valueOf(onPrimary));
                btnBuild.setTextColor(onPrimary);
                btnBuild.setBackgroundTintList(ColorStateList.valueOf(primary));
                buildSpinner.setVisibility(View.VISIBLE);
            }
            case BUILD_SUCCESS -> {
                btnBuild.setEnabled(true);
                btnBuild.setAlpha(1f);
                btnBuild.setText(R.string.web_editor_build_done);
                btnBuild.setIconResource(R.drawable.ic_mtrl_check);
                btnBuild.setIconTint(ColorStateList.valueOf(onGreen));
                btnBuild.setTextColor(onGreen);
                btnBuild.setBackgroundTintList(ColorStateList.valueOf(green));
                buildSpinner.setVisibility(View.GONE);
                uiHandler.postDelayed(resetBuildState, 2600);
            }
            case BUILD_FAILURE -> {
                btnBuild.setEnabled(true);
                btnBuild.setAlpha(1f);
                btnBuild.setText(R.string.web_editor_build_failed);
                btnBuild.setIconResource(R.drawable.ic_mtrl_warning);
                btnBuild.setIconTint(ColorStateList.valueOf(onError));
                btnBuild.setTextColor(onError);
                btnBuild.setBackgroundTintList(ColorStateList.valueOf(error));
                buildSpinner.setVisibility(View.GONE);
                uiHandler.postDelayed(resetBuildState, 3200);
            }
            default -> {
                btnBuild.setEnabled(true);
                btnBuild.setAlpha(1f);
                btnBuild.setText(R.string.web_editor_build);
                btnBuild.setIconResource(R.drawable.ic_mtrl_apk_document);
                btnBuild.setIconTint(ColorStateList.valueOf(onPrimary));
                btnBuild.setTextColor(onPrimary);
                btnBuild.setBackgroundTintList(ColorStateList.valueOf(primary));
                buildSpinner.setVisibility(View.GONE);
            }
        }
    }

    private void showSaveState(boolean saved) {
        uiHandler.removeCallbacks(resetSaveState);
        btnSave.setIconResource(saved ? R.drawable.ic_mtrl_check : R.drawable.ic_mtrl_warning);
        btnSave.setIconTint(ColorStateList.valueOf(MaterialColors.getColor(this,
                saved ? R.attr.colorGreen : R.attr.colorError,
                MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0))));
        btnSave.setContentDescription(getString(saved
                ? R.string.web_editor_saved : R.string.web_editor_save_failed));
        uiHandler.postDelayed(resetSaveState, 1500);
        updateTitleState();
        btnSave.setAlpha(1f);
    }

    private void changeFontSize() {
        EditText input = dialogInput(getString(R.string.web_editor_font_size));
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(prefs.getInt("font_size", 13)));
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_font_size)
                .setView(dialogInputContainer(input))
                .setPositiveButton(R.string.web_editor_save, (d, w) -> {
                    try {
                        int size = Integer.parseInt(input.getText().toString().trim());
                        size = Math.max(8, Math.min(32, size));
                        editor.setTextSize(size);
                        prefs.edit().putInt("font_size", size).apply();
                    } catch (NumberFormatException ignored) {
                    }
                })
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private EditText dialogInput(String hint) {
        EditText input = new EditText(this);
        input.setHint(hint);
        input.setSingleLine(true);
        input.setTextSize(15f);
        input.setTextColor(MaterialColors.getColor(this, R.attr.colorOnSurface, 0));
        input.setHintTextColor(MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0));
        input.setPadding(dp(16), dp(12), dp(16), dp(12));
        input.setBackgroundResource(R.drawable.bg_web_input);
        return input;
    }

    private View dialogInputContainer(EditText input) {
        FrameLayout frame = new FrameLayout(this);
        frame.setPadding(dp(24), dp(8), dp(24), 0);
        frame.addView(input, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
        return frame;
    }

    private void goToLine() {
        EditText input = dialogInput(getString(R.string.web_editor_goto));
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_goto)
                .setView(dialogInputContainer(input))
                .setPositiveButton(R.string.web_editor_go, (d, w) -> {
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
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private void showSnippets() {
        boolean rtl = getResources().getConfiguration().getLayoutDirection()
                == View.LAYOUT_DIRECTION_RTL;
        String htmlSnippet = "<!DOCTYPE html>\n<html lang=\"" + Locale.getDefault().getLanguage()
                + "\" dir=\"" + (rtl ? "rtl" : "ltr") + "\">\n<head>\n"
                + "  <meta charset=\"utf-8\">\n"
                + "  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1\">\n"
                + "  <title></title>\n</head>\n<body>\n  \n</body>\n</html>\n";
        final String[][] snippets = {
                {getString(R.string.web_snippet_html5), htmlSnippet},
                {getString(R.string.web_snippet_div), "<div class=\"\">\n  \n</div>\n"},
                {getString(R.string.web_snippet_link), "<a href=\"\"></a>\n"},
                {getString(R.string.web_snippet_image), "<img src=\"\" alt=\"\">\n"},
                {getString(R.string.web_snippet_script), "<script>\n  \n</script>\n"},
                {getString(R.string.web_snippet_style), "<style>\n  \n</style>\n"},
                {getString(R.string.web_snippet_function), "function name() {\n  \n}\n"},
                {getString(R.string.web_snippet_dom), "document.addEventListener('DOMContentLoaded', () => {\n  \n});\n"},
                {getString(R.string.web_snippet_css_rule), ".selector {\n  \n}\n"},
                {getString(R.string.web_snippet_css_center), "display: flex;\nalign-items: center;\njustify-content: center;\n"},
                {getString(R.string.web_snippet_fetch), "fetch('url')\n  .then(r => r.json())\n  .then(data => console.log(data));\n"},
        };
        String[] labels = new String[snippets.length];
        for (int i = 0; i < snippets.length; i++) {
            labels[i] = snippets[i][0];
        }
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_insert_snippet)
                .setItems(labels, (d, which) -> editor.commitText(snippets[which][1]))
                .show();
    }

    private void searchProject() {
        EditText input = dialogInput(getString(R.string.web_editor_find_hint));
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_search_project)
                .setView(dialogInputContainer(input))
                .setPositiveButton(R.string.search, (d, w) -> {
                    String query = input.getText().toString();
                    if (query.isEmpty()) {
                        return;
                    }
                    List<String> results = searchInFiles(query);
                    if (results.isEmpty()) {
                        Toast.makeText(this, getString(R.string.web_editor_results, 0),
                                Toast.LENGTH_SHORT).show();
                        return;
                    }
                    new pro.sketchware.ui.LuxeDialogBuilder(this)
                            .setTitle(getString(R.string.web_editor_results, results.size()))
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
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private List<String> searchInFiles(String query) {
        storeActiveBuffer();
        List<String> results = new ArrayList<>();
        for (String file : WebFileOps.search(scId, "")) {
            if (!WebFileOps.isText(file)) {
                continue;
            }
            try {
                String content = buffers.containsKey(file)
                        ? buffers.get(file) : WebFileOps.read(scId, file);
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
        if (!saveAll(false)) {
            return;
        }
        try {
            String path = WebFileOps.exportZip(scId);
            Toast.makeText(this, getString(R.string.web_editor_export_zip) + ": " + path,
                    Toast.LENGTH_LONG).show();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void validateProject() {
        if (!saveAll(false)) {
            Toast.makeText(this, R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
            return;
        }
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
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_validate_issues)
                .setMessage(message.toString().trim())
                .setPositiveButton(R.string.web_done, null)
                .show();
    }

    // ------------------------------------------------------------------
    // Bottom sheet
    // ------------------------------------------------------------------

    private void showEditorMenu() {
        BottomSheetDialog sheet = new pro.sketchware.ui.LuxeBottomSheetDialog(this);
        NestedScrollView scroll = new NestedScrollView(this);
        LinearLayout content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setPadding(dp(8), dp(8), dp(8), dp(16));
        content.setBackgroundColor(MaterialColors.getColor(this, R.attr.colorSurfaceContainerLow, 0));

        View handle = new View(this);
        LinearLayout.LayoutParams handleParams = new LinearLayout.LayoutParams(dp(32), dp(4));
        handleParams.gravity = Gravity.CENTER_HORIZONTAL;
        handleParams.topMargin = dp(4);
        handle.setLayoutParams(handleParams);
        handle.setBackgroundResource(R.drawable.bg_web_sheet_handle);
        content.addView(handle);

        TextView title = new TextView(this);
        title.setText(R.string.web_editor_menu);
        title.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleLarge);
        title.setTextColor(MaterialColors.getColor(this, R.attr.colorOnSurface, 0));
        title.setPadding(dp(16), dp(16), dp(16), dp(8));
        content.addView(title);

        addSheetSection(content, R.string.web_editor_edit_section);
        addSheetRow(content, R.drawable.ic_mtrl_undo, getString(R.string.web_editor_undo), null,
                () -> performAction(R.id.action_undo));
        addSheetRow(content, R.drawable.ic_mtrl_redo, getString(R.string.web_editor_redo), null,
                () -> performAction(R.id.action_redo));
        addSheetRow(content, R.drawable.ic_mtrl_save, getString(R.string.web_editor_save_all), null,
                () -> performAction(R.id.action_save));
        addSheetRow(content, R.drawable.ic_mtrl_formattext,
                getString(R.string.web_editor_insert_snippet), null,
                () -> performAction(R.id.action_snippets));
        addSheetRow(content, R.drawable.ic_mtrl_numbers, getString(R.string.web_editor_goto), null,
                () -> performAction(R.id.action_goto));

        addSheetSection(content, R.string.web_editor_search_section);
        addSheetRow(content, R.drawable.ic_mtrl_search, getString(R.string.web_editor_find_replace),
                null, () -> performAction(R.id.action_find));
        addSheetRow(content, R.drawable.ic_mtrl_search,
                getString(R.string.web_editor_search_project), null,
                () -> performAction(R.id.action_search_project));

        addSheetSection(content, R.string.web_editor_view_section);
        addSheetRow(content, R.drawable.ic_mtrl_text_select, getString(R.string.web_editor_word_wrap),
                getString(editor.isWordwrap() ? R.string.web_editor_state_on : R.string.web_editor_state_off),
                () -> performAction(R.id.action_wrap));
        addSheetRow(content, R.drawable.ic_mtrl_font, getString(R.string.web_editor_font_size), null,
                () -> performAction(R.id.action_font));
        addSheetRow(content, R.drawable.ic_mtrl_folder, getString(R.string.web_editor_files), null,
                () -> performAction(R.id.action_files));
        addSheetRow(content, R.drawable.ic_mtrl_preview, getString(R.string.web_editor_preview), null,
                () -> performAction(R.id.action_preview));

        addSheetSection(content, R.string.web_editor_project_section);
        addSheetRow(content, R.drawable.ic_mtrl_settings_applications,
                getString(R.string.web_editor_app_settings), null,
                () -> performAction(R.id.action_app_settings));
        addSheetRow(content, R.drawable.ic_mtrl_checklist, getString(R.string.web_editor_validate),
                null, () -> performAction(R.id.action_validate));
        addSheetRow(content, R.drawable.ic_mtrl_export, getString(R.string.web_editor_export_zip),
                null, () -> performAction(R.id.action_export_zip));
        addSheetRow(content, R.drawable.ic_mtrl_apk_document, getString(R.string.web_editor_build),
                null, () -> performAction(R.id.action_build));

        scroll.addView(content);
        sheet.setContentView(scroll);
        activeSheet = sheet;
        sheet.setOnDismissListener(d -> activeSheet = null);
        sheet.show();
        sheet.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
    }

    private void addSheetSection(LinearLayout parent, int titleRes) {
        TextView header = new TextView(this);
        header.setText(titleRes);
        header.setTextSize(12f);
        header.setTypeface(header.getTypeface(), android.graphics.Typeface.BOLD);
        header.setTextColor(MaterialColors.getColor(this, R.attr.colorPrimary, 0));
        header.setPadding(dp(16), dp(16), dp(16), dp(4));
        parent.addView(header);
    }

    private void addSheetRow(LinearLayout parent, int icon, String label, String trailing,
                             Runnable action) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(56));
        row.setPadding(dp(16), 0, dp(16), 0);
        row.setBackground(WebEditorUi.ripple(this,
                WebEditorUi.rounded(this, android.graphics.Color.TRANSPARENT, 12)));

        ImageView iconView = new ImageView(this);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(24), dp(24));
        iconView.setLayoutParams(iconParams);
        iconView.setImageResource(icon);
        iconView.setImageTintList(ColorStateList.valueOf(
                MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0)));
        row.addView(iconView);

        TextView labelView = new TextView(this);
        LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(
                0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        labelParams.leftMargin = dp(16);
        labelView.setLayoutParams(labelParams);
        labelView.setText(label);
        labelView.setTextSize(15f);
        labelView.setTextColor(MaterialColors.getColor(this, R.attr.colorOnSurface, 0));
        row.addView(labelView);

        if (trailing != null && !trailing.isEmpty()) {
            TextView trailingView = new TextView(this);
            trailingView.setText(trailing);
            trailingView.setTextSize(12f);
            trailingView.setTextColor(MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0));
            row.addView(trailingView);
        }

        ImageView chevron = new ImageView(this);
        LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(20), dp(20));
        chevronParams.leftMargin = dp(8);
        chevron.setLayoutParams(chevronParams);
        chevron.setImageResource(R.drawable.ic_mtrl_chevron_right_24);
        chevron.setImageTintList(ColorStateList.valueOf(
                MaterialColors.getColor(this, R.attr.colorOutline, 0)));
        row.addView(chevron);

        row.setOnClickListener(v -> {
            if (activeSheet != null) {
                activeSheet.dismiss();
            }
            action.run();
        });
        parent.addView(row);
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
            Toast.makeText(this, R.string.web_editor_replace_all, Toast.LENGTH_SHORT).show();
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
            if (!selection.isEmpty() && !selection.contains("\n")) {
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
        ((TextView) findViewById(R.id.drawer_title)).setText(projectName());
        updateDrawerSubtitle();

        EditText search = findViewById(R.id.file_search);
        search.addTextChangedListener(new TextWatcher() {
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
        findViewById(R.id.btn_close_drawer).setOnClickListener(v -> drawer.closeDrawer(GravityCompat.START));
    }

    private void updateDrawerSubtitle() {
        int count = WebFileOps.list(scId, "", WebFileOps.SORT_NAME).size();
        String size = WebFileTreeView.humanSize(WebFileOps.totalSize(scId));
        ((TextView) findViewById(R.id.drawer_subtitle)).setText(
                getString(R.string.web_editor_items, count, size));
    }

    @Override
    public void onFileClicked(String relativePath) {
        drawer.closeDrawer(GravityCompat.START);
        openFile(relativePath);
    }

    @Override
    public void onNodeLongPressed(String relativePath, boolean directory) {
        String[] actions = directory
                ? new String[]{getString(R.string.web_editor_rename), getString(R.string.web_editor_delete),
                getString(R.string.web_editor_copy_path), getString(R.string.web_editor_new_file),
                getString(R.string.web_editor_new_folder)}
                : new String[]{getString(R.string.web_editor_open), getString(R.string.web_editor_rename),
                getString(R.string.web_editor_delete), getString(R.string.web_editor_duplicate),
                getString(R.string.web_editor_copy_path)};
        new pro.sketchware.ui.LuxeDialogBuilder(this)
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
        ClipboardManager clipboard = (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
        if (clipboard != null) {
            clipboard.setPrimaryClip(ClipData.newPlainText("path", path));
            Toast.makeText(this, R.string.web_editor_copied, Toast.LENGTH_SHORT).show();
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
        EditText input = dialogInput(new File(path).getName());
        input.setText(new File(path).getName());
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_rename)
                .setView(dialogInputContainer(input))
                .setPositiveButton(R.string.web_editor_save, (d, w) -> {
                    try {
                        if (!saveAll(false)) {
                            Toast.makeText(WebAppEditorActivity.this,
                                    R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        String newName = input.getText().toString().trim();
                        String renamed = parentOf(path).isEmpty()
                                ? newName : parentOf(path) + "/" + newName;
                        String activeSuffix = activePath != null && activePath.startsWith(path + "/")
                                ? activePath.substring(path.length()) : null;
                        boolean wasActive = path.equals(activePath);
                        WebFileOps.rename(scId, path, newName);
                        closeTabsUnder(path);
                        if (wasActive) {
                            openFile(renamed);
                        } else if (activeSuffix != null) {
                            openFile(renamed + activeSuffix);
                        }
                        refreshTree();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private void confirmDelete(String path) {
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_delete)
                .setMessage(path)
                .setPositiveButton(R.string.web_editor_delete, (d, w) -> {
                    try {
                        if (!saveAll(false)) {
                            Toast.makeText(WebAppEditorActivity.this,
                                    R.string.web_editor_save_failed, Toast.LENGTH_SHORT).show();
                            return;
                        }
                        WebFileOps.delete(scId, path);
                        closeTabsUnder(path);
                        refreshTree();
                    } catch (Exception e) {
                        Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                    }
                })
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private void promptCreate(boolean directory) {
        promptCreateIn("", directory);
    }

    private void promptCreateIn(String dir, boolean directory) {
        EditText input = dialogInput(directory ? "folder-name" : "page.html");
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(directory ? R.string.web_editor_new_folder : R.string.web_editor_new_file)
                .setView(dialogInputContainer(input))
                .setPositiveButton(R.string.web_editor_create, (d, w) -> {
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
                .setNegativeButton(R.string.web_common_cancel, null)
                .show();
    }

    private void showImportOptions() {
        String[] options = {getString(R.string.web_editor_import_files),
                getString(R.string.web_editor_import_zip)};
        new pro.sketchware.ui.LuxeDialogBuilder(this)
                .setTitle(R.string.web_editor_import)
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
                    String imported = null;
                    for (Uri uri : uris) {
                        try {
                            String path = WebFileOps.importUri(this, scId, uri, displayName(uri), "");
                            if (WebFileOps.isText(path)) {
                                imported = path;
                            }
                        } catch (Exception e) {
                            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
                        }
                    }
                    refreshTree();
                    if (imported != null) {
                        drawer.closeDrawer(GravityCompat.START);
                        openFile(imported);
                    }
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
                        if (activePath == null) {
                            String start = WebProjectStore.startPageOrDefault(scId, config);
                            if (WebFileOps.isText(start)
                                    && new File(WebProjectConfig.wwwDir(scId), start).isFile()) {
                                openFile(start);
                            }
                        }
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
        updateDrawerSubtitle();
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
            editor.setLineNumberEnabled(true);
            editor.setPinLineNumber(true);
            editor.setTextDirection(View.TEXT_DIRECTION_LTR);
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
            updateTitleState();
            scrollTabIntoView();
        } catch (Exception e) {
            Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    private void scrollTabIntoView() {
        tabsScroll.post(() -> {
            View active = tabsContainer.findViewWithTag(activePath);
            if (active != null) {
                tabsScroll.smoothScrollTo(Math.max(0, active.getLeft() - dp(24)), 0);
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
        if (tabsContainer == null) {
            return;
        }
        tabsContainer.removeAllViews();
        for (String path : buffers.keySet()) {
            tabsContainer.addView(buildTab(path));
        }
        updateTitleState();
    }

    private View buildTab(String path) {
        boolean active = path.equals(activePath);
        LinearLayout tab = new LinearLayout(this);
        tab.setOrientation(LinearLayout.HORIZONTAL);
        tab.setGravity(Gravity.CENTER_VERTICAL);
        tab.setTag(path);
        tab.setMinimumHeight(dp(48));
        tab.setPadding(dp(8), 0, dp(4), 0);
        LinearLayout.LayoutParams tabParams = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT, dp(48));
        tabParams.setMarginEnd(dp(4));
        tab.setLayoutParams(tabParams);

        int fill = MaterialColors.getColor(this,
                active ? R.attr.colorPrimaryContainer : R.attr.colorSurfaceContainerLow, 0);
        tab.setBackground(WebEditorUi.ripple(this, WebEditorUi.rounded(this, fill, 12)));

        ImageView icon = new ImageView(this);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(18), dp(18));
        iconParams.rightMargin = dp(4);
        icon.setLayoutParams(iconParams);
        icon.setImageResource(WebEditorUi.fileIcon(path));
        icon.setImageTintList(ColorStateList.valueOf(MaterialColors.getColor(this,
                active ? R.attr.colorPrimary : R.attr.colorOnSurfaceVariant, 0)));
        tab.addView(icon);

        TextView name = new TextView(this);
        name.setText(WebEditorUi.fileName(path));
        name.setTextSize(12.5f);
        name.setSingleLine(true);
        name.setEllipsize(android.text.TextUtils.TruncateAt.END);
        name.setMaxWidth(dp(160));
        name.setTextColor(MaterialColors.getColor(this,
                active ? R.attr.colorOnPrimaryContainer : R.attr.colorOnSurfaceVariant, 0));
        tab.addView(name);

        View dot = new View(this);
        LinearLayout.LayoutParams dotParams = new LinearLayout.LayoutParams(dp(6), dp(6));
        dotParams.leftMargin = dp(4);
        dot.setLayoutParams(dotParams);
        dot.setTag("dirty_dot");
        dot.setBackgroundResource(R.drawable.bg_web_dirty_dot);
        dot.setVisibility(Boolean.TRUE.equals(dirty.get(path)) ? View.VISIBLE : View.GONE);
        tab.addView(dot);

        ImageButton close = new ImageButton(this);
        LinearLayout.LayoutParams closeParams = new LinearLayout.LayoutParams(dp(48), dp(48));
        close.setLayoutParams(closeParams);
        close.setPadding(dp(12), dp(12), dp(12), dp(12));
        close.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        close.setImageResource(R.drawable.ic_mtrl_close);
        close.setColorFilter(MaterialColors.getColor(this, R.attr.colorOnSurfaceVariant, 0));
        close.setContentDescription(getString(R.string.web_editor_close_tab));
        TypedValue background = new TypedValue();
        getTheme().resolveAttribute(android.R.attr.selectableItemBackgroundBorderless, background, true);
        close.setBackgroundResource(background.resourceId);
        tab.addView(close);

        tab.setOnClickListener(v -> openFile(path));
        close.setOnClickListener(v -> closeTab(path));
        return tab;
    }

    private void refreshDirtyDots() {
        for (int i = 0; i < tabsContainer.getChildCount(); i++) {
            View tab = tabsContainer.getChildAt(i);
            View dot = tab.findViewWithTag("dirty_dot");
            if (dot != null) {
                dot.setVisibility(Boolean.TRUE.equals(dirty.get((String) tab.getTag()))
                        ? View.VISIBLE : View.GONE);
            }
        }
    }

    private void closeTabsUnder(String path) {
        for (String open : new ArrayList<>(buffers.keySet())) {
            if (open.equals(path) || open.startsWith(path + "/")) {
                doCloseTab(open);
            }
        }
    }

    private void closeTab(String path) {
        boolean wasDirty = Boolean.TRUE.equals(dirty.get(path));
        if (wasDirty) {
            new pro.sketchware.ui.LuxeDialogBuilder(this)
                    .setTitle(R.string.web_editor_dirty)
                    .setMessage(R.string.web_editor_save_before_close)
                    .setPositiveButton(R.string.web_editor_save, (d, w) -> {
                        if (save(path)) {
                            doCloseTab(path);
                        }
                    })
                    .setNegativeButton(R.string.web_editor_discard, (d, w) -> doCloseTab(path))
                    .setNeutralButton(R.string.web_common_cancel, null)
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

    private boolean save(String path) {
        try {
            String content = path.equals(activePath) ? editor.getText().toString() : buffers.get(path);
            if (content == null) {
                return false;
            }
            WebFileOps.write(scId, path, content);
            buffers.put(path, content);
            dirty.put(path, false);
            return true;
        } catch (Exception e) {
            Toast.makeText(this, R.string.web_editor_save_failed, Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private boolean saveAll(boolean showToast) {
        storeActiveBuffer();
        boolean ok = true;
        for (String path : new ArrayList<>(buffers.keySet())) {
            if (Boolean.TRUE.equals(dirty.get(path))) {
                ok = save(path) && ok;
            }
        }
        updateTabs();
        persistSession();
        if (showToast) {
            Toast.makeText(this, ok ? R.string.web_editor_saved : R.string.web_editor_save_failed,
                    Toast.LENGTH_SHORT).show();
        }
        return ok;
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
    // Symbol bar
    // ------------------------------------------------------------------

    private void setupSymbolBar() {
        LinearLayout bar = findViewById(R.id.symbol_bar);
        String[] symbols = {"Tab", "{", "}", "(", ")", "[", "]", "<", ">", "/", "\"", "'", "=", ";"};
        for (String symbol : symbols) {
            MaterialButton key = (MaterialButton) getLayoutInflater().inflate(
                    R.layout.item_web_symbol_button, bar, false);
            key.setText(symbol);
            key.setContentDescription("Tab".equals(symbol)
                    ? getString(R.string.web_editor_symbol_tab) : symbol);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(dp(48), dp(48));
            params.setMarginEnd(dp(4));
            key.setLayoutParams(params);
            key.setOnClickListener(v -> {
                editor.requestFocus();
                editor.commitText("Tab".equals(symbol) ? "    " : symbol);
            });
            bar.addView(key);
        }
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
            updateStatus();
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

    private int dp(float value) {
        return WebEditorUi.dp(this, value);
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
        if (findBar.getVisibility() == View.VISIBLE) {
            findBar.setVisibility(View.GONE);
            editor.getSearcher().stopSearch();
            return;
        }
        if (drawer.isDrawerOpen(GravityCompat.START)) {
            drawer.closeDrawer(GravityCompat.START);
            return;
        }
        boolean hasDirty = dirty.containsValue(true);
        if (hasDirty) {
            new pro.sketchware.ui.LuxeDialogBuilder(this)
                    .setTitle(R.string.web_editor_dirty)
                    .setMessage(R.string.web_editor_save_before_leave)
                    .setPositiveButton(R.string.web_editor_save, (d, w) -> {
                        saveAll(false);
                        finish();
                    })
                    .setNegativeButton(R.string.web_editor_discard, (d, w) -> finish())
                    .setNeutralButton(R.string.web_common_cancel, null)
                    .show();
            return;
        }
        super.onBackPressed();
    }

    @Override
    public void onDestroy() {
        autosaveHandler.removeCallbacksAndMessages(null);
        uiHandler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }
}
