package com.campustrack.app.location;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;

/**
 * Re-registers the configured campus geofence after device reboot or app update,
 * provided tracking is enabled and required permissions are still granted.
 */
public class BootReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        String action = intent.getAction();
        if (!Intent.ACTION_BOOT_COMPLETED.equals(action)
                && !Intent.ACTION_MY_PACKAGE_REPLACED.equals(action)) {
            return;
        }

        final Context appContext = context.getApplicationContext();
        if (!GeofencePreferences.isTrackingEnabled(appContext)) {
            return;
        }
        if (!LocationPermissionHelper.hasAllGeofencePermissions(appContext)) {
            GeofencePreferences.setLastError(
                    appContext,
                    "Tracking paused after restart because location permission is missing."
            );
            return;
        }

        final PendingResult pendingResult = goAsync();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                CampusLocationEntity active = AppDatabase.getInstance(appContext)
                        .campusLocationDao()
                        .getActiveLocationSync();
                if (active != null) {
                    new GeofenceManager(appContext).registerCampusGeofence(
                            active,
                            new GeofenceManager.RegistrationCallback() {
                                @Override
                                public void onSuccess() {
                                    pendingResult.finish();
                                }

                                @Override
                                public void onError(String message) {
                                    pendingResult.finish();
                                }
                            }
                    );
                } else {
                    pendingResult.finish();
                }
            } catch (Exception e) {
                GeofencePreferences.setLastError(appContext, e.getMessage());
                pendingResult.finish();
            }
        });
    }
}
