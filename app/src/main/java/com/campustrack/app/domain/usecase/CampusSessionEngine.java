package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;

import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Pure-Java state machine and summary calculator for campus visit sessions.
 * Keeps all transition rules deterministic and unit-testable outside Android.
 *
 * <p>Never fabricates missing entry/exit timestamps or durations.</p>
 */
public final class CampusSessionEngine {

    /** Window within which a repeated EXIT after a COMPLETED session is treated as duplicate. */
    public static final long DUPLICATE_EXIT_WINDOW_MILLIS = TimeUnit.MINUTES.toMillis(5);

    /** Threshold after which an ACTIVE session may be flagged for user review (never auto-closed). */
    public static final long STALE_ACTIVE_THRESHOLD_MILLIS = TimeUnit.HOURS.toMillis(18);

    private CampusSessionEngine() {
    }

    public enum TransitionAction {
        INSERT_SESSION,
        UPDATE_SESSION,
        NO_OP_DUPLICATE_ENTER,
        NO_OP_DUPLICATE_EXIT
    }

    public static final class TransitionResult {
        @NonNull
        public final TransitionAction action;
        @Nullable
        public final CampusSessionEntity session;
        @NonNull
        public final String campusStatus;

        public TransitionResult(
                @NonNull TransitionAction action,
                @Nullable CampusSessionEntity session,
                @NonNull String campusStatus
        ) {
            this.action = action;
            this.session = session;
            this.campusStatus = campusStatus;
        }
    }

    public static final class DailySummary {
        public final int visitsToday;
        public final long completedDurationMillis;
        public final long activeElapsedMillis;
        public final boolean hasActiveSession;
        @Nullable
        public final Long lastEntryTimestamp;
        @Nullable
        public final Long lastExitTimestamp;
        @Nullable
        public final SessionStatus currentSessionStatus;

        public DailySummary(
                int visitsToday,
                long completedDurationMillis,
                long activeElapsedMillis,
                boolean hasActiveSession,
                @Nullable Long lastEntryTimestamp,
                @Nullable Long lastExitTimestamp,
                @Nullable SessionStatus currentSessionStatus
        ) {
            this.visitsToday = visitsToday;
            this.completedDurationMillis = completedDurationMillis;
            this.activeElapsedMillis = activeElapsedMillis;
            this.hasActiveSession = hasActiveSession;
            this.lastEntryTimestamp = lastEntryTimestamp;
            this.lastExitTimestamp = lastExitTimestamp;
            this.currentSessionStatus = currentSessionStatus;
        }

        public long getTotalDisplayDurationMillis() {
            return completedDurationMillis + activeElapsedMillis;
        }
    }

    @NonNull
    public static TransitionResult handleEnter(
            @Nullable CampusSessionEntity activeSession,
            long eventTimeMillis,
            @NonNull EventSource source
    ) {
        if (activeSession != null) {
            return new TransitionResult(
                    TransitionAction.NO_OP_DUPLICATE_ENTER,
                    activeSession,
                    "INSIDE"
            );
        }

        CampusSessionEntity created = new CampusSessionEntity(
                eventTimeMillis,
                null,
                null,
                SessionStatus.ACTIVE,
                source,
                null,
                ReviewStatus.NONE,
                false,
                eventTimeMillis,
                eventTimeMillis
        );
        return new TransitionResult(TransitionAction.INSERT_SESSION, created, "INSIDE");
    }

