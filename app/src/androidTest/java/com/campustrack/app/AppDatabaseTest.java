package com.campustrack.app;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import android.content.Context;
import android.database.sqlite.SQLiteConstraintException;

import androidx.room.Room;
import androidx.test.core.app.ApplicationProvider;
import androidx.test.ext.junit.runners.AndroidJUnit4;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.CampusLocationDao;
import com.campustrack.app.data.local.dao.CampusSessionDao;
import com.campustrack.app.data.local.dao.SubjectAttendanceDao;
import com.campustrack.app.data.local.dao.SubjectDao;
import com.campustrack.app.data.local.dao.TimetableDao;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;

import org.junit.After;
import org.junit.Before;
import org.junit.Test;
import org.junit.runner.RunWith;

/**
 * Instrumented Room database tests covering CRUD, duplicate prevention,
 * and foreign key cascade behavior.
 */
@RunWith(AndroidJUnit4.class)
public class AppDatabaseTest {

    private AppDatabase db;
    private SubjectDao subjectDao;
    private SubjectAttendanceDao attendanceDao;
    private TimetableDao timetableDao;
    private CampusLocationDao locationDao;
    private CampusSessionDao sessionDao;

    @Before
    public void createDb() {
        Context context = ApplicationProvider.getApplicationContext();
        db = Room.inMemoryDatabaseBuilder(context, AppDatabase.class)
                .allowMainThreadQueries()
                .build();
        subjectDao = db.subjectDao();
        attendanceDao = db.subjectAttendanceDao();
        timetableDao = db.timetableDao();
        locationDao = db.campusLocationDao();
        sessionDao = db.campusSessionDao();
    }

    @After
    public void closeDb() {
        db.close();
    }

    @Test
    public void subject_insertReadUpdateDelete() {
        long now = System.currentTimeMillis();
        SubjectEntity subject = new SubjectEntity("Algorithms", "CS301", 0, 0, false, now, now);
        long id = subjectDao.insert(subject);
        assertTrue(id > 0);

        SubjectEntity loaded = subjectDao.getByIdSync(id);
        assertNotNull(loaded);
        assertEquals("Algorithms", loaded.name);
        assertEquals("CS301", loaded.code);

        loaded.name = "Data Structures & Algorithms";
        subjectDao.update(loaded);
        assertEquals("Data Structures & Algorithms", subjectDao.getByIdSync(id).name);

        subjectDao.delete(loaded);
        assertNull(subjectDao.getByIdSync(id));
    }

    @Test
    public void subjectAttendance_preventsDuplicateOccurrence() {
        long now = System.currentTimeMillis();
        long subjectId = subjectDao.insert(new SubjectEntity("OS", "CS302", 0, 0, false, now, now));

        SubjectAttendanceEntity first = new SubjectAttendanceEntity(
                subjectId, null, "2026-12-20", 0,
                AttendanceStatus.PRESENT, EventSource.USER_ENTERED, null, false, now, now
        );
        attendanceDao.insert(first);

        SubjectAttendanceEntity duplicate = new SubjectAttendanceEntity(
                subjectId, null, "2026-12-20", 0,
                AttendanceStatus.ABSENT, EventSource.USER_ENTERED, null, false, now, now
        );
        try {
            attendanceDao.insert(duplicate);
            fail("Expected SQLiteConstraintException for duplicate subject+date+period");
        } catch (SQLiteConstraintException expected) {
            // Expected behavior
        }

        // Different period slot on the same date is allowed
        SubjectAttendanceEntity secondPeriod = new SubjectAttendanceEntity(
                subjectId, null, "2026-12-20", 1,
                AttendanceStatus.ABSENT, EventSource.USER_ENTERED, "Afternoon lab", false, now, now
        );
        assertTrue(attendanceDao.insert(secondPeriod) > 0);
        assertEquals(2, attendanceDao.countCountedForSubjectSync(subjectId));
        assertEquals(1, attendanceDao.countByStatusForSubjectSync(subjectId, AttendanceStatus.PRESENT));
    }

    @Test
    public void subjectDelete_cascadesToAttendanceAndTimetable() {
        long now = System.currentTimeMillis();
        long subjectId = subjectDao.insert(new SubjectEntity("DBMS", "CS303", 0, 0, false, now, now));
        SubjectEntity saved = subjectDao.getByIdSync(subjectId);

        long entryId = timetableDao.insert(
                new TimetableEntryEntity(subjectId, 1, "09:00", "10:00", "Period 1", now, now)
        );
        attendanceDao.insert(new SubjectAttendanceEntity(
                subjectId, entryId, "2026-12-20", 0,
                AttendanceStatus.PRESENT, EventSource.USER_ENTERED, null, false, now, now
        ));

        subjectDao.delete(saved);
        assertEquals(0, timetableDao.getEntriesForSubjectSync(subjectId).size());
        assertEquals(0, attendanceDao.getForSubjectSync(subjectId).size());
    }

    @Test
    public void campusLocationAndSession_insertReadUpdate() {
        long now = System.currentTimeMillis();
        long locId = locationDao.insert(
                new CampusLocationEntity("Main Campus", 12.9716, 77.5946, 150f, true, now, now)
        );
        assertTrue(locId > 0);
        CampusLocationEntity active = locationDao.getActiveLocationSync();
        assertNotNull(active);
        assertEquals("Main Campus", active.name);

        long sessionId = sessionDao.insert(new CampusSessionEntity(
                now, null, null,
                SessionStatus.ACTIVE, EventSource.MANUAL, null,
                ReviewStatus.NONE, false, now, now
        ));
        CampusSessionEntity session = sessionDao.getByIdSync(sessionId);
        assertNotNull(session);
        assertEquals(SessionStatus.ACTIVE, session.sessionStatus);

        session.exitTimestamp = now + 3_600_000L;
        session.durationMillis = 3_600_000L;
        session.exitSource = EventSource.MANUAL;
        session.sessionStatus = SessionStatus.COMPLETED;
        sessionDao.update(session);

        CampusSessionEntity updated = sessionDao.getByIdSync(sessionId);
        assertEquals(SessionStatus.COMPLETED, updated.sessionStatus);
        assertEquals(Long.valueOf(3_600_000L), updated.durationMillis);
    }
}
