package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists the user's configurable attendance target percentage (1..100, default 75).
 */
public final class AttendancePreferences {

    private static final String PREFS_NAME = "campustrack_attendance_prefs";
    private static final String KEY_TARGET_PERCENT = "target_attendance_percent";
    public static final int DEFAULT_TARGET_PERCENT = 75;
    public static final int MIN_TARGET_PERCENT = 1;
    public static final int MAX_TARGET_PERCENT = 100;

    private AttendancePreferences() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static int getTargetPercent(Context context) {
        int saved = getPrefs(context).getInt(KEY_TARGET_PERCENT, DEFAULT_TARGET_PERCENT);
        return clampTarget(saved);
    }

    public static void setTargetPercent(Context context, int targetPercent) {
        getPrefs(context).edit()
                .putInt(KEY_TARGET_PERCENT, clampTarget(targetPercent))
                .apply();
    }

    public static int clampTarget(int value) {
        return Math.max(MIN_TARGET_PERCENT, Math.min(MAX_TARGET_PERCENT, value));
    }
}
