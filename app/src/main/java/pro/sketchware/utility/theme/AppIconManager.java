package pro.sketchware.utility.theme;

import android.content.ComponentName;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;

import pro.sketchware.R;

public final class AppIconManager {

    public static final int ICON_CLASSIC = 0;
    public static final int ICON_CODE = 1;
    public static final int ICON_TERMINAL = 2;
    public static final int ICON_BOLT = 3;
    public static final int ICON_CROWN = 4;
    public static final int ICON_ROCKET = 5;
    public static final int ICON_SHIELD = 6;
    public static final int ICON_PALETTE = 7;
    public static final int ICON_LEAF = 8;
    public static final int ICON_FLAME = 9;
    public static final int ICON_WAVE = 10;
    public static final int ICON_STAR = 11;

    public static final int[] ICONS = {
            ICON_CLASSIC, ICON_CODE, ICON_TERMINAL, ICON_BOLT, ICON_CROWN,
            ICON_ROCKET, ICON_SHIELD, ICON_PALETTE, ICON_LEAF, ICON_FLAME,
            ICON_WAVE, ICON_STAR
    };

    private static final String PREF = "themedata";
    private static final String KEY = "app_icon";
    private static final String[] ALIASES = {
            "LauncherIconClassic", "LauncherIconCode", "LauncherIconTerminal",
            "LauncherIconBolt", "LauncherIconCrown", "LauncherIconRocket",
            "LauncherIconShield", "LauncherIconPalette", "LauncherIconLeaf",
            "LauncherIconFlame", "LauncherIconWave", "LauncherIconStar"
    };
    private static final int[] ICON_RES = {
            R.mipmap.ic_launcher, R.mipmap.ic_launcher_code,
            R.mipmap.ic_launcher_terminal, R.mipmap.ic_launcher_bolt,
            R.mipmap.ic_launcher_crown, R.mipmap.ic_launcher_rocket,
            R.mipmap.ic_launcher_shield, R.mipmap.ic_launcher_palette,
            R.mipmap.ic_launcher_leaf, R.mipmap.ic_launcher_flame,
            R.mipmap.ic_launcher_wave, R.mipmap.ic_launcher_star
    };
    private static final int[] ROUND_ICON_RES = {
            R.mipmap.ic_launcher_round, R.mipmap.ic_launcher_code,
            R.mipmap.ic_launcher_terminal, R.mipmap.ic_launcher_bolt,
            R.mipmap.ic_launcher_crown, R.mipmap.ic_launcher_rocket,
            R.mipmap.ic_launcher_shield, R.mipmap.ic_launcher_palette,
            R.mipmap.ic_launcher_leaf, R.mipmap.ic_launcher_flame,
            R.mipmap.ic_launcher_wave, R.mipmap.ic_launcher_star
    };
    private static final int[] NAME_RES = {
            R.string.icon_classic, R.string.icon_code, R.string.icon_terminal,
            R.string.icon_bolt, R.string.icon_crown, R.string.icon_rocket,
            R.string.icon_shield, R.string.icon_palette, R.string.icon_leaf,
            R.string.icon_flame, R.string.icon_wave, R.string.icon_star
    };
    private static final int[] DESCRIPTION_RES = {
            R.string.icon_classic_description, R.string.icon_code_description,
            R.string.icon_terminal_description, R.string.icon_bolt_description,
            R.string.icon_crown_description, R.string.icon_rocket_description,
            R.string.icon_shield_description, R.string.icon_palette_description,
            R.string.icon_leaf_description, R.string.icon_flame_description,
            R.string.icon_wave_description, R.string.icon_star_description
    };

    private AppIconManager() {
    }

    public static int getSelected(Context context) {
        int icon = prefs(context).getInt(KEY, ICON_CLASSIC);
        return normalize(icon);
    }

    public static int normalize(int icon) {
        for (int candidate : ICONS) {
            if (candidate == icon) {
                return candidate;
            }
        }
        return ICON_CLASSIC;
    }

    public static int iconRes(int icon) {
        return ICON_RES[normalize(icon)];
    }

    public static int roundIconRes(int icon) {
        return ROUND_ICON_RES[normalize(icon)];
    }

    public static int nameRes(int icon) {
        return NAME_RES[normalize(icon)];
    }

    public static int descriptionRes(int icon) {
        return DESCRIPTION_RES[normalize(icon)];
    }

    public static boolean applyIcon(Context context, int icon) {
        icon = normalize(icon);
        PackageManager pm = context.getPackageManager();
        String packageName = context.getPackageName();
        int[] previousStates = new int[ICONS.length];
        for (int i = 0; i < ICONS.length; i++) {
            previousStates[i] = pm.getComponentEnabledSetting(component(packageName, ICONS[i]));
        }
        try {
            // Enable the new alias first so the launcher never sees a package without
            // a MAIN/LAUNCHER component while the old one is being disabled.
            pm.setComponentEnabledSetting(component(packageName, icon),
                    PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                    PackageManager.DONT_KILL_APP);
            for (int candidate : ICONS) {
                if (candidate != icon) {
                    pm.setComponentEnabledSetting(component(packageName, candidate),
                            PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                            PackageManager.DONT_KILL_APP);
                }
            }
            prefs(context).edit().putInt(KEY, icon).apply();
            return true;
        } catch (RuntimeException e) {
            for (int i = 0; i < ICONS.length; i++) {
                try {
                    pm.setComponentEnabledSetting(component(packageName, ICONS[i]),
                            previousStates[i], PackageManager.DONT_KILL_APP);
                } catch (RuntimeException ignored) {
                }
            }
            return false;
        }
    }

    /** Repairs the manifest state after an update or a failed previous switch. */
    public static void ensureApplied(Context context) {
        int selected = getSelected(context);
        if (!isSelectionApplied(context, selected)) {
            applyIcon(context, selected);
        }
    }

    private static boolean isSelectionApplied(Context context, int selected) {
        PackageManager pm = context.getPackageManager();
        String packageName = context.getPackageName();
        for (int candidate : ICONS) {
            int state = pm.getComponentEnabledSetting(component(packageName, candidate));
            boolean enabled = state == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
                    || (state == PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
                    && candidate == ICON_CLASSIC);
            if (enabled != (candidate == selected)) {
                return false;
            }
        }
        return true;
    }

    private static ComponentName component(String packageName, int icon) {
        return new ComponentName(packageName, packageName + "." + ALIASES[icon]);
    }

    private static SharedPreferences prefs(Context context) {
        return context.getSharedPreferences(PREF, Context.MODE_PRIVATE);
    }
}
