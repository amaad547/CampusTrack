package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.CalendarCell;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.DayStatus;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.MonthlyStats;

import org.junit.Test;

import java.util.Arrays;
import java.util.Calendar;
import java.util.Collections;
import java.util.List;

/**
 * Unit tests for {@link AttendanceCalendarEngine}.
 */
public class AttendanceCalendarEngineTest {

    private SubjectAttendanceEntity rec(long subjectId, String date, int slot, AttendanceStatus status) {
        return new SubjectAttendanceEntity(
                subjectId, null, date, slot, status, EventSource.USER_ENTERED, null, false, 1000L, 1000L
        );
    }

    @Test
    public void buildMonthGrid_classifiesStatusesAndNeverMarksMissingAsAbsent() {
        List<SubjectAttendanceEntity> records = Arrays.asList(
                rec(1, "2026-12-01", 0, AttendanceStatus.PRESENT),
                rec(1, "2026-12-02", 0, AttendanceStatus.ABSENT),
                rec(1, "2026-12-03", 0, AttendanceStatus.PRESENT),
                rec(2, "2026-12-03", 0, AttendanceStatus.ABSENT), // mixed day
                rec(1, "2026-12-04", 0, AttendanceStatus.CANCELLED)
        );

        List<CalendarCell> cells = AttendanceCalendarEngine.buildMonthGrid(
                2026, Calendar.DECEMBER, "2026-12-22", records, null
        );

        assertEquals(DayStatus.PRESENT, findDay(cells, 1).status);
        assertEquals(DayStatus.ABSENT, findDay(cells, 2).status);
        assertEquals(DayStatus.MIXED, findDay(cells, 3).status);
        assertEquals(DayStatus.CANCELLED, findDay(cells, 4).status);
        assertEquals(DayStatus.NO_RECORD, findDay(cells, 5).status); // missing != absent
        assertTrue(findDay(cells, 22).isToday);
    }

    @Test
    public void monthlyStats_excludesCancelledAndDeduplicates() {
        List<SubjectAttendanceEntity> records = Arrays.asList(
                rec(1, "2026-12-01", 0, AttendanceStatus.PRESENT),
                rec(1, "2026-12-01", 0, AttendanceStatus.PRESENT), // duplicate ignored
                rec(1, "2026-12-02", 0, AttendanceStatus.ABSENT),
                rec(1, "2026-12-03", 0, AttendanceStatus.CANCELLED),
                rec(2, "2026-12-04", 0, AttendanceStatus.PRESENT),
                rec(1, "2026-11-10", 0, AttendanceStatus.ABSENT)   // previous month ignored
        );

        MonthlyStats all = AttendanceCalendarEngine.computeMonthlyStats(2026, Calendar.DECEMBER, records, null);
        assertEquals(2, all.presentCount);
        assertEquals(1, all.absentCount);
        assertEquals(1, all.cancelledCount);
        assertEquals(3, all.totalRecorded);
        assertEquals(66.67, all.percentage, 0.1);

        MonthlyStats subj1 = AttendanceCalendarEngine.computeMonthlyStats(2026, Calendar.DECEMBER, records, 1L);
        assertEquals(1, subj1.presentCount);
        assertEquals(1, subj1.absentCount);
        assertEquals(50.0, subj1.percentage, 0.01);

        MonthlyStats empty = AttendanceCalendarEngine.computeMonthlyStats(2026, Calendar.DECEMBER, Collections.emptyList(), null);
        assertEquals(0, empty.totalRecorded);
        assertEquals(0.0, empty.percentage, 0.01);
    }

    @Test
    public void filterRecordsForDate_filtersBySubjectAndDeduplicates() {
        List<SubjectAttendanceEntity> records = Arrays.asList(
                rec(1, "2026-12-10", 0, AttendanceStatus.PRESENT),
                rec(1, "2026-12-10", 0, AttendanceStatus.PRESENT),
                rec(2, "2026-12-10", 0, AttendanceStatus.ABSENT),
                rec(1, "2026-12-11", 0, AttendanceStatus.PRESENT)
        );
        assertEquals(2, AttendanceCalendarEngine.filterRecordsForDate("2026-12-10", records, null).size());
        assertEquals(1, AttendanceCalendarEngine.filterRecordsForDate("2026-12-10", records, 2L).size());
    }

    private CalendarCell findDay(List<CalendarCell> cells, int day) {
        for (CalendarCell c : cells) {
            if (c.dayOfMonth == day) {
                return c;
            }
        }
        throw new AssertionError("Day " + day + " not found");
    }
}
