package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java evaluation engine for smart automatic subject attendance (Time + Location).
 *
 * <p>Attendance is eligible ONLY when:</p>
 * <ol>
 *   <li>Current time is strictly within the subject's scheduled class duration (start &lt;= now &lt;= end).</li>
 *   <li>Campus presence has been verified inside the configured geofence.</li>
 *   <li>The subject has {@code autoAttendanceEnabled == true}.</li>
 *   <li>No record already exists for that subject/date/periodSlot (manual corrections always win).</li>
 * </ol>
 */
public final class AutoAttendanceEngine {

    private static final double EARTH_RADIUS_METERS = 6_371_000.0;

    private AutoAttendanceEngine() {
    }

    public static final class Candidate {
        public final long subjectId;
        @NonNull
        public final String subjectName;
        public final long timetableEntryId;
        public final int periodSlot;
        @NonNull
        public final String startTime;
        @NonNull
        public final String endTime;
        public final boolean hasOverlapConflict;

        public Candidate(
                long subjectId,
                @NonNull String subjectName,
                long timetableEntryId,
                int periodSlot,
                @NonNull String startTime,
                @NonNull String endTime,
                boolean hasOverlapConflict
        ) {
            this.subjectId = subjectId;
            this.subjectName = subjectName;
            this.timetableEntryId = timetableEntryId;
            this.periodSlot = periodSlot;
            this.startTime = startTime;
            this.endTime = endTime;
            this.hasOverlapConflict = hasOverlapConflict;
        }
    }

    /**
     * Parses a 24-hour {@code HH:mm} string into minutes since midnight (0..1439).
     * Returns -1 if malformed.
     */
    public static int parseMinutesOfDay(@Nullable String time) {
        if (time == null) {
            return -1;
        }
        String trimmed = time.trim();
        String[] parts = trimmed.split(":");
        if (parts.length != 2) {
            return -1;
        }
        try {
            int hour = Integer.parseInt(parts[0]);
            int minute = Integer.parseInt(parts[1]);
            if (hour < 0 || hour > 23 || minute < 0 || minute > 59) {
                return -1;
            }
            return hour * 60 + minute;
        } catch (NumberFormatException e) {
            return -1;
        }
    }

    /**
     * Validates that both times are valid HH:mm strings and end time is strictly after start time.
     */
    public static boolean isValidTimeRange(@Nullable String startTime, @Nullable String endTime) {
        int start = parseMinutesOfDay(startTime);
        int end = parseMinutesOfDay(endTime);
        return start >= 0 && end >= 0 && end > start;
    }

    /**
     * Returns true if {@code currentMinutesOfDay} falls inside {@code [startTime, endTime]}.
     */
    public static boolean isWithinClassWindow(
            @Nullable String startTime,
            @Nullable String endTime,
            int currentMinutesOfDay
    ) {
        int start = parseMinutesOfDay(startTime);
        int end = parseMinutesOfDay(endTime);
        if (start < 0 || end <= start || currentMinutesOfDay < 0 || currentMinutesOfDay > 1439) {
            return false;
        }
        return currentMinutesOfDay >= start && currentMinutesOfDay <= end;
    }

    /**
     * Returns true if two timetable entries on the same day have overlapping time intervals.
     */
    public static boolean hasScheduleOverlap(
            @NonNull TimetableEntryEntity a,
            @NonNull TimetableEntryEntity b
    ) {
        if (a.dayOfWeek != b.dayOfWeek) {
            return false;
        }
        int aStart = parseMinutesOfDay(a.startTime);
        int aEnd = parseMinutesOfDay(a.endTime);
        int bStart = parseMinutesOfDay(b.startTime);
        int bEnd = parseMinutesOfDay(b.endTime);
        if (aStart < 0 || aEnd <= aStart || bStart < 0 || bEnd <= bStart) {
            return false;
        }
        return aStart < bEnd && bStart < aEnd;
    }

