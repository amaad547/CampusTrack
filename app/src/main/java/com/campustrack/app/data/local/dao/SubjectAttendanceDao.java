package com.campustrack.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.domain.model.AttendanceStatus;

import java.util.List;

@Dao
public interface SubjectAttendanceDao {

    /**
     * Uses ABORT strategy so duplicate (subject_id, class_date, period_slot) rows
     * throw SQLiteConstraintException instead of silently overwriting user edits.
     */
    @Insert(onConflict = OnConflictStrategy.ABORT)
    long insert(SubjectAttendanceEntity record);

    @Update
    int update(SubjectAttendanceEntity record);

    @Delete
    int delete(SubjectAttendanceEntity record);

    @Query("SELECT * FROM subject_attendance WHERE id = :id LIMIT 1")
    SubjectAttendanceEntity getByIdSync(long id);

    @Query("SELECT * FROM subject_attendance WHERE subject_id = :subjectId AND class_date = :classDate AND period_slot = :periodSlot LIMIT 1")
    SubjectAttendanceEntity getByOccurrenceSync(long subjectId, String classDate, int periodSlot);

    @Query("SELECT * FROM subject_attendance WHERE subject_id = :subjectId ORDER BY class_date DESC, period_slot DESC")
    LiveData<List<SubjectAttendanceEntity>> observeForSubject(long subjectId);

    @Query("SELECT * FROM subject_attendance WHERE subject_id = :subjectId")
    List<SubjectAttendanceEntity> getForSubjectSync(long subjectId);

    @Query("SELECT * FROM subject_attendance WHERE class_date = :classDate")
    List<SubjectAttendanceEntity> getByDateSync(String classDate);

    @Query("SELECT * FROM subject_attendance ORDER BY class_date DESC, period_slot DESC")
    LiveData<List<SubjectAttendanceEntity>> observeAll();

    @Query("SELECT * FROM subject_attendance ORDER BY id ASC")
    List<SubjectAttendanceEntity> getAllSync();

    @Query("SELECT COUNT(*) FROM subject_attendance WHERE subject_id = :subjectId AND status IN ('PRESENT', 'ABSENT')")
    int countCountedForSubjectSync(long subjectId);

    @Query("SELECT COUNT(*) FROM subject_attendance WHERE subject_id = :subjectId AND status = :status")
    int countByStatusForSubjectSync(long subjectId, AttendanceStatus status);

    @Query("SELECT COUNT(*) FROM subject_attendance WHERE status = :status")
    LiveData<Integer> observeTotalByStatus(AttendanceStatus status);

    @Query("DELETE FROM subject_attendance")
    void deleteAll();
}
