package com.campustrack.app.ui.dashboard;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.local.entity.UserProfileEntity;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.data.repository.UserProfileRepository;

import java.util.Calendar;
import java.util.List;

/**
 * ViewModel supplying live offline Room data to the Home Dashboard.
 */
public class DashboardViewModel extends AndroidViewModel {

    private final LiveData<CampusLocationEntity> activeLocation;
    private final LiveData<List<CampusSessionEntity>> allSessions;
    private final LiveData<List<SubjectEntity>> activeSubjects;
    private final LiveData<UserProfileEntity> userProfile;
    private final LiveData<List<TimetableEntryEntity>> todayTimetable;

    public DashboardViewModel(@NonNull Application application) {
        super(application);
        CampusRepository campusRepository = new CampusRepository(application);
        SubjectRepository subjectRepository = new SubjectRepository(application);
        UserProfileRepository profileRepository = new UserProfileRepository(application);
        this.activeLocation = campusRepository.observeActiveLocation();
        this.allSessions = campusRepository.observeAllSessions();
        this.activeSubjects = subjectRepository.observeActiveSubjects();
        this.userProfile = profileRepository.observeProfile();
        int calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        int isoDay = calDay == Calendar.SUNDAY ? 7 : (calDay - 1);
        this.todayTimetable = subjectRepository.observeTimetableForDay(isoDay);
    }

    public LiveData<List<TimetableEntryEntity>> getTodayTimetable() {
        return todayTimetable;
    }

    public LiveData<UserProfileEntity> getUserProfile() {
        return userProfile;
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
