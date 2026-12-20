package com.campustrack.app.data.preferences;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.appcompat.app.AppCompatDelegate;

/**
 * Persists and applies the user's selected theme mode (System, Light, or Dark).
 */
public final class ThemePreferences {

    private static final String PREFS_NAME = "campustrack_preferences";
    private static final String KEY_THEME_MODE = "theme_mode";

    public static final int MODE_SYSTEM = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM;
    public static final int MODE_LIGHT = AppCompatDelegate.MODE_NIGHT_NO;
    public static final int MODE_DARK = AppCompatDelegate.MODE_NIGHT_YES;

    private ThemePreferences() {
    }

    public static int getThemeMode(Context context) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        return prefs.getInt(KEY_THEME_MODE, MODE_SYSTEM);
    }

    public static void setThemeMode(Context context, int nightMode) {
        SharedPreferences prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        prefs.edit().putInt(KEY_THEME_MODE, nightMode).apply();
        AppCompatDelegate.setDefaultNightMode(nightMode);
    }

    public static void applySavedTheme(Context context) {
        AppCompatDelegate.setDefaultNightMode(getThemeMode(context));
    }
}
