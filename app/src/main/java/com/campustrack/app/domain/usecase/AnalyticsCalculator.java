package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.ui.common.SamplePreviewData.MonthlyTrendPoint;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Pure-Java analytics aggregator computing honest metrics from persisted Room records.
 *
 * <p>Never treats campus presence as subject attendance and excludes unknown/incomplete
 * sessions from duration averages.</p>
 */
public final class AnalyticsCalculator {

    private static final String[] MONTH_ABBR = {
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
    };

    private AnalyticsCalculator() {
    }

    public static final class AttendanceHighlights {
        public final int totalCounted;
        public final int totalPresent;
        public final int totalAbsent;
        public final double overallPercentage;
        public final int belowTargetCount;
        @Nullable
        public final SubjectEntity highestSubject;
        @Nullable
        public final SubjectEntity lowestSubject;

        public AttendanceHighlights(
                int totalCounted,
                int totalPresent,
                int totalAbsent,
                double overallPercentage,
                int belowTargetCount,
                @Nullable SubjectEntity highestSubject,
                @Nullable SubjectEntity lowestSubject
        ) {
            this.totalCounted = totalCounted;
            this.totalPresent = totalPresent;
            this.totalAbsent = totalAbsent;
            this.overallPercentage = overallPercentage;
            this.belowTargetCount = belowTargetCount;
            this.highestSubject = highestSubject;
            this.lowestSubject = lowestSubject;
        }
    }

    public static final class MonthlyCampusStats {
        public final int visitCount;
        public final int completedSessionCount;
        public final long averageDurationMillis;

        public MonthlyCampusStats(int visitCount, int completedSessionCount, long averageDurationMillis) {
            this.visitCount = visitCount;
            this.completedSessionCount = completedSessionCount;
            this.averageDurationMillis = averageDurationMillis;
        }
    }

    @NonNull
    public static AttendanceHighlights computeAttendanceHighlights(
            @Nullable List<SubjectEntity> subjects,
            double targetPercent
    ) {
        if (subjects == null || subjects.isEmpty()) {
            return new AttendanceHighlights(0, 0, 0, 0.0, 0, null, null);
        }

        int totalCounted = 0;
        int totalPresent = 0;
        int belowTarget = 0;
        SubjectEntity highest = null;
        double highestPct = -1.0;
        SubjectEntity lowest = null;
        double lowestPct = 101.0;

        for (SubjectEntity s : subjects) {
            totalCounted += s.totalClasses;
            totalPresent += s.attendedClasses;
            if (s.totalClasses <= 0) {
                continue;
            }
            int absent = Math.max(0, s.totalClasses - s.attendedClasses);
            double pct = AttendanceCalculator.calculatePercentage(s.attendedClasses, absent);
            if (pct < targetPercent) {
                belowTarget++;
            }
            if (pct > highestPct) {
                highestPct = pct;
                highest = s;
            }
            if (pct < lowestPct) {
                lowestPct = pct;
                lowest = s;
            }
        }

        int totalAbsent = Math.max(0, totalCounted - totalPresent);
        double overall = AttendanceCalculator.calculatePercentage(totalPresent, totalAbsent);
        return new AttendanceHighlights(totalCounted, totalPresent, totalAbsent, overall, belowTarget, highest, lowest);
    }

    /**
     * Groups attendance records by ISO month ({@code yyyy-MM}), excluding CANCELLED classes
     * from the denominator. Returns up to the latest {@code maxMonths} points.
     */
    @NonNull
    public static List<MonthlyTrendPoint> computeMonthlyAttendanceTrend(
            @Nullable List<SubjectAttendanceEntity> records,
            int maxMonths
    ) {
        List<MonthlyTrendPoint> points = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return points;
        }

        TreeMap<String, int[]> monthCounts = new TreeMap<>();
        for (SubjectAttendanceEntity r : records) {
            if (r.status == AttendanceStatus.CANCELLED) {
                continue;
            }
            if (r.classDate == null || r.classDate.length() < 7) {
                continue;
            }
            String key = r.classDate.substring(0, 7); // yyyy-MM
            int[] pair = monthCounts.get(key);
            if (pair == null) {
                pair = new int[]{0, 0}; // [present, absent]
                monthCounts.put(key, pair);
            }
            if (r.status == AttendanceStatus.PRESENT) {
                pair[0]++;
            } else if (r.status == AttendanceStatus.ABSENT) {
                pair[1]++;
            }
        }

        List<Map.Entry<String, int[]>> entries = new ArrayList<>(monthCounts.entrySet());
        int start = Math.max(0, entries.size() - Math.max(1, maxMonths));
        for (int i = start; i < entries.size(); i++) {
            Map.Entry<String, int[]> e = entries.get(i);
            int[] pair = e.getValue();
            double pct = AttendanceCalculator.calculatePercentage(pair[0], pair[1]);
            points.add(new MonthlyTrendPoint(formatMonthLabel(e.getKey()), (float) pct));
        }
        return points;
    }

    /**
     * Computes monthly campus visit count and average duration.
     * Only COMPLETED sessions with non-null duration contribute to the average.
     */
    @NonNull
    public static MonthlyCampusStats computeMonthlyCampusStats(
            @Nullable List<CampusSessionEntity> sessions,
            int year,
            int monthZeroBased
    ) {
        if (sessions == null || sessions.isEmpty()) {
            return new MonthlyCampusStats(0, 0, 0L);
        }

        Calendar cal = Calendar.getInstance();
        int visits = 0;
        int completedCount = 0;
        long totalDuration = 0L;

        for (CampusSessionEntity s : sessions) {
            cal.setTimeInMillis(s.entryTimestamp);
            if (cal.get(Calendar.YEAR) != year || cal.get(Calendar.MONTH) != monthZeroBased) {
                continue;
            }
            if (s.entrySource != EventSource.UNKNOWN) {
                visits++;
            }
            if (s.sessionStatus == SessionStatus.COMPLETED && s.durationMillis != null) {
                completedCount++;
                totalDuration += s.durationMillis;
            }
        }

        long avg = completedCount > 0 ? (totalDuration / completedCount) : 0L;
        return new MonthlyCampusStats(visits, completedCount, avg);
    }

    private static String formatMonthLabel(String yyyyMm) {
        try {
            int monthIdx = Integer.parseInt(yyyyMm.substring(5, 7)) - 1;
            if (monthIdx >= 0 && monthIdx < 12) {
                return MONTH_ABBR[monthIdx];
            }
        } catch (NumberFormatException | StringIndexOutOfBoundsException ignored) {
            // fall through to raw substring
        }
        return yyyyMm;
    }
}
