package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.concurrent.TimeUnit;

/**
 * Local SharedPreferences store for per-category notification toggles
 * and duplicate-notification cooldown timestamps.
 */
public final class NotificationPreferences {

    private static final String PREFS_NAME = "campustrack_notification_prefs";
    private static final String KEY_ENTRY_EXIT_ALERTS = "entry_exit_alerts";
    private static final String KEY_REVIEW_ALERTS = "review_alerts";
    private static final String KEY_LOW_ATTENDANCE_ALERTS = "low_attendance_alerts";
    private static final String KEY_ATTENDANCE_REMINDERS = "attendance_reminders";
    private static final String KEY_AUTO_ATTENDANCE_ALERTS = "auto_attendance_alerts";
    private static final String KEY_LOW_ATT_PREFIX = "last_low_att_notif_";
    private static final long LOW_ATTENDANCE_COOLDOWN_MILLIS = TimeUnit.HOURS.toMillis(24);

    private NotificationPreferences() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean areEntryExitAlertsEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_ENTRY_EXIT_ALERTS, true);
    }

    public static void setEntryExitAlertsEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_ENTRY_EXIT_ALERTS, enabled).apply();
    }

    public static boolean areReviewAlertsEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_REVIEW_ALERTS, true);
    }

    public static void setReviewAlertsEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_REVIEW_ALERTS, enabled).apply();
    }

    public static boolean areLowAttendanceAlertsEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_LOW_ATTENDANCE_ALERTS, true);
    }

    public static void setLowAttendanceAlertsEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_LOW_ATTENDANCE_ALERTS, enabled).apply();
    }

    public static boolean areAttendanceRemindersEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_ATTENDANCE_REMINDERS, false);
    }

    public static void setAttendanceRemindersEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_ATTENDANCE_REMINDERS, enabled).apply();
    }

    public static boolean areAutoAttendanceAlertsEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_AUTO_ATTENDANCE_ALERTS, true);
    }

    public static void setAutoAttendanceAlertsEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_AUTO_ATTENDANCE_ALERTS, enabled).apply();
    }

    /**
     * Prevents duplicate low-attendance notifications for the same subject within 24 hours.
     */
    public static boolean canSendLowAttendanceAlert(Context context, long subjectId, long nowMillis) {
        long last = getPrefs(context).getLong(KEY_LOW_ATT_PREFIX + subjectId, 0L);
        return (nowMillis - last) >= LOW_ATTENDANCE_COOLDOWN_MILLIS;
    }

    public static void markLowAttendanceAlertSent(Context context, long subjectId, long nowMillis) {
        getPrefs(context).edit().putLong(KEY_LOW_ATT_PREFIX + subjectId, nowMillis).apply();
    }
}
