package com.campustrack.app.ui.common;

import java.util.Arrays;
import java.util.List;

/**
 * UI PREVIEW DATA ONLY.
 *
 * This class is strictly for Phase 1 UI layout previews and must NOT be treated
 * as real Room database records or live geofence events. Replace with ViewModels
 * backed by Room repositories in Phase 2+.
 */
public final class SamplePreviewData {

    private SamplePreviewData() {
    }

    public enum SessionStatus {
        ACTIVE,
        COMPLETED,
        INCOMPLETE,
        NEEDS_REVIEW
    }

    public static final class CampusSessionItem {
        public final String dateLabel;
        public final String dayLabel;
        public final String entryTime;
        public final String exitTime;
        public final String duration;
        public final SessionStatus status;
        public final boolean isThisWeek;

        public CampusSessionItem(
                String dateLabel,
                String dayLabel,
                String entryTime,
                String exitTime,
                String duration,
                SessionStatus status,
                boolean isThisWeek
        ) {
            this.dateLabel = dateLabel;
            this.dayLabel = dayLabel;
            this.entryTime = entryTime;
            this.exitTime = exitTime;
            this.duration = duration;
            this.status = status;
            this.isThisWeek = isThisWeek;
        }
    }

    public static final class SubjectItem {
        public final String name;
        public final String code;
        public final int present;
        public final int absent;
        public final int cancelled;

        public SubjectItem(String name, String code, int present, int absent, int cancelled) {
            this.name = name;
            this.code = code;
            this.present = present;
            this.absent = absent;
            this.cancelled = cancelled;
        }

        public int getCountedTotal() {
            return present + absent;
        }

        public float getPercentage() {
            int total = getCountedTotal();
            if (total == 0) {
                return 0f;
            }
            return (present * 100f) / total;
        }

        public int getClassesNeededFor75() {
            int total = getCountedTotal();
            if (total == 0) {
                return 0;
            }
            double needed = Math.ceil((0.75 * total - present) / 0.25);
            return (int) Math.max(0, needed);
        }
    }

    public static final class MonthlyTrendPoint {
        public final String monthLabel;
        public final float percentage;

        public MonthlyTrendPoint(String monthLabel, float percentage) {
            this.monthLabel = monthLabel;
            this.percentage = percentage;
        }
    }

    public static List<CampusSessionItem> getSampleSessions() {
        return Arrays.asList(
                new CampusSessionItem("Today, 20 Dec", "Sun", "08:42 AM", "Active", "3h 25m (est.)", SessionStatus.ACTIVE, true),
                new CampusSessionItem("19 Dec", "Sat", "09:05 AM", "03:48 PM", "6h 43m", SessionStatus.COMPLETED, true),
                new CampusSessionItem("18 Dec", "Fri", "08:51 AM", "Missing", "Unknown", SessionStatus.INCOMPLETE, true),
                new CampusSessionItem("17 Dec", "Thu", "09:12 AM", "04:15 PM", "7h 03m", SessionStatus.COMPLETED, true),
                new CampusSessionItem("15 Dec", "Tue", "08:30 AM", "11:40 AM", "3h 10m", SessionStatus.NEEDS_REVIEW, true),
                new CampusSessionItem("12 Dec", "Sat", "09:00 AM", "02:30 PM", "5h 30m", SessionStatus.COMPLETED, false),
                new CampusSessionItem("10 Dec", "Thu", "08:58 AM", "04:05 PM", "7h 07m", SessionStatus.COMPLETED, false)
        );
    }

    public static List<CampusSessionItem> getRecentActivity() {
        return Arrays.asList(
                new CampusSessionItem("Today, 20 Dec", "Sun", "08:42 AM", "Active", "3h 25m (est.)", SessionStatus.ACTIVE, true),
                new CampusSessionItem("19 Dec", "Sat", "09:05 AM", "03:48 PM", "6h 43m", SessionStatus.COMPLETED, true),
                new CampusSessionItem("18 Dec", "Fri", "08:51 AM", "Missing", "Unknown", SessionStatus.INCOMPLETE, true)
        );
    }

    public static List<SubjectItem> getSampleSubjects() {
        return Arrays.asList(
                new SubjectItem("Data Structures & Algorithms", "CS301", 11, 1, 1),
                new SubjectItem("Operating Systems", "CS302", 9, 2, 0),
                new SubjectItem("Database Management Systems", "CS303", 8, 3, 1),
                new SubjectItem("Computer Networks", "CS304", 6, 3, 0),
                new SubjectItem("Software Engineering", "CS305", 8, 0, 1)
        );
    }

    public static List<MonthlyTrendPoint> getSampleMonthlyTrend() {
        return Arrays.asList(
                new MonthlyTrendPoint("Aug", 78f),
                new MonthlyTrendPoint("Sep", 84f),
                new MonthlyTrendPoint("Oct", 72f),
                new MonthlyTrendPoint("Nov", 86f),
                new MonthlyTrendPoint("Dec", 82.4f)
        );
    }
}
