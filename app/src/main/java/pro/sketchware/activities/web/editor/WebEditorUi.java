package pro.sketchware.activities.web.editor;

import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.view.View;

import com.google.android.material.color.MaterialColors;

import java.io.File;
import java.util.Locale;

import pro.sketchware.R;

/** Shared Material 3 helpers for the web code editor and its file panel. */
public final class WebEditorUi {

    private WebEditorUi() {
    }

    public static int color(Context context, int attr) {
        return MaterialColors.getColor(context, attr, 0);
    }

    public static int dp(Context context, float value) {
        return (int) (value * context.getResources().getDisplayMetrics().density + 0.5f);
    }

    public static GradientDrawable rounded(Context context, int fill, float radiusDp) {
        GradientDrawable drawable = new GradientDrawable();
        drawable.setShape(GradientDrawable.RECTANGLE);
        drawable.setColor(fill);
        drawable.setCornerRadius(dp(context, radiusDp));
        return drawable;
    }

    public static GradientDrawable outlined(Context context, int fill, int stroke, float radiusDp) {
        GradientDrawable drawable = rounded(context, fill, radiusDp);
        drawable.setStroke(dp(context, 1), stroke);
        return drawable;
    }

    public static RippleDrawable ripple(Context context, GradientDrawable content) {
        int ripple = color(context, R.attr.colorControlHighlight);
        return new RippleDrawable(ColorStateList.valueOf(ripple), content, null);
    }

    public static int fileIcon(String path) {
        String extension = extensionOf(path);
        switch (extension) {
            case "html":
            case "htm":
                return R.drawable.ic_mtrl_web;
            case "css":
                return R.drawable.ic_mtrl_palette;
            case "js":
            case "mjs":
                return R.drawable.ic_mtrl_code;
            case "json":
                return R.drawable.ic_mtrl_code;
            case "xml":
            case "svg":
                return R.drawable.ic_mtrl_code;
            case "png":
            case "jpg":
            case "jpeg":
            case "gif":
            case "webp":
            case "bmp":
                return R.drawable.ic_mtrl_image;
            default:
                return R.drawable.ic_mtrl_file;
        }
    }

    public static String fileTypeLabel(Context context, String path) {
        if (path == null || path.isEmpty()) {
            return context.getString(R.string.web_editor_status_type);
        }
        String extension = extensionOf(path);
        switch (extension) {
            case "html":
            case "htm":
                return "HTML";
            case "css":
                return "CSS";
            case "js":
            case "mjs":
                return "JS";
            case "json":
                return "JSON";
            case "xml":
                return "XML";
            case "svg":
                return "SVG";
            case "png":
            case "jpg":
            case "jpeg":
            case "gif":
            case "webp":
            case "bmp":
                return context.getString(R.string.web_editor_type_image);
            default:
                return context.getString(R.string.web_editor_type_text);
        }
    }

    public static String fileName(String path) {
        return path == null || path.isEmpty() ? "" : new File(path).getName();
    }

    public static String extensionOf(String path) {
        String name = path == null ? "" : path.toLowerCase(Locale.ROOT);
        int dot = name.lastIndexOf('.');
        int slash = name.lastIndexOf('/');
        return dot > slash ? name.substring(dot + 1) : "";
    }

    public static void setVisible(View view, boolean visible) {
        view.setVisibility(visible ? View.VISIBLE : View.GONE);
    }
}
