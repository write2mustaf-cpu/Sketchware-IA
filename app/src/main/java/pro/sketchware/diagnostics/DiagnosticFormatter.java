package pro.sketchware.diagnostics;

import android.content.Context;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import pro.sketchware.BuildConfig;
import pro.sketchware.R;

/** Produces readable, copy-ready diagnostic reports. */
public final class DiagnosticFormatter {
    private DiagnosticFormatter() {
    }

    public static String formatTime(long timestamp) {
        return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.getDefault())
                .format(new Date(timestamp));
    }

    public static String levelLabel(Context context, String level) {
        if (DiagnosticEntry.LEVEL_CRASH.equals(level)) {
            return context.getString(R.string.diagnostic_log_level_crash);
        }
        if (DiagnosticEntry.LEVEL_WARNING.equals(level)) {
            return context.getString(R.string.diagnostic_log_level_warning);
        }
        return context.getString(R.string.diagnostic_log_level_error);
    }

    public static String formatEntry(Context context, DiagnosticEntry entry) {
        StringBuilder report = new StringBuilder();
        report.append("=== ").append(context.getString(R.string.diagnostic_log_title)).append(" ===\n");
        appendLine(report, context.getString(R.string.diagnostic_log_version), entry.getDisplayVersion());
        appendLine(report, context.getString(R.string.diagnostic_log_time), formatTime(entry.getTimestamp()));
        appendLine(report, context.getString(R.string.diagnostic_log_type), levelLabel(context, entry.getLevel()));
        appendLine(report, context.getString(R.string.diagnostic_log_section), entry.getCategory());
        appendLine(report, context.getString(R.string.diagnostic_log_screen), entry.getScreen());
        appendLine(report, context.getString(R.string.diagnostic_log_device), entry.getDeviceModel());
        appendLine(report, context.getString(R.string.diagnostic_log_android), entry.getAndroidVersion());
        appendLine(report, context.getString(R.string.diagnostic_log_memory), entry.getMemory());
        appendLine(report, context.getString(R.string.diagnostic_log_network), entry.getNetwork());
        report.append('\n')
                .append("--- ").append(context.getString(R.string.diagnostic_log_message)).append(" ---\n")
                .append(entry.getMessage()).append('\n');
        report.append('\n')
                .append("--- ").append(context.getString(R.string.diagnostic_log_stack_trace)).append(" ---\n")
                .append(entry.getStackTrace().isEmpty()
                        ? context.getString(R.string.diagnostic_log_no_stack)
                        : entry.getStackTrace())
                .append('\n');
        report.append('\n')
                .append("--- ").append(context.getString(R.string.diagnostic_log_actions)).append(" ---\n");
        if (entry.getBreadcrumbs().isEmpty()) {
            report.append(context.getString(R.string.diagnostic_log_no_actions)).append('\n');
        } else {
            for (String breadcrumb : entry.getBreadcrumbs()) {
                report.append("- ").append(breadcrumb).append('\n');
            }
        }
        return report.toString();
    }

    public static String formatAll(Context context, List<DiagnosticEntry> entries) {
        StringBuilder report = new StringBuilder();
        report.append("=== ").append(context.getString(R.string.diagnostic_log_title)).append(" ===\n");
        appendLine(report, context.getString(R.string.diagnostic_log_version),
                BuildConfig.VERSION_NAME + " (" + BuildConfig.VERSION_CODE + ")");
        appendLine(report, context.getString(R.string.diagnostic_log_export_time),
                formatTime(System.currentTimeMillis()));
        appendLine(report, context.getString(R.string.diagnostic_log_export_count),
                String.valueOf(entries.size()));
        report.append('\n');
        for (int i = 0; i < entries.size(); i++) {
            if (i > 0) {
                report.append("\n----------------------------------------\n\n");
            }
            report.append(formatEntry(context, entries.get(i)));
        }
        return report.toString();
    }

    private static void appendLine(StringBuilder report, String label, String value) {
        report.append(label).append(": ").append(value).append('\n');
    }
}
