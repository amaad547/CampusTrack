package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.domain.usecase.CampusSessionEngine;
import com.campustrack.app.domain.usecase.CampusSessionEngine.DailySummary;
import com.campustrack.app.domain.usecase.CampusSessionEngine.TransitionAction;
import com.campustrack.app.domain.usecase.CampusSessionEngine.TransitionResult;

import org.junit.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.concurrent.TimeUnit;

/**
 * Unit tests for {@link CampusSessionEngine}.
 */
public class CampusSessionEngineTest {

    @Test
    public void enter_withoutActiveSession_createsActiveSession() {
        long t0 = 1_700_000_000_000L;
        TransitionResult result = CampusSessionEngine.handleEnter(null, t0, EventSource.GEOFENCE);

        assertEquals(TransitionAction.INSERT_SESSION, result.action);
        assertEquals("INSIDE", result.campusStatus);
        assertNotNull(result.session);
        assertEquals(SessionStatus.ACTIVE, result.session.sessionStatus);
        assertEquals(t0, result.session.entryTimestamp);
        assertNull(result.session.exitTimestamp);
        assertNull(result.session.durationMillis);
    }

    @Test
    public void enter_withActiveSession_ignoresDuplicate() {
        long t0 = 1_700_000_000_000L;
        CampusSessionEntity active = new CampusSessionEntity(
                t0, null, null, SessionStatus.ACTIVE, EventSource.GEOFENCE,
                null, ReviewStatus.NONE, false, t0, t0
        );

        TransitionResult result = CampusSessionEngine.handleEnter(active, t0 + 60_000L, EventSource.GEOFENCE);
        assertEquals(TransitionAction.NO_OP_DUPLICATE_ENTER, result.action);
        assertEquals("INSIDE", result.campusStatus);
        assertEquals(t0, result.session.entryTimestamp);
    }

    @Test
    public void exit_withActiveSession_closesAsCompletedWithExactDuration() {
        long t0 = 1_700_000_000_000L;
        long duration = TimeUnit.HOURS.toMillis(3);
        CampusSessionEntity active = new CampusSessionEntity(
                t0, null, null, SessionStatus.ACTIVE, EventSource.GEOFENCE,
                null, ReviewStatus.NONE, false, t0, t0
        );

        TransitionResult result = CampusSessionEngine.handleExit(active, null, t0 + duration, EventSource.GEOFENCE);
        assertEquals(TransitionAction.UPDATE_SESSION, result.action);
        assertEquals("OUTSIDE", result.campusStatus);
        assertEquals(SessionStatus.COMPLETED, result.session.sessionStatus);
        assertEquals(ReviewStatus.NONE, result.session.reviewStatus);
        assertEquals(Long.valueOf(duration), result.session.durationMillis);
    }

    @Test
    public void exit_beforeEntryTimestamp_marksNeedsReviewWithoutFabricatedDuration() {
        long t0 = 1_700_000_000_000L;
        CampusSessionEntity active = new CampusSessionEntity(
                t0, null, null, SessionStatus.ACTIVE, EventSource.GEOFENCE,
                null, ReviewStatus.NONE, false, t0, t0
        );

        TransitionResult result = CampusSessionEngine.handleExit(active, null, t0 - 60_000L, EventSource.GEOFENCE);
        assertEquals(TransitionAction.UPDATE_SESSION, result.action);
        assertEquals(SessionStatus.NEEDS_REVIEW, result.session.sessionStatus);
        assertEquals(ReviewStatus.PENDING, result.session.reviewStatus);
        assertNull(result.session.durationMillis);
    }

    @Test
    public void exit_shortlyAfterCompleted_ignoresDuplicateExit() {
        long t0 = 1_700_000_000_000L;
        long exitTime = t0 + TimeUnit.HOURS.toMillis(2);
        CampusSessionEntity completed = new CampusSessionEntity(
                t0, exitTime, TimeUnit.HOURS.toMillis(2), SessionStatus.COMPLETED,
                EventSource.GEOFENCE, EventSource.GEOFENCE, ReviewStatus.NONE, false, t0, exitTime
        );

        TransitionResult result = CampusSessionEngine.handleExit(
                null, completed, exitTime + TimeUnit.MINUTES.toMillis(2), EventSource.GEOFENCE
        );
        assertEquals(TransitionAction.NO_OP_DUPLICATE_EXIT, result.action);
        assertEquals("OUTSIDE", result.campusStatus);
    }

