package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Academic subject entity. Stores denormalized {@code totalClasses} and
 * {@code attendedClasses} updated atomically inside repository transactions.
 */
@Entity(
        tableName = "subjects",
        indices = {
                @Index(value = {"name"}),
                @Index(value = {"is_archived"})
        }
)
public class SubjectEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @NonNull
    @ColumnInfo(name = "name")
    public String name;

    @Nullable
    @ColumnInfo(name = "code")
    public String code;

    @ColumnInfo(name = "total_classes")
    public int totalClasses;

    @ColumnInfo(name = "attended_classes")
    public int attendedClasses;

    @ColumnInfo(name = "is_archived")
    public boolean isArchived;

    @ColumnInfo(name = "auto_attendance_enabled", defaultValue = "0")
    public boolean autoAttendanceEnabled;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public SubjectEntity(
            @NonNull String name,
            @Nullable String code,
            int totalClasses,
            int attendedClasses,
            boolean isArchived,
            long createdAt,
            long updatedAt
    ) {
        this(name, code, totalClasses, attendedClasses, isArchived, false, createdAt, updatedAt);
    }

    @androidx.room.Ignore
    public SubjectEntity(
            @NonNull String name,
            @Nullable String code,
            int totalClasses,
            int attendedClasses,
            boolean isArchived,
            boolean autoAttendanceEnabled,
            long createdAt,
            long updatedAt
    ) {
        this.name = name;
        this.code = code;
        this.totalClasses = totalClasses;
        this.attendedClasses = attendedClasses;
        this.isArchived = isArchived;
        this.autoAttendanceEnabled = autoAttendanceEnabled;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
