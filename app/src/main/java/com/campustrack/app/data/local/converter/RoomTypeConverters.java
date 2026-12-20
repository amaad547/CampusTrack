package com.campustrack.app.data.local.converter;

import androidx.room.TypeConverter;

import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;

/**
 * Room TypeConverters for domain enums persisted as stable string names.
 */
public final class RoomTypeConverters {

    private RoomTypeConverters() {
    }

    @TypeConverter
    public static String fromSessionStatus(SessionStatus status) {
        return status == null ? null : status.name();
    }

    @TypeConverter
    public static SessionStatus toSessionStatus(String value) {
        if (value == null) {
            return null;
        }
        try {
            return SessionStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return SessionStatus.NEEDS_REVIEW;
        }
    }

    @TypeConverter
    public static String fromReviewStatus(ReviewStatus status) {
        return status == null ? null : status.name();
    }

    @TypeConverter
    public static ReviewStatus toReviewStatus(String value) {
        if (value == null) {
            return null;
        }
        try {
            return ReviewStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return ReviewStatus.PENDING;
        }
    }

    @TypeConverter
    public static String fromAttendanceStatus(AttendanceStatus status) {
        return status == null ? null : status.name();
    }

    @TypeConverter
    public static AttendanceStatus toAttendanceStatus(String value) {
        if (value == null) {
            return null;
        }
        try {
            return AttendanceStatus.valueOf(value);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    @TypeConverter
    public static String fromEventSource(EventSource source) {
        return source == null ? null : source.name();
    }

    @TypeConverter
    public static EventSource toEventSource(String value) {
        if (value == null) {
            return null;
        }
        try {
            return EventSource.valueOf(value);
        } catch (IllegalArgumentException e) {
            return EventSource.UNKNOWN;
        }
    }
}
