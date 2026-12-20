package com.campustrack.app.ui.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.data.repository.SubjectRepository;

import java.util.List;

/**
 * ViewModel supplying live offline Room data to the Home Dashboard.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final LiveData<CampusLocationEntity> activeLocation;
    private final LiveData<List<CampusSessionEntity>> allSessions;
    private final LiveData<List<SubjectEntity>> activeSubjects;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        CampusRepository campusRepository = new CampusRepository(application);
        SubjectRepository subjectRepository = new SubjectRepository(application);
        this.activeLocation = campusRepository.observeActiveLocation();
        this.allSessions = campusRepository.observeAllSessions();
        this.activeSubjects = subjectRepository.observeActiveSubjects();
    }

    public LiveData<CampusLocationEntity> getActiveLocation() {
        return activeLocation;
    }

    public LiveData<List<CampusSessionEntity>> getAllSessions() {
        return allSessions;
    }

    public LiveData<List<SubjectEntity>> getActiveSubjects() {
        return activeSubjects;
    }
}
