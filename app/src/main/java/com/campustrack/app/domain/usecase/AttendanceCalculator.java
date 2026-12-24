package com.campustrack.app.domain.usecase;

/**
 * Pure Java attendance calculations (zero Android framework dependencies).
 */
public final class AttendanceCalculator {

    private AttendanceCalculator() {
    }

    /**
     * Calculates attendance percentage as {@code present / (present + absent) * 100}.
     * Returns 0.0 when no counted classes exist.
     */
    public static double calculatePercentage(int present, int absent) {
        int counted = Math.max(0, present) + Math.max(0, absent);
        if (counted == 0) {
            return 0.0;
        }
        return (Math.max(0, present) * 100.0) / counted;
    }

    /**
     * Calculates the minimum number of consecutive additional PRESENT classes
     * required to reach {@code targetFraction} (e.g., 0.75 for 75%).
     *
     * <p>Returns 0 if the target is already met or if no classes are counted and target &lt;= 0.
     * Returns {@code -1} if the target is mathematically unreachable (e.g., target == 1.0 with
     * at least one existing absence).</p>
     */
    public static int calculateClassesNeeded(int present, int absent, double targetFraction) {
        int safePresent = Math.max(0, present);
        int safeAbsent = Math.max(0, absent);
        int counted = safePresent + safeAbsent;

        if (targetFraction <= 0.0) {
            return 0;
        }
        if (targetFraction >= 1.0) {
            if (safeAbsent > 0) {
                return -1; // Unreachable once any absence exists for 100% target
            }
            return counted == 0 ? 1 : 0;
        }

        if (counted > 0 && ((double) safePresent / counted) >= targetFraction) {
            return 0;
        }
        if (counted == 0) {
            return 1;
        }

        double raw = (targetFraction * counted - safePresent) / (1.0 - targetFraction);
        // Guard against IEEE-754 overshoot (e.g., 1.0 / (1.0 - 0.8) = 5.000000000000001)
        return (int) Math.max(0, Math.ceil(raw - 1e-9));
    }

    /**
     * Calculates the maximum number of consecutive future classes that can be missed
     * while remaining at or above {@code targetFraction} (e.g., 0.75 for 75%).
     *
     * <p>Returns 0 if already below target, no counted classes exist, or target &gt;= 1.0.</p>
     */
    public static int calculateClassesCanMiss(int present, int absent, double targetFraction) {
        int safePresent = Math.max(0, present);
        int safeAbsent = Math.max(0, absent);
        int counted = safePresent + safeAbsent;

        if (counted == 0 || targetFraction <= 0.0 || targetFraction >= 1.0) {
            return 0;
        }
        if (((double) safePresent / counted) < targetFraction) {
            return 0;
        }

        double maxTotal = Math.floor(safePresent / targetFraction);
        return (int) Math.max(0, maxTotal - counted);
    }
}
