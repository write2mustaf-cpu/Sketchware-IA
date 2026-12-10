package pro.sketchware.activities.web.editor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.google.android.material.color.MaterialColors;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import pro.sketchware.R;

/** Hierarchical file explorer with expandable folders and Material 3 file-type icons. */
public class WebFileTreeView extends LinearLayout {

    public interface Listener {
        void onFileClicked(String relativePath);

        void onNodeLongPressed(String relativePath, boolean directory);
    }

    private final Set<String> expanded = new HashSet<>();
    private final Context context;
    private Listener listener;
    private String scId;
    private int sortMode = WebFileOps.SORT_NAME;
    private String highlight;
    private String activePath;

    public WebFileTreeView(Context context) {
        this(context, null);
    }

    public WebFileTreeView(Context context, AttributeSet attrs) {
        this(context, attrs, 0);
    }

    public WebFileTreeView(Context context, AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        this.context = context;
        setOrientation(VERTICAL);
        setPadding(0, dp(4), 0, dp(12));
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setSortMode(int sortMode) {
        this.sortMode = sortMode;
        refresh();
    }

    public void setHighlight(String query) {
        this.highlight = query;
        refresh();
    }

    public void setActivePath(String activePath) {
        this.activePath = activePath;
        refresh();
    }

    public boolean isExpanded(String path) {
        return expanded.contains(path);
    }

    public void expand(String path) {
        expanded.add(path);
        refresh();
    }

    public void load(String scId) {
        this.scId = scId;
        expanded.add("");
        refresh();
    }

    public void refresh() {
        if (scId == null) {
            return;
        }
        removeAllViews();
        render("", 0);
        if (getChildCount() == 0) {
            TextView empty = new TextView(context);
            empty.setText(R.string.web_editor_no_files);
            empty.setTextSize(13f);
            empty.setGravity(Gravity.CENTER);
            empty.setPadding(dp(24), dp(32), dp(24), dp(32));
            empty.setTextColor(MaterialColors.getColor(context, R.attr.colorOnSurfaceVariant, 0));
            addView(empty);
        }
    }

    private void render(String dir, int depth) {
        boolean searching = highlight != null && !highlight.trim().isEmpty();
        String query = searching ? highlight.trim().toLowerCase(Locale.ROOT) : "";
        List<WebFileOps.Node> nodes = WebFileOps.list(scId, dir, sortMode);
        for (WebFileOps.Node node : nodes) {
            if (searching && !node.directory
                    && !node.path.toLowerCase(Locale.ROOT).contains(query)) {
                continue;
            }
            addRow(node, depth);
            if (node.directory && (expanded.contains(node.path) || searching)) {
                render(node.path, depth + 1);
            }
        }
    }

    private void addRow(WebFileOps.Node node, int depth) {
        boolean active = node.path.equals(activePath);
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setMinimumHeight(dp(48));
        row.setPadding(dp(8 + depth * 16), 0, dp(12), 0);
        LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, dp(48));
        rowParams.leftMargin = dp(8);
        rowParams.rightMargin = dp(8);
        row.setLayoutParams(rowParams);
        if (active) {
            row.setBackground(WebEditorUi.ripple(context,
                    WebEditorUi.rounded(context,
                            MaterialColors.getColor(context, R.attr.colorSecondaryContainer, 0), 12)));
        } else {
            row.setBackground(WebEditorUi.ripple(context,
                    WebEditorUi.rounded(context, android.graphics.Color.TRANSPARENT, 12)));
        }

        if (node.directory) {
            ImageView chevron = new ImageView(context);
            LinearLayout.LayoutParams chevronParams = new LinearLayout.LayoutParams(dp(16), dp(16));
            chevron.setLayoutParams(chevronParams);
            chevron.setImageResource(R.drawable.ic_mtrl_chevron_right_24);
            chevron.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(context, R.attr.colorOnSurfaceVariant, 0)));
            chevron.setRotation(expanded.contains(node.path) ? 90 : 0);
            row.addView(chevron);

            ImageView folder = new ImageView(context);
            LinearLayout.LayoutParams folderParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            folderParams.leftMargin = dp(8);
            folder.setLayoutParams(folderParams);
            folder.setImageResource(R.drawable.ic_mtrl_folder);
            folder.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(context, R.attr.colorPrimary, 0)));
            row.addView(folder);
        } else {
            ImageView file = new ImageView(context);
            LinearLayout.LayoutParams fileParams = new LinearLayout.LayoutParams(dp(20), dp(20));
            fileParams.leftMargin = dp(24);
            file.setLayoutParams(fileParams);
            file.setImageResource(WebEditorUi.fileIcon(node.path));
            file.setImageTintList(ColorStateList.valueOf(
                    MaterialColors.getColor(context, R.attr.colorOnSurfaceVariant, 0)));
            row.addView(file);
        }

        TextView name = new TextView(context);
        name.setText(node.name);
        name.setTextSize(13.5f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        name.setTextDirection(View.TEXT_DIRECTION_LTR);
        name.setTextColor(MaterialColors.getColor(context,
                active ? R.attr.colorOnSecondaryContainer : R.attr.colorOnSurface, 0));
        if (node.directory) {
            name.setTypeface(name.getTypeface(), Typeface.BOLD);
        }
        LinearLayout.LayoutParams nameParams = new LinearLayout.LayoutParams(
                0, LayoutParams.WRAP_CONTENT, 1f);
        nameParams.leftMargin = dp(8);
        name.setLayoutParams(nameParams);
        row.addView(name);

        if (!node.directory) {
            TextView size = new TextView(context);
            size.setText(humanSize(node.size));
            size.setTextSize(10.5f);
            size.setTextColor(MaterialColors.getColor(context, R.attr.colorOnSurfaceVariant, 0));
            row.addView(size);
        }

        row.setOnClickListener(v -> {
            if (node.directory) {
                if (expanded.contains(node.path)) {
                    expanded.remove(node.path);
                } else {
                    expanded.add(node.path);
                }
                refresh();
            } else if (listener != null) {
                listener.onFileClicked(node.path);
            }
        });
        row.setOnLongClickListener(v -> {
            if (listener != null) {
                listener.onNodeLongPressed(node.path, node.directory);
            }
            return true;
        });

        addView(row);
        View line = new View(context);
        LinearLayout.LayoutParams lineParams = new LinearLayout.LayoutParams(
                LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f)));
        lineParams.leftMargin = dp(56 + depth * 16);
        lineParams.rightMargin = dp(16);
        line.setLayoutParams(lineParams);
        line.setBackgroundColor(MaterialColors.getColor(context, R.attr.colorOutlineVariant, 0));
        addView(line);
    }

    public static String humanSize(long bytes) {
        if (bytes < 1024) {
            return bytes + " B";
        }
        if (bytes < 1024 * 1024) {
            return String.format(Locale.US, "%.1f KB", bytes / 1024f);
        }
        return String.format(Locale.US, "%.1f MB", bytes / (1024f * 1024f));
    }

    private int dp(float value) {
        return WebEditorUi.dp(context, value);
    }
}
