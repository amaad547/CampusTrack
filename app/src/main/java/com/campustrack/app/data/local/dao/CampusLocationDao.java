package com.campustrack.app.data.local.dao;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Delete;
import androidx.room.Insert;
import androidx.room.Query;
import androidx.room.Update;

import com.campustrack.app.data.local.entity.CampusLocationEntity;

import java.util.List;

@Dao
public interface CampusLocationDao {

    @Insert
    long insert(CampusLocationEntity location);

    @Update
    int update(CampusLocationEntity location);

    @Delete
    int delete(CampusLocationEntity location);

    @Query("SELECT * FROM campus_locations WHERE is_active = 1 ORDER BY updated_at DESC LIMIT 1")
    LiveData<CampusLocationEntity> observeActiveLocation();

    @Query("SELECT * FROM campus_locations WHERE is_active = 1 ORDER BY updated_at DESC LIMIT 1")
    CampusLocationEntity getActiveLocationSync();

    @Query("SELECT * FROM campus_locations ORDER BY updated_at DESC")
    LiveData<List<CampusLocationEntity>> observeAllLocations();

    @Query("SELECT * FROM campus_locations ORDER BY id ASC")
    List<CampusLocationEntity> getAllLocationsSync();

    @Query("UPDATE campus_locations SET is_active = 0")
    void deactivateAll();

    @Query("DELETE FROM campus_locations")
    void deleteAll();
}
