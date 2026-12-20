package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.ForeignKey;
import androidx.room.Index;
import androidx.room.PrimaryKey;

import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;

/**
 * Manually verified academic attendance record for a subject occurrence.
 *
 * <p>The unique index on (subject_id, class_date, period_slot) prevents duplicate
 * records for the same subject and date while allowing multiple distinct periods
 * per day when {@code periodSlot} differs.</p>
 */
@Entity(
        tableName = "subject_attendance",
        foreignKeys = {
                @ForeignKey(
                        entity = SubjectEntity.class,
                        parentColumns = "id",
                        childColumns = "subject_id",
                        onDelete = ForeignKey.CASCADE
                ),
                @ForeignKey(
                        entity = TimetableEntryEntity.class,
                        parentColumns = "id",
                        childColumns = "timetable_entry_id",
                        onDelete = ForeignKey.SET_NULL
                )
        },
        indices = {
                @Index(value = {"subject_id"}),
                @Index(value = {"timetable_entry_id"}),
                @Index(value = {"class_date"}),
                @Index(value = {"subject_id", "class_date", "period_slot"}, unique = true)
        }
)
public class SubjectAttendanceEntity {

    @PrimaryKey(autoGenerate = true)
    public long id;

    @ColumnInfo(name = "subject_id")
    public long subjectId;

    @Nullable
    @ColumnInfo(name = "timetable_entry_id")
    public Long timetableEntryId;

    /** ISO-8601 date string in yyyy-MM-dd format. */
    @NonNull
    @ColumnInfo(name = "class_date")
    public String classDate;

    /** Non-null slot identifier (0 for default/single daily entry). */
    @ColumnInfo(name = "period_slot")
    public int periodSlot;

    @NonNull
    @ColumnInfo(name = "status")
    public AttendanceStatus status;

    @NonNull
    @ColumnInfo(name = "source")
    public EventSource source;

    @Nullable
    @ColumnInfo(name = "notes")
    public String notes;

    @ColumnInfo(name = "manually_edited")
    public boolean manuallyEdited;

    @Nullable
    @ColumnInfo(name = "marked_timestamp")
    public Long markedTimestamp;

    @Nullable
    @ColumnInfo(name = "original_source")
    public EventSource originalSource;

    @Nullable
    @ColumnInfo(name = "correction_reason")
    public String correctionReason;

    @ColumnInfo(name = "created_at")
    public long createdAt;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public SubjectAttendanceEntity(
            long subjectId,
            @Nullable Long timetableEntryId,
            @NonNull String classDate,
            int periodSlot,
            @NonNull AttendanceStatus status,
            @NonNull EventSource source,
            @Nullable String notes,
            boolean manuallyEdited,
            long createdAt,
            long updatedAt
    ) {
        this.subjectId = subjectId;
        this.timetableEntryId = timetableEntryId;
        this.classDate = classDate;
        this.periodSlot = periodSlot;
        this.status = status;
        this.source = source;
        this.notes = notes;
        this.manuallyEdited = manuallyEdited;
        this.markedTimestamp = createdAt;
        this.originalSource = source;
        this.correctionReason = null;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
    }
}
