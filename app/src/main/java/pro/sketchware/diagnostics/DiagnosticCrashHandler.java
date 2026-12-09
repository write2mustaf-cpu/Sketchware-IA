package pro.sketchware.diagnostics;

import android.os.Process;

/** Logs uncaught failures, then delegates to the previous handler (Crashlytics/default). */
public final class DiagnosticCrashHandler implements Thread.UncaughtExceptionHandler {
    private final Thread.UncaughtExceptionHandler delegate;

    public DiagnosticCrashHandler(Thread.UncaughtExceptionHandler delegate) {
        this.delegate = delegate;
    }

    @Override
    public void uncaughtException(Thread thread, Throwable throwable) {
        try {
            DiagnosticLogger.logCrash(thread, throwable);
        } catch (Throwable ignored) {
            // Logging must never mask the original crash.
        }
        if (delegate != null && delegate != this) {
            delegate.uncaughtException(thread, throwable);
            return;
        }
        Process.killProcess(Process.myPid());
        System.exit(10);
    }
}
