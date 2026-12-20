package com.campustrack.app.data.local.entity;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.ColumnInfo;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

/**
 * Local student profile stored strictly on-device.
 * Uses a fixed primary key ({@link #SINGLETON_ID} = 1) so duplicate profile
 * rows can never be created.
 */
@Entity(tableName = "user_profile")
public class UserProfileEntity {

    public static final int SINGLETON_ID = 1;

    @PrimaryKey
    public int id = SINGLETON_ID;

    @NonNull
    @ColumnInfo(name = "full_name")
    public String fullName;

    @NonNull
    @ColumnInfo(name = "college_name")
    public String collegeName;

    @NonNull
    @ColumnInfo(name = "course_branch")
    public String courseBranch;

    @NonNull
    @ColumnInfo(name = "current_semester")
    public String currentSemester;

    @Nullable
    @ColumnInfo(name = "student_id")
    public String studentId;

    @Nullable
    @ColumnInfo(name = "email")
    public String email;

    @ColumnInfo(name = "updated_at")
    public long updatedAt;

    public UserProfileEntity(
            @NonNull String fullName,
            @NonNull String collegeName,
            @NonNull String courseBranch,
            @NonNull String currentSemester,
            @Nullable String studentId,
            @Nullable String email,
            long updatedAt
    ) {
        this.id = SINGLETON_ID;
        this.fullName = fullName;
        this.collegeName = collegeName;
        this.courseBranch = courseBranch;
        this.currentSemester = currentSemester;
        this.studentId = studentId;
        this.email = email;
        this.updatedAt = updatedAt;
    }
}
