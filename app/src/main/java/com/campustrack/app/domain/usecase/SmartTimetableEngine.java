package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.TimetableEntryEntity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java helper for ordering weekly timetable entries, inserting free periods,
 * detecting duplicates/overlaps, computing schedule status labels, and next-class countdowns.
 *
 * <p>Schedule statuses describe time ONLY — never attendance completion.</p>
 */
public final class SmartTimetableEngine {

    /** Minimum gap between two consecutive classes to show a free-period row. */
    public static final int MIN_FREE_PERIOD_MINUTES = 15;

    private SmartTimetableEngine() {
    }

    public enum SlotStatus {
        ONGOING,
        UPCOMING,
        ENDED,
        SCHEDULED
    }

    public static final class ScheduleSlot {
        public final boolean isFreePeriod;
        @Nullable
        public final TimetableEntryEntity entry;
        @NonNull
        public final String subjectName;
        @NonNull
        public final String startTime;
        @NonNull
        public final String endTime;
        public final int durationMinutes;
        @NonNull
        public final SlotStatus status;
        public final boolean hasOverlapConflict;

        private ScheduleSlot(
                boolean isFreePeriod,
                @Nullable TimetableEntryEntity entry,
                @NonNull String subjectName,
                @NonNull String startTime,
                @NonNull String endTime,
                int durationMinutes,
                @NonNull SlotStatus status,
                boolean hasOverlapConflict
        ) {
            this.isFreePeriod = isFreePeriod;
            this.entry = entry;
            this.subjectName = subjectName;
            this.startTime = startTime;
            this.endTime = endTime;
            this.durationMinutes = durationMinutes;
            this.status = status;
            this.hasOverlapConflict = hasOverlapConflict;
        }

        public static ScheduleSlot classSlot(
                @NonNull TimetableEntryEntity entry,
                @NonNull String subjectName,
                @NonNull SlotStatus status,
                boolean hasOverlapConflict
        ) {
            int start = AutoAttendanceEngine.parseMinutesOfDay(entry.startTime);
            int end = AutoAttendanceEngine.parseMinutesOfDay(entry.endTime);
            int dur = (start >= 0 && end > start) ? (end - start) : 0;
            return new ScheduleSlot(false, entry, subjectName, entry.startTime, entry.endTime, dur, status, hasOverlapConflict);
        }

        public static ScheduleSlot freePeriod(int startMinutes, int endMinutes) {
            int dur = Math.max(0, endMinutes - startMinutes);
            return new ScheduleSlot(
                    true,
                    null,
                    "Free Period",
                    formatMinutesOfDay(startMinutes),
                    formatMinutesOfDay(endMinutes),
                    dur,
                    SlotStatus.SCHEDULED,
                    false
            );
        }
    }

    public static final class NextClassInfo {
        @NonNull
        public final TimetableEntryEntity entry;
        @NonNull
        public final String subjectName;
        public final int minutesUntilStart;

        public NextClassInfo(
                @NonNull TimetableEntryEntity entry,
                @NonNull String subjectName,
                int minutesUntilStart
        ) {
            this.entry = entry;
            this.subjectName = subjectName;
            this.minutesUntilStart = minutesUntilStart;
        }
    }

    public static final class DaySummary {
        public final int totalCount;
        public final int ongoingCount;
        public final int upcomingCount;
        public final int endedCount;
        @Nullable
        public final ScheduleSlot ongoingSlot;
        @Nullable
        public final NextClassInfo nextClass;

        public DaySummary(
                int totalCount,
                int ongoingCount,
                int upcomingCount,
                int endedCount,
                @Nullable ScheduleSlot ongoingSlot,
                @Nullable NextClassInfo nextClass
        ) {
            this.totalCount = totalCount;
            this.ongoingCount = ongoingCount;
            this.upcomingCount = upcomingCount;
            this.endedCount = endedCount;
            this.ongoingSlot = ongoingSlot;
            this.nextClass = nextClass;
        }
    }

