package pro.sketchware.utility.theme;

import android.app.Activity;
import android.app.Application;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.view.ViewTreeObserver;
import android.widget.Button;
import android.widget.ImageButton;

import androidx.appcompat.widget.AppCompatButton;
import androidx.appcompat.widget.AppCompatImageButton;
import androidx.appcompat.widget.Toolbar;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.floatingactionbutton.ExtendedFloatingActionButton;
import com.google.android.material.floatingactionbutton.FloatingActionButton;
import com.google.android.material.textfield.TextInputLayout;

import java.util.WeakHashMap;

import pro.sketchware.R;

public final class ButtonStyleManager {

    public static final int SHAPE_PILL = 0;
    public static final int SHAPE_ROUNDED = 1;
    public static final int SHAPE_SOFT = 2;
    public static final int SHAPE_SQUARE = 3;

    public static final int[] SHAPES = {
            SHAPE_PILL, SHAPE_ROUNDED, SHAPE_SOFT, SHAPE_SQUARE
    };

    private static final String PREFS = "button_settings";
    private static final String KEY_SHAPE = "button_shape";
    private static final String KEY_ENABLED = "buttons_enabled";
    private static final String KEY_TEXT = "show_text_buttons";
    private static final String KEY_ICON = "show_icon_buttons";
    private static final String KEY_FAB = "show_fab_buttons";

    private static final WeakHashMap<Activity, Integer> appliedShapes = new WeakHashMap<>();
    private static final WeakHashMap<View, Boolean> rootsWithHiddenButtons = new WeakHashMap<>();
    private static boolean lifecycleInstalled;

    private ButtonStyleManager() {
    }

    /** Applies the selected shape overlay before the activity inflates its content. */
    public static void applyOverlay(Activity activity) {
        int shape = getShape(activity);
        activity.getTheme().applyStyle(overlayFor(shape), true);
        appliedShapes.put(activity, shape);
    }

    /** Recreates a screen whose button shape was changed while it was in the back stack. */
    public static boolean recreateIfStyleChanged(Activity activity) {
        int current = getShape(activity);
        Integer applied = appliedShapes.get(activity);
        if (applied != null && applied != current && !activity.isFinishing()) {
            appliedShapes.put(activity, current);
            activity.recreate();
            return true;
        }
        return false;
    }

    public static int overlayFor(int shape) {
        return switch (normalizeShape(shape)) {
            case SHAPE_ROUNDED -> R.style.ThemeOverlay_SketchwarePro_Buttons_Rounded;
            case SHAPE_SOFT -> R.style.ThemeOverlay_SketchwarePro_Buttons_Soft;
            case SHAPE_SQUARE -> R.style.ThemeOverlay_SketchwarePro_Buttons_Square;
            default -> R.style.ThemeOverlay_SketchwarePro_Buttons_Pill;
        };
    }

    public static int getShape(Context context) {
        return normalizeShape(prefs(context).getInt(KEY_SHAPE, SHAPE_PILL));
    }

    public static void setShape(Context context, int shape) {
        prefs(context).edit().putInt(KEY_SHAPE, normalizeShape(shape)).apply();
    }

    public static int normalizeShape(int shape) {
        for (int candidate : SHAPES) {
            if (candidate == shape) {
                return candidate;
            }
        }
        return SHAPE_PILL;
    }

    public static int shapeLabelRes(int shape) {
        return switch (normalizeShape(shape)) {
            case SHAPE_ROUNDED -> R.string.button_shape_rounded;
            case SHAPE_SOFT -> R.string.button_shape_soft;
            case SHAPE_SQUARE -> R.string.button_shape_square;
            default -> R.string.button_shape_pill;
        };
    }

    public static boolean areButtonsEnabled(Context context) {
        return prefs(context).getBoolean(KEY_ENABLED, true);
    }

    public static boolean areTextButtonsVisible(Context context) {
        return prefs(context).getBoolean(KEY_TEXT, true);
    }

    public static boolean areIconButtonsVisible(Context context) {
        return prefs(context).getBoolean(KEY_ICON, true);
    }

    public static boolean areFabButtonsVisible(Context context) {
        return prefs(context).getBoolean(KEY_FAB, true);
    }

    public static void setButtonsEnabled(Context context, boolean enabled) {
        prefs(context).edit().putBoolean(KEY_ENABLED, enabled).apply();
    }

    public static void setTextButtonsVisible(Context context, boolean visible) {
        prefs(context).edit().putBoolean(KEY_TEXT, visible).apply();
    }

    public static void setIconButtonsVisible(Context context, boolean visible) {
        prefs(context).edit().putBoolean(KEY_ICON, visible).apply();
    }

    public static void setFabButtonsVisible(Context context, boolean visible) {
        prefs(context).edit().putBoolean(KEY_FAB, visible).apply();
    }

    public static int visibilityLabelRes(Context context) {
        if (!areButtonsEnabled(context)) {
            return R.string.settings_buttons_visibility_hidden;
        }
        if (areTextButtonsVisible(context) && areIconButtonsVisible(context)
                && areFabButtonsVisible(context)) {
            return R.string.settings_buttons_visibility_all;
        }
        return R.string.settings_buttons_visibility_custom;
    }

