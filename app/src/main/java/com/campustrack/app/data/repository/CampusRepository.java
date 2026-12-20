package com.campustrack.app.data.repository;

import android.content.Context;

import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.CampusLocationDao;
import com.campustrack.app.data.local.dao.CampusSessionDao;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;

import java.util.List;

/**
 * Offline-first repository for campus locations and campus sessions.
 * Does NOT interact with GPS or Geofencing APIs (handled in Phases 3–4).
 */
public class CampusRepository {

    public interface OperationCallback {
        void onComplete(boolean success, String message);
    }

    private final AppDatabase database;
    private final CampusLocationDao locationDao;
    private final CampusSessionDao sessionDao;

    public CampusRepository(Context context) {
        this.database = AppDatabase.getInstance(context);
        this.locationDao = database.campusLocationDao();
        this.sessionDao = database.campusSessionDao();
    }

    public LiveData<CampusLocationEntity> observeActiveLocation() {
        return locationDao.observeActiveLocation();
    }

    public LiveData<List<CampusSessionEntity>> observeAllSessions() {
        return sessionDao.observeAllSessions();
    }

    public LiveData<List<CampusSessionEntity>> observeRecentSessions(int limit) {
        return sessionDao.observeRecentSessions(limit);
    }

    public LiveData<List<CampusSessionEntity>> observeSessionsNeedingReview() {
        return sessionDao.observeSessionsNeedingReview();
    }

    public LiveData<List<CampusSessionEntity>> observeSessionsSince(long startMillis) {
        return sessionDao.observeSessionsSince(startMillis);
    }

    public void saveActiveLocation(CampusLocationEntity location, OperationCallback callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                database.runInTransaction(() -> {
                    locationDao.deactivateAll();
                    location.isActive = true;
                    location.updatedAt = System.currentTimeMillis();
                    if (location.id == 0) {
                        location.createdAt = location.updatedAt;
                        locationDao.insert(location);
                    } else {
                        locationDao.update(location);
                    }
                });
                if (callback != null) {
                    callback.onComplete(true, null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onComplete(false, e.getMessage());
                }
            }
        });
    }

    public void insertSession(CampusSessionEntity session, OperationCallback callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                long now = System.currentTimeMillis();
                session.createdAt = now;
                session.updatedAt = now;
                sessionDao.insert(session);
                if (callback != null) {
                    callback.onComplete(true, null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onComplete(false, e.getMessage());
                }
            }
        });
    }

    public void updateSession(CampusSessionEntity session, OperationCallback callback) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                session.updatedAt = System.currentTimeMillis();
                if (session.exitTimestamp != null) {
                    session.durationMillis = Math.max(0L, session.exitTimestamp - session.entryTimestamp);
                } else {
                    session.durationMillis = null;
                }
                sessionDao.update(session);
                if (callback != null) {
                    callback.onComplete(true, null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onComplete(false, e.getMessage());
                }
            }
        });
    }

    public void closeActiveSession(
            long exitTimestamp,
            EventSource exitSource,
            OperationCallback callback
    ) {
        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                database.runInTransaction(() -> {
                    CampusSessionEntity active = sessionDao.getLatestByStatusSync(SessionStatus.ACTIVE);
                    if (active == null) {
                        return;
                    }
                    long now = System.currentTimeMillis();
                    active.exitTimestamp = exitTimestamp;
                    active.exitSource = exitSource;
                    if (exitTimestamp >= active.entryTimestamp) {
                        active.durationMillis = exitTimestamp - active.entryTimestamp;
                        active.sessionStatus = SessionStatus.COMPLETED;
                        active.reviewStatus = ReviewStatus.NONE;
                    } else {
                        // Never fabricate duration for out-of-order events
                        active.durationMillis = null;
                        active.sessionStatus = SessionStatus.NEEDS_REVIEW;
                        active.reviewStatus = ReviewStatus.PENDING;
                    }
                    active.updatedAt = now;
                    sessionDao.update(active);
                });
                if (callback != null) {
                    callback.onComplete(true, null);
                }
            } catch (Exception e) {
                if (callback != null) {
                    callback.onComplete(false, e.getMessage());
                }
            }
        });
    }

    public void deleteSession(CampusSessionEntity session) {
        AppDatabase.databaseWriteExecutor.execute(() -> sessionDao.delete(session));
    }

    public void clearAllSessions() {
        AppDatabase.databaseWriteExecutor.execute(sessionDao::deleteAll);
    }
}
