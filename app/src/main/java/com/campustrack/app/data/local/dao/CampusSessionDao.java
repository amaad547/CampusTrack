package com.campustrack.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.domain.model.SessionStatus;

import java.util.List;

@Dao
public interface CampusSessionDao {

    @Insert
    long insert(CampusSessionEntity session);

    @Update
    int update(CampusSessionEntity session);

    @Delete
    int delete(CampusSessionEntity session);

    @Query("SELECT * FROM campus_sessions WHERE id = :id LIMIT 1")
    CampusSessionEntity getByIdSync(long id);

    @Query("SELECT * FROM campus_sessions ORDER BY entry_timestamp DESC")
    LiveData<List<CampusSessionEntity>> observeAllSessions();

    @Query("SELECT * FROM campus_sessions ORDER BY id ASC")
    List<CampusSessionEntity> getAllSessionsSync();

    @Query("SELECT * FROM campus_sessions ORDER BY entry_timestamp DESC LIMIT :limit")
    LiveData<List<CampusSessionEntity>> observeRecentSessions(int limit);

    @Query("SELECT * FROM campus_sessions WHERE session_status = :status ORDER BY entry_timestamp DESC LIMIT 1")
    CampusSessionEntity getLatestByStatusSync(SessionStatus status);

    @Query("SELECT * FROM campus_sessions WHERE session_status IN ('INCOMPLETE', 'NEEDS_REVIEW') ORDER BY entry_timestamp DESC")
    LiveData<List<CampusSessionEntity>> observeSessionsNeedingReview();

    @Query("SELECT * FROM campus_sessions WHERE entry_timestamp >= :startMillis ORDER BY entry_timestamp DESC")
    LiveData<List<CampusSessionEntity>> observeSessionsSince(long startMillis);

    @Query("DELETE FROM campus_sessions")
    void deleteAll();
}
