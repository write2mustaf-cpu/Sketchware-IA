package pro.sketchware;

import android.app.Application;
import android.content.Context;
import android.content.Intent;
import android.content.res.Configuration;
import android.content.res.Resources;
import android.os.Build;
import android.os.Process;
import android.util.Log;

import androidx.annotation.NonNull;

import com.besome.sketch.tools.CollectErrorActivity;
import pro.sketchware.utility.AdManager;
import pro.sketchware.utility.LanguageManager;
import pro.sketchware.utility.TranslationFunction;
import pro.sketchware.utility.theme.ThemeManager;

import java.util.Locale;

public class SketchApplication extends Application {
    private static Context mApplicationContext;
    private Resources localizedResources;
    private String localizedLanguage;

    public static Context getContext() {
        return mApplicationContext;
    }

    @Override
    public Resources getResources() {
        return TranslationFunction.wrapResources(this, getLocalizedResources());
    }

    private Resources getLocalizedResources() {
        Resources base = super.getResources();
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            return base;
        }
        String language;
        try {
            language = LanguageManager.getSavedLanguage(this);
        } catch (RuntimeException e) {
            return base;
        }
        if (language == null || language.isEmpty()) {
            return base;
        }
        if (localizedResources == null || !language.equals(localizedLanguage)) {
            try {
                Configuration configuration = new Configuration(base.getConfiguration());
                configuration.setLocale(Locale.forLanguageTag(language));
                localizedResources = createConfigurationContext(configuration).getResources();
                localizedLanguage = language;
            } catch (RuntimeException e) {
                return base;
            }
        }
        return localizedResources;
    }

    @Override
    public void onConfigurationChanged(@NonNull Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        localizedResources = null;
        localizedLanguage = null;
    }

    @Override
    public void onCreate() {
        mApplicationContext = getApplicationContext();
        Thread.UncaughtExceptionHandler previousHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                Intent intent = new Intent(getApplicationContext(), CollectErrorActivity.class);
                intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                intent.putExtra("error", Log.getStackTraceString(throwable));
                startActivity(intent);
            } catch (Throwable launchFailure) {
                if (previousHandler != null) {
                    previousHandler.uncaughtException(thread, throwable);
                    return;
                }
            } finally {
                Process.killProcess(Process.myPid());
                System.exit(1);
            }
        });
        super.onCreate();
        LanguageManager.applySavedLanguage(this);
        ThemeManager.applyTheme(this, ThemeManager.getCurrentTheme(this));
        AdManager.initialize(this);
    }
}
