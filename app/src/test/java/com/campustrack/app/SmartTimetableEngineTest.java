package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.domain.usecase.SmartTimetableEngine;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.DaySummary;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.ScheduleSlot;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.SlotStatus;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Unit tests for {@link SmartTimetableEngine}.
 */
public class SmartTimetableEngineTest {

    private TimetableEntryEntity entry(long id, long subjectId, int day, String start, String end) {
        TimetableEntryEntity e = new TimetableEntryEntity(subjectId, day, start, end, null, 0L, 0L);
        e.id = id;
        return e;
    }

    private Map<Long, String> names() {
        Map<Long, String> map = new HashMap<>();
        map.put(1L, "Mathematics");
        map.put(2L, "Physics");
        map.put(3L, "Algorithms");
        return map;
    }

    @Test
    public void buildDaySchedule_ordersChronologicallyAndInsertsFreePeriod() {
        // Out-of-order input: 11:00-12:00 and 09:00-10:00 -> 60 min free gap between them
        List<TimetableEntryEntity> entries = Arrays.asList(
                entry(2, 2L, 1, "11:00", "12:00"),
                entry(1, 1L, 1, "09:00", "10:00")
        );

        // Current time: 09:30 (570 mins)
        List<ScheduleSlot> slots = SmartTimetableEngine.buildDaySchedule(entries, names(), 570, true);
        assertEquals(3, slots.size());
        assertFalse(slots.get(0).isFreePeriod);
        assertEquals("Mathematics", slots.get(0).subjectName);
        assertEquals(SlotStatus.ONGOING, slots.get(0).status);

        assertTrue(slots.get(1).isFreePeriod);
        assertEquals(60, slots.get(1).durationMinutes);

        assertFalse(slots.get(2).isFreePeriod);
        assertEquals("Physics", slots.get(2).subjectName);
        assertEquals(SlotStatus.UPCOMING, slots.get(2).status);
    }

    @Test
    public void computeTodaySummary_tracksOngoingNextAndEndedHonestly() {
        List<TimetableEntryEntity> entries = Arrays.asList(
                entry(1, 1L, 1, "08:00", "09:00"), // ended
                entry(2, 2L, 1, "09:30", "10:30"), // ongoing
                entry(3, 3L, 1, "11:15", "12:15")  // upcoming (in 75 min at 10:00)
        );

        DaySummary summary = SmartTimetableEngine.computeTodaySummary(entries, names(), 600);
        assertEquals(3, summary.totalCount);
        assertEquals(1, summary.endedCount);
        assertEquals(1, summary.ongoingCount);
        assertEquals(1, summary.upcomingCount);
        assertNotNull(summary.ongoingSlot);
        assertEquals("Physics", summary.ongoingSlot.subjectName);
        assertNotNull(summary.nextClass);
        assertEquals("Algorithms", summary.nextClass.subjectName);
        assertEquals(75, summary.nextClass.minutesUntilStart);
        assertEquals("in 1h 15m", SmartTimetableEngine.formatCountdown(75));
    }

    @Test
    public void buildDaySchedule_flagsOverlappingClasses() {
        List<TimetableEntryEntity> entries = Arrays.asList(
                entry(1, 1L, 1, "10:00", "11:00"),
                entry(2, 2L, 1, "10:30", "11:30")
        );

        List<ScheduleSlot> slots = SmartTimetableEngine.buildDaySchedule(entries, names(), 615, true);
        assertEquals(2, slots.size());
        assertTrue(slots.get(0).hasOverlapConflict);
        assertTrue(slots.get(1).hasOverlapConflict);
    }

    @Test
    public void duplicateAndOverlapDetection_respectsExcludeId() {
        List<TimetableEntryEntity> existing = Collections.singletonList(
                entry(10, 1L, 1, "10:00", "11:00")
        );

        assertTrue(SmartTimetableEngine.isDuplicateEntry(1L, 1, "10:00", "11:00", existing, -1L));
        assertFalse(SmartTimetableEngine.isDuplicateEntry(1L, 1, "10:00", "11:00", existing, 10L));
        assertTrue(SmartTimetableEngine.hasAnyOverlap(1, "10:30", "11:30", existing, -1L));
        assertFalse(SmartTimetableEngine.hasAnyOverlap(1, "10:30", "11:30", existing, 10L));
        assertNull(SmartTimetableEngine.computeTodaySummary(Collections.emptyList(), names(), 600).nextClass);
    }
}
