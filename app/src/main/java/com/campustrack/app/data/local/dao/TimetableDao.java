package com.campustrack.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.campustrack.app.data.local.entity.TimetableEntryEntity;

import java.util.List;

@Dao
public interface TimetableDao {

    @Insert
    long insert(TimetableEntryEntity entry);

    @Update
    int update(TimetableEntryEntity entry);

    @Delete
    int delete(TimetableEntryEntity entry);

    @Query("SELECT * FROM timetable_entries WHERE day_of_week = :dayOfWeek ORDER BY start_time ASC")
    LiveData<List<TimetableEntryEntity>> observeEntriesForDay(int dayOfWeek);

    @Query("SELECT * FROM timetable_entries WHERE day_of_week = :dayOfWeek ORDER BY start_time ASC")
    List<TimetableEntryEntity> getEntriesForDaySync(int dayOfWeek);

    @Query("SELECT * FROM timetable_entries WHERE subject_id = :subjectId ORDER BY day_of_week ASC, start_time ASC")
    LiveData<List<TimetableEntryEntity>> observeEntriesForSubject(long subjectId);

    @Query("SELECT * FROM timetable_entries WHERE subject_id = :subjectId")
    List<TimetableEntryEntity> getEntriesForSubjectSync(long subjectId);

    @Query("SELECT * FROM timetable_entries ORDER BY day_of_week ASC, start_time ASC")
    LiveData<List<TimetableEntryEntity>> observeAllEntries();

    @Query("SELECT * FROM timetable_entries ORDER BY day_of_week ASC, start_time ASC")
    List<TimetableEntryEntity> getAllEntriesSync();

    @Query("DELETE FROM timetable_entries")
    void deleteAll();
}
