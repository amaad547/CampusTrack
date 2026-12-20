package com.campustrack.app.domain.model;

/**
 * Origin of a recorded event (campus transition or academic attendance).
 */
public enum EventSource {
    GEOFENCE,
    AUTO_GEOFENCE,
    MANUAL,
    USER_ENTERED,
    UNKNOWN
}
