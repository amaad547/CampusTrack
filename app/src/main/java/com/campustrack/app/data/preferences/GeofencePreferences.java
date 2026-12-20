package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Local SharedPreferences store for geofence tracking state and permission flags.
 */
public final class GeofencePreferences {

    private static final String PREFS_NAME = "campustrack_geofence_prefs";
    private static final String KEY_TRACKING_ENABLED = "tracking_enabled";
    private static final String KEY_CAMPUS_STATUS = "campus_status";
    private static final String KEY_LAST_ERROR = "last_registration_error";
    private static final String KEY_LAST_EVENT_TIME = "last_event_timestamp";
    private static final String KEY_BG_PROMPTED = "background_permission_prompted";
    private static final String KEY_FG_PROMPTED = "foreground_permission_prompted";

    public static final String STATUS_UNKNOWN = "UNKNOWN";
    public static final String STATUS_INSIDE = "INSIDE";
    public static final String STATUS_OUTSIDE = "OUTSIDE";

    private GeofencePreferences() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static boolean isTrackingEnabled(Context context) {
        return getPrefs(context).getBoolean(KEY_TRACKING_ENABLED, false);
    }

    public static void setTrackingEnabled(Context context, boolean enabled) {
        getPrefs(context).edit().putBoolean(KEY_TRACKING_ENABLED, enabled).apply();
    }

    public static String getCampusStatus(Context context) {
        return getPrefs(context).getString(KEY_CAMPUS_STATUS, STATUS_UNKNOWN);
    }

    public static void setCampusStatus(Context context, String status, long timestamp) {
        getPrefs(context).edit()
                .putString(KEY_CAMPUS_STATUS, status)
                .putLong(KEY_LAST_EVENT_TIME, timestamp)
                .apply();
    }

    public static String getLastError(Context context) {
        return getPrefs(context).getString(KEY_LAST_ERROR, null);
    }

    public static void setLastError(Context context, String error) {
        getPrefs(context).edit().putString(KEY_LAST_ERROR, error).apply();
    }

    public static long getLastEventTime(Context context) {
        return getPrefs(context).getLong(KEY_LAST_EVENT_TIME, 0L);
    }

    public static boolean wasForegroundPermissionPrompted(Context context) {
        return getPrefs(context).getBoolean(KEY_FG_PROMPTED, false);
    }

    public static void markForegroundPermissionPrompted(Context context) {
        getPrefs(context).edit().putBoolean(KEY_FG_PROMPTED, true).apply();
    }

    public static boolean wasBackgroundPermissionPrompted(Context context) {
        return getPrefs(context).getBoolean(KEY_BG_PROMPTED, false);
    }

    public static void markBackgroundPermissionPrompted(Context context) {
        getPrefs(context).edit().putBoolean(KEY_BG_PROMPTED, true).apply();
    }
}
