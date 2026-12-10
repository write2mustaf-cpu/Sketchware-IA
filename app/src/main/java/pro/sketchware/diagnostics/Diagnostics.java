package pro.sketchware.diagnostics;

import android.app.Activity;
import android.app.ActivityManager;
import android.app.Application;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.ComponentCallbacks2;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.net.ConnectivityManager;
import android.net.Network;
import android.net.NetworkCapabilities;
import android.net.Uri;
import android.os.BatteryManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.Process;
import android.os.StatFs;
import android.os.SystemClock;
import android.util.Log;
import android.view.View;
import android.widget.Toast;

import androidx.core.content.FileProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;
import com.google.gson.Gson;
import com.google.gson.reflect.TypeToken;

import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.lang.reflect.Type;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Date;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TimeZone;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicLong;

import pro.sketchware.BuildConfig;
import pro.sketchware.R;

/**
 * Central fail-safe diagnostics recorder. Public methods catch their own failures so logging
 * can never become the cause of a crash or a visible slowdown.
 */
public final class Diagnostics {
    public static final int INFO = 1;
    public static final int WARNING = 2;
    public static final int ERROR = 3;
    public static final int CRASH = 4;

    public static final String SECTION_APP = "app";
    public static final String SECTION_UI = "ui";
    public static final String SECTION_NETWORK = "network";
    public static final String SECTION_STORAGE = "storage";
    public static final String SECTION_PERMISSION = "permission";
    public static final String SECTION_SERVICE = "service";
    public static final String SECTION_MEMORY = "memory";
    public static final String SECTION_ANR = "anr";
    public static final String SECTION_BUILD = "build";
    public static final String EXTRA_ENTRY_ID = "diagnostics_entry_id";

    private static final String TAG = "Diagnostics";
    private static final String PREFS = "diagnostics_prefs";
    private static final String KEY_ENABLED = "enabled";
    private static final String KEY_MAX = "max_entries";
    private static final String KEY_RETENTION = "retention_days";
    private static final String KEY_DETAIL = "detail";
    private static final String KEY_NOTIFY = "notify";
    private static final String KEY_PENDING_CRASH = "pending_crash";
    private static final int DEFAULT_MAX = 500;
    private static final int DEFAULT_RETENTION = 7;
    private static final int MAX_BREADCRUMBS = 20;
    private static final long NOTIFY_INTERVAL_MS = 20_000L;
    private static final long ANR_THRESHOLD_MS = 5_000L;

