package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine.Candidate;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Unit tests covering smart automatic attendance rules (Phase 8).
 */
public class AutoAttendanceEngineTest {

    private SubjectEntity subject(long id, String name, boolean autoEnabled) {
        SubjectEntity s = new SubjectEntity(name, "C" + id, 0, 0, false, autoEnabled, 1000L, 1000L);
        s.id = id;
        return s;
    }

    private TimetableEntryEntity entry(long id, long subjectId, int day, String start, String end) {
        TimetableEntryEntity e = new TimetableEntryEntity(subjectId, day, start, end, null, 1000L, 1000L);
        e.id = id;
        return e;
    }

    @Test
    public void timeValidation_andWindowBounds() {
        assertTrue(AutoAttendanceEngine.isValidTimeRange("10:00", "11:00"));
        assertFalse(AutoAttendanceEngine.isValidTimeRange("11:00", "10:00"));
        assertFalse(AutoAttendanceEngine.isValidTimeRange("10:00", "10:00"));
        assertFalse(AutoAttendanceEngine.isValidTimeRange("25:00", "26:00"));

        // 10:17 AM = 617 minutes
        assertTrue(AutoAttendanceEngine.isWithinClassWindow("10:00", "11:00", 617));
        assertTrue(AutoAttendanceEngine.isWithinClassWindow("10:00", "11:00", 600));
        assertTrue(AutoAttendanceEngine.isWithinClassWindow("10:00", "11:00", 660));
        assertFalse(AutoAttendanceEngine.isWithinClassWindow("10:00", "11:00", 599)); // before start
        assertFalse(AutoAttendanceEngine.isWithinClassWindow("10:00", "11:00", 661)); // after end
    }

    @Test
    public void scenarioA_and_B_entersOrAlreadyInsideDuringClass_marksPresent() {
        SubjectEntity math = subject(1, "Mathematics", true);
        TimetableEntryEntity slot = entry(10, 1, 1, "10:00", "11:00");

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 617, true,
                Collections.singletonList(math),
                Collections.singletonList(slot),
                Collections.emptyList()
        );
        assertEquals(1, result.size());
        assertEquals("Mathematics", result.get(0).subjectName);
        assertFalse(result.get(0).hasOverlapConflict);
    }

    @Test
    public void scenarioC_entersBeforeClassStarts_doesNotMark() {
        SubjectEntity math = subject(1, "Mathematics", true);
        TimetableEntryEntity slot = entry(10, 1, 1, "10:00", "11:00");

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 585, true, // 09:45 AM
                Collections.singletonList(math),
                Collections.singletonList(slot),
                Collections.emptyList()
        );
        assertTrue(result.isEmpty());
    }

    @Test
    public void scenarioE_notVerifiedInsideCampus_neverMarksPresent() {
        SubjectEntity math = subject(1, "Mathematics", true);
        TimetableEntryEntity slot = entry(10, 1, 1, "10:00", "11:00");

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 617, false,
                Collections.singletonList(math),
                Collections.singletonList(slot),
                Collections.emptyList()
        );
        assertTrue(result.isEmpty());
    }

    @Test
    public void autoDisabledSubject_isSkipped() {
        SubjectEntity history = subject(2, "History", false);
        TimetableEntryEntity slot = entry(11, 2, 1, "10:00", "11:00");

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 617, true,
                Collections.singletonList(history),
                Collections.singletonList(slot),
                Collections.emptyList()
        );
        assertTrue(result.isEmpty());
    }

    @Test
    public void manualCorrection_andDuplicateRecord_neverOverwritten() {
        SubjectEntity math = subject(1, "Mathematics", true);
        TimetableEntryEntity slot = entry(10, 1, 1, "10:00", "11:00");

        SubjectAttendanceEntity manualAbsent = new SubjectAttendanceEntity(
                1, 10L, "2026-12-21", 0,
                AttendanceStatus.ABSENT, EventSource.USER_ENTERED,
                "Was on leave", true, 1000L, 1000L
        );

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 630, true,
                Collections.singletonList(math),
                Collections.singletonList(slot),
                Collections.singletonList(manualAbsent)
        );
        assertTrue(result.isEmpty());
    }

    @Test
    public void overlappingSchedules_bothEligibleAndFlaggedAsConflict() {
        SubjectEntity math = subject(1, "Mathematics", true);
        SubjectEntity physics = subject(2, "Physics", true);
        TimetableEntryEntity s1 = entry(10, 1, 1, "10:00", "11:00");
        TimetableEntryEntity s2 = entry(11, 2, 1, "10:30", "11:30");

        assertTrue(AutoAttendanceEngine.hasScheduleOverlap(s1, s2));

        List<Candidate> result = AutoAttendanceEngine.evaluateEligiblePeriods(
                1, 645, true, // 10:45 AM
                Arrays.asList(math, physics),
                Arrays.asList(s1, s2),
                Collections.emptyList()
        );
        assertEquals(2, result.size());
        assertTrue(result.get(0).hasOverlapConflict);
        assertTrue(result.get(1).hasOverlapConflict);
    }

    @Test
    public void dayBoundary_wrongDayDoesNotMatch() {
        SubjectEntity math = subject(1, "Mathematics", true);
        TimetableEntryEntity mondaySlot = entry(10, 1, 1, "10:00", "11:00");

        List<Candidate> tuesdayResult = AutoAttendanceEngine.evaluateEligiblePeriods(
                2, 617, true,
                Collections.singletonList(math),
                Collections.singletonList(mondaySlot),
                Collections.emptyList()
        );
        assertTrue(tuesdayResult.isEmpty());
    }

    @Test
    public void haversineGeofenceCheck_validatesInsideAndOutside() {
        // Campus center (approx. Bengaluru coordinates for unit test only)
        double campusLat = 12.9716;
        double campusLng = 77.5946;
        assertTrue(AutoAttendanceEngine.isInsideGeofence(campusLat, campusLng, campusLat, campusLng, 150f));
        assertTrue(AutoAttendanceEngine.isInsideGeofence(campusLat + 0.0005, campusLng, campusLat, campusLng, 150f));
        assertFalse(AutoAttendanceEngine.isInsideGeofence(campusLat + 0.01, campusLng, campusLat, campusLng, 150f));
    }
}