    /**
     * Computes great-circle distance in meters using the Haversine formula.
     */
    public static double distanceMeters(double lat1, double lng1, double lat2, double lng2) {
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2.0) * Math.sin(dLat / 2.0)
                + Math.cos(Math.toRadians(lat1))
                * Math.cos(Math.toRadians(lat2))
                * Math.sin(dLng / 2.0) * Math.sin(dLng / 2.0);
        double c = 2.0 * Math.atan2(Math.sqrt(a), Math.sqrt(1.0 - a));
        return EARTH_RADIUS_METERS * c;
    }

    public static boolean isInsideGeofence(
            double lat,
            double lng,
            double campusLat,
            double campusLng,
            float radiusMeters
    ) {
        if (radiusMeters <= 0f) {
            return false;
        }
        return distanceMeters(lat, lng, campusLat, campusLng) <= radiusMeters;
    }

    /**
     * Evaluates which scheduled periods are eligible to be automatically marked PRESENT
     * given verified campus presence right now.
     */
    @NonNull
    public static List<Candidate> evaluateEligiblePeriods(
            int dayOfWeek,
            int currentMinutesOfDay,
            boolean isLocationVerifiedInside,
            @Nullable List<SubjectEntity> subjects,
            @Nullable List<TimetableEntryEntity> dayEntries,
            @Nullable List<SubjectAttendanceEntity> existingDateRecords
    ) {
        List<Candidate> eligible = new ArrayList<>();
        if (!isLocationVerifiedInside
                || subjects == null || subjects.isEmpty()
                || dayEntries == null || dayEntries.isEmpty()) {
            return eligible;
        }

        Map<Long, SubjectEntity> subjectMap = new HashMap<>();
        for (SubjectEntity s : subjects) {
            subjectMap.put(s.id, s);
        }

        // Index existing records by "subjectId:periodSlot" to guarantee zero duplicates
        // and guarantee manual edits/entries are never overwritten.
        Map<String, SubjectAttendanceEntity> existingMap = new HashMap<>();
        if (existingDateRecords != null) {
            for (SubjectAttendanceEntity r : existingDateRecords) {
                existingMap.put(r.subjectId + ":" + r.periodSlot, r);
            }
        }

        // Group same-day entries by subject to assign deterministic period slots sorted by startTime
        Map<Long, List<TimetableEntryEntity>> bySubject = new HashMap<>();
        for (TimetableEntryEntity e : dayEntries) {
            if (e.dayOfWeek != dayOfWeek) {
                continue;
            }
            List<TimetableEntryEntity> list = bySubject.get(e.subjectId);
            if (list == null) {
                list = new ArrayList<>();
                bySubject.put(e.subjectId, list);
            }
            list.add(e);
        }

        for (List<TimetableEntryEntity> list : bySubject.values()) {
            Collections.sort(list, Comparator.comparingInt(e -> parseMinutesOfDay(e.startTime)));
        }

        // Collect all currently active entries matching time window
        List<TimetableEntryEntity> activeNow = new ArrayList<>();
        for (TimetableEntryEntity e : dayEntries) {
            if (e.dayOfWeek == dayOfWeek && isWithinClassWindow(e.startTime, e.endTime, currentMinutesOfDay)) {
                activeNow.add(e);
            }
        }

        boolean overlapConflict = activeNow.size() > 1;
        for (TimetableEntryEntity e : activeNow) {
            SubjectEntity subject = subjectMap.get(e.subjectId);
            if (subject == null || !subject.autoAttendanceEnabled || subject.isArchived) {
                continue;
            }

            List<TimetableEntryEntity> sameSubject = bySubject.get(e.subjectId);
            int periodSlot = 0;
            if (sameSubject != null && sameSubject.size() > 1) {
                int idx = sameSubject.indexOf(e);
                periodSlot = idx >= 0 ? (idx + 1) : 0;
            }

            if (existingMap.containsKey(e.subjectId + ":" + periodSlot)) {
                // Already marked (auto, manual, or manually corrected) -> NEVER overwrite!
                continue;
            }

            eligible.add(new Candidate(
                    subject.id,
                    subject.name,
                    e.id,
                    periodSlot,
                    e.startTime,
                    e.endTime,
                    overlapConflict
            ));
        }

        return eligible;
    }

    /**
     * Convenience factory for creating an automatic PRESENT record with exact detection timestamp.
     */
    @NonNull
    public static SubjectAttendanceEntity createAutoPresentRecord(
            @NonNull Candidate candidate,
            @NonNull String classDate,
            long detectedAtMillis
    ) {
        String note = candidate.hasOverlapConflict
                ? "Auto-marked (schedule overlap detected)"
                : "Auto-marked via campus geofence";
        SubjectAttendanceEntity record = new SubjectAttendanceEntity(
                candidate.subjectId,
                candidate.timetableEntryId > 0 ? candidate.timetableEntryId : null,
                classDate,
                candidate.periodSlot,
                AttendanceStatus.PRESENT,
                EventSource.AUTO_GEOFENCE,
                note,
                false,
                detectedAtMillis,
                detectedAtMillis
        );
        record.markedTimestamp = detectedAtMillis;
        record.originalSource = EventSource.AUTO_GEOFENCE;
        return record;
    }
}