    private static final Object LOCK = new Object();
    private static final Gson GSON = new Gson();
    private static final List<DiagnosticEntry> ENTRIES = new ArrayList<>();
    private static final Deque<String> BREADCRUMBS = new ArrayDeque<>();
    private static final List<Listener> LISTENERS = new CopyOnWriteArrayList<>();
    private static final Map<String, Long> LAST_NOTIFY = new ConcurrentHashMap<>();
    private static final ExecutorService WRITER = Executors.newSingleThreadExecutor(r -> {
        Thread thread = new Thread(r, "diagnostics-writer");
        thread.setDaemon(true);
        return thread;
    });
    private static final AtomicBoolean WRITE_SCHEDULED = new AtomicBoolean();
    private static final AtomicLong LAST_MAIN_BEAT = new AtomicLong();
    private static final AtomicBoolean ANR_REPORTED = new AtomicBoolean();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());

    private static volatile Context context;
    private static volatile boolean initialized;
    private static volatile boolean enabled = true;
    private static volatile boolean notifyEnabled = true;
    private static volatile int maxEntries = DEFAULT_MAX;
    private static volatile int retentionDays = DEFAULT_RETENTION;
    private static volatile String detail = "full";
    private static volatile String sessionId = "";
    private static volatile String currentScreen = "";
    private static volatile Activity currentActivity;
    private static volatile boolean resumed;
    private static volatile String pendingCrashId;
    private static volatile boolean pendingPromptShown;
    private static volatile long lastMemoryLog;
    private static volatile String versionName = "?";
    private static volatile int versionCode;
    private static volatile String buildType = "release";
    private static volatile String cachedDevice;
    private static volatile String cachedNetwork;
    private static volatile long metadataCachedAt;
    private static volatile long networkCachedAt;
    private static volatile Thread.UncaughtExceptionHandler previousCrashHandler;

    private Diagnostics() {
    }

    public interface Listener {
        void onDiagnosticsChanged();
    }

    public static void install(Application application) {
        if (initialized) {
            return;
        }
        try {
            context = application.getApplicationContext();
            sessionId = UUID.randomUUID().toString();
            SharedPreferences prefs = prefs();
            enabled = prefs.getBoolean(KEY_ENABLED, true);
            notifyEnabled = prefs.getBoolean(KEY_NOTIFY, true);
            maxEntries = clamp(prefs.getInt(KEY_MAX, DEFAULT_MAX), 50, 5000);
            retentionDays = clamp(prefs.getInt(KEY_RETENTION, DEFAULT_RETENTION), 0, 365);
            detail = normalizeDetail(prefs.getString(KEY_DETAIL, "full"));
            pendingCrashId = prefs.getString(KEY_PENDING_CRASH, null);
            loadVersion();
            loadEntries();
            initialized = true;
            installCrashHandler();
            registerLifecycle(application);
            registerMemoryCallbacks(application);
            startAnrWatchdog();
            trimLocked();
            checkHealth();
        } catch (Throwable error) {
            Log.e(TAG, "Unable to initialize diagnostics", error);
        }
    }

    public static void log(int level, String section, String message) {
        log(level, section, message, null);
    }

    public static void log(int level, String section, String message, Throwable error) {
        try {
            if (!initialized || !enabled) {
                return;
            }
            String safeStack = error == null ? "" : redact(Log.getStackTraceString(error));
            if (!fullDetail()) {
                safeStack = "";
            }
            logInternal(level, section, message,
                    error == null ? "event" : error.getClass().getName(), safeStack);
        } catch (Throwable ignored) {
            // Never let diagnostics break the caller.
        }
    }

    public static void compile(String projectId, String errorText) {
        try {
            if (!initialized || !enabled) {
                return;
            }
            String details = errorText == null ? "" : errorText;
            if (details.length() > 64_000) {
                details = details.substring(0, 64_000) + "\n[compile log truncated]";
            }
            int newline = details.indexOf('\n');
            String firstLine = newline < 0 ? details : details.substring(0, newline);
            if (firstLine.length() > 300) {
                firstLine = firstLine.substring(0, 300) + "...";
            }
            logInternal(ERROR, SECTION_BUILD,
                    "Compile failed for project " + projectId + ": " + firstLine,
                    "compile", details);
        } catch (Throwable ignored) {
        }
    }

    private static void logInternal(int level, String section, String message, String type,
                                    String stack) {
        long now = System.currentTimeMillis();
        String safeMessage = redact(message == null ? "" : message);
        String safeStack = stack == null ? "" : redact(stack);
        String safeSection = section == null || section.isEmpty() ? SECTION_APP : redact(section);
        String safeType = type == null || type.isEmpty() ? "event" : type;
        String safeScreen = currentScreen;
        String fingerprint = fingerprint(level, safeSection, safeType, safeMessage, safeStack);

        DiagnosticEntry entry;
        synchronized (LOCK) {
            entry = findLocked(fingerprint);
            if (entry != null) {
                entry.count++;
                entry.timestamp = now;
                entry.message = safeMessage;
                entry.screen = safeScreen;
                if (!safeStack.isEmpty()) {
                    entry.stackTrace = safeStack;
                }
                entry.breadcrumbs = fullDetail() ? breadcrumbSnapshot() : new ArrayList<>();
                entry.device = fullDetail() ? deviceInfo() : "";
                entry.network = fullDetail() ? networkInfo() : "";
                ENTRIES.remove(entry);
                ENTRIES.add(0, entry);
            } else {
                entry = newEntry(level, safeSection, safeScreen, safeType, safeMessage,
                        safeStack, fingerprint, now);
                ENTRIES.add(0, entry);
            }
            trimLocked();
        }
        scheduleWrite();
        notifyChanged();
        if (level >= ERROR) {
            maybeNotify(entry);
        }
    }

    private static DiagnosticEntry newEntry(int level, String section, String screen, String type,
                                            String message, String stack, String fingerprint,
                                            long timestamp) {
        DiagnosticEntry entry = new DiagnosticEntry();
        entry.id = UUID.randomUUID().toString();
        entry.sessionId = sessionId;
        entry.timestamp = timestamp;
        entry.level = level;
        entry.section = section;
        entry.screen = screen;
        entry.type = type;
        entry.message = message;
        entry.stackTrace = stack;
        entry.fingerprint = fingerprint;
        entry.versionName = versionName;
        entry.versionCode = versionCode;
        entry.buildType = buildType;
        entry.device = fullDetail() ? deviceInfo() : "";
        entry.network = fullDetail() ? networkInfo() : "";
        entry.breadcrumbs = fullDetail() ? breadcrumbSnapshot() : new ArrayList<>();
        return entry;
    }

    public static void breadcrumb(String action) {
        try {
            if (!initialized || !enabled || action == null || action.isEmpty()) {
                return;
            }
            String line = timeOnly(System.currentTimeMillis()) + " " + redact(action);
            synchronized (BREADCRUMBS) {
                BREADCRUMBS.addLast(line);
                while (BREADCRUMBS.size() > MAX_BREADCRUMBS) {
                    BREADCRUMBS.removeFirst();
                }
            }
        } catch (Throwable ignored) {
        }
    }

    public static void trackTap(View view) {
        try {
            if (view == null) {
                return;
            }
            String id = "";
            if (view.getId() != View.NO_ID && context != null) {
                try {
                    id = context.getResources().getResourceEntryName(view.getId());
                } catch (Throwable ignored) {
                }
            }
            breadcrumb("tap " + view.getClass().getSimpleName()
                    + (id.isEmpty() ? "" : "#" + id));
        } catch (Throwable ignored) {
        }
    }

    public static void network(String method, String url, int code, long durationMs,
                               Throwable error) {
        try {
            String safeUrl = redactUrl(url);
            breadcrumb("network " + method + " " + safeUrl);
            if (error != null || code >= 400 || code <= 0) {
                log(ERROR, SECTION_NETWORK, method + " " + safeUrl + " -> "
                        + (code > 0 ? code : "failed") + " (" + durationMs + " ms)", error);
            } else if (durationMs > 3000L) {
                log(WARNING, SECTION_NETWORK, "Slow request " + method + " " + safeUrl
                        + " -> " + code + " (" + durationMs + " ms)");
            }
        } catch (Throwable ignored) {
        }
    }

    public static void storage(String operation, String path, Throwable error) {
        log(ERROR, SECTION_STORAGE, operation + " " + redact(path), error);
    }

    public static void permission(String permission, boolean granted) {
        log(granted ? INFO : WARNING, SECTION_PERMISSION,
                "Permission " + permission + (granted ? " granted" : " denied"));
    }

    public static void service(String service, String action, Throwable error) {
        log(error == null ? INFO : ERROR, SECTION_SERVICE, service + " " + action, error);
    }

    public static void onTrimMemory(int level) {
        try {
            if (level != ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW
                    && level != ComponentCallbacks2.TRIM_MEMORY_RUNNING_CRITICAL
                    && level != ComponentCallbacks2.TRIM_MEMORY_BACKGROUND
                    && level != ComponentCallbacks2.TRIM_MEMORY_MODERATE
                    && level != ComponentCallbacks2.TRIM_MEMORY_COMPLETE) {
                return;
            }
            long now = System.currentTimeMillis();
            if (now - lastMemoryLog < 60_000L) {
                return;
            }
            lastMemoryLog = now;
            log(WARNING, SECTION_MEMORY, "Low memory signal " + level);
        } catch (Throwable ignored) {
        }
    }

    public static void onLowMemory() {
        log(WARNING, SECTION_MEMORY, "System reported low memory");
    }

    public static void showPendingCrashPrompt(Activity activity) {
        try {
            if (activity == null || pendingPromptShown || activity.isFinishing()
                    || activity instanceof DiagnosticsActivity) {
                return;
            }
            String id = pendingCrashId;
            if (id == null || id.isEmpty()) {
                return;
            }
            DiagnosticEntry entry = getEntry(id);
            if (entry == null) {
                clearPendingCrash();
                return;
            }
            pendingPromptShown = true;
            new pro.sketchware.ui.LuxeDialogBuilder(activity)
                    .setTitle(R.string.diagnostics_crash_prompt_title)
                    .setMessage(R.string.diagnostics_crash_prompt_message)
                    .setPositiveButton(R.string.diagnostics_view_report,
                            (dialog, which) -> DiagnosticsActivity.start(activity, id))
                    .setNeutralButton(R.string.diagnostics_copy, (dialog, which) ->
                            copyText(activity, buildReport(entry), R.string.diagnostics_copied))
                    .setNegativeButton(R.string.common_word_close, null)
                    .setOnDismissListener(dialog -> clearPendingCrash())
                    .show();
        } catch (Throwable ignored) {
        }
    }

    public static List<DiagnosticEntry> getEntries() {
        synchronized (LOCK) {
            return new ArrayList<>(ENTRIES);
        }
    }

    public static DiagnosticEntry getEntry(String id) {
        if (id == null) {
            return null;
        }
        synchronized (LOCK) {
            for (DiagnosticEntry entry : ENTRIES) {
                if (id.equals(entry.id)) {
                    return entry;
                }
            }
        }
        return null;
    }

    public static DiagnosticEntry getLatest() {
        synchronized (LOCK) {
            return ENTRIES.isEmpty() ? null : ENTRIES.get(0);
        }
    }

    public static int countLevel(int level) {
        int count = 0;
        synchronized (LOCK) {
            for (DiagnosticEntry entry : ENTRIES) {
                if (entry.level == level) {
                    count += Math.max(1, entry.count);
                }
            }
        }
        return count;
    }

    public static Set<String> getSections() {
        Set<String> sections = new HashSet<>();
        synchronized (LOCK) {
            for (DiagnosticEntry entry : ENTRIES) {
                if (entry.section != null && !entry.section.isEmpty()) {
                    sections.add(entry.section);
                }
            }
        }
        return sections;
    }

    public static Set<String> getVersions() {
        Set<String> versions = new HashSet<>();
        synchronized (LOCK) {
            for (DiagnosticEntry entry : ENTRIES) {
                if (entry.versionName != null) {
                    versions.add(entry.versionName + " (" + entry.versionCode + ")");
                }
            }
        }
        return versions;
    }

    public static String buildReport(DiagnosticEntry entry) {
        if (entry == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        out.append("──── تقرير مشكلة ────\n");
        out.append("المعرّف: ").append(entry.id).append('\n');
        out.append("الجلسة: ").append(entry.sessionId).append('\n');
        out.append("الإصدار: ").append(entry.versionName).append(" (بناء ")
                .append(entry.versionCode).append(") - ").append(entry.buildType).append('\n');
        out.append("الوقت: ").append(formatTime(entry.timestamp)).append('\n');
        out.append("المستوى: ").append(levelName(entry.level)).append('\n');
        out.append("القسم: ").append(entry.section).append('\n');
        out.append("الشاشة: ").append(entry.screen == null ? "" : entry.screen).append('\n');
        out.append("النوع: ").append(entry.type).append('\n');
        out.append("الرسالة: ").append(entry.message).append('\n');
        if (entry.stackTrace != null && !entry.stackTrace.isEmpty()) {
            out.append("Stack Trace:\n").append(entry.stackTrace).append('\n');
        }
        out.append("الجهاز: ").append(entry.device).append('\n');
        out.append("الشبكة: ").append(entry.network).append('\n');
        out.append("عدد التكرار: ").append(Math.max(1, entry.count)).append('\n');
        out.append("آخر الإجراءات:\n");
        if (entry.breadcrumbs == null || entry.breadcrumbs.isEmpty()) {
            out.append("لا توجد إجراءات مسجّلة\n");
        } else {
            int index = 1;
            for (String breadcrumb : entry.breadcrumbs) {
                out.append(index++).append(") ").append(breadcrumb).append('\n');
            }
        }
        return out.toString();
    }

    public static String buildAllReport() {
        StringBuilder out = new StringBuilder();
        out.append("──── سجل التشخيص ────\n");
        out.append("الإصدار: ").append(versionName).append(" (بناء ").append(versionCode)
                .append(") - ").append(buildType).append('\n');
        out.append("الجلسة: ").append(sessionId).append('\n');
        out.append("الوقت: ").append(formatTime(System.currentTimeMillis())).append('\n');
        out.append("عدد السجلات: ").append(getEntries().size()).append("\n\n");
        for (DiagnosticEntry entry : getEntries()) {
            out.append(buildReport(entry)).append('\n');
        }
        return out.toString();
    }

    public static String buildLastReport() {
        DiagnosticEntry entry = getLatest();
        return entry == null ? "" : buildReport(entry);
    }

    public static void copyEntry(Activity activity, String id) {
        DiagnosticEntry entry = getEntry(id);
        if (entry != null) {
            copyText(activity, buildReport(entry), R.string.diagnostics_copied);
        }
    }

    public static void copyAll(Activity activity) {
        copyText(activity, buildAllReport(), R.string.diagnostics_copied);
    }

    public static void copyText(Activity activity, String text, int toastRes) {
        try {
            ClipboardManager clipboard = (ClipboardManager)
                    activity.getSystemService(Context.CLIPBOARD_SERVICE);
            if (clipboard != null) {
                clipboard.setPrimaryClip(ClipData.newPlainText("diagnostics", text));
                Toast.makeText(activity, toastRes, Toast.LENGTH_SHORT).show();
            }
        } catch (Throwable ignored) {
        }
    }

    public static File exportAll() throws IOException {
        File dir = new File(context.getCacheDir(), "diagnostics");
        if (!dir.exists() && !dir.mkdirs()) {
            throw new IOException("Cannot create diagnostics directory");
        }
        String stamp = new SimpleDateFormat("yyyyMMdd-HHmmss", Locale.US)
                .format(new Date());
        File target = new File(dir, "diagnostics-" + stamp + ".txt");
        try (OutputStreamWriter writer = new OutputStreamWriter(
                new FileOutputStream(target), StandardCharsets.UTF_8)) {
            writer.write(buildAllReport());
        }
        return target;
    }

    public static void shareAll(Activity activity) {
        try {
            shareFile(activity, exportAll());
        } catch (Throwable error) {
            Toast.makeText(activity, R.string.diagnostics_share_failed,
                    Toast.LENGTH_LONG).show();
            log(ERROR, SECTION_STORAGE, "Export diagnostics failed", error);
        }
    }

    public static void shareEntry(Activity activity, String id) {
        DiagnosticEntry entry = getEntry(id);
        if (entry == null) {
            return;
        }
        try {
            File dir = new File(context.getCacheDir(), "diagnostics");
            if (!dir.exists() && !dir.mkdirs()) {
                throw new IOException("Cannot create diagnostics directory");
            }
            File file = new File(dir, "diagnostic-" + id + ".txt");
            try (OutputStreamWriter writer = new OutputStreamWriter(
                    new FileOutputStream(file), StandardCharsets.UTF_8)) {
                writer.write(buildReport(entry));
            }
            shareFile(activity, file);
        } catch (Throwable error) {
            Toast.makeText(activity, R.string.diagnostics_share_failed,
                    Toast.LENGTH_LONG).show();
            log(ERROR, SECTION_STORAGE, "Share diagnostics entry failed", error);
        }
    }

    private static void shareFile(Activity activity, File file) {
        Uri uri = FileProvider.getUriForFile(activity,
                activity.getPackageName() + ".provider", file);
        Intent intent = new Intent(Intent.ACTION_SEND)
                .setType("text/plain")
                .putExtra(Intent.EXTRA_STREAM, uri)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        activity.startActivity(Intent.createChooser(intent,
                activity.getString(R.string.diagnostics_share)));
    }

    public static void clearAll() {
        try {
            synchronized (LOCK) {
                ENTRIES.clear();
                BREADCRUMBS.clear();
            }
            clearPendingCrash();
            writeSnapshot(true);
            notifyChanged();
        } catch (Throwable ignored) {
        }
    }

    public static void addListener(Listener listener) {
        if (listener != null) {
            LISTENERS.add(listener);
        }
    }

    public static void removeListener(Listener listener) {
        LISTENERS.remove(listener);
    }

    public static void notifyChanged() {
        for (Listener listener : LISTENERS) {
            MAIN.post(() -> {
                try {
                    listener.onDiagnosticsChanged();
                } catch (Throwable ignored) {
                }
            });
        }
    }

    public static boolean isEnabled() {
        return enabled;
    }

    public static void setEnabled(boolean value) {
        enabled = value;
        prefs().edit().putBoolean(KEY_ENABLED, value).apply();
    }

    public static boolean isNotifyEnabled() {
        return notifyEnabled;
    }

    public static void setNotifyEnabled(boolean value) {
        notifyEnabled = value;
        prefs().edit().putBoolean(KEY_NOTIFY, value).apply();
    }

    public static int getMaxEntries() {
        return maxEntries;
    }

    public static void setMaxEntries(int value) {
        maxEntries = clamp(value, 50, 5000);
        prefs().edit().putInt(KEY_MAX, maxEntries).apply();
        synchronized (LOCK) {
            trimLocked();
        }
        scheduleWrite();
        notifyChanged();
    }

    public static int getRetentionDays() {
        return retentionDays;
    }

    public static void setRetentionDays(int value) {
        retentionDays = clamp(value, 0, 365);
        prefs().edit().putInt(KEY_RETENTION, retentionDays).apply();
        synchronized (LOCK) {
            trimLocked();
        }
        scheduleWrite();
        notifyChanged();
    }

    public static String getDetailLevel() {
        return detail;
    }

    public static void setDetailLevel(String value) {
        detail = normalizeDetail(value);
        prefs().edit().putString(KEY_DETAIL, detail).apply();
    }

    public static String getVersionName() {
        return versionName;
    }

    public static int getVersionCode() {
        return versionCode;
    }

    public static String getBuildType() {
        return buildType;
    }

    public static String getSessionId() {
        return sessionId;
    }

    public static String formatTime(long timestamp) {
        SimpleDateFormat format = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
        format.setTimeZone(TimeZone.getDefault());
        return format.format(new Date(timestamp)) + " (" + TimeZone.getDefault().getID() + ")";
    }

    public static String levelName(int level) {
        switch (level) {
            case CRASH:
                return "انهيار";
            case ERROR:
                return "خطأ";
            case WARNING:
                return "تحذير";
            default:
                return "معلومة";
        }
    }

    public static int levelColor(int level) {
        switch (level) {
            case CRASH:
                return 0xFFB3261E;
            case ERROR:
                return 0xFFE65100;
            case WARNING:
                return 0xFFF9A825;
            default:
                return 0xFF2E7D32;
        }
    }

    public static String redact(String text) {
        try {
            return DiagnosticRedactor.redact(text);
        } catch (Throwable ignored) {
            return text == null ? "" : text;
        }
    }

    public static String redactUrl(String raw) {
        if (raw == null || raw.isEmpty()) {
            return "";
        }
        try {
            Uri uri = Uri.parse(raw);
            StringBuilder out = new StringBuilder();
            if (uri.getScheme() != null) {
                out.append(uri.getScheme()).append("://");
            }
            if (uri.getHost() != null) {
                out.append(uri.getHost());
            }
            if (uri.getPath() != null) {
                out.append(uri.getPath());
            }
            if (uri.getQuery() != null && !uri.getQuery().isEmpty()) {
                out.append('?').append(redact(uri.getQuery()));
            }
            return out.toString();
        } catch (Throwable ignored) {
            return redact(raw);
        }
    }

    private static void maybeNotify(DiagnosticEntry entry) {
        try {
            if (!notifyEnabled || !resumed || currentActivity == null
                    || currentActivity instanceof DiagnosticsActivity
                    || currentActivity.isFinishing()) {
                return;
            }
            long now = System.currentTimeMillis();
            Long last = LAST_NOTIFY.get(entry.fingerprint);
            if (last != null && now - last < NOTIFY_INTERVAL_MS) {
                return;
            }
            LAST_NOTIFY.put(entry.fingerprint, now);
            Activity activity = currentActivity;
            MAIN.post(() -> {
                try {
                    View root = activity.findViewById(android.R.id.content);
                    if (root != null) {
                        Snackbar.make(root, R.string.diagnostics_problem_notice,
                                        Snackbar.LENGTH_LONG)
                                .setAction(R.string.diagnostics_open, v ->
                                        DiagnosticsActivity.start(activity, entry.id))
                                .show();
                    }
                } catch (Throwable ignored) {
                }
            });
        } catch (Throwable ignored) {
        }
    }

    private static void installCrashHandler() {
        previousCrashHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            try {
                recordCrash(thread, throwable);
            } catch (Throwable ignored) {
            }
            try {
                Thread.UncaughtExceptionHandler previous = previousCrashHandler;
                if (previous != null) {
                    previous.uncaughtException(thread, throwable);
                }
            } catch (Throwable ignored) {
            } finally {
                Process.killProcess(Process.myPid());
                System.exit(10);
            }
        });
    }

    private static void recordCrash(Thread thread, Throwable throwable) {
        if (!enabled) {
            return;
        }
        long now = System.currentTimeMillis();
        String stack = redact(Log.getStackTraceString(throwable))
                + "\nThread: " + thread.getName();
        String message = redact(String.valueOf(throwable.getMessage()));
        String fingerprint = fingerprint(CRASH, "crash", throwable.getClass().getName(),
                message, stack);
        DiagnosticEntry entry;
        synchronized (LOCK) {
            entry = findLocked(fingerprint);
            if (entry == null) {
                entry = newEntry(CRASH, "crash", currentScreen, throwable.getClass().getName(),
                        message, stack, fingerprint, now);
                ENTRIES.add(0, entry);
            } else {
                entry.count++;
                entry.timestamp = now;
                entry.message = message;
                entry.stackTrace = stack;
                entry.breadcrumbs = breadcrumbSnapshot();
                entry.device = deviceInfo();
                entry.network = networkInfo();
                ENTRIES.remove(entry);
                ENTRIES.add(0, entry);
            }
            entry.sessionId = sessionId;
            trimLocked();
        }
        pendingCrashId = entry.id;
        prefs().edit().putString(KEY_PENDING_CRASH, entry.id).commit();
        writeSnapshot(true);
        breadcrumb("crash on " + thread.getName());
    }

    private static void checkHealth() {
        try {
            if (!enabled) {
                return;
            }
            StatFs stat = new StatFs(context.getFilesDir().getAbsolutePath());
            long free = stat.getAvailableBytes();
            if (free < 500L * 1024L * 1024L) {
                log(WARNING, SECTION_STORAGE, "Low storage: " + mb(free) + " available");
            }
            ActivityManager manager = (ActivityManager)
                    context.getSystemService(Context.ACTIVITY_SERVICE);
            if (manager != null) {
                ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                manager.getMemoryInfo(memory);
                if (memory.lowMemory) {
                    log(WARNING, SECTION_MEMORY, "System reports low memory");
                }
            }
            ConnectivityManager connectivity = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (connectivity != null && connectivity.getActiveNetwork() == null) {
                log(WARNING, SECTION_NETWORK, "Device is offline");
            }
        } catch (Throwable ignored) {
        }
    }

    private static void startAnrWatchdog() {
        try {
            LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
            ANR_REPORTED.set(false);
            Runnable beat = new Runnable() {
                @Override
                public void run() {
                    LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
                    ANR_REPORTED.set(false);
                    MAIN.postDelayed(this, 1000L);
                }
            };
            MAIN.postDelayed(beat, 1000L);
            Thread watchdog = new Thread(() -> {
                while (true) {
                    try {
                        Thread.sleep(2000L);
                        // The OS may freeze backgrounded processes or turn the screen off;
                        // neither should be reported as a main-thread ANR.
                        if (!resumed || currentActivity == null || !isScreenInteractive()) {
                            LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
                            ANR_REPORTED.set(false);
                            continue;
                        }
                        long blocked = SystemClock.uptimeMillis() - LAST_MAIN_BEAT.get();
                        if (blocked >= ANR_THRESHOLD_MS && ANR_REPORTED.compareAndSet(false, true)) {
                            log(WARNING, SECTION_ANR,
                                    "Main thread unresponsive for " + blocked + " ms\n"
                                            + stackOf(Looper.getMainLooper().getThread()));
                        }
                    } catch (InterruptedException ignored) {
                        return;
                    } catch (Throwable ignored) {
                    }
                }
            }, "diagnostics-anr");
            watchdog.setDaemon(true);
            watchdog.start();
        } catch (Throwable ignored) {
        }
    }

    private static boolean isScreenInteractive() {
        Context ctx = context;
        if (ctx == null) {
            return false;
        }
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        return pm == null || pm.isInteractive();
    }

    private static void registerLifecycle(Application application) {
        application.registerActivityLifecycleCallbacks(
                new Application.ActivityLifecycleCallbacks() {
                    @Override
                    public void onActivityCreated(Activity activity, Bundle savedInstanceState) {
                    }

                    @Override
                    public void onActivityStarted(Activity activity) {
                    }

                    @Override
                    public void onActivityResumed(Activity activity) {
                        currentActivity = activity;
                        resumed = true;
                        currentScreen = activity.getClass().getSimpleName();
                        LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
                        ANR_REPORTED.set(false);
                        breadcrumb("screen " + currentScreen);
                    }

                    @Override
                    public void onActivityPaused(Activity activity) {
                        if (currentActivity == activity) {
                            resumed = false;
                        }
                        LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
                        ANR_REPORTED.set(false);
                        breadcrumb("leave " + activity.getClass().getSimpleName());
                    }

                    @Override
                    public void onActivityStopped(Activity activity) {
                        LAST_MAIN_BEAT.set(SystemClock.uptimeMillis());
                        ANR_REPORTED.set(false);
                    }

                    @Override
                    public void onActivitySaveInstanceState(Activity activity, Bundle outState) {
                    }

                    @Override
                    public void onActivityDestroyed(Activity activity) {
                        if (currentActivity == activity) {
                            currentActivity = null;
                        }
                    }
                });
    }

    private static void registerMemoryCallbacks(Application application) {
        application.registerComponentCallbacks(new ComponentCallbacks2() {
            @Override
            public void onTrimMemory(int level) {
                Diagnostics.onTrimMemory(level);
            }

            @Override
            public void onLowMemory() {
                Diagnostics.onLowMemory();
            }

            @Override
            public void onConfigurationChanged(android.content.res.Configuration newConfig) {
            }
        });
    }

    private static void loadVersion() {
        try {
            PackageInfo info = context.getPackageManager()
                    .getPackageInfo(context.getPackageName(), 0);
            versionName = info.versionName == null ? "?" : info.versionName;
            versionCode = (int) (Build.VERSION.SDK_INT >= 28
                    ? info.getLongVersionCode() : info.versionCode);
            buildType = BuildConfig.BUILD_TYPE == null ? "release" : BuildConfig.BUILD_TYPE;
        } catch (Throwable ignored) {
            versionName = "?";
            versionCode = 0;
            buildType = BuildConfig.DEBUG ? "debug" : "release";
        }
    }

    private static void loadEntries() {
        File file = entriesFile();
        if (!file.isFile()) {
            return;
        }
        try (InputStreamReader reader = new InputStreamReader(
                new FileInputStream(file), StandardCharsets.UTF_8)) {
            Type type = new TypeToken<List<DiagnosticEntry>>() { }.getType();
            List<DiagnosticEntry> loaded = GSON.fromJson(reader, type);
            if (loaded != null) {
                synchronized (LOCK) {
                    ENTRIES.clear();
                    ENTRIES.addAll(loaded);
                }
            }
        } catch (Throwable error) {
            Log.e(TAG, "Unable to read diagnostics", error);
        }
    }

    private static void scheduleWrite() {
        if (!initialized) {
            return;
        }
        if (!WRITE_SCHEDULED.compareAndSet(false, true)) {
            return;
        }
        try {
            WRITER.execute(() -> {
                WRITE_SCHEDULED.set(false);
                writeSnapshot(false);
            });
        } catch (Throwable error) {
            WRITE_SCHEDULED.set(false);
        }
    }

    private static void writeSnapshot(boolean sync) {
        try {
            List<DiagnosticEntry> snapshot;
            synchronized (LOCK) {
                snapshot = new ArrayList<>(ENTRIES);
            }
            File dir = diagnosticsDir();
            if (!dir.exists() && !dir.mkdirs()) {
                return;
            }
            File target = entriesFile();
            File temp = new File(dir, "entries.json.tmp");
            try (FileOutputStream stream = new FileOutputStream(temp);
                 OutputStreamWriter writer = new OutputStreamWriter(
                         stream, StandardCharsets.UTF_8)) {
                writer.write(GSON.toJson(snapshot));
                writer.flush();
                if (sync) {
                    stream.getFD().sync();
                }
            }
            if (!temp.renameTo(target)) {
                try (FileOutputStream out = new FileOutputStream(target);
                     FileInputStream in = new FileInputStream(temp)) {
                    byte[] buffer = new byte[8192];
                    int read;
                    while ((read = in.read(buffer)) != -1) {
                        out.write(buffer, 0, read);
                    }
                }
                //noinspection ResultOfMethodCallIgnored
                temp.delete();
            }
        } catch (Throwable error) {
            if (sync) {
                Log.e(TAG, "Unable to persist crash", error);
            }
        }
    }

    private static void trimLocked() {
        if (retentionDays > 0) {
            long cutoff = System.currentTimeMillis() - retentionDays * 86_400_000L;
            ENTRIES.removeIf(entry -> entry.timestamp < cutoff);
        }
        while (ENTRIES.size() > maxEntries) {
            ENTRIES.remove(ENTRIES.size() - 1);
        }
    }

    private static DiagnosticEntry findLocked(String fingerprint) {
        for (DiagnosticEntry entry : ENTRIES) {
            if (fingerprint.equals(entry.fingerprint)) {
                return entry;
            }
        }
        return null;
    }

    private static String fingerprint(int level, String section, String type, String message,
                                      String stack) {
        String top = "";
        if (stack != null && !stack.isEmpty()) {
            int line = stack.indexOf('\n');
            top = line > 0 ? stack.substring(0, line) : stack;
        }
        return level + "|" + section + "|" + type + "|" + message + "|" + top;
    }

    private static List<String> breadcrumbSnapshot() {
        synchronized (BREADCRUMBS) {
            return new ArrayList<>(BREADCRUMBS);
        }
    }

    private static String deviceInfo() {
        long now = System.currentTimeMillis();
        String value = cachedDevice;
        if (value == null || now - metadataCachedAt > 30_000L) {
            value = buildDeviceInfo();
            cachedDevice = value;
            metadataCachedAt = now;
        }
        return value;
    }

    private static String buildDeviceInfo() {
        try {
            StringBuilder out = new StringBuilder();
            out.append(Build.MANUFACTURER).append(' ').append(Build.MODEL)
                    .append(" | Android ").append(Build.VERSION.RELEASE)
                    .append(" (SDK ").append(Build.VERSION.SDK_INT).append(')')
                    .append(" | ").append(Build.SUPPORTED_ABIS.length > 0
                            ? Build.SUPPORTED_ABIS[0] : "?");
            ActivityManager manager = (ActivityManager)
                    context.getSystemService(Context.ACTIVITY_SERVICE);
            if (manager != null) {
                ActivityManager.MemoryInfo memory = new ActivityManager.MemoryInfo();
                manager.getMemoryInfo(memory);
                out.append(" | RAM free ").append(mb(memory.availMem))
                        .append(" / ").append(mb(memory.totalMem));
            }
            StatFs stat = new StatFs(context.getFilesDir().getAbsolutePath());
            out.append(" | storage free ").append(mb(stat.getAvailableBytes()));
            IntentFilter batteryFilter = new IntentFilter(Intent.ACTION_BATTERY_CHANGED);
            Intent battery = Build.VERSION.SDK_INT >= 33
                    ? context.registerReceiver(null, batteryFilter, Context.RECEIVER_NOT_EXPORTED)
                    : context.registerReceiver(null, batteryFilter);
            if (battery != null) {
                int level = battery.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
                int scale = battery.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
                if (level >= 0 && scale > 0) {
                    out.append(" | battery ").append(level * 100 / scale).append('%');
                }
            }
            out.append(" | ").append(networkInfo());
            return out.toString();
        } catch (Throwable error) {
            return Build.MANUFACTURER + " " + Build.MODEL + " | Android "
                    + Build.VERSION.RELEASE + " (SDK " + Build.VERSION.SDK_INT + ")";
        }
    }

    private static String networkInfo() {
        long now = System.currentTimeMillis();
        String value = cachedNetwork;
        if (value == null || now - networkCachedAt > 30_000L) {
            value = buildNetworkInfo();
            cachedNetwork = value;
            networkCachedAt = now;
        }
        return value;
    }

    private static String buildNetworkInfo() {
        try {
            ConnectivityManager manager = (ConnectivityManager)
                    context.getSystemService(Context.CONNECTIVITY_SERVICE);
            if (manager == null) {
                return "unknown";
            }
            Network network = manager.getActiveNetwork();
            if (network == null) {
                return "offline";
            }
            NetworkCapabilities capabilities = manager.getNetworkCapabilities(network);
            if (capabilities == null) {
                return "unknown";
            }
            String type;
            if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)) {
                type = "Wi-Fi";
            } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)) {
                type = "cellular";
            } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)) {
                type = "ethernet";
            } else if (capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) {
                type = "VPN";
            } else {
                type = "other";
            }
            return type + (capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_VALIDATED) ? " (online)" : " (limited)")
                    + (capabilities.hasCapability(
                    NetworkCapabilities.NET_CAPABILITY_NOT_METERED) ? "" : " metered");
        } catch (Throwable ignored) {
            return "unknown";
        }
    }

    private static String stackOf(Thread thread) {
        if (thread == null) {
            return "";
        }
        StringBuilder out = new StringBuilder();
        for (StackTraceElement element : thread.getStackTrace()) {
            out.append("\tat ").append(element).append('\n');
        }
        return out.toString();
    }

    private static String mb(long bytes) {
        return String.format(Locale.US, "%.0f MB", bytes / (1024.0 * 1024.0));
    }

    private static String timeOnly(long timestamp) {
        return new SimpleDateFormat("HH:mm:ss", Locale.US).format(new Date(timestamp));
    }

    private static int clamp(int value, int min, int max) {
        return Math.max(min, Math.min(max, value));
    }

    private static String normalizeDetail(String value) {
        return "basic".equalsIgnoreCase(value) ? "basic" : "full";
    }

    private static boolean fullDetail() {
        return !"basic".equals(detail);
    }

    private static SharedPreferences prefs() {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    private static File diagnosticsDir() {
        return new File(context.getFilesDir(), "diagnostics");
    }

    private static File entriesFile() {
        return new File(diagnosticsDir(), "entries.json");
    }

    private static void clearPendingCrash() {
        pendingCrashId = null;
        try {
            prefs().edit().remove(KEY_PENDING_CRASH).apply();
        } catch (Throwable ignored) {
        }
    }
}
