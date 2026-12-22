package com.campustrack.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.campustrack.app.data.local.entity.SubjectEntity;

import java.util.List;

@Dao
public interface SubjectDao {

    @Insert
    long insert(SubjectEntity subject);

    @Update
    int update(SubjectEntity subject);

    @Delete
    int delete(SubjectEntity subject);

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    SubjectEntity getByIdSync(long id);

    @Query("SELECT * FROM subjects WHERE id = :id LIMIT 1")
    LiveData<SubjectEntity> observeById(long id);

    @Query("SELECT * FROM subjects WHERE is_archived = 0 ORDER BY name ASC")
    LiveData<List<SubjectEntity>> observeActiveSubjects();

    @Query("SELECT * FROM subjects WHERE is_archived = 0 ORDER BY name ASC")
    List<SubjectEntity> getActiveSubjectsSync();

    @Query("SELECT * FROM subjects ORDER BY name ASC")
    LiveData<List<SubjectEntity>> observeAllSubjects();

    @Query("SELECT * FROM subjects ORDER BY id ASC")
    List<SubjectEntity> getAllSubjectsSync();

    @Query("UPDATE subjects SET total_classes = :total, attended_classes = :attended, updated_at = :updatedAt WHERE id = :subjectId")
    void updateCounts(long subjectId, int total, int attended, long updatedAt);

    @Query("DELETE FROM subjects")
    void deleteAll();
}
