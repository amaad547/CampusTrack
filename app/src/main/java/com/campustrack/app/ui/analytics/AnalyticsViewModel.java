package com.campustrack.app.ui.analytics;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.domain.model.AttendanceStatus;

import java.util.List;

/**
 * ViewModel supplying live offline Room records to {@link AnalyticsFragment}.
 */
public class AnalyticsViewModel extends AndroidViewModel {

    private final LiveData<List<SubjectEntity>> activeSubjects;
    private final LiveData<List<SubjectAttendanceEntity>> allAttendance;
    private final LiveData<Integer> totalCancelled;
    private final LiveData<List<CampusSessionEntity>> allSessions;

    public AnalyticsViewModel(@NonNull Application application) {
        super(application);
        SubjectRepository subjectRepo = new SubjectRepository(application);
        CampusRepository campusRepo = new CampusRepository(application);
        this.activeSubjects = subjectRepo.observeActiveSubjects();
        this.allAttendance = subjectRepo.observeAllAttendance();
        this.totalCancelled = subjectRepo.observeTotalByStatus(AttendanceStatus.CANCELLED);
        this.allSessions = campusRepo.observeAllSessions();
    }

    public LiveData<List<SubjectEntity>> getActiveSubjects() {
        return activeSubjects;
    }

    public LiveData<List<SubjectAttendanceEntity>> getAllAttendance() {
        return allAttendance;
    }

    public LiveData<Integer> getTotalCancelled() {
        return totalCancelled;
    }

    public LiveData<List<CampusSessionEntity>> getAllSessions() {
        return allSessions;
    }
}