    @Test
    public void exit_withoutActiveSession_createsNeedsReviewSessionWithNullDuration() {
        long t0 = 1_700_000_000_000L;
        TransitionResult result = CampusSessionEngine.handleExit(null, null, t0, EventSource.GEOFENCE);

        assertEquals(TransitionAction.INSERT_SESSION, result.action);
        assertEquals("OUTSIDE", result.campusStatus);
        assertNotNull(result.session);
        assertEquals(SessionStatus.NEEDS_REVIEW, result.session.sessionStatus);
        assertEquals(EventSource.UNKNOWN, result.session.entrySource);
        assertEquals(ReviewStatus.PENDING, result.session.reviewStatus);
        assertNull(result.session.durationMillis);
    }

    @Test
    public void isPotentiallyIncomplete_flagsStaleActiveSessionsOnly() {
        long t0 = 1_700_000_000_000L;
        CampusSessionEntity active = new CampusSessionEntity(
                t0, null, null, SessionStatus.ACTIVE, EventSource.GEOFENCE,
                null, ReviewStatus.NONE, false, t0, t0
        );

        assertFalse(CampusSessionEngine.isPotentiallyIncomplete(active, t0 + TimeUnit.HOURS.toMillis(4)));
        assertTrue(CampusSessionEngine.isPotentiallyIncomplete(active, t0 + TimeUnit.HOURS.toMillis(19)));

        active.sessionStatus = SessionStatus.COMPLETED;
        assertFalse(CampusSessionEngine.isPotentiallyIncomplete(active, t0 + TimeUnit.HOURS.toMillis(24)));
    }

    @Test
    public void computeDailySummary_aggregatesTodayHonestly() {
        long startOfDay = 1_700_000_000_000L;
        long endOfDay = startOfDay + TimeUnit.DAYS.toMillis(1);
        long now = startOfDay + TimeUnit.HOURS.toMillis(8);

        CampusSessionEntity morning = new CampusSessionEntity(
                startOfDay + TimeUnit.HOURS.toMillis(1),
                startOfDay + TimeUnit.HOURS.toMillis(3),
                TimeUnit.HOURS.toMillis(2),
                SessionStatus.COMPLETED, EventSource.GEOFENCE, EventSource.GEOFENCE,
                ReviewStatus.NONE, false, startOfDay, startOfDay
        );
        CampusSessionEntity afternoonActive = new CampusSessionEntity(
                startOfDay + TimeUnit.HOURS.toMillis(6),
                null, null,
                SessionStatus.ACTIVE, EventSource.GEOFENCE, null,
                ReviewStatus.NONE, false, startOfDay, startOfDay
        );
        CampusSessionEntity orphanExit = new CampusSessionEntity(
                startOfDay + TimeUnit.HOURS.toMillis(4),
                startOfDay + TimeUnit.HOURS.toMillis(4),
                null,
                SessionStatus.NEEDS_REVIEW, EventSource.UNKNOWN, EventSource.GEOFENCE,
                ReviewStatus.PENDING, false, startOfDay, startOfDay
        );

        DailySummary summary = CampusSessionEngine.computeDailySummary(
                Arrays.asList(afternoonActive, orphanExit, morning),
                startOfDay, endOfDay, now
        );

        assertEquals(2, summary.visitsToday); // orphan UNKNOWN entry not counted as a visit
        assertEquals(TimeUnit.HOURS.toMillis(2), summary.completedDurationMillis);
        assertEquals(TimeUnit.HOURS.toMillis(2), summary.activeElapsedMillis);
        assertTrue(summary.hasActiveSession);
        assertEquals(SessionStatus.ACTIVE, summary.currentSessionStatus);

        DailySummary empty = CampusSessionEngine.computeDailySummary(
                Collections.emptyList(), startOfDay, endOfDay, now
        );
        assertEquals(0, empty.visitsToday);
        assertFalse(empty.hasActiveSession);
        assertNull(empty.lastEntryTimestamp);
    }
}
