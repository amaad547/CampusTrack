package com.campustrack.app.location;

/**
 * Pure-Java validation helper for campus coordinates and geofence radius.
 */
public final class LocationValidator {

    public static final double MIN_LATITUDE = -90.0;
    public static final double MAX_LATITUDE = 90.0;
    public static final double MIN_LONGITUDE = -180.0;
    public static final double MAX_LONGITUDE = 180.0;

    public static final float DEFAULT_RADIUS_METERS = 150f;
    public static final float MIN_RADIUS_METERS = 50f;
    public static final float MAX_RADIUS_METERS = 2000f;

    private LocationValidator() {
    }

    public static boolean isValidLatitude(double latitude) {
        return !Double.isNaN(latitude)
                && !Double.isInfinite(latitude)
                && latitude >= MIN_LATITUDE
                && latitude <= MAX_LATITUDE;
    }

    public static boolean isValidLongitude(double longitude) {
        return !Double.isNaN(longitude)
                && !Double.isInfinite(longitude)
                && longitude >= MIN_LONGITUDE
                && longitude <= MAX_LONGITUDE;
    }

    public static boolean isValidRadius(float radiusMeters) {
        return !Float.isNaN(radiusMeters)
                && !Float.isInfinite(radiusMeters)
                && radiusMeters >= MIN_RADIUS_METERS
                && radiusMeters <= MAX_RADIUS_METERS;
    }

    public static boolean isValidName(String name) {
        return name != null && !name.trim().isEmpty();
    }

    public static float clampRadius(float radiusMeters) {
        if (Float.isNaN(radiusMeters) || Float.isInfinite(radiusMeters)) {
            return DEFAULT_RADIUS_METERS;
        }
        return Math.max(MIN_RADIUS_METERS, Math.min(MAX_RADIUS_METERS, radiusMeters));
    }
}
