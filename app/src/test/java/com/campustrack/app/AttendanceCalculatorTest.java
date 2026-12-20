package com.campustrack.app;

import static org.junit.Assert.assertEquals;

import com.campustrack.app.domain.usecase.AttendanceCalculator;

import org.junit.Test;

/**
 * Unit tests for {@link AttendanceCalculator}.
 */
public class AttendanceCalculatorTest {

    @Test
    public void calculatePercentage_noClasses_returnsZero() {
        assertEquals(0.0, AttendanceCalculator.calculatePercentage(0, 0), 0.0001);
    }

    @Test
    public void calculatePercentage_mixedCounts_matchesExpected() {
        // 42 / (42 + 9) * 100 = 82.3529...
        assertEquals(82.3529, AttendanceCalculator.calculatePercentage(42, 9), 0.01);
    }

    @Test
    public void calculatePercentage_allPresent_returnsHundred() {
        assertEquals(100.0, AttendanceCalculator.calculatePercentage(10, 0), 0.0001);
    }

    @Test
    public void calculateClassesNeeded_alreadyAboveTarget_returnsZero() {
        assertEquals(0, AttendanceCalculator.calculateClassesNeeded(8, 2, 0.75));
    }

    @Test
    public void calculateClassesNeeded_belowTarget_calculatesCorrectly() {
        // 6 / 9 = 66.7%; need ceil((0.75*9 - 6)/0.25) = 3 more present classes
        assertEquals(3, AttendanceCalculator.calculateClassesNeeded(6, 3, 0.75));
        // 8 / 11 = 72.7%; need ceil((0.75*11 - 8)/0.25) = 1 more present class
        assertEquals(1, AttendanceCalculator.calculateClassesNeeded(8, 3, 0.75));
    }

    @Test
    public void calculateClassesNeeded_noClassesYet_returnsOne() {
        assertEquals(1, AttendanceCalculator.calculateClassesNeeded(0, 0, 0.75));
    }

    @Test
    public void calculateClassesNeeded_targetHundredWithAbsence_returnsUnreachable() {
        assertEquals(-1, AttendanceCalculator.calculateClassesNeeded(9, 1, 1.0));
    }

    @Test
    public void calculateClassesNeeded_targetHundredWithoutAbsence_returnsZero() {
        assertEquals(0, AttendanceCalculator.calculateClassesNeeded(5, 0, 1.0));
    }

    @Test
    public void calculateClassesCanMiss_aboveTarget_returnsExactMargin() {
        // 8 / 10 = 80% -> floor(8 / 0.75) - 10 = 10 - 10 = 0
        assertEquals(0, AttendanceCalculator.calculateClassesCanMiss(8, 2, 0.75));
        // 9 / 10 = 90% -> floor(9 / 0.75) - 10 = 12 - 10 = 2
        assertEquals(2, AttendanceCalculator.calculateClassesCanMiss(9, 1, 0.75));
    }

    @Test
    public void calculateClassesCanMiss_belowTargetOrEmpty_returnsZero() {
        assertEquals(0, AttendanceCalculator.calculateClassesCanMiss(6, 3, 0.75));
        assertEquals(0, AttendanceCalculator.calculateClassesCanMiss(0, 0, 0.75));
        assertEquals(0, AttendanceCalculator.calculateClassesCanMiss(5, 0, 1.0));
    }
}
