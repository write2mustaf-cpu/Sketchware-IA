package pro.sketchware.utility.theme;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatDelegate;

import java.util.WeakHashMap;

import pro.sketchware.R;

public final class ThemeManager {

    public static final int THEME_SYSTEM = 0;
    public static final int THEME_LIGHT = 1;
    public static final int THEME_DARK = 2;
    public static final int THEME_AMOLED = 3;
    public static final int THEME_BLUE = 4;
    public static final int THEME_GREEN = 5;
    public static final int THEME_PURPLE = 6;
    public static final int THEME_GOLD = 7;

    public static final int[] THEMES = {
            THEME_SYSTEM, THEME_LIGHT, THEME_DARK, THEME_AMOLED,
            THEME_BLUE, THEME_GREEN, THEME_PURPLE, THEME_GOLD
    };

    private static final String THEME_PREF = "themedata";
    private static final String THEME_KEY = "idetheme";
    private static final WeakHashMap<Activity, Integer> appliedThemes = new WeakHashMap<>();

    private ThemeManager() {
    }

    public static boolean applyTheme(Context context, int type) {
        int normalized = normalize(type);
        boolean changed = getCurrentTheme(context) != normalized;
        saveTheme(context, normalized);
        AppCompatDelegate.setDefaultNightMode(nightModeFor(normalized));
        return changed;
    }

    /** Applies the selected colour overlay before the activity inflates its content. */
    public static void applyThemeOverlay(Activity activity) {
        int theme = getCurrentTheme(activity);
        int overlay = overlayFor(theme);
        if (overlay != 0) {
            activity.getTheme().applyStyle(overlay, true);
        }
        appliedThemes.put(activity, theme);
    }

    /**
     * Recreates an already-created screen when the selection changed while it was
     * paused. This keeps every screen in the back stack in sync without a restart.
     */
    public static boolean recreateIfThemeChanged(Activity activity) {
        int current = getCurrentTheme(activity);
        Integer applied = appliedThemes.get(activity);
        if (applied != null && applied != current && !activity.isFinishing()) {
            appliedThemes.put(activity, current);
            activity.recreate();
            return true;
        }
        return false;
    }

    public static int getCurrentTheme(Context context) {
        return normalize(getPreferences(context).getInt(THEME_KEY, THEME_SYSTEM));
    }

    public static boolean isSystemTheme(Context context) {
        return getCurrentTheme(context) == THEME_SYSTEM;
    }

    public static int getSystemAppliedTheme(Context context) {
        int nightModeFlags = context.getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return nightModeFlags == Configuration.UI_MODE_NIGHT_YES ? THEME_DARK : THEME_LIGHT;
    }

    public static boolean isDarkTheme(Context context) {
        int theme = getCurrentTheme(context);
        if (theme == THEME_SYSTEM) {
            return getSystemAppliedTheme(context) == THEME_DARK;
        }
        return theme != THEME_LIGHT;
    }

    public static int normalize(int theme) {
        for (int candidate : THEMES) {
            if (candidate == theme) {
                return candidate;
            }
        }
        return THEME_SYSTEM;
    }

    public static int overlayFor(int theme) {
        return switch (normalize(theme)) {
            case THEME_AMOLED -> R.style.ThemeOverlay_SketchwarePro_Amoled;
            case THEME_BLUE -> R.style.ThemeOverlay_SketchwarePro_Blue;
            case THEME_GREEN -> R.style.ThemeOverlay_SketchwarePro_Green;
            case THEME_PURPLE -> R.style.ThemeOverlay_SketchwarePro_Purple;
            case THEME_GOLD -> R.style.ThemeOverlay_SketchwarePro_Gold;
            default -> 0;
        };
    }

    public static int nightModeFor(int theme) {
        return switch (normalize(theme)) {
            case THEME_LIGHT -> AppCompatDelegate.MODE_NIGHT_NO;
            case THEME_SYSTEM -> AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
            default -> AppCompatDelegate.MODE_NIGHT_YES;
        };
    }

