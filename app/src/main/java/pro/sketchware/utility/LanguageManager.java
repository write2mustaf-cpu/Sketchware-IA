package pro.sketchware.utility;

import android.app.LocaleManager;
import android.content.Context;
import android.content.SharedPreferences;
import android.os.Build;
import android.os.LocaleList;

import androidx.annotation.RequiresApi;
import androidx.appcompat.app.AppCompatDelegate;
import androidx.core.os.LocaleListCompat;

import pro.sketchware.core.TranslationManager;

public final class LanguageManager {

    public static final String LANGUAGE_SYSTEM = "";
    public static final String LANGUAGE_ENGLISH = "en";
    public static final String LANGUAGE_ARABIC = "ar";
    public static final String LANGUAGE_RUSSIAN = "ru";
    public static final String LANGUAGE_PORTUGUESE_BRAZIL = "pt-BR";
    public static final String LANGUAGE_CHINESE_SIMPLIFIED = "zh-CN";
    public static final String LANGUAGE_HINDI = "hi";
    public static final String LANGUAGE_TURKISH = "tr";
    public static final String DEFAULT_LANGUAGE = LANGUAGE_ARABIC;

    private static final String PREFERENCES = "app_language";
    private static final String KEY_LANGUAGE = "language_tag";

    private LanguageManager() {
    }

    public static void applySavedLanguage(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            // The framework persists per-app locales on Android 13+, but a fresh
            // install has no locale yet, so seed the Arabic default once.
            if (getPreferences(context).contains(KEY_LANGUAGE)) {
                return;
            }
            String frameworkLanguage = Api33.get(context);
            if (frameworkLanguage == null || frameworkLanguage.isEmpty()) {
                getPreferences(context).edit().putString(KEY_LANGUAGE, DEFAULT_LANGUAGE).apply();
                Api33.apply(context, DEFAULT_LANGUAGE);
            }
            return;
        }
        AppCompatDelegate.setApplicationLocales(toLocales(getSavedLanguage(context)));
    }

    public static void setLanguage(Context context, String languageTag) {
        getPreferences(context).edit().putString(KEY_LANGUAGE, languageTag).apply();
        applyLanguage(context, languageTag);
        clearTranslationCaches(context);
    }

    private static void clearTranslationCaches(Context context) {
        TranslationManager.b().a();
        TranslationFunction.initialize(context);
    }

    public static String getSavedLanguage(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            String frameworkLanguage = Api33.get(context);
            if (frameworkLanguage != null && !frameworkLanguage.isEmpty()) {
                return frameworkLanguage;
            }
        }
        return getPreferences(context).getString(KEY_LANGUAGE, DEFAULT_LANGUAGE);
    }

    private static void applyLanguage(Context context, String languageTag) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Api33.apply(context, languageTag);
        } else {
            AppCompatDelegate.setApplicationLocales(toLocales(languageTag));
        }
    }

    private static LocaleListCompat toLocales(String languageTag) {
        return languageTag == null || languageTag.isEmpty()
                ? LocaleListCompat.getEmptyLocaleList()
                : LocaleListCompat.forLanguageTags(languageTag);
    }

    private static SharedPreferences getPreferences(Context context) {
        return context.getApplicationContext()
                .getSharedPreferences(PREFERENCES, Context.MODE_PRIVATE);
    }

    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    private static final class Api33 {
        static void apply(Context context, String languageTag) {
            LocaleManager localeManager = context.getSystemService(LocaleManager.class);
            if (localeManager == null) {
                return;
            }
            LocaleList locales = languageTag == null || languageTag.isEmpty()
                    ? LocaleList.getEmptyLocaleList()
                    : LocaleList.forLanguageTags(languageTag);
            localeManager.setApplicationLocales(locales);
        }

        static String get(Context context) {
            LocaleManager localeManager = context.getSystemService(LocaleManager.class);
            if (localeManager == null) {
                return null;
            }
            LocaleList locales = localeManager.getApplicationLocales();
            return locales.isEmpty() ? LANGUAGE_SYSTEM : locales.get(0).toLanguageTag();
        }
    }
}
