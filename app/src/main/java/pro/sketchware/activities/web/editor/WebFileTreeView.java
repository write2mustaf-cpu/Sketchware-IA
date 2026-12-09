package pro.sketchware.activities.web.editor;

import android.content.Context;
import android.graphics.Typeface;
import android.text.TextUtils;
import android.util.AttributeSet;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Hierarchical file explorer with expandable folders. */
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
    }

    private void render(String dir, int depth) {
        List<WebFileOps.Node> nodes = WebFileOps.list(scId, dir, sortMode);
        for (WebFileOps.Node node : nodes) {
            if (highlight != null && !highlight.trim().isEmpty()
                    && !node.path.toLowerCase(Locale.ROOT).contains(highlight.trim().toLowerCase(Locale.ROOT))
                    && !node.directory) {
                continue;
            }
            addRow(node, depth);
            if (node.directory && expanded.contains(node.path)) {
                render(node.path, depth + 1);
            }
        }
    }

    private void addRow(WebFileOps.Node node, int depth) {
        LinearLayout row = new LinearLayout(context);
        row.setOrientation(HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(dp(12 + depth * 16), dp(9), dp(12), dp(9));
        row.setBackgroundColor(node.path.equals(activePath) ? 0x1A1F6FEB : 0x00000000);

        TextView icon = new TextView(context);
        if (node.directory) {
            icon.setText(expanded.contains(node.path) ? "▾" : "▸");
            icon.setTextSize(13f);
        } else {
            icon.setText("•");
            icon.setTextSize(14f);
        }
        icon.setTextColor(0xFF6B7280);
        LinearLayout.LayoutParams iconParams = new LinearLayout.LayoutParams(dp(16), dp(16));
        icon.setLayoutParams(iconParams);
        icon.setGravity(Gravity.CENTER);
        row.addView(icon);

        TextView name = new TextView(context);
        name.setText(node.name);
        name.setTextSize(13.5f);
        name.setSingleLine(true);
        name.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        name.setTextColor(node.directory ? 0xFF111827 : 0xFF374151);
        if (node.directory) {
            name.setTypeface(Typeface.DEFAULT_BOLD);
        }
        if (node.path.equals(activePath)) {
            name.setTextColor(0xFF1F6FEB);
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
            size.setTextColor(0xFF9CA3AF);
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

        View line = new View(context);
        line.setBackgroundColor(0x0D000000);
        addView(row);
        addView(line, new LinearLayout.LayoutParams(LayoutParams.MATCH_PARENT, Math.max(1, dp(0.5f))));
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
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