    @NonNull
    public static List<ScheduleSlot> buildDaySchedule(
            @Nullable List<TimetableEntryEntity> entries,
            @NonNull Map<Long, String> subjectNames,
            int currentMinutesOfDay,
            boolean isToday
    ) {
        List<ScheduleSlot> slots = new ArrayList<>();
        if (entries == null || entries.isEmpty()) {
            return slots;
        }

        List<TimetableEntryEntity> sorted = new ArrayList<>(entries);
        Collections.sort(sorted, Comparator.comparingInt(e -> AutoAttendanceEngine.parseMinutesOfDay(e.startTime)));

        int latestEndSoFar = -1;
        for (int i = 0; i < sorted.size(); i++) {
            TimetableEntryEntity current = sorted.get(i);
            int curStart = AutoAttendanceEngine.parseMinutesOfDay(current.startTime);
            int curEnd = AutoAttendanceEngine.parseMinutesOfDay(current.endTime);

            // Insert free period row when there is a meaningful gap after previous class(es)
            if (i > 0 && latestEndSoFar >= 0 && curStart - latestEndSoFar >= MIN_FREE_PERIOD_MINUTES) {
                slots.add(ScheduleSlot.freePeriod(latestEndSoFar, curStart));
            }

            boolean conflict = false;
            for (int j = 0; j < sorted.size(); j++) {
                if (i != j && AutoAttendanceEngine.hasScheduleOverlap(current, sorted.get(j))) {
                    conflict = true;
                    break;
                }
            }

            SlotStatus status;
            if (!isToday || curStart < 0 || curEnd <= curStart) {
                status = SlotStatus.SCHEDULED;
            } else if (currentMinutesOfDay >= curStart && currentMinutesOfDay <= curEnd) {
                status = SlotStatus.ONGOING;
            } else if (currentMinutesOfDay < curStart) {
                status = SlotStatus.UPCOMING;
            } else {
                status = SlotStatus.ENDED;
            }

            String name = subjectNames.get(current.subjectId);
            if (name == null || name.trim().isEmpty()) {
                name = "Subject";
            }
            slots.add(ScheduleSlot.classSlot(current, name, status, conflict));

            if (curEnd > latestEndSoFar) {
                latestEndSoFar = curEnd;
            }
        }

        return slots;
    }

    @NonNull
    public static DaySummary computeTodaySummary(
            @Nullable List<TimetableEntryEntity> todayEntries,
            @NonNull Map<Long, String> subjectNames,
            int currentMinutesOfDay
    ) {
        List<ScheduleSlot> slots = buildDaySchedule(todayEntries, subjectNames, currentMinutesOfDay, true);
        int total = 0;
        int ongoing = 0;
        int upcoming = 0;
        int ended = 0;
        ScheduleSlot ongoingSlot = null;
        NextClassInfo nextClass = null;

        for (ScheduleSlot slot : slots) {
            if (slot.isFreePeriod || slot.entry == null) {
                continue;
            }
            total++;
            if (slot.status == SlotStatus.ONGOING) {
                ongoing++;
                if (ongoingSlot == null) {
                    ongoingSlot = slot;
                }
            } else if (slot.status == SlotStatus.UPCOMING) {
                upcoming++;
                if (nextClass == null) {
                    int start = AutoAttendanceEngine.parseMinutesOfDay(slot.startTime);
                    int diff = Math.max(0, start - currentMinutesOfDay);
                    nextClass = new NextClassInfo(slot.entry, slot.subjectName, diff);
                }
            } else if (slot.status == SlotStatus.ENDED) {
                ended++;
            }
        }

        return new DaySummary(total, ongoing, upcoming, ended, ongoingSlot, nextClass);
    }

    public static boolean isDuplicateEntry(
            long subjectId,
            int dayOfWeek,
            @NonNull String startTime,
            @NonNull String endTime,
            @Nullable List<TimetableEntryEntity> existingDayEntries,
            long excludeId
    ) {
        if (existingDayEntries == null) {
            return false;
        }
        for (TimetableEntryEntity e : existingDayEntries) {
            if (e.id == excludeId) {
                continue;
            }
            if (e.subjectId == subjectId
                    && e.dayOfWeek == dayOfWeek
                    && startTime.equals(e.startTime)
                    && endTime.equals(e.endTime)) {
                return true;
            }
        }
        return false;
    }

    public static boolean hasAnyOverlap(
            int dayOfWeek,
            @NonNull String startTime,
            @NonNull String endTime,
            @Nullable List<TimetableEntryEntity> existingDayEntries,
            long excludeId
    ) {
        if (existingDayEntries == null) {
            return false;
        }
        TimetableEntryEntity candidate = new TimetableEntryEntity(0L, dayOfWeek, startTime, endTime, null, 0L, 0L);
        for (TimetableEntryEntity e : existingDayEntries) {
            if (e.id == excludeId) {
                continue;
            }
            if (AutoAttendanceEngine.hasScheduleOverlap(candidate, e)) {
                return true;
            }
        }
        return false;
    }

    @NonNull
    public static String formatCountdown(int minutesUntil) {
        if (minutesUntil <= 0) {
            return "starting now";
        }
        int hours = minutesUntil / 60;
        int mins = minutesUntil % 60;
        if (hours > 0 && mins > 0) {
            return String.format(Locale.US, "in %dh %dm", hours, mins);
        } else if (hours > 0) {
            return String.format(Locale.US, "in %dh", hours);
        }
        return String.format(Locale.US, "in %dm", mins);
    }

    @NonNull
    public static String formatMinutesOfDay(int minutes) {
        int clamped = Math.max(0, Math.min(1439, minutes));
        return String.format(Locale.US, "%02d:%02d", clamped / 60, clamped % 60);
    }
}
