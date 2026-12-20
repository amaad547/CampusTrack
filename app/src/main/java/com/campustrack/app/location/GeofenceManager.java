package com.campustrack.app.location;

import android.annotation.SuppressLint;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.location.Location;
import android.os.Build;

import androidx.annotation.NonNull;

import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.google.android.gms.common.api.ApiException;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofenceStatusCodes;
import com.google.android.gms.location.GeofencingClient;
import com.google.android.gms.location.GeofencingRequest;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.util.Collections;

/**
 * Manages campus geofence registration, removal, and one-shot current location
 * retrieval for setup. Does NOT perform continuous GPS polling.
 */
public class GeofenceManager {

    public static final String GEOFENCE_REQUEST_ID = "campustrack_primary_campus";
    public static final String ACTION_GEOFENCE_EVENT = "com.campustrack.app.action.GEOFENCE_EVENT";
    private static final int PENDING_INTENT_REQUEST_CODE = 4001;
    private static final int NOTIFICATION_RESPONSIVENESS_MS = 60_000;

    public interface RegistrationCallback {
        void onSuccess();
        void onError(String message);
    }

    public interface LocationCallback {
        void onLocation(double latitude, double longitude, float accuracyMeters);
        void onError(String message);
    }

    private final Context appContext;
    private final GeofencingClient geofencingClient;
    private final FusedLocationProviderClient fusedLocationClient;

    public GeofenceManager(@NonNull Context context) {
        this.appContext = context.getApplicationContext();
        this.geofencingClient = LocationServices.getGeofencingClient(appContext);
        this.fusedLocationClient = LocationServices.getFusedLocationProviderClient(appContext);
    }

    @SuppressLint("MissingPermission")
    public void registerCampusGeofence(
            @NonNull CampusLocationEntity location,
            @NonNull RegistrationCallback callback
    ) {
        if (!LocationPermissionHelper.hasFineLocationPermission(appContext)) {
            String msg = "Precise location permission is required to register a campus geofence.";
            GeofencePreferences.setLastError(appContext, msg);
            callback.onError(msg);
            return;
        }
        if (!LocationPermissionHelper.isLocationServicesEnabled(appContext)) {
            String msg = "Device location services are turned off.";
            GeofencePreferences.setLastError(appContext, msg);
            callback.onError(msg);
            return;
        }
        if (!LocationValidator.isValidLatitude(location.latitude)
                || !LocationValidator.isValidLongitude(location.longitude)
                || !LocationValidator.isValidRadius(location.radiusMeters)) {
            String msg = "Campus coordinates or radius are invalid.";
            GeofencePreferences.setLastError(appContext, msg);
            callback.onError(msg);
            return;
        }

        Geofence geofence = new Geofence.Builder()
                .setRequestId(GEOFENCE_REQUEST_ID)
                .setCircularRegion(location.latitude, location.longitude, location.radiusMeters)
                .setExpirationDuration(Geofence.NEVER_EXPIRE)
                .setTransitionTypes(Geofence.GEOFENCE_TRANSITION_ENTER | Geofence.GEOFENCE_TRANSITION_EXIT)
                .setNotificationResponsiveness(NOTIFICATION_RESPONSIVENESS_MS)
                .build();

        GeofencingRequest request = new GeofencingRequest.Builder()
                .setInitialTrigger(GeofencingRequest.INITIAL_TRIGGER_ENTER)
                .addGeofence(geofence)
                .build();

        PendingIntent pendingIntent = createGeofencePendingIntent();

        geofencingClient.removeGeofences(Collections.singletonList(GEOFENCE_REQUEST_ID))
                .addOnCompleteListener(removeTask ->
                        geofencingClient.addGeofences(request, pendingIntent)
                                .addOnSuccessListener(unused -> {
                                    GeofencePreferences.setLastError(appContext, null);
                                    GeofencePreferences.setTrackingEnabled(appContext, true);
                                    AutoAttendanceEvaluator.schedulePeriodicCheck(appContext);
                                    callback.onSuccess();
                                })
                                .addOnFailureListener(e -> {
                                    String error = mapGeofenceError(e);
                                    GeofencePreferences.setLastError(appContext, error);
                                    callback.onError(error);
                                })
                );
    }

    public void removeCampusGeofence(@NonNull RegistrationCallback callback) {
        geofencingClient.removeGeofences(createGeofencePendingIntent())
                .addOnSuccessListener(unused -> {
                    GeofencePreferences.setTrackingEnabled(appContext, false);
                    GeofencePreferences.setLastError(appContext, null);
                    AutoAttendanceEvaluator.cancelPeriodicCheck(appContext);
                    GeofencePreferences.setCampusStatus(
                            appContext,
                            GeofencePreferences.STATUS_UNKNOWN,
                            System.currentTimeMillis()
                    );
                    callback.onSuccess();
                })
                .addOnFailureListener(e -> {
                    String error = mapGeofenceError(e);
                    GeofencePreferences.setLastError(appContext, error);
                    callback.onError(error);
                });
    }

    /**
     * Explicit, one-shot location lookup used only when the user taps "Use Current Location".
     */
    @SuppressLint("MissingPermission")
    public void fetchCurrentLocation(@NonNull LocationCallback callback) {
        if (!LocationPermissionHelper.hasFineLocationPermission(appContext)) {
            callback.onError("Precise location permission is required to read current location.");
            return;
        }
        if (!LocationPermissionHelper.isLocationServicesEnabled(appContext)) {
            callback.onError("Turn on device location services to detect your campus.");
            return;
        }

        CancellationTokenSource tokenSource = new CancellationTokenSource();
        fusedLocationClient.getCurrentLocation(Priority.PRIORITY_HIGH_ACCURACY, tokenSource.getToken())
                .addOnSuccessListener((Location location) -> {
                    if (location == null) {
                        callback.onError("Could not obtain a location fix. Try again outdoors or enter coordinates manually.");
                    } else {
                        callback.onLocation(location.getLatitude(), location.getLongitude(), location.getAccuracy());
                    }
                })
                .addOnFailureListener(e -> callback.onError(
                        e.getMessage() != null ? e.getMessage() : "Location lookup failed."
                ));
    }

    private PendingIntent createGeofencePendingIntent() {
        Intent intent = new Intent(appContext, GeofenceReceiver.class);
        intent.setAction(ACTION_GEOFENCE_EVENT);
        int flags = PendingIntent.FLAG_UPDATE_CURRENT;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            // Android 12+ requires FLAG_MUTABLE so Play Services can attach geofence extras.
            flags |= PendingIntent.FLAG_MUTABLE;
        }
        return PendingIntent.getBroadcast(appContext, PENDING_INTENT_REQUEST_CODE, intent, flags);
    }

    private String mapGeofenceError(Exception e) {
        if (e instanceof ApiException) {
            int code = ((ApiException) e).getStatusCode();
            switch (code) {
                case GeofenceStatusCodes.GEOFENCE_NOT_AVAILABLE:
                    return "Geofencing is currently unavailable on this device.";
                case GeofenceStatusCodes.GEOFENCE_TOO_MANY_GEOFENCES:
                    return "Too many geofences registered by this app.";
                case GeofenceStatusCodes.GEOFENCE_TOO_MANY_PENDING_INTENTS:
                    return "Too many PendingIntents provided for geofencing.";
                case GeofenceStatusCodes.GEOFENCE_INSUFFICIENT_LOCATION_PERMISSION:
                    return "Background location permission is required for reliable geofencing.";
                default:
                    return "Geofence error (" + code + ").";
            }
        }
        return e.getMessage() != null ? e.getMessage() : "Unknown geofence error.";
    }
}
