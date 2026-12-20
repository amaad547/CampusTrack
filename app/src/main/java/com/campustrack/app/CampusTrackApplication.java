package com.campustrack.app;

import android.app.Application;

import com.campustrack.app.data.preferences.ThemePreferences;

/**
 * Application entry point for CampusTrack.
 * Applies persisted theme preferences before activities are created.
 */
public class CampusTrackApplication extends Application {

    @Override
    public void onCreate() {
        super.onCreate();
        ThemePreferences.applySavedTheme(this);
    }
}
