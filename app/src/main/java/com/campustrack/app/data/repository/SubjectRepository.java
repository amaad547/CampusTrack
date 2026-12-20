package com.campustrack.app.data.repository;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.SubjectAttendanceDao;
import com.campustrack.app.data.local.dao.SubjectDao;
import com.campustrack.app.data.local.dao.TimetableDao;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;

import java.util.List;

/**
 * Offline-first repository for subjects, timetable entries, and manually verified
 * subject attendance records.
 *
 * <p>All attendance writes execute atomically inside Room transactions so
 * denormalized subject counters stay consistent with {@code subject_attendance}.</p>
 */
public class SubjectRepository {

    public interface ResultCallback {
        void onSuccess();
        void onError(String message, boolean isDuplicate);
    }

    private final AppDatabase database;
    private final SubjectDao subjectDao;
    private final SubjectAttendanceDao attendanceDao;
    private final TimetableDao timetableDao;

    public SubjectRepository(Context context) {
        this.database = AppDatabase.getInstance(context);
        this.subjectDao = database.subjectDao();
        this.attendanceDao = database.subjectAttendanceDao();
        this.timetableDao = database.timetableDao();
    }

    public LiveData<List<SubjectEntity>> observeActiveSubjects() {
        return subjectDao.observeActiveSubjects();
    }

    public LiveData<List<SubjectEntity>> observeAllSubjects() {
        return subjectDao.observeAllSubjects();
    }

    public LiveData<SubjectEntity> observeSubjectById(long subjectId) {
        return subjectDao.observeById(subjectId);
    }

    public LiveData<List<TimetableEntryEntity>> observeTimetableForSubject(long subjectId) {
        return timetableDao.observeEntriesForSubject(subjectId);
    }

    public LiveData<List<SubjectAttendanceEntity>> observeAttendanceForSubject(long subjectId) {
        return attendanceDao.observeForSubject(subjectId);
    }

    public LiveData<List<SubjectAttendanceEntity>> observeAllAttendance() {
        return attendanceDao.observeAll();
    }

    public LiveData<Integer> observeTotalByStatus(AttendanceStatus status) {
        return attendanceDao.observeTotalByStatus(status);
    }

    public LiveData<List<TimetableEntryEntity>> observeTimetableForDay(int dayOfWeek) {
        return timetableDao.observeEntriesForDay(dayOfWeek);
    }

    public void addSubject(@NonNull String name, @Nullable String code, @Nullable ResultCallback callback) {
        addSubject(name, code, false, callback);
    }

    public void addSubject(
            @NonNull String name,
            @Nullable String code,
            boolean autoAttendanceEnabled,
            @Nullable ResultCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                String trimmedName = name.trim();
                String trimmedCode = (code == null || code.trim().isEmpty()) ? null : code.trim();
                SubjectEntity subject = new SubjectEntity(
                        trimmedName, trimmedCode, 0, 0, false, autoAttendanceEnabled, now, now
                );
                subjectDao.insert(subject);
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e.getMessage(), false);
                }
            }
        });
    }

    public void updateSubject(SubjectEntity subject, @Nullable ResultCallback callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                subject.updatedAt = System.currentTimeMillis();
                subjectDao.update(subject);
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e.getMessage(), false);
                }
            }
        });
    }

    public void deleteSubject(SubjectEntity subject) {
        AppDatabase.databaseWriteExecutor.execute(() -> subjectDao.delete(subject));
    }

    /**
     * Inserts a new manually entered attendance record. Rejects duplicates for the same
     * (subject_id, class_date, period_slot) via Room's unique index and ABORT conflict strategy.
     */
    public void recordAttendance(
            long subjectId,
            @Nullable Long timetableEntryId,
            @NonNull String classDate,
            int periodSlot,
            @NonNull AttendanceStatus status,
            @Nullable String notes,
            @Nullable ResultCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                database.runInTransaction(() -> {
                    long now = System.currentTimeMillis();
                    SubjectAttendanceEntity record = new SubjectAttendanceEntity(
                            subjectId,
                            timetableEntryId,
                            classDate,
                            periodSlot,
                            status,
                            EventSource.USER_ENTERED,
                            notes,
                            false,
                            now,
                            now
                    );
                    attendanceDao.insert(record);
                    recalculateSubjectCountsSync(subjectId, now);
                });
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (SQLiteConstraintException e) {
                if (callback != null) {
                    callback.onError("Attendance already recorded for this subject and date.", true);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e.getMessage(), false);
                }
            }
        });
    }

    /**
     * Explicitly updates an existing attendance record (user correction).
     */
    public void updateAttendanceRecord(
            @NonNull SubjectAttendanceEntity record,
            @NonNull AttendanceStatus newStatus,
            @Nullable String newNotes,
            @Nullable ResultCallback callback
    ) {
        updateAttendanceRecord(record, newStatus, newNotes, null, callback);
    }

    public void updateAttendanceRecord(
            @NonNull SubjectAttendanceEntity record,
            @NonNull AttendanceStatus newStatus,
            @Nullable String newNotes,
            @Nullable String correctionReason,
            @Nullable ResultCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                database.runInTransaction(() -> {
                    long now = System.currentTimeMillis();
                    if (record.originalSource == null) {
                        record.originalSource = record.source;
                    }
                    record.status = newStatus;
                    record.source = EventSource.USER_ENTERED;
                    record.notes = newNotes;
                    record.correctionReason = (correctionReason == null || correctionReason.trim().isEmpty())
                            ? null
                            : correctionReason.trim();
                    record.manuallyEdited = true;
                    record.updatedAt = now;
                    attendanceDao.update(record);
                    recalculateSubjectCountsSync(record.subjectId, now);
                });
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e.getMessage(), false);
                }
            }
        });
    }

    public void deleteAttendanceRecord(@NonNull SubjectAttendanceEntity record) {
        AppDatabase.databaseWriteExecutor.execute(() -> database.runInTransaction(() -> {
            attendanceDao.delete(record);
            recalculateSubjectCountsSync(record.subjectId, System.currentTimeMillis());
        }));
    }

    public void addTimetableEntry(
            long subjectId,
            int dayOfWeek,
            @NonNull String startTime,
            @NonNull String endTime,
            @Nullable String periodLabel,
            @Nullable ResultCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                String trimmedLabel = (periodLabel == null || periodLabel.trim().isEmpty())
                        ? null
                        : periodLabel.trim();
                TimetableEntryEntity entry = new TimetableEntryEntity(
                        subjectId, dayOfWeek, startTime, endTime, trimmedLabel, now, now
                );
                timetableDao.insert(entry);
                if (callback != null) {
                    callback.onSuccess();
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onError(e.getMessage(), false);
                }
            }
        });
    }

    public void deleteTimetableEntry(@NonNull TimetableEntryEntity entry) {
        AppDatabase.databaseWriteExecutor.execute(() -> timetableDao.delete(entry));
    }

    public void clearAllSubjectsAndAttendance() {
        AppDatabase.databaseWriteExecutor.execute(() -> database.runInTransaction(() -> {
            attendanceDao.deleteAll();
            timetableDao.deleteAll();
            subjectDao.deleteAll();
        }));
    }

    private void recalculateSubjectCountsSync(long subjectId, long now) {
        int counted = attendanceDao.countCountedForSubjectSync(subjectId);
        int present = attendanceDao.countByStatusForSubjectSync(subjectId, AttendanceStatus.PRESENT);
        subjectDao.updateCounts(subjectId, counted, present, now);
    }
}