    public static String summary(Context context) {
        return context.getString(R.string.settings_buttons_summary,
                context.getString(shapeLabelRes(getShape(context))),
                context.getString(visibilityLabelRes(context)));
    }

    public static void reset(Context context) {
        prefs(context).edit()
                .putInt(KEY_SHAPE, SHAPE_PILL)
                .putBoolean(KEY_ENABLED, true)
                .putBoolean(KEY_TEXT, true)
                .putBoolean(KEY_ICON, true)
                .putBoolean(KEY_FAB, true)
                .apply();
    }

    /**
     * Hides or restores buttons in every activity. The original visibility is stored on the
     * view so turning a category back on restores exactly what the screen had before.
     */
    public static void install(Application application) {
        if (lifecycleInstalled) {
            return;
        }
        lifecycleInstalled = true;
        application.registerActivityLifecycleCallbacks(new Application.ActivityLifecycleCallbacks() {
            @Override
            public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                View decor = activity.getWindow().getDecorView();
                decor.post(() -> {
                    applyVisibility(activity);
                    decor.getViewTreeObserver().addOnGlobalLayoutListener(
                            new ViewTreeObserver.OnGlobalLayoutListener() {
                                @Override
                                public void onGlobalLayout() {
                                    if (!decor.isAttachedToWindow()) {
                                        decor.getViewTreeObserver().removeOnGlobalLayoutListener(this);
                                        return;
                                    }
                                    applyVisibility(decor);
                                }
                            });
                });
            }

            @Override
            public void onActivityStarted(Activity activity) {
            }

            @Override
            public void onActivityResumed(Activity activity) {
                applyVisibility(activity);
            }

            @Override
            public void onActivityPaused(Activity activity) {
            }

            @Override
            public void onActivityStopped(Activity activity) {
            }

            @Override
            public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
            }

            @Override
            public void onActivityDestroyed(Activity activity) {
            }
        });
    }

    public static void applyVisibility(Activity activity) {
        if (activity != null) {
            applyVisibility(activity.getWindow().getDecorView());
        }
    }

    public static void applyVisibility(View root) {
        if (root == null) {
            return;
        }
        SharedPreferences preferences = prefs(root.getContext());
        boolean enabled = preferences.getBoolean(KEY_ENABLED, true);
        boolean text = preferences.getBoolean(KEY_TEXT, true);
        boolean icon = preferences.getBoolean(KEY_ICON, true);
        boolean fab = preferences.getBoolean(KEY_FAB, true);
        boolean allVisible = enabled && text && icon && fab;
        if (allVisible && !Boolean.TRUE.equals(rootsWithHiddenButtons.get(root))) {
            return;
        }
        boolean[] hidden = {false};
        applyToView(root, enabled, text, icon, fab, hidden);
        if (hidden[0]) {
            rootsWithHiddenButtons.put(root, true);
        } else {
            rootsWithHiddenButtons.remove(root);
        }
    }

    private static void applyToView(View view, boolean enabled, boolean text,
                                    boolean icon, boolean fab, boolean[] hidden) {
        boolean hide = shouldHide(view, enabled, text, icon, fab);
        Object original = view.getTag(R.id.tag_button_original_visibility);
        if (hide) {
            if (original == null) {
                view.setTag(R.id.tag_button_original_visibility, view.getVisibility());
            }
            if (view.getVisibility() != View.GONE) {
                view.setVisibility(View.GONE);
            }
            hidden[0] = true;
        } else if (original instanceof Integer originalVisibility) {
            view.setVisibility(originalVisibility);
            view.setTag(R.id.tag_button_original_visibility, null);
        }

        if (view instanceof ViewGroup group) {
            for (int i = 0; i < group.getChildCount(); i++) {
                applyToView(group.getChildAt(i), enabled, text, icon, fab, hidden);
            }
        }
    }

    private static boolean shouldHide(View view, boolean enabled, boolean text,
                                      boolean icon, boolean fab) {
        if (view instanceof FloatingActionButton || view instanceof ExtendedFloatingActionButton) {
            return !enabled || !fab;
        }
        if (view instanceof ImageButton || view instanceof AppCompatImageButton) {
            if (isInsideToolbar(view) || isInsideTextInput(view)) {
                return false;
            }
            return !enabled || !icon;
        }
        if (view instanceof MaterialButton || view instanceof Button || view instanceof AppCompatButton) {
            return !enabled || !text;
        }
        return false;
    }

    private static boolean isInsideToolbar(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent instanceof Toolbar) {
                return true;
            }
            parent = parent.getParent();
        }
        return false;
    }

    private static boolean isInsideTextInput(View view) {
        ViewParent parent = view.getParent();
        while (parent != null) {
            if (parent instanceof TextInputLayout) {
                return true;
            }
            parent = parent.getParent();
        }
        return false;
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }
}
