package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

/**
 * Persists metadata about the most recent local backup operation.
 */
public final class BackupPreferences {

    private static final String PREFS_NAME = "campustrack_backup_prefs";
    private static final String KEY_LAST_TIME = "last_backup_time";
    private static final String KEY_LAST_NAME = "last_backup_name";
    private static final String KEY_LAST_SIZE = "last_backup_size";
    private static final String KEY_LAST_STATUS = "last_backup_status";

    private BackupPreferences() {
    }

    private static SharedPreferences getPrefs(Context context) {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
    }

    public static void recordBackup(Context context, long timestamp, String fileName, long sizeBytes, String status) {
        getPrefs(context).edit()
                .putLong(KEY_LAST_TIME, timestamp)
                .putString(KEY_LAST_NAME, fileName)
                .putLong(KEY_LAST_SIZE, sizeBytes)
                .putString(KEY_LAST_STATUS, status)
                .apply();
    }

    public static long getLastBackupTime(Context context) {
        return getPrefs(context).getLong(KEY_LAST_TIME, 0L);
    }

    public static String getLastBackupName(Context context) {
        return getPrefs(context).getString(KEY_LAST_NAME, null);
    }

    public static long getLastBackupSize(Context context) {
        return getPrefs(context).getLong(KEY_LAST_SIZE, -1L);
    }

    public static String getLastBackupStatus(Context context) {
        return getPrefs(context).getString(KEY_LAST_STATUS, null);
    }
}
