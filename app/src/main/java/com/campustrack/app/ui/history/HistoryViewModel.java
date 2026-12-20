package com.campustrack.app.ui.history;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.repository.CampusRepository;

import java.util.List;

/**
 * ViewModel exposing persisted campus sessions from Room to {@link HistoryFragment}.
 */
public class HistoryViewModel extends AndroidViewModel {

    private final CampusRepository repository;
    private final LiveData<List<CampusSessionEntity>> allSessions;

    public HistoryViewModel(@NonNull Application application) {
        super(application);
        this.repository = new CampusRepository(application);
        this.allSessions = repository.observeAllSessions();
    }

    public LiveData<List<CampusSessionEntity>> getAllSessions() {
        return allSessions;
    }

    public void updateSession(
            @NonNull CampusSessionEntity session,
            CampusRepository.OperationCallback callback
    ) {
        repository.updateSession(session, callback);
    }

    public void deleteSession(@NonNull CampusSessionEntity session) {
        repository.deleteSession(session);
    }
}
