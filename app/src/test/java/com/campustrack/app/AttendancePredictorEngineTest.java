package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionResult;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionStatus;

import org.junit.Test;

import java.util.Arrays;

/**
 * Unit tests covering all Attendance Predictor scenarios.
 */
public class AttendancePredictorEngineTest {

    @Test
    public void scenario1_12of20_at75_needs12Classes() {
        PredictionResult r = AttendancePredictorEngine.predict(12, 8, 75);
        assertEquals(PredictionStatus.BELOW_TARGET, r.status);
        assertEquals(12, r.requiredClasses);
        assertEquals(0, r.canMissClasses);
        assertEquals(60.0, r.currentPercentage, 0.01);
        assertEquals(75.0, r.projectedPercentage, 0.01);
    }

    @Test
    public void scenario2_15of20_at75_targetAchievedExactly() {
        PredictionResult r = AttendancePredictorEngine.predict(15, 5, 75);
        assertEquals(PredictionStatus.ON_TARGET, r.status);
        assertEquals(0, r.requiredClasses);
        assertEquals(0, r.canMissClasses);
        assertEquals(75.0, r.currentPercentage, 0.01);
    }

    @Test
    public void scenario3_18of20_at75_canMiss4Classes() {
        PredictionResult r = AttendancePredictorEngine.predict(18, 2, 75);
        assertEquals(PredictionStatus.ON_TARGET, r.status);
        assertEquals(0, r.requiredClasses);
        assertEquals(4, r.canMissClasses);
        assertEquals(90.0, r.currentPercentage, 0.01);
    }

    @Test
    public void scenario4_0of0_noRecordsAvailable() {
        PredictionResult r = AttendancePredictorEngine.predict(0, 0, 75);
        assertEquals(PredictionStatus.NO_RECORDS, r.status);
        assertEquals(0, r.totalConducted);
        assertEquals(0, r.requiredClasses);
        assertEquals(0, r.canMissClasses);
    }

    @Test
    public void scenario5_0of20_at75_needs60Classes() {
        // ceil((0.75 * 20 - 0) / 0.25) = ceil(15 / 0.25) = 60
        PredictionResult r = AttendancePredictorEngine.predict(0, 20, 75);
        assertEquals(PredictionStatus.BELOW_TARGET, r.status);
        assertEquals(60, r.requiredClasses);
        assertEquals(75.0, r.projectedPercentage, 0.01);
    }

    @Test
    public void scenario7_targetChangedTo80_updatesPrediction() {
        // 15/20 = 75% -> at 80%, need ceil((0.80 * 20 - 15) / 0.20) = ceil(1 / 0.20) = 5
        PredictionResult r = AttendancePredictorEngine.predict(15, 5, 80);
        assertEquals(PredictionStatus.BELOW_TARGET, r.status);
        assertEquals(5, r.requiredClasses);
        assertEquals(80.0, r.projectedPercentage, 0.01);
    }

    @Test
    public void unreachableTarget100WithAbsence() {
        PredictionResult r = AttendancePredictorEngine.predict(9, 1, 100);
        assertEquals(PredictionStatus.UNREACHABLE, r.status);
        assertEquals(-1, r.requiredClasses);
        assertEquals(0, r.canMissClasses);
    }

    @Test
    public void overallAndSubjectPredictionsCalculatedSeparately() {
        SubjectEntity s1 = new SubjectEntity("Math", "M1", 20, 18, false, 0L, 0L); // 90%
        SubjectEntity s2 = new SubjectEntity("Physics", "P1", 20, 12, false, 0L, 0L); // 60%

        PredictionResult overall = AttendancePredictorEngine.predictOverall(Arrays.asList(s1, s2), 75);
        assertEquals(30, overall.present);
        assertEquals(40, overall.totalConducted);
        assertEquals(PredictionStatus.ON_TARGET, overall.status);
        assertTrue(overall.currentPercentage == 75.0);
    }
}