    public static int labelFor(int theme) {
        return switch (normalize(theme)) {
            case THEME_LIGHT -> R.string.theme_light;
            case THEME_DARK -> R.string.theme_dark;
            case THEME_AMOLED -> R.string.theme_amoled;
            case THEME_BLUE -> R.string.theme_blue;
            case THEME_GREEN -> R.string.theme_green;
            case THEME_PURPLE -> R.string.theme_purple;
            case THEME_GOLD -> R.string.theme_gold;
            default -> R.string.theme_system;
        };
    }

    public static int descriptionFor(int theme) {
        return switch (normalize(theme)) {
            case THEME_LIGHT -> R.string.theme_light_description;
            case THEME_DARK -> R.string.theme_dark_description;
            case THEME_AMOLED -> R.string.theme_amoled_description;
            case THEME_BLUE -> R.string.theme_blue_description;
            case THEME_GREEN -> R.string.theme_green_description;
            case THEME_PURPLE -> R.string.theme_purple_description;
            case THEME_GOLD -> R.string.theme_gold_description;
            default -> R.string.theme_system_description;
        };
    }

    public static int iconFor(int theme) {
        return switch (normalize(theme)) {
            case THEME_LIGHT -> R.drawable.ic_mtrl_light_mode;
            case THEME_DARK -> R.drawable.ic_mtrl_dark_mode;
            case THEME_AMOLED -> R.drawable.ic_mtrl_contrast;
            case THEME_BLUE -> R.drawable.ic_mtrl_water_drop;
            case THEME_GREEN -> R.drawable.ic_mtrl_eco;
            case THEME_PURPLE -> R.drawable.ic_mtrl_auto_awesome;
            case THEME_GOLD -> R.drawable.ic_mtrl_workspace_premium;
            default -> R.drawable.ic_mtrl_palette;
        };
    }

    public static PreviewPalette paletteFor(Context context, int theme) {
        return switch (normalize(theme)) {
            case THEME_LIGHT -> new PreviewPalette(0xFFFFFFFF, 0xFFF1F4F8, 0xFF1A1C1E,
                    0xFF00639B, 0xFFD7E9FF, 0xFF5D6470);
            case THEME_DARK -> new PreviewPalette(0xFF101418, 0xFF1D232A, 0xFFE6EAF0,
                    0xFF8CCBFF, 0xFF004B75, 0xFFB8C3CE);
            case THEME_AMOLED -> new PreviewPalette(0xFF000000, 0xFF0A0A0A, 0xFFF7F7F7,
                    0xFF9CCFFF, 0xFF003354, 0xFFB8B8B8);
            case THEME_BLUE -> new PreviewPalette(0xFF07131F, 0xFF0D2234, 0xFFEAF4FF,
                    0xFF6FC8FF, 0xFF004B75, 0xFFAFC4D8);
            case THEME_GREEN -> new PreviewPalette(0xFF06130D, 0xFF0D2419, 0xFFE9FFF2,
                    0xFF63E6A0, 0xFF00522E, 0xFFA9CDB9);
            case THEME_PURPLE -> new PreviewPalette(0xFF120A1C, 0xFF211432, 0xFFF6ECFF,
                    0xFFD9A8FF, 0xFF520096, 0xFFC8B2DC);
            case THEME_GOLD -> new PreviewPalette(0xFF171203, 0xFF2A2108, 0xFFFFF7E0,
                    0xFFF2C94C, 0xFF5A4700, 0xFFD8C690);
            default -> {
                boolean dark = getSystemAppliedTheme(context) == THEME_DARK;
                yield dark
                        ? new PreviewPalette(0xFF101418, 0xFF1D232A, 0xFFE6EAF0,
                        0xFF8CCBFF, 0xFF004B75, 0xFFB8C3CE)
                        : new PreviewPalette(0xFFFFFFFF, 0xFFF1F4F8, 0xFF1A1C1E,
                        0xFF00639B, 0xFFD7E9FF, 0xFF5D6470);
            }
        };
    }

    private static void saveTheme(Context context, int theme) {
        getPreferences(context).edit().putInt(THEME_KEY, theme).apply();
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getSharedPreferences(THEME_PREF, Context.MODE_PRIVATE);
    }

    public record PreviewPalette(int background, int surface, int text, int primary,
                                 int primaryContainer, int secondaryText) {
    }
}
