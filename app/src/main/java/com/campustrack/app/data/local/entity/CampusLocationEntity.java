package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * User-configured campus geofence location.
 * Designed so multiple locations can be supported in future phases.
 */
@Entity(
        tableName = "campus_locations",
        indices = {@Index(value = {"is_active"})}
)
public class CampusLocationEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "name")
    public String name;

    @ColumnInfo(name = "latitude")
    public double latitude;

    @ColumnInfo(name = "longitude")
    public double longitude;

    @ColumnInfo(name = "radius_meters")
    public float radiusMeters;

    @ColumnInfo(name = "is_active")
    public boolean isActive;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public CampusLocationEntity(
            @NonNull String name,
            double latitude,
            double longitude,
            float radiusMeters,
            boolean isActive,
            long createdAt,
            long updatedAt
    ) {
        this.name = name;
        this.latitude = latitude;
        this.longitude = longitude;
        this.radiusMeters = radiusMeters;
        this.isActive = isActive;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
