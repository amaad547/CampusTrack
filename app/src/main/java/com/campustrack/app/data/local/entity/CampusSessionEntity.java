package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;

/**
 * Best-effort record of a campus entry/exit interval.
 * Does NOT imply attendance in any subject class.
 */
@Entity(
        tableName = "campus_sessions",
        indices = {
                @Index(value = {"entry_timestamp"}),
                @Index(value = {"session_status"}),
                @Index(value = {"review_status"})
        }
)
public class CampusSessionEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "entry_timestamp")
    public long entryTimestamp;

    @Nullable
    @ColumnInfo(name = "exit_timestamp")
    public Long exitTimestamp;

    @Nullable
    @ColumnInfo(name = "duration_millis")
    public Long durationMillis;

    @NonNull
    @ColumnInfo(name = "session_status")
    public SessionStatus sessionStatus;

    @NonNull
    @ColumnInfo(name = "entry_source")
    public EventSource entrySource;

    @Nullable
    @ColumnInfo(name = "exit_source")
    public EventSource exitSource;

    @NonNull
    @ColumnInfo(name = "review_status")
    public ReviewStatus reviewStatus;

    @ColumnInfo(name = "manually_edited")
    public boolean manuallyEdited;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public CampusSessionEntity(
            long entryTimestamp,
            @Nullable Long exitTimestamp,
            @Nullable Long durationMillis,
            @NonNull SessionStatus sessionStatus,
            @NonNull EventSource entrySource,
            @Nullable EventSource exitSource,
            @NonNull ReviewStatus reviewStatus,
            boolean manuallyEdited,
            long createdAt,
            long updatedAt
    ) {
        this.entryTimestamp = entryTimestamp;
        this.exitTimestamp = exitTimestamp;
        this.durationMillis = durationMillis;
        this.sessionStatus = sessionStatus;
        this.entrySource = entrySource;
        this.exitSource = exitSource;
        this.reviewStatus = reviewStatus;
        this.manuallyEdited = manuallyEdited;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
