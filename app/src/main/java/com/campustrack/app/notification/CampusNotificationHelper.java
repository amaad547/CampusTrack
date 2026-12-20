package com.campustrack.app.notification;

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

import com.campustrack.app.MainActivity;
import com.campustrack.app.R;
import com.campustrack.app.data.preferences.NotificationPreferences;

/**
 * Privacy-conscious local notifications for campus session events.
 * Does not expose exact coordinates on the lock screen.
 */
public final class CampusNotificationHelper {

    public static final String CHANNEL_ID = "campus_session_channel";
    private static final int NOTIFICATION_ID_ENTRY_EXIT = 2001;
    private static final int NOTIFICATION_ID_REVIEW = 2002;

    private CampusNotificationHelper() {
    }

    public static void ensureChannel(Context context) {
        NotificationManager manager = context.getSystemService(NotificationManager.class);
        if (manager == null) {
            return;
        }
        NotificationChannel channel = new NotificationChannel(
                CHANNEL_ID,
                context.getString(R.string.notif_channel_name),
                NotificationManager.IMPORTANCE_DEFAULT
        );
        channel.setDescription(context.getString(R.string.notif_channel_desc));
        manager.createNotificationChannel(channel);
    }

    public static void notifyEntry(Context context) {
        if (!NotificationPreferences.areEntryExitAlertsEnabled(context)) {
            return;
        }
        post(
                context,
                NOTIFICATION_ID_ENTRY_EXIT,
                context.getString(R.string.notif_entry_title),
                context.getString(R.string.notif_entry_body)
        );
    }

    public static void notifyExit(Context context) {
        if (!NotificationPreferences.areEntryExitAlertsEnabled(context)) {
            return;
        }
        post(
                context,
                NOTIFICATION_ID_ENTRY_EXIT,
                context.getString(R.string.notif_exit_title),
                context.getString(R.string.notif_exit_body)
        );
    }

    public static void notifyNeedsReview(Context context) {
        if (!NotificationPreferences.areReviewAlertsEnabled(context)) {
            return;
        }
        post(
                context,
                NOTIFICATION_ID_REVIEW,
                context.getString(R.string.notif_review_title),
                context.getString(R.string.notif_review_body)
        );
    }

    public static void notifyLowAttendance(Context context, long subjectId, String subjectName, double percentage) {
        if (!NotificationPreferences.areLowAttendanceAlertsEnabled(context)) {
            return;
        }
        long now = System.currentTimeMillis();
        if (!NotificationPreferences.canSendLowAttendanceAlert(context, subjectId, now)) {
            return;
        }
        String body = context.getString(R.string.notif_low_att_body_format, subjectName, percentage);
        post(
                context,
                (int) (3000 + (subjectId % 1000)),
                context.getString(R.string.notif_low_att_title),
                body
        );
        NotificationPreferences.markLowAttendanceAlertSent(context, subjectId, now);
    }

    public static void notifyAutoAttendanceMarked(Context context, long subjectId, String subjectName, String timeLabel) {
        if (!NotificationPreferences.areAutoAttendanceAlertsEnabled(context)) {
            return;
        }
        String body = context.getString(R.string.notif_auto_att_body_format, subjectName, timeLabel);
        post(
                context,
                (int) (4000 + (subjectId % 1000)),
                context.getString(R.string.notif_auto_att_title),
                body
        );
    }

    private static void post(Context context, int id, String title, String body) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            return;
        }

        ensureChannel(context);

        Intent openIntent = new Intent(context, MainActivity.class);
        openIntent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TOP);
        PendingIntent pendingIntent = PendingIntent.getActivity(
                context,
                id,
                openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );

        NotificationCompat.Builder builder = new NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_campus)
                .setContentTitle(title)
                .setContentText(body)
                .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                .setPriority(NotificationCompat.PRIORITY_DEFAULT)
                .setAutoCancel(true)
                .setContentIntent(pendingIntent);

        NotificationManagerCompat.from(context).notify(id, builder.build());
    }
}
