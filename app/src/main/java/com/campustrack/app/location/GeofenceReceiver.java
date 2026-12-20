package com.campustrack.app.location;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.dao.CampusSessionDao;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.domain.model.EventSource;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.domain.usecase.CampusSessionEngine;
import com.campustrack.app.domain.usecase.CampusSessionEngine.TransitionAction;
import com.campustrack.app.domain.usecase.CampusSessionEngine.TransitionResult;
import com.campustrack.app.notification.CampusNotificationHelper;
import com.google.android.gms.location.Geofence;
import com.google.android.gms.location.GeofencingEvent;

import java.util.List;

/**
 * Receives Android Geofencing transition broadcasts and delegates session state
 * transitions to {@link CampusSessionEngine}. Never marks subject attendance
 * automatically and never fabricates missing timestamps or durations.
 */
public class GeofenceReceiver extends BroadcastReceiver {

    @Override
    public void onReceive(Context context, Intent intent) {
        if (context == null || intent == null) {
            return;
        }
        if (!GeofenceManager.ACTION_GEOFENCE_EVENT.equals(intent.getAction())) {
            return;
        }

        GeofencingEvent event = GeofencingEvent.fromIntent(intent);
        if (event == null) {
            return;
        }
        if (event.hasError()) {
            GeofencePreferences.setLastError(
                    context.getApplicationContext(),
                    "Geofence transition error (" + event.getErrorCode() + ")."
            );
            return;
        }

        int transition = event.getGeofenceTransition();
        if (transition != Geofence.GEOFENCE_TRANSITION_ENTER
                && transition != Geofence.GEOFENCE_TRANSITION_EXIT) {
            return;
        }

        List<Geofence> triggering = event.getTriggeringGeofences();
        if (triggering == null || triggering.isEmpty()) {
            return;
        }

        boolean matchesCampus = false;
        for (Geofence geofence : triggering) {
            if (GeofenceManager.GEOFENCE_REQUEST_ID.equals(geofence.getRequestId())) {
                matchesCampus = true;
                break;
            }
        }
        if (!matchesCampus) {
            return;
        }

        final Context appContext = context.getApplicationContext();
        final long eventTime = System.currentTimeMillis();
        final PendingResult pendingResult = goAsync();

        AppDatabase.databaseWriteExecutor.execute(() -> {
            try {
                AppDatabase db = AppDatabase.getInstance(appContext);
                CampusSessionDao sessionDao = db.campusSessionDao();
                db.runInTransaction(() -> {
                    CampusSessionEntity active = sessionDao.getLatestByStatusSync(SessionStatus.ACTIVE);
                    TransitionResult result;
                    if (transition == Geofence.GEOFENCE_TRANSITION_ENTER) {
                        result = CampusSessionEngine.handleEnter(active, eventTime, EventSource.GEOFENCE);
                    } else {
                        CampusSessionEntity latestCompleted =
                                sessionDao.getLatestByStatusSync(SessionStatus.COMPLETED);
                        result = CampusSessionEngine.handleExit(
                                active, latestCompleted, eventTime, EventSource.GEOFENCE
                        );
                    }

                    if (result.action == TransitionAction.INSERT_SESSION && result.session != null) {
                        sessionDao.insert(result.session);
                    } else if (result.action == TransitionAction.UPDATE_SESSION && result.session != null) {
                        sessionDao.update(result.session);
                    }

                    GeofencePreferences.setCampusStatus(appContext, result.campusStatus, eventTime);
                    GeofencePreferences.setLastError(appContext, null);

                    if (result.action == TransitionAction.INSERT_SESSION
                            && result.session != null
                            && result.session.sessionStatus == SessionStatus.ACTIVE) {
                        CampusNotificationHelper.notifyEntry(appContext);
                    } else if (result.action == TransitionAction.UPDATE_SESSION
                            && result.session != null
                            && result.session.sessionStatus == SessionStatus.COMPLETED) {
                        CampusNotificationHelper.notifyExit(appContext);
                    } else if (result.session != null
                            && result.session.sessionStatus == SessionStatus.NEEDS_REVIEW
                            && result.action != TransitionAction.NO_OP_DUPLICATE_ENTER
                            && result.action != TransitionAction.NO_OP_DUPLICATE_EXIT) {
                        CampusNotificationHelper.notifyNeedsReview(appContext);
                    }
                });

                // Evaluate smart automatic subject attendance when campus ENTER is verified.
                if (transition == Geofence.GEOFENCE_TRANSITION_ENTER) {
                    AutoAttendanceEvaluator.evaluateWithVerifiedPresenceSync(appContext, eventTime);
                }
            } catch (Exception e) {
                GeofencePreferences.setLastError(appContext, e.getMessage());
            } finally {
                pendingResult.finish();
            }
        });
    }
}
