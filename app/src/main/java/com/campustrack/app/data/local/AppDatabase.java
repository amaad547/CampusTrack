package com.campustrack.app.data.local;

import android.content.Context;

import androidx.annotation.NonNull;
import androidx.room.Database;
import androidx.room.Room;
import androidx.room.RoomDatabase;
import androidx.room.TypeConverters;
import androidx.room.migration.Migration;
import androidx.sqlite.db.SupportSQLiteDatabase;

import com.campustrack.app.data.local.converter.RoomTypeConverters;
import com.campustrack.app.data.local.dao.CampusLocationDao;
import com.campustrack.app.data.local.dao.CampusSessionDao;
import com.campustrack.app.data.local.dao.SubjectAttendanceDao;
import com.campustrack.app.data.local.dao.SubjectDao;
import com.campustrack.app.data.local.dao.TimetableDao;
import com.campustrack.app.data.local.dao.UserProfileDao;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.local.entity.UserProfileEntity;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * Offline-first Room database for CampusTrack.
 *
 * <p>Schema export is enabled and destructive migrations are intentionally NOT used
 * so real user data is preserved across app updates. Add explicit {@link Migration}
 * instances here whenever {@code version} is incremented.</p>
 */
@Database(
        entities = {
                CampusLocationEntity.class,
                CampusSessionEntity.class,
                SubjectEntity.class,
                TimetableEntryEntity.class,
                SubjectAttendanceEntity.class,
                UserProfileEntity.class
        },
        version = 3,
        exportSchema = true
)
@TypeConverters({RoomTypeConverters.class})
public abstract class AppDatabase extends RoomDatabase {

    private static final String DATABASE_NAME = "campustrack.db";
    private static final int WRITE_EXECUTOR_THREADS = 2;

    /**
     * Non-destructive migration from v1 to v2 adding opt-in automatic attendance flag
     * on subjects and audit fields (marked_timestamp, original_source, correction_reason)
     * on subject_attendance. Existing user records are preserved completely.
     */
    public static final Migration MIGRATION_1_2 = new Migration(1, 2) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL("ALTER TABLE subjects ADD COLUMN auto_attendance_enabled INTEGER NOT NULL DEFAULT 0");
            db.execSQL("ALTER TABLE subject_attendance ADD COLUMN marked_timestamp INTEGER");
            db.execSQL("ALTER TABLE subject_attendance ADD COLUMN original_source TEXT");
            db.execSQL("ALTER TABLE subject_attendance ADD COLUMN correction_reason TEXT");
        }
    };

    public static final Migration MIGRATION_2_3 = new Migration(2, 3) {
        @Override
        public void migrate(@NonNull SupportSQLiteDatabase db) {
            db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `user_profile` ("
                            + "`id` INTEGER NOT NULL, "
                            + "`full_name` TEXT NOT NULL, "
                            + "`college_name` TEXT NOT NULL, "
                            + "`course_branch` TEXT NOT NULL, "
                            + "`current_semester` TEXT NOT NULL, "
                            + "`student_id` TEXT, "
                            + "`email` TEXT, "
                            + "`updated_at` INTEGER NOT NULL, "
                            + "PRIMARY KEY(`id`))"
            );
        }
    };

    private static final Migration[] ALL_MIGRATIONS = new Migration[]{
            MIGRATION_1_2,
            MIGRATION_2_3
    };

    private static volatile AppDatabase instance;

    public static final ExecutorService databaseWriteExecutor =
            Executors.newFixedThreadPool(WRITE_EXECUTOR_THREADS);

    public abstract CampusLocationDao campusLocationDao();

    public abstract CampusSessionDao campusSessionDao();

    public abstract SubjectDao subjectDao();

    public abstract TimetableDao timetableDao();

    public abstract SubjectAttendanceDao subjectAttendanceDao();

    public abstract UserProfileDao userProfileDao();

    public static AppDatabase getInstance(Context context) {
        if (instance == null) {
            synchronized (AppDatabase.class) {
                if (instance == null) {
                    instance = Room.databaseBuilder(
                                    context.getApplicationContext(),
                                    AppDatabase.class,
                                    DATABASE_NAME
                            )
                            .addMigrations(ALL_MIGRATIONS)
                            .build();
                }
            }
        }
        return instance;
    }
}