    @NonNull
    public static TransitionResult handleExit(
            @Nullable CampusSessionEntity activeSession,
            @Nullable CampusSessionEntity latestCompletedSession,
            long eventTimeMillis,
            @NonNull EventSource source
    ) {
        if (activeSession == null) {
            if (latestCompletedSession != null
                    && latestCompletedSession.exitTimestamp != null
                    && Math.abs(eventTimeMillis - latestCompletedSession.exitTimestamp) <= DUPLICATE_EXIT_WINDOW_MILLIS) {
                return new TransitionResult(
                        TransitionAction.NO_OP_DUPLICATE_EXIT,
                        latestCompletedSession,
                        "OUTSIDE"
                );
            }

            // Exit without a matching entry: record reviewable session without fabricating entry/duration.
            CampusSessionEntity reviewSession = new CampusSessionEntity(
                    eventTimeMillis,
                    eventTimeMillis,
                    null,
                    SessionStatus.NEEDS_REVIEW,
                    EventSource.UNKNOWN,
                    source,
                    ReviewStatus.PENDING,
                    false,
                    eventTimeMillis,
                    eventTimeMillis
            );
            return new TransitionResult(TransitionAction.INSERT_SESSION, reviewSession, "OUTSIDE");
        }

        activeSession.exitTimestamp = eventTimeMillis;
        activeSession.exitSource = source;
        activeSession.updatedAt = eventTimeMillis;

        if (eventTimeMillis >= activeSession.entryTimestamp) {
            activeSession.durationMillis = eventTimeMillis - activeSession.entryTimestamp;
            activeSession.sessionStatus = SessionStatus.COMPLETED;
            activeSession.reviewStatus = ReviewStatus.NONE;
        } else {
            // Out-of-order exit timestamp: never fabricate a negative or zero duration.
            activeSession.durationMillis = null;
            activeSession.sessionStatus = SessionStatus.NEEDS_REVIEW;
            activeSession.reviewStatus = ReviewStatus.PENDING;
        }

        return new TransitionResult(TransitionAction.UPDATE_SESSION, activeSession, "OUTSIDE");
    }

    /**
     * Returns true when an ACTIVE session has remained open longer than
     * {@link #STALE_ACTIVE_THRESHOLD_MILLIS} and should be highlighted for review.
     */
    public static boolean isPotentiallyIncomplete(@Nullable CampusSessionEntity session, long nowMillis) {
        return session != null
                && session.sessionStatus == SessionStatus.ACTIVE
                && (nowMillis - session.entryTimestamp) >= STALE_ACTIVE_THRESHOLD_MILLIS;
    }

    /**
     * Computes today's honest campus summary from persisted sessions.
     * Sessions with null duration (INCOMPLETE / NEEDS_REVIEW) contribute 0 ms.
     */
    @NonNull
    public static DailySummary computeDailySummary(
            @Nullable List<CampusSessionEntity> sessions,
            long startOfDayMillis,
            long endOfDayMillis,
            long nowMillis
    ) {
        if (sessions == null || sessions.isEmpty()) {
            return new DailySummary(0, 0L, 0L, false, null, null, null);
        }

        int visitsToday = 0;
        long completedMillis = 0L;
        long activeElapsedMillis = 0L;
        boolean hasActive = false;
        Long lastEntry = null;
        Long lastExit = null;
        SessionStatus latestStatus = null;

        for (CampusSessionEntity s : sessions) {
            if (latestStatus == null) {
                latestStatus = s.sessionStatus;
            }
            if (lastEntry == null || s.entryTimestamp > lastEntry) {
                if (s.entrySource != EventSource.UNKNOWN) {
                    lastEntry = s.entryTimestamp;
                }
            }
            if (s.exitTimestamp != null && (lastExit == null || s.exitTimestamp > lastExit)) {
                lastExit = s.exitTimestamp;
            }
            if (s.sessionStatus == SessionStatus.ACTIVE && !hasActive) {
                hasActive = true;
                if (nowMillis > s.entryTimestamp) {
                    activeElapsedMillis = nowMillis - s.entryTimestamp;
                }
            }

            boolean enteredToday = s.entryTimestamp >= startOfDayMillis && s.entryTimestamp < endOfDayMillis;
            if (enteredToday && s.entrySource != EventSource.UNKNOWN) {
                visitsToday++;
            }
            if (enteredToday && s.sessionStatus == SessionStatus.COMPLETED && s.durationMillis != null) {
                completedMillis += s.durationMillis;
            }
        }

        return new DailySummary(
                visitsToday,
                completedMillis,
                activeElapsedMillis,
                hasActive,
                lastEntry,
                lastExit,
                latestStatus
        );
    }
}
