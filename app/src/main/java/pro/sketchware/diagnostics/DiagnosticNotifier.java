package pro.sketchware.diagnostics;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;

import java.util.concurrent.atomic.AtomicLong;

import pro.sketchware.R;

/** Small, low-priority notification that opens the diagnostic log. */
public final class DiagnosticNotifier {
    private static final String CHANNEL_ID = "diagnostic_log";
    private static final int NOTIFICATION_ID = 3354;
    private static final AtomicLong LAST_NOTIFICATION = new AtomicLong(0L);
    private static final long NORMAL_INTERVAL_MS = 30_000L;
    private static final long CRASH_INTERVAL_MS = 2_000L;

    private DiagnosticNotifier() {
    }

    public static void ensureChannel(Context context) {
        if (context == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.O) {
            return;
        }
        NotificationManager manager =
                (NotificationManager) context.getSystemService(Context.NOTIFICATION_SERVICE);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.diagnostic_log_notification_channel),
                NotificationManager.IMPORTANCE_LOW);
        channel.setDescription(context.getString(R.string.diagnostic_log_notification_channel_description));
        channel.setShowBadge(false);
        channel.enableVibration(false);
        channel.setSound(null, null);
        manager.createNotificationChannel(channel);
    }

    public static void notifyIssue(Context context, DiagnosticEntry entry) {
        if (context == null || entry == null) {
            return;
        }
        try {
            if (!canNotify(context)) {
                return;
            }
            long now = System.currentTimeMillis();
            long interval = DiagnosticEntry.LEVEL_CRASH.equals(entry.getLevel())
                    ? CRASH_INTERVAL_MS : NORMAL_INTERVAL_MS;
            long previous = LAST_NOTIFICATION.get();
            if (now - previous < interval || !LAST_NOTIFICATION.compareAndSet(previous, now)) {
                return;
            }
            ensureChannel(context);
            Intent intent = new Intent(context, DiagnosticLogActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent pendingIntent = PendingIntent.getActivity(
                    context, NOTIFICATION_ID, intent,
                    PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
            String text = context.getString(R.string.diagnostic_notification_text);
            NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                    .setSmallIcon(R.drawable.ic_mtrl_bug_report)
                    .setContentTitle(context.getString(R.string.diagnostic_notification_title))
                    .setContentText(text)
                    .setStyle(new NotificationCompat.BigTextStyle().bigText(text))
                    .setContentIntent(pendingIntent)
                    .setAutoCancel(true)
                    .setOnlyAlertOnce(true)
                    .setPriority(NotificationCompat.PRIORITY_LOW)
                    .setCategory(NotificationCompat.CATEGORY_ERROR)
                    .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                    .setWhen(entry.getTimestamp())
                    .setShowWhen(true)
                    .setColor(ContextCompat.getColor(context, R.color.chat_error));
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, builder.build());
        } catch (RuntimeException ignored) {
            // Notifications are best-effort and must never break logging.
        }
    }

    private static boolean canNotify(Context context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return false;
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled();
    }
}
