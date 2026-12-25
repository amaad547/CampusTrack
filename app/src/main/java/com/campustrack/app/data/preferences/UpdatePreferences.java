package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.NonNull;

/**
 * Local preferences storing automatic update check cooldown and dismissed version state.
 */
public final class UpdatePreferences {

    private static final String PREFS_NAME = "campustrack_update_prefs";
    private static final String KEY_LAST_CHECK_MILLIS = "last_auto_check_millis";
    private static final String KEY_DISMISSED_VERSION_CODE = "dismissed_version_code";

    private UpdatePreferences() {
    }

    private static SharedPreferences getPrefs(@NonNull Context context) {
        return context.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static long getLastCheckMillis(@NonNull Context context) {
        return getPrefs(context).getLong(KEY_LAST_CHECK_MILLIS, 0L);
    }

    public static void setLastCheckMillis(@NonNull Context context, long timestampMillis) {
        getPrefs(context).edit().putLong(KEY_LAST_CHECK_MILLIS, timestampMillis).apply();
    }

    public static long getDismissedVersionCode(@NonNull Context context) {
        return getPrefs(context).getLong(KEY_DISMISSED_VERSION_CODE, -1L);
    }

    public static void setDismissedVersionCode(@NonNull Context context, long versionCode) {
        getPrefs(context).edit().putLong(KEY_DISMISSED_VERSION_CODE, versionCode).apply();
    }
}
