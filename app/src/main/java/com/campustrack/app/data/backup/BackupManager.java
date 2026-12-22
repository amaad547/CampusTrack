package com.campustrack.app.data.backup;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.local.entity.UserProfileEntity;
import com.campustrack.app.data.preferences.BackupPreferences;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.data.preferences.NotificationPreferences;
import com.campustrack.app.data.preferences.ThemePreferences;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.location.GeofenceManager;
import com.campustrack.app.location.LocationPermissionHelper;

import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Offline, versioned JSON Backup & Restore manager for CampusTrack.
 *
 * <p>Uses Android Storage Access Framework (no broad storage permissions),
 * SHA-256 checksum validation, foreign-key referential checks, an internal safety
 * snapshot before restoring, and a single atomic Room transaction so a failed
 * restore never leaves the database partially modified.</p>
 */
public final class BackupManager {

    public static final int SUPPORTED_FORMAT_VERSION = 1;
    public static final int CURRENT_SCHEMA_VERSION = 3;
    public static final String EXPECTED_APP_NAME = "CampusTrack";
    private static final String SAFETY_BACKUP_FILE = "last_safety_backup.json";
    private static final int MAX_BACKUP_FILE_BYTES = 10 * 1024 * 1024; // 10 MB safety cap

    private BackupManager() {
    }

    public static final class BackupPreview {
        public final long createdAt;
        @NonNull
        public final String appVersion;
        public final int formatVersion;
        public final int schemaVersion;
        public final int subjectCount;
        public final int attendanceCount;
        public final int timetableCount;
        public final int campusLocationCount;
        public final int campusSessionCount;
        public final boolean hasProfile;
        @NonNull
        final JSONObject dataObject;

        BackupPreview(
                long createdAt,
                @NonNull String appVersion,
                int formatVersion,
                int schemaVersion,
                int subjectCount,
                int attendanceCount,
                int timetableCount,
                int campusLocationCount,
                int campusSessionCount,
                boolean hasProfile,
                @NonNull JSONObject dataObject
        ) {
            this.createdAt = createdAt;
            this.appVersion = appVersion;
            this.formatVersion = formatVersion;
            this.schemaVersion = schemaVersion;
            this.subjectCount = subjectCount;
            this.attendanceCount = attendanceCount;
            this.timetableCount = timetableCount;
            this.campusLocationCount = campusLocationCount;
            this.campusSessionCount = campusSessionCount;
            this.hasProfile = hasProfile;
            this.dataObject = dataObject;
        }
    }

    public interface ExportCallback {
        void onSuccess(@NonNull String fileName, long sizeBytes);
        void onError(@NonNull String message);
    }

    public interface ValidateCallback {
        void onValid(@NonNull BackupPreview preview);
        void onInvalid(@NonNull String errorMessage);
    }

    public interface RestoreCallback {
        void onSuccess();
        void onError(@NonNull String errorMessage);
    }

    @NonNull
    public static String suggestedBackupFileName() {
        String date = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        return "CampusTrack_Backup_" + date + ".json";
    }

    /**
     * Computes lowercase SHA-256 hex digest of a UTF-8 string.
     */
    @NonNull
    public static String computeSha256(@NonNull String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                String h = Integer.toHexString(0xff & b);
                if (h.length() == 1) {
                    hex.append('0');
                }
                hex.append(h);
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }

