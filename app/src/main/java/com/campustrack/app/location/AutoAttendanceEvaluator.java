package com.campustrack.app.location;

import android.annotation.SuppressLint;
import android.app.AlarmManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.database.sqlite.SQLiteConstraintException;
import android.location.Location;

import androidx.annotation.NonNull;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.SubjectAttendanceDao;
import com.campustrack.app.data.local.dao.SubjectDao;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine.Candidate;
import com.campustrack.app.notification.CampusNotificationHelper;
import com.google.android.gms.location.FusedLocationProviderClient;
import com.google.android.gms.location.LocationServices;
import com.google.android.gms.location.Priority;
import com.google.android.gms.tasks.CancellationTokenSource;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Coordinates Time + Location evaluation for opt-in smart automatic subject attendance.
 *
 * <p>Uses geofence entry events plus lightweight inexact periodic checks (15 min) and
 * foreground checks — never continuous GPS polling. Never fabricates location evidence
 * and never overwrites manual records.</p>
 */
public final class AutoAttendanceEvaluator {

    private static final int ALARM_REQUEST_CODE = 5001;
    private static final long CHECK_INTERVAL_MILLIS = AlarmManager.INTERVAL_FIFTEEN_MINUTES;

    private AutoAttendanceEvaluator() {
    }

    /**
     * Schedules an inexact periodic check while campus tracking is active.
     * Respects Doze and OEM battery optimization (not an exact alarm).
     */
    public static void schedulePeriodicCheck(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        PendingIntent pi = createCheckPendingIntent(appContext);
        long firstTrigger = System.currentTimeMillis() + CHECK_INTERVAL_MILLIS;
        alarmManager.setInexactRepeating(
                AlarmManager.RTC_WAKEUP,
                firstTrigger,
                CHECK_INTERVAL_MILLIS,
                pi
        );
    }

    public static void cancelPeriodicCheck(@NonNull Context context) {
        Context appContext = context.getApplicationContext();
        AlarmManager alarmManager = (AlarmManager) appContext.getSystemService(Context.ALARM_SERVICE);
        if (alarmManager == null) {
            return;
        }
        alarmManager.cancel(createCheckPendingIntent(appContext));
    }

    /**
     * Evaluates and marks eligible auto-attendance subjects immediately when campus
     * presence has ALREADY been verified (e.g., inside GeofenceReceiver ENTER event).
     * Must be called on a background thread.
     */
    public static void evaluateWithVerifiedPresenceSync(@NonNull Context appContext, long detectedAtMillis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(detectedAtMillis);
        int isoDay = getIsoDayOfWeek(cal);
        int minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        String classDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(detectedAtMillis));
        String timeLabel = new SimpleDateFormat("hh:mm a", Locale.getDefault()).format(new Date(detectedAtMillis));

        AppDatabase db = AppDatabase.getInstance(appContext);
        List<SubjectEntity> subjects = db.subjectDao().getActiveSubjectsSync();
        List<TimetableEntryEntity> dayEntries = db.timetableDao().getEntriesForDaySync(isoDay);
        List<SubjectAttendanceEntity> existingToday = db.subjectAttendanceDao().getByDateSync(classDate);

        List<Candidate> eligible = AutoAttendanceEngine.evaluateEligiblePeriods(
                isoDay, minutesOfDay, true, subjects, dayEntries, existingToday
        );
        if (eligible.isEmpty()) {
            return;
        }

        SubjectAttendanceDao attendanceDao = db.subjectAttendanceDao();
        SubjectDao subjectDao = db.subjectDao();

