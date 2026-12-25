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

    public static final class TrendPoint {
        public final String label;
        public final float percentage;
        public final int presentCount;
        public final int absentCount;

        public TrendPoint(String label, float percentage, int presentCount, int absentCount) {
            this.label = label;
            this.percentage = percentage;
            this.presentCount = presentCount;
            this.absentCount = absentCount;
        }
    }

    public static final class MonthlyComparisonPoint {
        public final String monthLabel;
        public final int presentCount;
        public final int absentCount;

        public MonthlyComparisonPoint(String monthLabel, int presentCount, int absentCount) {
            this.monthLabel = monthLabel;
            this.presentCount = presentCount;
            this.absentCount = absentCount;
        }
    }

    public static final class DistributionStats {
        public final int presentCount;
        public final int absentCount;
        public final int cancelledCount;
        public final int totalCount;

        public DistributionStats(int presentCount, int absentCount, int cancelledCount) {
            this.presentCount = presentCount;
            this.absentCount = absentCount;
            this.cancelledCount = cancelledCount;
            this.totalCount = presentCount + absentCount + cancelledCount;
        }
    }

    public static final class SubjectComparisonPoint {
        public final String name;
        public final float percentage;
        public final int present;
        public final int total;

        public SubjectComparisonPoint(String name, float percentage, int present, int total) {
            this.name = name;
            this.percentage = percentage;
            this.present = present;
            this.total = total;
        }
    }

    public enum TimeFilter {
        WEEKLY,
        MONTHLY,
        ALL_TIME
    }

    public static final class FilteredStats {
        public final int totalConducted;
        public final int presentCount;
        public final int absentCount;
        public final int cancelledCount;
        public final double overallPercentage;

        public FilteredStats(int totalConducted, int presentCount, int absentCount, int cancelledCount, double overallPercentage) {
            this.totalConducted = totalConducted;
            this.presentCount = presentCount;
            this.absentCount = absentCount;
            this.cancelledCount = cancelledCount;
            this.overallPercentage = overallPercentage;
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

    /**
     * Computes monthly attendance trend line points with counts, excluding CANCELLED classes.
     */
    @NonNull
    public static List<TrendPoint> computeMonthlyTrendLine(
            @Nullable List<SubjectAttendanceEntity> records,
            int maxMonths
    ) {
        List<TrendPoint> points = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return points;
        }
        TreeMap<String, int[]> monthCounts = groupByMonth(records);
        List<Map.Entry<String, int[]>> entries = new ArrayList<>(monthCounts.entrySet());
        int start = Math.max(0, entries.size() - Math.max(1, maxMonths));
        for (int i = start; i < entries.size(); i++) {
            Map.Entry<String, int[]> e = entries.get(i);
            int[] pair = e.getValue();
            double pct = AttendanceCalculator.calculatePercentage(pair[0], pair[1]);
            points.add(new TrendPoint(formatMonthLabel(e.getKey()), (float) pct, pair[0], pair[1]));
        }
        return points;
    }

    /**
     * Computes weekly attendance trend line points grouped by ISO week key ({@code yyyy-Www}),
     * excluding CANCELLED classes.
     */
    @NonNull
    public static List<TrendPoint> computeWeeklyTrendLine(
            @Nullable List<SubjectAttendanceEntity> records,
            int maxWeeks
    ) {
        List<TrendPoint> points = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return points;
        }
        TreeMap<String, int[]> weekCounts = new TreeMap<>();
        Calendar cal = Calendar.getInstance();
        cal.setMinimalDaysInFirstWeek(4);
        cal.setFirstDayOfWeek(Calendar.MONDAY);
        for (SubjectAttendanceEntity r : records) {
            if (r.status == AttendanceStatus.CANCELLED || r.classDate == null || r.classDate.length() < 10) {
                continue;
            }
            try {
                int y = Integer.parseInt(r.classDate.substring(0, 4));
                int m = Integer.parseInt(r.classDate.substring(5, 7)) - 1;
                int d = Integer.parseInt(r.classDate.substring(8, 10));
                cal.set(y, m, d, 0, 0, 0);
                int week = cal.get(Calendar.WEEK_OF_YEAR);
                int weekYear = cal.get(Calendar.YEAR);
                // Adjust year boundary for Dec/Jan weeks
                if (m == Calendar.DECEMBER && week == 1) {
                    weekYear++;
                } else if (m == Calendar.JANUARY && week >= 52) {
                    weekYear--;
                }
                String key = String.format(java.util.Locale.US, "%04d-W%02d", weekYear, week);
                int[] pair = weekCounts.get(key);
                if (pair == null) {
                    pair = new int[]{0, 0};
                    weekCounts.put(key, pair);
                }
                if (r.status == AttendanceStatus.PRESENT) {
                    pair[0]++;
                } else if (r.status == AttendanceStatus.ABSENT) {
                    pair[1]++;
                }
            } catch (NumberFormatException | StringIndexOutOfBoundsException ignored) {
                // Skip malformed date
            }
        }
        List<Map.Entry<String, int[]>> entries = new ArrayList<>(weekCounts.entrySet());
        int start = Math.max(0, entries.size() - Math.max(1, maxWeeks));
        for (int i = start; i < entries.size(); i++) {
            Map.Entry<String, int[]> e = entries.get(i);
            int[] pair = e.getValue();
            double pct = AttendanceCalculator.calculatePercentage(pair[0], pair[1]);
            String label = e.getKey().substring(5); // "W01"
            points.add(new TrendPoint(label, (float) pct, pair[0], pair[1]));
        }
        return points;
    }

    /**
     * Computes month-by-month Present vs. Absent counts, excluding CANCELLED classes.
     */
    @NonNull
    public static List<MonthlyComparisonPoint> computeMonthlyComparison(
            @Nullable List<SubjectAttendanceEntity> records,
            int maxMonths
    ) {
        List<MonthlyComparisonPoint> result = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return result;
        }
        TreeMap<String, int[]> monthCounts = groupByMonth(records);
        List<Map.Entry<String, int[]>> entries = new ArrayList<>(monthCounts.entrySet());
        int start = Math.max(0, entries.size() - Math.max(1, maxMonths));
        for (int i = start; i < entries.size(); i++) {
            Map.Entry<String, int[]> e = entries.get(i);
            int[] pair = e.getValue();
            result.add(new MonthlyComparisonPoint(formatMonthLabel(e.getKey()), pair[0], pair[1]));
        }
        return result;
    }

    /**
     * Computes Present / Absent / Cancelled distribution from actual Room records.
     */
    @NonNull
    public static DistributionStats computeDistribution(@Nullable List<SubjectAttendanceEntity> records) {
        int present = 0;
        int absent = 0;
        int cancelled = 0;
        if (records != null) {
            for (SubjectAttendanceEntity r : records) {
                if (r.status == AttendanceStatus.PRESENT) {
                    present++;
                } else if (r.status == AttendanceStatus.ABSENT) {
                    absent++;
                } else if (r.status == AttendanceStatus.CANCELLED) {
                    cancelled++;
                }
            }
        }
        return new DistributionStats(present, absent, cancelled);
    }

    /**
     * Builds subject comparison bar points for subjects with at least one recorded class.
     */
    @NonNull
    public static List<SubjectComparisonPoint> computeSubjectComparison(
            @Nullable List<SubjectEntity> subjects
    ) {
        List<SubjectComparisonPoint> result = new ArrayList<>();
        if (subjects == null) {
            return result;
        }
        for (SubjectEntity s : subjects) {
            if (s.totalClasses <= 0) {
                continue;
            }
            int absent = Math.max(0, s.totalClasses - s.attendedClasses);
            double pct = AttendanceCalculator.calculatePercentage(s.attendedClasses, absent);
            result.add(new SubjectComparisonPoint(s.name, (float) pct, s.attendedClasses, s.totalClasses));
        }
        return result;
    }

    /**
     * Generates a hypothetical attendance projection curve starting at current attendance
     * and simulating attending {@code attendCount} followed by missing {@code missCount} classes.
     */
    @NonNull
    public static List<TrendPoint> computePredictionCurve(
            int present,
            int totalConducted,
            int attendCount,
            int missCount
    ) {
        List<TrendPoint> curve = new ArrayList<>();
        int p = Math.max(0, present);
        int t = Math.max(p, totalConducted);
        if (t == 0 && attendCount == 0 && missCount == 0) {
            return curve;
        }
        if (t > 0) {
            curve.add(new TrendPoint("Now", (float) ((p * 100.0) / t), p, t - p));
        }
        int step = 0;
        for (int i = 0; i < Math.max(0, attendCount); i++) {
            p++;
            t++;
            step++;
            curve.add(new TrendPoint("+" + step, (float) ((p * 100.0) / t), p, t - p));
        }
        for (int i = 0; i < Math.max(0, missCount); i++) {
            t++;
            step++;
            curve.add(new TrendPoint("+" + step, (float) ((p * 100.0) / t), p, t - p));
        }
        return curve;
    }

    private static TreeMap<String, int[]> groupByMonth(List<SubjectAttendanceEntity> records) {
        TreeMap<String, int[]> monthCounts = new TreeMap<>();
        for (SubjectAttendanceEntity r : records) {
            if (r.status == AttendanceStatus.CANCELLED || r.classDate == null || r.classDate.length() < 7) {
                continue;
            }
            String key = r.classDate.substring(0, 7);
            int[] pair = monthCounts.get(key);
            if (pair == null) {
                pair = new int[]{0, 0};
                monthCounts.put(key, pair);
            }
            if (r.status == AttendanceStatus.PRESENT) {
                pair[0]++;
            } else if (r.status == AttendanceStatus.ABSENT) {
                pair[1]++;
            }
        }
        return monthCounts;
    }

    /**
     * Filters attendance records to the selected {@link TimeFilter} relative to {@code todayIso}
     * ({@code yyyy-MM-dd}):
     * <ul>
     *   <li>{@code WEEKLY}: last 7 days inclusive (today - 6 days .. today).</li>
     *   <li>{@code MONTHLY}: last 30 days inclusive (today - 29 days .. today).</li>
     *   <li>{@code ALL_TIME}: all non-null records unchanged.</li>
     * </ul>
     */
    @NonNull
    public static List<SubjectAttendanceEntity> filterRecordsByRange(
            @Nullable List<SubjectAttendanceEntity> records,
            @NonNull TimeFilter filter,
            @NonNull String todayIso
    ) {
        List<SubjectAttendanceEntity> out = new ArrayList<>();
        if (records == null || records.isEmpty()) {
            return out;
        }
        if (filter == TimeFilter.ALL_TIME) {
            out.addAll(records);
            return out;
        }
        int daysBack = (filter == TimeFilter.WEEKLY) ? 6 : 29;
        String cutoffIso = shiftIsoDate(todayIso, -daysBack);
        for (SubjectAttendanceEntity r : records) {
            if (r.classDate == null || r.classDate.length() < 10) {
                continue;
            }
            String date = r.classDate.substring(0, 10);
            if (date.compareTo(cutoffIso) >= 0 && date.compareTo(todayIso) <= 0) {
                out.add(r);
            }
        }
        return out;
    }

    /**
     * Computes attendance totals and percentage strictly from the given attendance records,
     * excluding CANCELLED classes from conducted totals and percentage denominator.
     */
    @NonNull
    public static FilteredStats computeFilteredStats(@Nullable List<SubjectAttendanceEntity> records) {
        int present = 0;
        int absent = 0;
        int cancelled = 0;
        if (records != null) {
            for (SubjectAttendanceEntity r : records) {
                if (r.status == AttendanceStatus.PRESENT) {
                    present++;
                } else if (r.status == AttendanceStatus.ABSENT) {
                    absent++;
                } else if (r.status == AttendanceStatus.CANCELLED) {
                    cancelled++;
                }
            }
        }
        int conducted = present + absent;
        double pct = AttendanceCalculator.calculatePercentage(present, absent);
        return new FilteredStats(conducted, present, absent, cancelled, pct);
    }

    /**
     * Computes per-subject comparison bars directly from filtered attendance records,
     * respecting manual corrections and excluding CANCELLED entries.
     */
    @NonNull
    public static List<SubjectComparisonPoint> computeSubjectComparisonFromRecords(
            @Nullable List<SubjectEntity> subjects,
            @Nullable List<SubjectAttendanceEntity> records
    ) {
        List<SubjectComparisonPoint> out = new ArrayList<>();
        if (subjects == null || subjects.isEmpty() || records == null || records.isEmpty()) {
            return out;
        }
        Map<Long, int[]> countsBySubject = new java.util.HashMap<>();
        for (SubjectAttendanceEntity r : records) {
            if (r.status == AttendanceStatus.CANCELLED) {
                continue;
            }
            int[] pair = countsBySubject.get(r.subjectId);
            if (pair == null) {
                pair = new int[]{0, 0};
                countsBySubject.put(r.subjectId, pair);
            }
            if (r.status == AttendanceStatus.PRESENT) {
                pair[0]++;
            } else if (r.status == AttendanceStatus.ABSENT) {
                pair[1]++;
            }
        }
        for (SubjectEntity s : subjects) {
            int[] pair = countsBySubject.get(s.id);
            if (pair == null) {
                continue;
            }
            int total = pair[0] + pair[1];
            if (total <= 0) {
                continue;
            }
            double pct = AttendanceCalculator.calculatePercentage(pair[0], pair[1]);
            out.add(new SubjectComparisonPoint(s.name, (float) pct, pair[0], total));
        }
        return out;
    }

    private static String shiftIsoDate(String isoDate, int daysDelta) {
        try {
            int y = Integer.parseInt(isoDate.substring(0, 4));
            int m = Integer.parseInt(isoDate.substring(5, 7)) - 1;
            int d = Integer.parseInt(isoDate.substring(8, 10));
            Calendar cal = Calendar.getInstance();
            cal.clear();
            cal.set(y, m, d);
            cal.add(Calendar.DAY_OF_YEAR, daysDelta);
            return String.format(
                    java.util.Locale.US,
                    "%04d-%02d-%02d",
                    cal.get(Calendar.YEAR),
                    cal.get(Calendar.MONTH) + 1,
                    cal.get(Calendar.DAY_OF_MONTH)
            );
        } catch (NumberFormatException | StringIndexOutOfBoundsException ignored) {
            return isoDate;
        }
    }
}
