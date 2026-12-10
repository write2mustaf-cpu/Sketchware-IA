package pro.sketchware.activities.web;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.core.content.FileProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.progressindicator.LinearProgressIndicator;

import java.io.File;
import java.util.function.Consumer;

import pro.sketchware.R;
import pro.sketchware.utility.SketchwareUtil;

/** Modal build progress used by the two web app screens. */
public class WebBuildProgressDialog implements WebAppBuildRunner.Listener {

    private final Activity activity;
    private final WebAppBuildRunner runner;
    private final Consumer<String> onSuccess;
    private final MaterialAlertDialogBuilder builder;
    private androidx.appcompat.app.AlertDialog dialog;
    private LinearProgressIndicator progress;
    private TextView message;
    private TextView percent;
    private boolean finished;
    private java.util.function.Consumer<Boolean> onFinished;

    /** Receives the final build state before the success or failure dialog is shown. */
    public void setOnFinished(java.util.function.Consumer<Boolean> onFinished) {
        this.onFinished = onFinished;
    }

    public WebBuildProgressDialog(Activity activity, String scId, Consumer<String> onSuccess) {
        this.activity = activity;
        this.onSuccess = onSuccess;
        this.runner = new WebAppBuildRunner(activity, scId, this);
        this.builder = new pro.sketchware.ui.LuxeDialogBuilder(activity)
                .setTitle(R.string.web_building_title)
                .setCancelable(false)
                .setNegativeButton(R.string.web_cancel, null);
    }

    public void start() {
        View view = LayoutInflater.from(activity).inflate(R.layout.dialog_web_build, null, false);
        progress = view.findViewById(R.id.build_progress);
        message = view.findViewById(R.id.build_message);
        percent = view.findViewById(R.id.build_percent);
        progress.setIndeterminate(true);
        builder.setView(view);
        dialog = builder.create();
        dialog.setOnShowListener(d -> dialog.getButton(
                        android.content.DialogInterface.BUTTON_NEGATIVE)
                .setOnClickListener(v -> {
                    runner.cancel();
                    dialog.getButton(android.content.DialogInterface.BUTTON_NEGATIVE)
                            .setEnabled(false);
                    if (message != null) {
                        message.setText(R.string.web_canceling);
                    }
                }));
        dialog.show();
        runner.start();
    }

    public boolean isRunning() {
        return runner.isRunning();
    }

    public void dismiss() {
        if (dialog != null && dialog.isShowing()) {
            dialog.dismiss();
        }
    }

    @Override
    public void onBuildProgress(String text, int value) {
        activity.runOnUiThread(() -> {
            if (message != null) {
                message.setText(text);
            }
            if (progress != null) {
                if (progress.isIndeterminate()) {
                    progress.setIndeterminate(false);
                }
                progress.setProgressCompat(value, true);
            }
            if (percent != null) {
                percent.setText(value + "%");
            }
        });
    }

    @Override
    public void onBuildFinished(boolean success, String result, String apkPath) {
        activity.runOnUiThread(() -> {
            if (finished) {
                return;
            }
            finished = true;
            dismiss();
            if (onFinished != null) {
                onFinished.accept(success);
            }
            if (activity.isFinishing() || activity.isDestroyed()) {
                return;
            }
            if (success) {
                showSuccess(apkPath);
            } else {
                showFailure(result);
            }
        });
    }

    private void showSuccess(String apkPath) {
        File apk = new File(apkPath);
        String size = apk.isFile()
                ? String.format(java.util.Locale.US, "%.1f MB", apk.length() / (1024f * 1024f))
                : "";
        new pro.sketchware.ui.LuxeDialogBuilder(activity)
                .setTitle(R.string.web_build_success_title)
                .setMessage(activity.getString(R.string.web_build_success_message, apkPath)
                        + (size.isEmpty() ? "" : "\n\n" + size))
                .setPositiveButton(R.string.web_install, (d, which) -> installApk(activity, apkPath))
                .setNeutralButton(R.string.web_share, (d, which) -> shareApk(activity, apkPath))
                .setNegativeButton(R.string.web_done, null)
                .setOnDismissListener(d -> {
                    if (onSuccess != null) {
                        onSuccess.accept(apkPath);
                    }
                })
                .show();
    }

    public static void shareApk(Activity activity, String apkPath) {
        File apk = new File(apkPath);
        if (!apk.isFile()) {
            SketchwareUtil.toastError(activity.getString(R.string.ui_built_apk_not_found));
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".provider", apk);
            Intent intent = new Intent(Intent.ACTION_SEND)
                    .setType("application/vnd.android.package-archive")
                    .putExtra(Intent.EXTRA_STREAM, uri)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
            activity.startActivity(Intent.createChooser(intent,
                    activity.getString(R.string.web_share)));
        } catch (Exception e) {
            SketchwareUtil.toastError(activity.getString(R.string.common_error_an_error_occurred));
        }
    }

    private void showFailure(String result) {
        new pro.sketchware.ui.LuxeDialogBuilder(activity)
                .setTitle(R.string.web_build_failed_title)
                .setMessage(shorten(result))
                .setPositiveButton(R.string.web_copy_log, (d, which) -> copyLog())
                .setNegativeButton(R.string.web_done, null)
                .show();
    }

    private void copyLog() {
        File log = runner.getLogFile();
        if (log == null || !log.isFile()) {
            SketchwareUtil.toastError(activity.getString(R.string.web_log_missing));
            return;
        }
        android.content.ClipboardManager clipboard = (android.content.ClipboardManager)
                activity.getSystemService(android.content.Context.CLIPBOARD_SERVICE);
        if (clipboard != null) {
            String text = pro.sketchware.utility.FileUtil.readFile(log.getAbsolutePath());
            clipboard.setPrimaryClip(android.content.ClipData.newPlainText("build log",
                    shorten(text)));
            SketchwareUtil.toast(activity.getString(R.string.web_log_copied));
        }
    }

    public static void installApk(Activity activity, String apkPath) {
        File apk = new File(apkPath);
        if (!apk.isFile()) {
            SketchwareUtil.toastError(activity.getString(R.string.ui_built_apk_not_found));
            return;
        }
        try {
            Uri uri = FileProvider.getUriForFile(activity,
                    activity.getPackageName() + ".provider", apk);
            Intent intent = new Intent(Intent.ACTION_VIEW)
                    .setDataAndType(uri, "application/vnd.android.package-archive")
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            activity.startActivity(intent);
        } catch (Exception e) {
            SketchwareUtil.toastError(activity.getString(R.string.common_error_an_error_occurred));
        }
    }

    private static String shorten(String text) {
        if (text == null) {
            return "";
        }
        return text.length() > 4000 ? text.substring(0, 4000) : text;
    }
}