    public static void exportBackupToUri(
            @NonNull Context context,
            @NonNull Uri destinationUri,
            @NonNull ExportCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                String json = createBackupJsonSync(appContext);
                byte[] bytes = json.getBytes(StandardCharsets.UTF_8);

                OutputStream out = appContext.getContentResolver().openOutputStream(destinationUri, "wt");
                if (out == null) {
                    callback.onError("Could not open selected destination file.");
                    return;
                }
                try (OutputStream stream = out) {
                    stream.write(bytes);
                    stream.flush();
                }

                String fileName = queryDisplayName(appContext, destinationUri);
                if (fileName == null || fileName.trim().isEmpty()) {
                    fileName = suggestedBackupFileName();
                }
                BackupPreferences.recordBackup(appContext, System.currentTimeMillis(), fileName, bytes.length, "Success");
                callback.onSuccess(fileName, bytes.length);
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Failed to create backup.";
                BackupPreferences.recordBackup(appContext, System.currentTimeMillis(), suggestedBackupFileName(), -1L, "Failed");
                callback.onError(msg);
            }
        });
    }

    public static void readAndValidateBackup(
            @NonNull Context context,
            @NonNull Uri sourceUri,
            @NonNull ValidateCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                InputStream in = appContext.getContentResolver().openInputStream(sourceUri);
                if (in == null) {
                    callback.onInvalid("Could not read selected backup file.");
                    return;
                }
                String rawJson;
                try (InputStream stream = in) {
                    rawJson = readAllUtf8(stream);
                }
                BackupPreview preview = parseAndValidateJson(rawJson);
                callback.onValid(preview);
            } catch (IllegalArgumentException e) {
                callback.onInvalid(e.getMessage() != null ? e.getMessage() : "Invalid backup file.");
            } catch (Exception e) {
                callback.onInvalid("Could not parse backup file. Make sure it is a valid CampusTrack JSON backup.");
            }
        });
    }

    /**
     * Atomically restores a validated backup inside a single Room transaction.
     * Creates an internal safety snapshot first. Never triggers auto-attendance marking.
     */
    public static void restoreBackup(
            @NonNull Context context,
            @NonNull BackupPreview preview,
            @NonNull RestoreCallback callback
    ) {
        final Context appContext = context.getApplicationContext();
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                // 1. Write an internal safety backup before touching any table
                writeSafetyBackupSync(appContext);

                // 2. Parse entities strictly before entering the transaction
                JSONObject data = preview.dataObject;
                UserProfileEntity profile = parseProfile(data.optJSONObject("userProfile"));
                List<SubjectEntity> subjects = parseSubjects(data.optJSONArray("subjects"));
                List<TimetableEntryEntity> timetable = parseTimetable(data.optJSONArray("timetableEntries"));
                List<SubjectAttendanceEntity> attendance = parseAttendance(data.optJSONArray("subjectAttendance"));
                List<CampusLocationEntity> locations = parseCampusLocations(data.optJSONArray("campusLocations"));
                List<CampusSessionEntity> sessions = parseCampusSessions(data.optJSONArray("campusSessions"));
                JSONObject settings = data.optJSONObject("settings");

                // 3. Re-validate foreign-key referential integrity & duplicate constraints
                validateIntegrity(subjects, timetable, attendance, locations, sessions);

                // 4. Atomic transaction: if any insert fails, SQLite rolls everything back cleanly
                AppDatabase db = AppDatabase.getInstance(appContext);
                db.runInTransaction(() -> {
                    db.subjectAttendanceDao().deleteAll();
                    db.timetableDao().deleteAll();
                    db.subjectDao().deleteAll();
                    db.campusSessionDao().deleteAll();
                    db.campusLocationDao().deleteAll();
                    db.userProfileDao().deleteAll();

                    if (profile != null) {
                        db.userProfileDao().upsert(profile);
                    }
                    for (SubjectEntity s : subjects) {
                        db.subjectDao().insert(s);
                    }
                    for (TimetableEntryEntity t : timetable) {
                        db.timetableDao().insert(t);
                    }
                    for (SubjectAttendanceEntity a : attendance) {
                        db.subjectAttendanceDao().insert(a);
                    }
                    for (CampusLocationEntity loc : locations) {
                        db.campusLocationDao().insert(loc);
                    }
                    for (CampusSessionEntity cs : sessions) {
                        db.campusSessionDao().insert(cs);
                    }
                });

                // 5. Restore settings strictly AFTER database transaction succeeds
                if (settings != null) {
                    applyRestoredSettings(appContext, settings);
                }

                // 6. Safely re-register active campus geofence if enabled and permitted
                if (GeofencePreferences.isTrackingEnabled(appContext)
                        && LocationPermissionHelper.hasFineLocationPermission(appContext)) {
                    CampusLocationEntity active = db.campusLocationDao().getActiveLocationSync();
                    if (active != null) {
                        new GeofenceManager(appContext).registerCampusGeofence(
                                active,
                                new GeofenceManager.RegistrationCallback() {
                                    @Override
                                    public void onSuccess() { }

                                    @Override
                                    public void onError(String message) { }
                                }
                        );
                    }
                }

                callback.onSuccess();
            } catch (Exception e) {
                String msg = e.getMessage() != null ? e.getMessage() : "Restore failed. Existing data was preserved.";
                callback.onError(msg);
            }
        });
    }

    @NonNull
    static String createBackupJsonSync(@NonNull Context appContext) throws JSONException {
        AppDatabase db = AppDatabase.getInstance(appContext);

        JSONObject data = new JSONObject();

        // User profile
        UserProfileEntity profile = db.userProfileDao().getProfileSync();
        if (profile != null) {
            JSONObject p = new JSONObject();
            p.put("fullName", profile.fullName);
            p.put("collegeName", profile.collegeName);
            p.put("courseBranch", profile.courseBranch);
            p.put("currentSemester", profile.currentSemester);
            p.put("studentId", profile.studentId != null ? profile.studentId : JSONObject.NULL);
            p.put("email", profile.email != null ? profile.email : JSONObject.NULL);
            p.put("updatedAt", profile.updatedAt);
            data.put("userProfile", p);
        } else {
            data.put("userProfile", JSONObject.NULL);
        }

        // Subjects
        JSONArray subjectsArr = new JSONArray();
        for (SubjectEntity s : db.subjectDao().getAllSubjectsSync()) {
            JSONObject o = new JSONObject();
            o.put("id", s.id);
            o.put("name", s.name);
            o.put("code", s.code != null ? s.code : JSONObject.NULL);
            o.put("totalClasses", s.totalClasses);
            o.put("attendedClasses", s.attendedClasses);
            o.put("isArchived", s.isArchived);
            o.put("autoAttendanceEnabled", s.autoAttendanceEnabled);
            o.put("createdAt", s.createdAt);
            o.put("updatedAt", s.updatedAt);
            subjectsArr.put(o);
        }
        data.put("subjects", subjectsArr);

        // Timetable entries
        JSONArray timetableArr = new JSONArray();
        for (TimetableEntryEntity t : db.timetableDao().getAllEntriesSync()) {
            JSONObject o = new JSONObject();
            o.put("id", t.id);
            o.put("subjectId", t.subjectId);
            o.put("dayOfWeek", t.dayOfWeek);
            o.put("startTime", t.startTime);
            o.put("endTime", t.endTime);
            o.put("periodLabel", t.periodLabel != null ? t.periodLabel : JSONObject.NULL);
            o.put("createdAt", t.createdAt);
            o.put("updatedAt", t.updatedAt);
            timetableArr.put(o);
        }
        data.put("timetableEntries", timetableArr);

        // Subject attendance records
        JSONArray attArr = new JSONArray();
        for (SubjectAttendanceEntity a : db.subjectAttendanceDao().getAllSync()) {
            JSONObject o = new JSONObject();
            o.put("id", a.id);
            o.put("subjectId", a.subjectId);
            o.put("timetableEntryId", a.timetableEntryId != null ? a.timetableEntryId : JSONObject.NULL);
            o.put("classDate", a.classDate);
            o.put("periodSlot", a.periodSlot);
            o.put("status", a.status.name());
            o.put("source", a.source.name());
            o.put("notes", a.notes != null ? a.notes : JSONObject.NULL);
            o.put("manuallyEdited", a.manuallyEdited);
            o.put("markedTimestamp", a.markedTimestamp != null ? a.markedTimestamp : JSONObject.NULL);
            o.put("originalSource", a.originalSource != null ? a.originalSource.name() : JSONObject.NULL);
            o.put("correctionReason", a.correctionReason != null ? a.correctionReason : JSONObject.NULL);
            o.put("createdAt", a.createdAt);
            o.put("updatedAt", a.updatedAt);
            attArr.put(o);
        }
        data.put("subjectAttendance", attArr);

        // Campus locations
        JSONArray locArr = new JSONArray();
        for (CampusLocationEntity loc : db.campusLocationDao().getAllLocationsSync()) {
            JSONObject o = new JSONObject();
            o.put("id", loc.id);
            o.put("name", loc.name);
            o.put("latitude", loc.latitude);
            o.put("longitude", loc.longitude);
            o.put("radiusMeters", loc.radiusMeters);
            o.put("isActive", loc.isActive);
            o.put("createdAt", loc.createdAt);
            o.put("updatedAt", loc.updatedAt);
            locArr.put(o);
        }
        data.put("campusLocations", locArr);

        // Campus sessions
        JSONArray sessArr = new JSONArray();
        for (CampusSessionEntity cs : db.campusSessionDao().getAllSessionsSync()) {
            JSONObject o = new JSONObject();
            o.put("id", cs.id);
            o.put("entryTimestamp", cs.entryTimestamp);
            o.put("exitTimestamp", cs.exitTimestamp != null ? cs.exitTimestamp : JSONObject.NULL);
            o.put("durationMillis", cs.durationMillis != null ? cs.durationMillis : JSONObject.NULL);
            o.put("sessionStatus", cs.sessionStatus.name());
            o.put("entrySource", cs.entrySource.name());
            o.put("exitSource", cs.exitSource != null ? cs.exitSource.name() : JSONObject.NULL);
            o.put("reviewStatus", cs.reviewStatus.name());
            o.put("manuallyEdited", cs.manuallyEdited);
            o.put("createdAt", cs.createdAt);
            o.put("updatedAt", cs.updatedAt);
            sessArr.put(o);
        }
        data.put("campusSessions", sessArr);

        // Safe application settings
        JSONObject settings = new JSONObject();
        settings.put("themeMode", ThemePreferences.getThemeMode(appContext));
        settings.put("trackingEnabled", GeofencePreferences.isTrackingEnabled(appContext));
        settings.put("entryExitAlerts", NotificationPreferences.areEntryExitAlertsEnabled(appContext));
        settings.put("reviewAlerts", NotificationPreferences.areReviewAlertsEnabled(appContext));
        settings.put("lowAttendanceAlerts", NotificationPreferences.areLowAttendanceAlertsEnabled(appContext));
        settings.put("attendanceReminders", NotificationPreferences.areAttendanceRemindersEnabled(appContext));
        settings.put("autoAttendanceAlerts", NotificationPreferences.areAutoAttendanceAlertsEnabled(appContext));
        data.put("settings", settings);

        String dataString = data.toString();
        String checksum = computeSha256(dataString);

        JSONObject root = new JSONObject();
        root.put("backupFormatVersion", SUPPORTED_FORMAT_VERSION);
        root.put("appName", EXPECTED_APP_NAME);
        root.put("appVersion", getAppVersionName(appContext));
        root.put("databaseSchemaVersion", CURRENT_SCHEMA_VERSION);
        root.put("createdAt", System.currentTimeMillis());
        root.put("checksum", checksum);
        root.put("data", data);

        return root.toString(2);
    }

    @NonNull
    private static BackupPreview parseAndValidateJson(@NonNull String rawJson) throws JSONException {
        if (rawJson.trim().isEmpty()) {
            throw new IllegalArgumentException("Backup file is empty.");
        }
        JSONObject root = new JSONObject(rawJson);

        String appName = root.optString("appName", "");
        if (!EXPECTED_APP_NAME.equals(appName)) {
            throw new IllegalArgumentException("This file is not a valid CampusTrack backup.");
        }

        int formatVersion = root.optInt("backupFormatVersion", -1);
        if (formatVersion <= 0 || formatVersion > SUPPORTED_FORMAT_VERSION) {
            throw new IllegalArgumentException(
                    "Unsupported backup format version (" + formatVersion + "). Please update CampusTrack."
            );
        }

        int schemaVersion = root.optInt("databaseSchemaVersion", -1);
        if (schemaVersion <= 0 || schemaVersion > CURRENT_SCHEMA_VERSION) {
            throw new IllegalArgumentException(
                    "Backup database schema version (" + schemaVersion + ") is newer than this app supports."
            );
        }

        String expectedChecksum = root.optString("checksum", "");
        JSONObject data = root.optJSONObject("data");
        if (data == null || expectedChecksum.isEmpty()) {
            throw new IllegalArgumentException("Backup file is missing required data or integrity checksum.");
        }

        String actualChecksum = computeSha256(data.toString());
        if (!expectedChecksum.equalsIgnoreCase(actualChecksum)) {
            throw new IllegalArgumentException("Backup integrity check failed. The file may be corrupted or modified.");
        }

        // Pre-validate ALL entities, enums, referential integrity, and duplicate IDs before preview
        UserProfileEntity profile = parseProfile(data.optJSONObject("userProfile"));
        List<SubjectEntity> subjects = parseSubjects(data.optJSONArray("subjects"));
        List<TimetableEntryEntity> timetable = parseTimetable(data.optJSONArray("timetableEntries"));
        List<SubjectAttendanceEntity> attendance = parseAttendance(data.optJSONArray("subjectAttendance"));
        List<CampusLocationEntity> locations = parseCampusLocations(data.optJSONArray("campusLocations"));
        List<CampusSessionEntity> sessions = parseCampusSessions(data.optJSONArray("campusSessions"));
        validateIntegrity(subjects, timetable, attendance, locations, sessions);

        return new BackupPreview(
                root.optLong("createdAt", 0L),
                root.optString("appVersion", "1.0"),
                formatVersion,
                schemaVersion,
                subjects.size(),
                attendance.size(),
                timetable.size(),
                locations.size(),
                sessions.size(),
                profile != null,
                data
        );
    }

    private static void validateIntegrity(
            List<SubjectEntity> subjects,
            List<TimetableEntryEntity> timetable,
            List<SubjectAttendanceEntity> attendance,
            List<CampusLocationEntity> locations,
            List<CampusSessionEntity> sessions
    ) {
        Set<Long> subjectIds = new HashSet<>();
        for (SubjectEntity s : subjects) {
            if (!subjectIds.add(s.id)) {
                throw new IllegalArgumentException("Backup contains duplicate subject ID: " + s.id);
            }
        }
        Set<Long> timetableIds = new HashSet<>();
        for (TimetableEntryEntity t : timetable) {
            if (!subjectIds.contains(t.subjectId)) {
                throw new IllegalArgumentException("Backup contains timetable entry referencing missing subject.");
            }
            if (!timetableIds.add(t.id)) {
                throw new IllegalArgumentException("Backup contains duplicate timetable ID: " + t.id);
            }
        }
        Set<Long> attendanceIds = new HashSet<>();
        Set<String> uniqueOccurrences = new HashSet<>();
        for (SubjectAttendanceEntity a : attendance) {
            if (!subjectIds.contains(a.subjectId)) {
                throw new IllegalArgumentException("Backup contains attendance record referencing missing subject.");
            }
            if (!attendanceIds.add(a.id)) {
                throw new IllegalArgumentException("Backup contains duplicate attendance ID: " + a.id);
            }
            if (a.timetableEntryId != null && !timetableIds.contains(a.timetableEntryId)) {
                a.timetableEntryId = null;
            }
            String key = a.subjectId + "|" + a.classDate + "|" + a.periodSlot;
            if (!uniqueOccurrences.add(key)) {
                throw new IllegalArgumentException("Backup contains duplicate attendance record on " + a.classDate);
            }
        }
        Set<Long> locationIds = new HashSet<>();
        for (CampusLocationEntity loc : locations) {
            if (!locationIds.add(loc.id)) {
                throw new IllegalArgumentException("Backup contains duplicate campus location ID: " + loc.id);
            }
        }
        Set<Long> sessionIds = new HashSet<>();
        for (CampusSessionEntity cs : sessions) {
            if (!sessionIds.add(cs.id)) {
                throw new IllegalArgumentException("Backup contains duplicate campus session ID: " + cs.id);
            }
        }
    }

    @Nullable
    private static UserProfileEntity parseProfile(@Nullable JSONObject o) {
        if (o == null) {
            return null;
        }
        String fullName = o.optString("fullName", "").trim();
        String college = o.optString("collegeName", "").trim();
        String course = o.optString("courseBranch", "").trim();
        String sem = o.optString("currentSemester", "").trim();
        if (fullName.isEmpty() || college.isEmpty() || course.isEmpty() || sem.isEmpty()) {
            return null;
        }
        return new UserProfileEntity(
                fullName,
                college,
                course,
                sem,
                optNullableString(o, "studentId"),
                optNullableString(o, "email"),
                o.optLong("updatedAt", System.currentTimeMillis())
        );
    }

    private static List<SubjectEntity> parseSubjects(@Nullable JSONArray arr) throws JSONException {
        List<SubjectEntity> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            SubjectEntity s = new SubjectEntity(
                    o.getString("name"),
                    optNullableString(o, "code"),
                    o.optInt("totalClasses", 0),
                    o.optInt("attendedClasses", 0),
                    o.optBoolean("isArchived", false),
                    o.optBoolean("autoAttendanceEnabled", false),
                    o.optLong("createdAt", System.currentTimeMillis()),
                    o.optLong("updatedAt", System.currentTimeMillis())
            );
            s.id = o.getLong("id");
            list.add(s);
        }
        return list;
    }

    private static List<TimetableEntryEntity> parseTimetable(@Nullable JSONArray arr) throws JSONException {
        List<TimetableEntryEntity> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            TimetableEntryEntity t = new TimetableEntryEntity(
                    o.getLong("subjectId"),
                    o.getInt("dayOfWeek"),
                    o.getString("startTime"),
                    o.getString("endTime"),
                    optNullableString(o, "periodLabel"),
                    o.optLong("createdAt", System.currentTimeMillis()),
                    o.optLong("updatedAt", System.currentTimeMillis())
            );
            t.id = o.getLong("id");
            list.add(t);
        }
        return list;
    }

    private static List<SubjectAttendanceEntity> parseAttendance(@Nullable JSONArray arr) throws JSONException {
        List<SubjectAttendanceEntity> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            SubjectAttendanceEntity a = new SubjectAttendanceEntity(
                    o.getLong("subjectId"),
                    o.isNull("timetableEntryId") ? null : o.getLong("timetableEntryId"),
                    o.getString("classDate"),
                    o.optInt("periodSlot", 0),
                    AttendanceStatus.valueOf(o.getString("status")),
                    parseEventSource(o.optString("source", "USER_ENTERED")),
                    optNullableString(o, "notes"),
                    o.optBoolean("manuallyEdited", false),
                    o.optLong("createdAt", System.currentTimeMillis()),
                    o.optLong("updatedAt", System.currentTimeMillis())
            );
            a.id = o.getLong("id");
            a.markedTimestamp = o.isNull("markedTimestamp") ? null : o.getLong("markedTimestamp");
            String orig = optNullableString(o, "originalSource");
            a.originalSource = orig != null ? parseEventSource(orig) : a.source;
            a.correctionReason = optNullableString(o, "correctionReason");
            list.add(a);
        }
        return list;
    }

    private static List<CampusLocationEntity> parseCampusLocations(@Nullable JSONArray arr) throws JSONException {
        List<CampusLocationEntity> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            CampusLocationEntity loc = new CampusLocationEntity(
                    o.getString("name"),
                    o.getDouble("latitude"),
                    o.getDouble("longitude"),
                    (float) o.getDouble("radiusMeters"),
                    o.optBoolean("isActive", true),
                    o.optLong("createdAt", System.currentTimeMillis()),
                    o.optLong("updatedAt", System.currentTimeMillis())
            );
            loc.id = o.getLong("id");
            list.add(loc);
        }
        return list;
    }

    private static List<CampusSessionEntity> parseCampusSessions(@Nullable JSONArray arr) throws JSONException {
        List<CampusSessionEntity> list = new ArrayList<>();
        if (arr == null) {
            return list;
        }
        for (int i = 0; i < arr.length(); i++) {
            JSONObject o = arr.getJSONObject(i);
            String exitSrc = optNullableString(o, "exitSource");
            CampusSessionEntity cs = new CampusSessionEntity(
                    o.getLong("entryTimestamp"),
                    o.isNull("exitTimestamp") ? null : o.getLong("exitTimestamp"),
                    o.isNull("durationMillis") ? null : o.getLong("durationMillis"),
                    SessionStatus.valueOf(o.getString("sessionStatus")),
                    parseEventSource(o.optString("entrySource", "UNKNOWN")),
                    exitSrc != null ? parseEventSource(exitSrc) : null,
                    ReviewStatus.valueOf(o.optString("reviewStatus", "NONE")),
                    o.optBoolean("manuallyEdited", false),
                    o.optLong("createdAt", System.currentTimeMillis()),
                    o.optLong("updatedAt", System.currentTimeMillis())
            );
            cs.id = o.getLong("id");
            list.add(cs);
        }
        return list;
    }

    private static void applyRestoredSettings(Context appContext, JSONObject settings) {
        if (settings.has("themeMode")) {
            ThemePreferences.setThemeMode(appContext, settings.optInt("themeMode", ThemePreferences.MODE_SYSTEM));
        }
        if (settings.has("trackingEnabled")) {
            GeofencePreferences.setTrackingEnabled(appContext, settings.optBoolean("trackingEnabled", false));
        }
        if (settings.has("entryExitAlerts")) {
            NotificationPreferences.setEntryExitAlertsEnabled(appContext, settings.optBoolean("entryExitAlerts", true));
        }
        if (settings.has("reviewAlerts")) {
            NotificationPreferences.setReviewAlertsEnabled(appContext, settings.optBoolean("reviewAlerts", true));
        }
        if (settings.has("lowAttendanceAlerts")) {
            NotificationPreferences.setLowAttendanceAlertsEnabled(appContext, settings.optBoolean("lowAttendanceAlerts", true));
        }
        if (settings.has("attendanceReminders")) {
            NotificationPreferences.setAttendanceRemindersEnabled(appContext, settings.optBoolean("attendanceReminders", false));
        }
        if (settings.has("autoAttendanceAlerts")) {
            NotificationPreferences.setAutoAttendanceAlertsEnabled(appContext, settings.optBoolean("autoAttendanceAlerts", true));
        }
    }

    private static void writeSafetyBackupSync(Context appContext) {
        try {
            String safetyJson = createBackupJsonSync(appContext);
            File file = new File(appContext.getFilesDir(), SAFETY_BACKUP_FILE);
            try (FileOutputStream fos = new FileOutputStream(file)) {
                fos.write(safetyJson.getBytes(StandardCharsets.UTF_8));
            }
        } catch (Exception ignored) {
            // Transaction rollback remains the primary atomicity guarantee.
        }
    }

    private static EventSource parseEventSource(String raw) {
        try {
            return EventSource.valueOf(raw);
        } catch (IllegalArgumentException e) {
            return EventSource.UNKNOWN;
        }
    }

    @Nullable
    private static String optNullableString(JSONObject o, String key) {
        if (o.isNull(key)) {
            return null;
        }
        String value = o.optString(key, null);
        return (value == null || value.isEmpty()) ? null : value;
    }

    @Nullable
    private static String queryDisplayName(Context context, Uri uri) {
        try (Cursor cursor = context.getContentResolver().query(
                uri, new String[]{OpenableColumns.DISPLAY_NAME}, null, null, null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                return cursor.getString(0);
            }
        } catch (Exception ignored) {
            // fall through to null
        }
        return null;
    }

    private static String readAllUtf8(InputStream stream) throws IOException {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        byte[] chunk = new byte[4096];
        int total = 0;
        int read;
        while ((read = stream.read(chunk)) != -1) {
            total += read;
            if (total > MAX_BACKUP_FILE_BYTES) {
                throw new IllegalArgumentException("Selected file is too large to be a valid CampusTrack backup.");
            }
            buffer.write(chunk, 0, read);
        }
        return buffer.toString(StandardCharsets.UTF_8.name());
    }

    private static String getAppVersionName(Context context) {
        try {
            PackageInfo info = context.getPackageManager().getPackageInfo(context.getPackageName(), 0);
            return info.versionName != null ? info.versionName : "1.0";
        } catch (PackageManager.NameNotFoundException e) {
            return "1.0";
        }
    }
}
