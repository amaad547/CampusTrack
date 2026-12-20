package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

/**
 * Scheduled weekly class period linked to a Subject.
 * Prepared for Phase 5 timetable management.
 */
@Entity(
        tableName = "timetable_entries",
        foreignKeys = {
                @ForeignKey(
                        entity = SubjectEntity.class,
                        parentColumns = "id",
                        childColumns = "subject_id",
                        onDelete = ForeignKey.CASCADE
                )
        },
        indices = {
                @Index(value = {"subject_id"}),
                @Index(value = {"day_of_week"})
        }
)
public class TimetableEntryEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "subject_id")
    public long subjectId;

    /** ISO day of week: 1 = Monday ... 7 = Sunday. */
    @ColumnInfo(name = "day_of_week")
    public int dayOfWeek;

    /** Start time in 24-hour HH:mm format. */
    @NonNull
    @ColumnInfo(name = "start_time")
    public String startTime;

    /** End time in 24-hour HH:mm format. */
    @NonNull
    @ColumnInfo(name = "end_time")
    public String endTime;

    @Nullable
    @ColumnInfo(name = "period_label")
    public String periodLabel;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public TimetableEntryEntity(
            long subjectId,
            int dayOfWeek,
            @NonNull String startTime,
            @NonNull String endTime,
            @Nullable String periodLabel,
            long createdAt,
            long updatedAt
    ) {
        this.subjectId = subjectId;
        this.dayOfWeek = dayOfWeek;
        this.startTime = startTime;
        this.endTime = endTime;
        this.periodLabel = periodLabel;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
