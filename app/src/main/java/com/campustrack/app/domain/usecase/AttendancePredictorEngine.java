package com.campustrack.app.domain.usecase;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.entity.SubjectEntity;

import java.util.List;

/**
 * Pure-Java attendance predictor reusing {@link AttendanceCalculator}.
 * Read-only: never modifies or fabricates attendance records.
 */
public final class AttendancePredictorEngine {

    private AttendancePredictorEngine() {
    }

    public enum PredictionStatus {
        NO_RECORDS,
        ON_TARGET,
        BELOW_TARGET,
        UNREACHABLE
    }

    public static final class PredictionResult {
        public final int present;
        public final int absent;
        public final int totalConducted;
        public final int targetPercent;
        public final double currentPercentage;
        @NonNull
        public final PredictionStatus status;
        /** Consecutive upcoming PRESENT classes needed (0 if on target, -1 if unreachable). */
        public final int requiredClasses;
        /** Maximum consecutive future classes that can be missed while staying >= target. */
        public final int canMissClasses;
        /** Projected attendance percentage after attending {@code requiredClasses}. */
        public final double projectedPercentage;

        public PredictionResult(
                int present,
                int absent,
                int totalConducted,
                int targetPercent,
                double currentPercentage,
                @NonNull PredictionStatus status,
                int requiredClasses,
                int canMissClasses,
                double projectedPercentage
        ) {
            this.present = present;
            this.absent = absent;
            this.totalConducted = totalConducted;
            this.targetPercent = targetPercent;
            this.currentPercentage = currentPercentage;
            this.status = status;
            this.requiredClasses = requiredClasses;
            this.canMissClasses = canMissClasses;
            this.projectedPercentage = projectedPercentage;
        }
    }

    @NonNull
    public static PredictionResult predict(int present, int absent, int targetPercent) {
        int safePresent = Math.max(0, present);
        int safeAbsent = Math.max(0, absent);
        int total = safePresent + safeAbsent;
        int clampedTarget = Math.max(1, Math.min(100, targetPercent));
        double targetFraction = clampedTarget / 100.0;

        if (total == 0) {
            return new PredictionResult(
                    0, 0, 0, clampedTarget, 0.0,
                    PredictionStatus.NO_RECORDS, 0, 0, 0.0
            );
        }

        double currentPct = AttendanceCalculator.calculatePercentage(safePresent, safeAbsent);
        boolean meetsTarget = (safePresent * 100L) >= ((long) clampedTarget * total);

        if (meetsTarget) {
            int canMiss = AttendanceCalculator.calculateClassesCanMiss(safePresent, safeAbsent, targetFraction);
            return new PredictionResult(
                    safePresent, safeAbsent, total, clampedTarget, currentPct,
                    PredictionStatus.ON_TARGET, 0, canMiss, currentPct
            );
        }

        int required = AttendanceCalculator.calculateClassesNeeded(safePresent, safeAbsent, targetFraction);
        if (required < 0) {
            return new PredictionResult(
                    safePresent, safeAbsent, total, clampedTarget, currentPct,
                    PredictionStatus.UNREACHABLE, -1, 0, currentPct
            );
        }

        double projectedPct = AttendanceCalculator.calculatePercentage(safePresent + required, safeAbsent);
        return new PredictionResult(
                safePresent, safeAbsent, total, clampedTarget, currentPct,
                PredictionStatus.BELOW_TARGET, required, 0, projectedPct
        );
    }

    @NonNull
    public static PredictionResult predictOverall(@Nullable List<SubjectEntity> subjects, int targetPercent) {
        if (subjects == null || subjects.isEmpty()) {
            return predict(0, 0, targetPercent);
        }
        int totalPresent = 0;
        int totalConducted = 0;
        for (SubjectEntity s : subjects) {
            totalPresent += Math.max(0, s.attendedClasses);
            totalConducted += Math.max(0, s.totalClasses);
        }
        int totalAbsent = Math.max(0, totalConducted - totalPresent);
        return predict(totalPresent, totalAbsent, targetPercent);
    }
}
