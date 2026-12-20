package com.campustrack.app.ui.subjects;

import android.app.Application;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;

import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.repository.SubjectRepository;

import java.util.Calendar;
import java.util.List;

/**
 * ViewModel exposing persisted subjects from Room to {@link SubjectsFragment}.
 */
public class SubjectsViewModel extends AndroidViewModel {

    private final SubjectRepository repository;
    private final LiveData<List<SubjectEntity>> activeSubjects;
    private final LiveData<List<TimetableEntryEntity>> todayTimetable;

    public SubjectsViewModel(@NonNull Application application) {
        super(application);
        this.repository = new SubjectRepository(application);
        this.activeSubjects = repository.observeActiveSubjects();
        this.todayTimetable = repository.observeTimetableForDay(getTodayIsoDay());
    }

    public LiveData<List<SubjectEntity>> getActiveSubjects() {
        return activeSubjects;
    }

    public LiveData<List<TimetableEntryEntity>> getTodayTimetable() {
        return todayTimetable;
    }

    private int getTodayIsoDay() {
        int calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        // Calendar: SUNDAY=1, MONDAY=2 ... SATURDAY=7 -> ISO: MONDAY=1 ... SUNDAY=7
        return calDay == Calendar.SUNDAY ? 7 : (calDay - 1);
    }

    public void addSubject(
            @NonNull String name,
            @Nullable String code,
            boolean autoAttendanceEnabled,
            @Nullable SubjectRepository.ResultCallback callback
    ) {
        repository.addSubject(name, code, autoAttendanceEnabled, callback);
    }

    public void deleteSubject(@NonNull SubjectEntity subject) {
        repository.deleteSubject(subject);
    }
}
