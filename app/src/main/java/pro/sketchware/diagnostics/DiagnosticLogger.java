package pro.sketchware.diagnostics;

import android.app.ActivityManager;
import android.app.Application;
import android.content.Context;
import android.net.ConnectivityManager;
import android.net.NetworkCapabilities;
import android.os.Build;
import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.List;
import java.util.Locale;

import pro.sketchware.BuildConfig;

/** Central, fail-safe entry point for recording diagnostic events. */
public final class DiagnosticLogger {
    private static final int MAX_BREADCRUMBS = 40;
    private static final Object BREADCRUMB_LOCK = new Object();
    private static final Deque<String> BREADCRUMBS = new ArrayDeque<>();

    private static volatile Context context;
    private static volatile DiagnosticStore store;
    private static volatile String currentScreen = "Application";
    private static volatile String versionName = "";
    private static volatile int versionCode;
    private static volatile String deviceModel = "Unknown";
    private static volatile String androidVersion = "Unknown";
    private static volatile boolean initialized;

    private DiagnosticLogger() {
    }

    public static void initialize(Application application) {
        if (application == null) {
            return;
        }
        try {
            Context appContext = application.getApplicationContext();
            context = appContext;
            store = DiagnosticStore.getInstance(appContext);
            versionName = BuildConfig.VERSION_NAME == null ? "" : BuildConfig.VERSION_NAME;
            versionCode = BuildConfig.VERSION_CODE;
            deviceModel = (Build.MANUFACTURER + " " + Build.MODEL).trim();
            androidVersion = "Android " + Build.VERSION.RELEASE
                    + " (SDK " + Build.VERSION.SDK_INT + ")";
            initialized = true;
            DiagnosticNotifier.ensureChannel(appContext);
        } catch (Throwable ignored) {
            initialized = false;
        }
    }

    public static void installCrashHandler() {
        try {
            Thread.UncaughtExceptionHandler existing = Thread.getDefaultUncaughtExceptionHandler();
            if (existing instanceof DiagnosticCrashHandler) {
                return;
            }
            Thread.setDefaultUncaughtExceptionHandler(new DiagnosticCrashHandler(existing));
        } catch (Throwable ignored) {
        }
    }

    public static void setScreen(String screen) {
        try {
            String value = screen == null ? "" : screen.trim();
            if (value.isEmpty()) {
                value = "Unknown";
            }
            if (!value.equals(currentScreen)) {
                currentScreen = value;
                breadcrumb("Screen: " + value);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void breadcrumb(String action) {
        try {
            if (action == null || action.trim().isEmpty()) {
                return;
            }
            String time = new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date());
            String line = time + " " + DiagnosticRedactor.redact(action.trim());
            synchronized (BREADCRUMB_LOCK) {
                while (BREADCRUMBS.size() >= MAX_BREADCRUMBS) {
                    BREADCRUMBS.removeFirst();
                }
                BREADCRUMBS.addLast(line);
            }
        } catch (Throwable ignored) {
        }
    }

    public static void logError(String category, String message, Throwable throwable) {
        log(DiagnosticEntry.LEVEL_ERROR, category, message, throwable, null);
    }

    public static void logWarning(String category, String message, Throwable throwable) {
        log(DiagnosticEntry.LEVEL_WARNING, category, message, throwable, null);
    }

    public static void logCrash(Thread thread, Throwable throwable) {
        try {
            if (!initialized || store == null || context == null) {
                return;
            }
            String threadName = thread == null ? "unknown" : thread.getName();
            DiagnosticEntry entry = buildEntry(
                    DiagnosticEntry.LEVEL_CRASH,
                    "Crash",
                    "Uncaught exception on thread " + threadName,
                    throwable,
                    threadName);
            store.addSync(entry);
            DiagnosticNotifier.notifyIssue(context, entry);
        } catch (Throwable ignored) {
            // The crash handler still has to delegate to the platform.
        }
    }

    private static void log(String level, String category, String message, Throwable throwable,
                            String threadName) {
        try {
            if (!initialized || store == null || context == null) {
                return;
            }
            DiagnosticEntry entry = buildEntry(level, category, message, throwable, threadName);
            store.add(entry);
            if (!DiagnosticEntry.LEVEL_WARNING.equals(level)) {
                DiagnosticNotifier.notifyIssue(context, entry);
            }
        } catch (Throwable ignored) {
        }
    }

    private static DiagnosticEntry buildEntry(String level, String category, String message,
                                               Throwable throwable, String threadName) {
        String stackTrace = "";
        if (throwable != null) {
            String prefix = threadName == null || threadName.isEmpty()
                    ? "" : "Thread: " + threadName + "\n";
            stackTrace = prefix + Log.getStackTraceString(throwable);
        }
        String safeMessage = message;
        if (safeMessage == null || safeMessage.trim().isEmpty()) {
            safeMessage = throwable == null ? "" : throwable.toString();
        }
        return DiagnosticEntry.builder()
                .level(level)
                .category(category)
                .screen(currentScreen)
                .message(safeMessage)
                .stackTrace(stackTrace)
                .versionName(versionName)
                .versionCode(versionCode)
                .deviceModel(deviceModel)
                .androidVersion(androidVersion)
                .memory(currentMemory())
                .network(currentNetwork())
                .breadcrumbs(snapshotBreadcrumbs())
                .build();
    }

    private static List<String> snapshotBreadcrumbs() {
        synchronized (BREADCRUMB_LOCK) {
            return new ArrayList<>(BREADCRUMBS);
        }
    }

    private static String currentMemory() {
        try {
            Runtime runtime = Runtime.getRuntime();
            long usedMb = (runtime.totalMemory() - runtime.freeMemory()) / (1024L * 1024L);
            long maxMb = runtime.maxMemory() / (1024L * 1024L);
            String result = usedMb + " MB / " + maxMb + " MB";
            if (context != null) {
                ActivityManager manager =
                        (ActivityManager) context.getSystemService(Context.ACTIVITY_SERVICE);
                if (manager != null) {
                    ActivityManager.MemoryInfo info = new ActivityManager.MemoryInfo();
                    manager.getMemoryInfo(info);
                    result += " (available " + (info.availMem / (1024L * 1024L)) + " MB)";
                }
            }
            return result;
        } catch (Throwable ignored) {
            return "Unknown";
        }
    }

    private static String currentNetwork() {
        try {
            if (context == null) {
                return "Unknown";
            }
            ConnectivityManager manager =
                    (ConnectivityManager) context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) {
                return "Unknown";
            }
            NetworkCapabilities capabilities =
                    manager.getNetworkCapabilities(manager.getActiveNetwork());
            if (capabilities == null) {
                return "Offline";
            }
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                return "Online (Wi-Fi)";
            }
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                return "Online (mobile)";
            }
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                return "Online (Ethernet)";
            }
            return "Online";
        } catch (Throwable ignored) {
            return "Unknown";
        }
    }
}
