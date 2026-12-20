package com.campustrack.app.domain.model;

/**
 * Academic attendance state for a subject class occurrence.
 * CANCELLED classes are excluded from the attendance denominator.
 */
public enum AttendanceStatus {
    PRESENT,
    ABSENT,
    CANCELLED
}
