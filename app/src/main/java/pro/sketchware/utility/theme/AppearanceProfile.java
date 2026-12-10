package pro.sketchware.utility.theme;

import android.content.Context;

import org.json.JSONException;
import org.json.JSONObject;

/** Portable backup of the appearance-only preferences: theme, launcher icon and buttons. */
public final class AppearanceProfile {

    private static final int SCHEMA = 1;

    private AppearanceProfile() {
    }

    public static JSONObject snapshot(Context context) throws JSONException {
        JSONObject profile = new JSONObject();
        profile.put("schema", SCHEMA);
        profile.put("theme", ThemeManager.getCurrentTheme(context));
        profile.put("icon", AppIconManager.getSelected(context));
        profile.put("buttonShape", ButtonStyleManager.getShape(context));
        profile.put("buttonsEnabled", ButtonStyleManager.areButtonsEnabled(context));
        profile.put("textButtons", ButtonStyleManager.areTextButtonsVisible(context));
        profile.put("iconButtons", ButtonStyleManager.areIconButtonsVisible(context));
        profile.put("fabButtons", ButtonStyleManager.areFabButtonsVisible(context));
        return profile;
    }

    /** Applies a profile and returns whether the launcher icon could be changed too. */
    public static boolean restore(Context context, String json) throws JSONException {
        JSONObject profile = new JSONObject(json);
        if (profile.optInt("schema", 0) > SCHEMA) {
            throw new JSONException("Unsupported appearance profile schema");
        }

        int theme = ThemeManager.normalize(profile.optInt("theme",
                ThemeManager.getCurrentTheme(context)));
        int icon = AppIconManager.normalize(profile.optInt("icon",
                AppIconManager.getSelected(context)));
        int shape = ButtonStyleManager.normalizeShape(profile.optInt("buttonShape",
                ButtonStyleManager.getShape(context)));

        ThemeManager.applyTheme(context, theme);
        boolean iconApplied = AppIconManager.applyIcon(context, icon);
        ButtonStyleManager.setShape(context, shape);
        ButtonStyleManager.setButtonsEnabled(context, profile.optBoolean("buttonsEnabled",
                ButtonStyleManager.areButtonsEnabled(context)));
        ButtonStyleManager.setTextButtonsVisible(context, profile.optBoolean("textButtons",
                ButtonStyleManager.areTextButtonsVisible(context)));
        ButtonStyleManager.setIconButtonsVisible(context, profile.optBoolean("iconButtons",
                ButtonStyleManager.areIconButtonsVisible(context)));
        ButtonStyleManager.setFabButtonsVisible(context, profile.optBoolean("fabButtons",
                ButtonStyleManager.areFabButtonsVisible(context)));
        return iconApplied;
    }

    public static void reset(Context context) {
        ThemeManager.applyTheme(context, ThemeManager.THEME_SYSTEM);
        AppIconManager.applyIcon(context, AppIconManager.ICON_CLASSIC);
        ButtonStyleManager.reset(context);
    }
}