        for (Candidate candidate : eligible) {
            try {
                db.runInTransaction(() -> {
                    SubjectAttendanceEntity record = AutoAttendanceEngine.createAutoPresentRecord(
                            candidate, classDate, detectedAtMillis
                    );
                    attendanceDao.insert(record);
                    int counted = attendanceDao.countCountedForSubjectSync(candidate.subjectId);
                    int present = attendanceDao.countByStatusForSubjectSync(
                            candidate.subjectId, AttendanceStatus.PRESENT
                    );
                    subjectDao.updateCounts(candidate.subjectId, counted, present, detectedAtMillis);
                });
                CampusNotificationHelper.notifyAutoAttendanceMarked(
                        appContext, candidate.subjectId, candidate.subjectName, timeLabel
                );
            } catch (SQLiteConstraintException ignored) {
                // Duplicate prevented atomically by unique index.
            }
        }
    }

    /**
     * Performs a single one-shot location verification ONLY if tracking is enabled,
     * permissions and location services are available, and at least one auto-enabled
     * subject is currently in its scheduled class window.
     */
    @SuppressLint("MissingPermission")
    public static void verifyLocationAndEvaluate(@NonNull Context context) {
        final Context appContext = context.getApplicationContext();
        if (!GeofencePreferences.isTrackingEnabled(appContext)) {
            return;
        }
        if (!LocationPermissionHelper.hasFineLocationPermission(appContext)) {
            return;
        }
        if (!LocationPermissionHelper.isLocationServicesEnabled(appContext)) {
            return;
        }

        AppDatabase.databaseWriteExecutor.execute(() -> {
            long now = System.currentTimeMillis();
            Calendar cal = Calendar.getInstance();
            cal.setTimeInMillis(now);
            int isoDay = getIsoDayOfWeek(cal);
            int minutesOfDay = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
            String classDate = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date(now));

            AppDatabase db = AppDatabase.getInstance(appContext);
            CampusLocationEntity campus = db.campusLocationDao().getActiveLocationSync();
            if (campus == null) {
                return;
            }

            List<SubjectEntity> subjects = db.subjectDao().getActiveSubjectsSync();
            List<TimetableEntryEntity> dayEntries = db.timetableDao().getEntriesForDaySync(isoDay);
            List<SubjectAttendanceEntity> existing = db.subjectAttendanceDao().getByDateSync(classDate);

            List<Candidate> eligibleIfInside = AutoAttendanceEngine.evaluateEligiblePeriods(
                    isoDay, minutesOfDay, true, subjects, dayEntries, existing
            );
            if (eligibleIfInside.isEmpty()) {
                // No active auto-attendance class needs verification right now — avoid GPS wake-up!
                return;
            }

            FusedLocationProviderClient client = LocationServices.getFusedLocationProviderClient(appContext);
            CancellationTokenSource cts = new CancellationTokenSource();
            client.getCurrentLocation(Priority.PRIORITY_BALANCED_POWER_ACCURACY, cts.getToken())
                    .addOnSuccessListener((Location loc) -> {
                        if (loc == null) {
                            return;
                        }
                        boolean inside = AutoAttendanceEngine.isInsideGeofence(
                                loc.getLatitude(),
                                loc.getLongitude(),
                                campus.latitude,
                                campus.longitude,
                                campus.radiusMeters
                        );
                        if (inside) {
                            long verifiedAt = System.currentTimeMillis();
                            GeofencePreferences.setCampusStatus(
                                    appContext, GeofencePreferences.STATUS_INSIDE, verifiedAt
                            );
                            AppDatabase.databaseWriteExecutor.execute(() ->
                                    evaluateWithVerifiedPresenceSync(appContext, verifiedAt)
                            );
                        }
                    });
        });
    }

    private static PendingIntent createCheckPendingIntent(Context appContext) {
        Intent intent = new Intent(appContext, AutoAttendanceCheckReceiver.class);
        return PendingIntent.getBroadcast(
                appContext,
                ALARM_REQUEST_CODE,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE
        );
    }

    private static int getIsoDayOfWeek(Calendar cal) {
        int calDay = cal.get(Calendar.DAY_OF_WEEK);
        return calDay == Calendar.SUNDAY ? 7 : (calDay - 1);
    }
}
