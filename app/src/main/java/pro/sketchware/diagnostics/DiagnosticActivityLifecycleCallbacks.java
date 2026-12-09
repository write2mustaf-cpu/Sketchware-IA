package pro.sketchware.diagnostics;

import android.app.Activity;
import android.app.Application;
import android.os.Bundle;

/** Records screen transitions as breadcrumbs for the next diagnostic entry. */
public final class DiagnosticActivityLifecycleCallbacks implements Application.ActivityLifecycleCallbacks {
    @Override
    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
    }

    @Override
    public void onActivityStarted(Activity activity) {
    }

    @Override
    public void onActivityResumed(Activity activity) {
        try {
            CharSequence title = activity.getTitle();
            String screen = title == null ? "" : title.toString().trim();
            if (screen.isEmpty()) {
                screen = activity.getClass().getSimpleName();
            }
            DiagnosticLogger.setScreen(screen);
        } catch (Throwable ignored) {
        }
    }

    @Override
    public void onActivityPaused(Activity activity) {
        try {
            CharSequence title = activity.getTitle();
            String screen = title == null ? "" : title.toString().trim();
            if (screen.isEmpty()) {
                screen = activity.getClass().getSimpleName();
            }
            DiagnosticLogger.breadcrumb("Paused: " + screen);
        } catch (Throwable ignored) {
        }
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
}
