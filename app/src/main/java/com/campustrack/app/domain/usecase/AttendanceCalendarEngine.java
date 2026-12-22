package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.domain.model.AttendanceStatus;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Pure-Java helper for building monthly attendance calendar grids,
 * deduplicating records across subjects, and computing honest monthly stats.
 *
 * <p>Missing records are strictly {@link DayStatus#NO_RECORD} (never Absent)
 * and cancelled/missing records are excluded from the percentage denominator.</p>
 */
public final class AttendanceCalendarEngine {

    private AttendanceCalendarEngine() {
    }

    public enum DayStatus {
        PRESENT,
        ABSENT,
        MIXED,
        CANCELLED,
        NO_RECORD
    }

    public static final class CalendarCell {
        /** 0 for leading empty padding cells, 1..31 for actual month days. */
        public final int dayOfMonth;
        @Nullable
        public final String isoDate;
        public final boolean isToday;
        @NonNull
        public final DayStatus status;
        public final int presentCount;
        public final int absentCount;
        public final int cancelledCount;

        public CalendarCell(
                int dayOfMonth,
                @Nullable String isoDate,
                boolean isToday,
                @NonNull DayStatus status,
                int presentCount,
                int absentCount,
                int cancelledCount
        ) {
            this.dayOfMonth = dayOfMonth;
            this.isoDate = isoDate;
            this.isToday = isToday;
            this.status = status;
            this.presentCount = presentCount;
            this.absentCount = absentCount;
            this.cancelledCount = cancelledCount;
        }
    }

    public static final class MonthlyStats {
        public final int presentCount;
        public final int absentCount;
        public final int cancelledCount;
        public final int totalRecorded;
        public final double percentage;

        public MonthlyStats(int presentCount, int absentCount, int cancelledCount) {
            this.presentCount = presentCount;
            this.absentCount = absentCount;
            this.cancelledCount = cancelledCount;
            this.totalRecorded = presentCount + absentCount;
            this.percentage = AttendanceCalculator.calculatePercentage(presentCount, absentCount);
        }
    }

    /**
     * Builds a Sunday-first 7-column grid for the requested month.
     */
    @NonNull
    public static List<CalendarCell> buildMonthGrid(
            int year,
            int monthZeroBased,
            @Nullable String todayIso,
            @Nullable List<SubjectAttendanceEntity> records,
            @Nullable Long subjectIdFilter
    ) {
        String monthPrefix = String.format(Locale.US, "%04d-%02d-", year, monthZeroBased + 1);
        Map<String, int[]> countsByDate = new HashMap<>();
        Set<String> seenKeys = new HashSet<>();

        if (records != null) {
            for (SubjectAttendanceEntity r : records) {
                if (subjectIdFilter != null && r.subjectId != subjectIdFilter) {
                    continue;
                }
                if (r.classDate == null || !r.classDate.startsWith(monthPrefix)) {
                    continue;
                }
                String uniqueKey = r.subjectId + "|" + r.classDate + "|" + r.periodSlot;
                if (!seenKeys.add(uniqueKey)) {
                    continue;
                }
                int[] counts = countsByDate.get(r.classDate);
                if (counts == null) {
                    counts = new int[]{0, 0, 0}; // [present, absent, cancelled]
                    countsByDate.put(r.classDate, counts);
                }
                if (r.status == AttendanceStatus.PRESENT) {
                    counts[0]++;
                } else if (r.status == AttendanceStatus.ABSENT) {
                    counts[1]++;
                } else if (r.status == AttendanceStatus.CANCELLED) {
                    counts[2]++;
                }
            }
        }

        Calendar cal = Calendar.getInstance();
        cal.set(Calendar.YEAR, year);
        cal.set(Calendar.MONTH, monthZeroBased);
        cal.set(Calendar.DAY_OF_MONTH, 1);

        int leadingBlanks = cal.get(Calendar.DAY_OF_WEEK) - 1; // Sunday = 0 .. Saturday = 6
        int daysInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH);

        List<CalendarCell> cells = new ArrayList<>(leadingBlanks + daysInMonth);
        for (int i = 0; i < leadingBlanks; i++) {
            cells.add(new CalendarCell(0, null, false, DayStatus.NO_RECORD, 0, 0, 0));
        }

        for (int day = 1; day <= daysInMonth; day++) {
            String iso = String.format(Locale.US, "%04d-%02d-%02d", year, monthZeroBased + 1, day);
            boolean isToday = iso.equals(todayIso);
            int[] c = countsByDate.get(iso);
            int p = c != null ? c[0] : 0;
            int a = c != null ? c[1] : 0;
            int x = c != null ? c[2] : 0;

            DayStatus status;
            if (p > 0 && a > 0) {
                status = DayStatus.MIXED;
            } else if (p > 0) {
                status = DayStatus.PRESENT;
            } else if (a > 0) {
                status = DayStatus.ABSENT;
            } else if (x > 0) {
                status = DayStatus.CANCELLED;
            } else {
                status = DayStatus.NO_RECORD;
            }

            cells.add(new CalendarCell(day, iso, isToday, status, p, a, x));
        }

        return cells;
    }

    /**
     * Computes monthly counts and percentage for the selected month and optional subject filter.
     * Excludes CANCELLED and missing records from the denominator and deduplicates occurrences.
     */
    @NonNull
    public static MonthlyStats computeMonthlyStats(
            int year,
            int monthZeroBased,
            @Nullable List<SubjectAttendanceEntity> records,
            @Nullable Long subjectIdFilter
    ) {
        String monthPrefix = String.format(Locale.US, "%04d-%02d-", year, monthZeroBased + 1);
        int present = 0;
        int absent = 0;
        int cancelled = 0;
        Set<String> seenKeys = new HashSet<>();

        if (records != null) {
            for (SubjectAttendanceEntity r : records) {
                if (subjectIdFilter != null && r.subjectId != subjectIdFilter) {
                    continue;
                }
                if (r.classDate == null || !r.classDate.startsWith(monthPrefix)) {
                    continue;
                }
                String uniqueKey = r.subjectId + "|" + r.classDate + "|" + r.periodSlot;
                if (!seenKeys.add(uniqueKey)) {
                    continue;
                }
                if (r.status == AttendanceStatus.PRESENT) {
                    present++;
                } else if (r.status == AttendanceStatus.ABSENT) {
                    absent++;
                } else if (r.status == AttendanceStatus.CANCELLED) {
                    cancelled++;
                }
            }
        }

        return new MonthlyStats(present, absent, cancelled);
    }

    /**
     * Returns all deduplicated records matching an exact ISO date and optional subject filter.
     */
    @NonNull
    public static List<SubjectAttendanceEntity> filterRecordsForDate(
            @NonNull String isoDate,
            @Nullable List<SubjectAttendanceEntity> records,
            @Nullable Long subjectIdFilter
    ) {
        List<SubjectAttendanceEntity> result = new ArrayList<>();
        if (records == null) {
            return result;
        }
        Set<String> seenKeys = new HashSet<>();
        for (SubjectAttendanceEntity r : records) {
            if (subjectIdFilter != null && r.subjectId != subjectIdFilter) {
                continue;
            }
            if (!isoDate.equals(r.classDate)) {
                continue;
            }
            String uniqueKey = r.subjectId + "|" + r.classDate + "|" + r.periodSlot;
            if (seenKeys.add(uniqueKey)) {
                result.add(r);
            }
        }
        return result;
    }
}
