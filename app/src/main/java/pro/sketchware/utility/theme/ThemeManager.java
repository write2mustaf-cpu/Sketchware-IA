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
    public static final int THEME_OCEAN = 8;
    public static final int THEME_SUNSET = 9;
    public static final int THEME_ROSE = 10;
    public static final int THEME_CYBER = 11;
    public static final int THEME_COFFEE = 12;
    public static final int THEME_MINT = 13;
    public static final int THEME_LAVENDER = 14;
    public static final int THEME_CRIMSON = 15;

    public static final int[] THEMES = {
            THEME_SYSTEM, THEME_LIGHT, THEME_DARK, THEME_AMOLED,
            THEME_BLUE, THEME_GREEN, THEME_PURPLE, THEME_GOLD,
            THEME_OCEAN, THEME_SUNSET, THEME_ROSE, THEME_CYBER,
            THEME_COFFEE, THEME_MINT, THEME_LAVENDER, THEME_CRIMSON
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
        ButtonStyleManager.applyOverlay(activity);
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
            case THEME_OCEAN -> R.style.ThemeOverlay_SketchwarePro_Ocean;
            case THEME_SUNSET -> R.style.ThemeOverlay_SketchwarePro_Sunset;
            case THEME_ROSE -> R.style.ThemeOverlay_SketchwarePro_Rose;
            case THEME_CYBER -> R.style.ThemeOverlay_SketchwarePro_Cyber;
            case THEME_COFFEE -> R.style.ThemeOverlay_SketchwarePro_Coffee;
            case THEME_MINT -> R.style.ThemeOverlay_SketchwarePro_Mint;
            case THEME_LAVENDER -> R.style.ThemeOverlay_SketchwarePro_Lavender;
            case THEME_CRIMSON -> R.style.ThemeOverlay_SketchwarePro_Crimson;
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
            case THEME_OCEAN -> R.string.theme_ocean;
            case THEME_SUNSET -> R.string.theme_sunset;
            case THEME_ROSE -> R.string.theme_rose;
            case THEME_CYBER -> R.string.theme_cyber;
            case THEME_COFFEE -> R.string.theme_coffee;
            case THEME_MINT -> R.string.theme_mint;
            case THEME_LAVENDER -> R.string.theme_lavender;
            case THEME_CRIMSON -> R.string.theme_crimson;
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
            case THEME_OCEAN -> R.string.theme_ocean_description;
            case THEME_SUNSET -> R.string.theme_sunset_description;
            case THEME_ROSE -> R.string.theme_rose_description;
            case THEME_CYBER -> R.string.theme_cyber_description;
            case THEME_COFFEE -> R.string.theme_coffee_description;
            case THEME_MINT -> R.string.theme_mint_description;
            case THEME_LAVENDER -> R.string.theme_lavender_description;
            case THEME_CRIMSON -> R.string.theme_crimson_description;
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
            case THEME_OCEAN -> R.drawable.ic_mtrl_water_drop;
            case THEME_SUNSET -> R.drawable.ic_mtrl_light_mode;
            case THEME_ROSE -> R.drawable.ic_mtrl_auto_awesome;
            case THEME_CYBER -> R.drawable.ic_mtrl_bolt;
            case THEME_COFFEE -> R.drawable.ic_mtrl_coffee;
            case THEME_MINT -> R.drawable.ic_mtrl_eco;
            case THEME_LAVENDER -> R.drawable.ic_mtrl_auto_awesome;
            case THEME_CRIMSON -> R.drawable.ic_mtrl_local_fire_department;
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
            case THEME_OCEAN -> new PreviewPalette(0xFF041417, 0xFF082226, 0xFFE6FFFC,
                    0xFF4FD1C5, 0xFF00504A, 0xFFA8CDC9);
            case THEME_SUNSET -> new PreviewPalette(0xFF1A0A05, 0xFF2A140B, 0xFFFFF1E8,
                    0xFFFFB07C, 0xFF6B3300, 0xFFD8B9A8);
            case THEME_ROSE -> new PreviewPalette(0xFF1A0710, 0xFF2A0F1C, 0xFFFFEDF4,
                    0xFFFF9EC4, 0xFF6B0D3E, 0xFFD8B0C0);
            case THEME_CYBER -> new PreviewPalette(0xFF07120A, 0xFF0D2414, 0xFFF0FFE6,
                    0xFF9CFF57, 0xFF2E5C00, 0xFFB2CDA1);
            case THEME_COFFEE -> new PreviewPalette(0xFF150F0B, 0xFF1E1611, 0xFFF6EADF,
                    0xFFD8A46A, 0xFF4A2E17, 0xFFCBB6A3);
            case THEME_MINT -> new PreviewPalette(0xFF071514, 0xFF0C1F1D, 0xFFE4FFF8,
                    0xFF5FE3C0, 0xFF00513F, 0xFFA9CCC4);
            case THEME_LAVENDER -> new PreviewPalette(0xFF0E0B1A, 0xFF171226, 0xFFF1ECFF,
                    0xFFC4B5FD, 0xFF3B2D6B, 0xFFC3B9D9);
            case THEME_CRIMSON -> new PreviewPalette(0xFF170708, 0xFF240C0E, 0xFFFFECEC,
                    0xFFFF8A8A, 0xFF5C0F14, 0xFFD9B3B3);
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
