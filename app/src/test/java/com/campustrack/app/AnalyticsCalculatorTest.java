package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.domain.usecase.AnalyticsCalculator;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.AttendanceHighlights;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.MonthlyCampusStats;
import com.campustrack.app.ui.common.SamplePreviewData.MonthlyTrendPoint;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Unit tests for {@link AnalyticsCalculator}.
 */
public class AnalyticsCalculatorTest {

    @Test
    public void highlights_handlesEmptyAndIgnoresZeroClassSubjects() {
        AttendanceHighlights empty = AnalyticsCalculator.computeAttendanceHighlights(
                Collections.emptyList(), 75.0
        );
        assertEquals(0, empty.totalCounted);
        assertNull(empty.highestSubject);
        assertNull(empty.lowestSubject);

        long now = System.currentTimeMillis();
        SubjectEntity s1 = new SubjectEntity("Algorithms", "CS301", 10, 9, false, now, now); // 90%
        SubjectEntity s2 = new SubjectEntity("Networks", "CS304", 10, 6, false, now, now);   // 60%
        SubjectEntity s3 = new SubjectEntity("Elective", "CS399", 0, 0, false, now, now);    // ignored

        AttendanceHighlights h = AnalyticsCalculator.computeAttendanceHighlights(
                Arrays.asList(s1, s2, s3), 75.0
        );
        assertEquals(20, h.totalCounted);
        assertEquals(15, h.totalPresent);
        assertEquals(5, h.totalAbsent);
        assertEquals(75.0, h.overallPercentage, 0.01);
        assertEquals(1, h.belowTargetCount);
        assertNotNull(h.highestSubject);
        assertEquals("Algorithms", h.highestSubject.name);
        assertNotNull(h.lowestSubject);
        assertEquals("Networks", h.lowestSubject.name);
    }

    @Test
    public void monthlyTrend_groupsAndExcludesCancelled() {
        long now = System.currentTimeMillis();
        List<SubjectAttendanceEntity> records = Arrays.asList(
                new SubjectAttendanceEntity(1, null, "2026-11-05", 0, AttendanceStatus.PRESENT, EventSource.USER_ENTERED, null, false, now, now),
                new SubjectAttendanceEntity(1, null, "2026-11-06", 0, AttendanceStatus.ABSENT, EventSource.USER_ENTERED, null, false, now, now),
                new SubjectAttendanceEntity(1, null, "2026-11-07", 0, AttendanceStatus.CANCELLED, EventSource.USER_ENTERED, null, false, now, now),
                new SubjectAttendanceEntity(1, null, "2026-12-01", 0, AttendanceStatus.PRESENT, EventSource.USER_ENTERED, null, false, now, now),
                new SubjectAttendanceEntity(1, null, "2026-12-02", 0, AttendanceStatus.PRESENT, EventSource.USER_ENTERED, null, false, now, now)
        );

        List<MonthlyTrendPoint> trend = AnalyticsCalculator.computeMonthlyAttendanceTrend(records, 6);
        assertEquals(2, trend.size());
        assertEquals("Nov", trend.get(0).monthLabel);
        assertEquals(50.0f, trend.get(0).percentage, 0.01f); // CANCELLED excluded
        assertEquals("Dec", trend.get(1).monthLabel);
        assertEquals(100.0f, trend.get(1).percentage, 0.01f);

        assertTrue(AnalyticsCalculator.computeMonthlyAttendanceTrend(Collections.emptyList(), 6).isEmpty());
    }

    @Test
    public void monthlyCampusStats_excludesIncompleteFromAverage() {
        Calendar cal = Calendar.getInstance();
        cal.set(2026, Calendar.DECEMBER, 10, 9, 0, 0);
        long t1 = cal.getTimeInMillis();
        cal.set(2026, Calendar.DECEMBER, 11, 9, 0, 0);
        long t2 = cal.getTimeInMillis();
        cal.set(2026, Calendar.DECEMBER, 12, 9, 0, 0);
        long t3 = cal.getTimeInMillis();

        CampusSessionEntity completed = new CampusSessionEntity(
                t1, t1 + TimeUnit.HOURS.toMillis(4), TimeUnit.HOURS.toMillis(4),
                SessionStatus.COMPLETED, EventSource.GEOFENCE, EventSource.GEOFENCE,
                ReviewStatus.NONE, false, t1, t1
        );
        CampusSessionEntity incomplete = new CampusSessionEntity(
                t2, null, null,
                SessionStatus.INCOMPLETE, EventSource.GEOFENCE, null,
                ReviewStatus.PENDING, false, t2, t2
        );
        CampusSessionEntity orphanExit = new CampusSessionEntity(
                t3, t3, null,
                SessionStatus.NEEDS_REVIEW, EventSource.UNKNOWN, EventSource.GEOFENCE,
                ReviewStatus.PENDING, false, t3, t3
        );

        MonthlyCampusStats stats = AnalyticsCalculator.computeMonthlyCampusStats(
                Arrays.asList(completed, incomplete, orphanExit), 2026, Calendar.DECEMBER
        );
        assertEquals(2, stats.visitCount); // orphan UNKNOWN exit excluded
        assertEquals(1, stats.completedSessionCount);
        assertEquals(TimeUnit.HOURS.toMillis(4), stats.averageDurationMillis);
    }
}
