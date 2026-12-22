package com.campustrack.app.ui.calendar;

import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.GridLayoutManager;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.ActivityAttendanceCalendarBinding;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.CalendarCell;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.MonthlyStats;
import com.google.android.material.chip.Chip;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Visual monthly attendance calendar backed by live Room records.
 */
public class AttendanceCalendarActivity extends AppCompatActivity {

    private ActivityAttendanceCalendarBinding binding;
    private CalendarDayAdapter dayAdapter;
    private CalendarDateDetailAdapter detailAdapter;

    private final List<SubjectEntity> subjects = new ArrayList<>();
    private final Map<Long, String> subjectNames = new HashMap<>();
    private final Map<Long, TimetableEntryEntity> timetableById = new HashMap<>();
    private List<SubjectAttendanceEntity> allRecords = new ArrayList<>();

    private int displayYear;
    private int displayMonth; // 0-based
    private final String todayIso = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Calendar.getInstance().getTime());
    private String selectedIsoDate = todayIso;
    @Nullable
    private Long selectedSubjectFilter = null; // null = All Subjects

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAttendanceCalendarBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        Calendar now = Calendar.getInstance();
        displayYear = now.get(Calendar.YEAR);
        displayMonth = now.get(Calendar.MONTH);

        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        dayAdapter = new CalendarDayAdapter();
        dayAdapter.setOnDayClickListener(iso -> {
            selectedIsoDate = iso;
            renderCalendarAndDetails();
        });
        binding.recyclerCalendarGrid.setLayoutManager(new GridLayoutManager(this, 7));
        binding.recyclerCalendarGrid.setAdapter(dayAdapter);

        detailAdapter = new CalendarDateDetailAdapter();
        binding.recyclerDateDetails.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerDateDetails.setAdapter(detailAdapter);

        binding.buttonPrevMonth.setOnClickListener(v -> shiftMonth(-1));
        binding.buttonNextMonth.setOnClickListener(v -> shiftMonth(1));

        SubjectRepository repository = new SubjectRepository(this);
        repository.observeActiveSubjects().observe(this, list -> {
            subjects.clear();
            subjectNames.clear();
            if (list != null) {
                subjects.addAll(list);
                for (SubjectEntity s : list) {
                    subjectNames.put(s.id, s.name);
                }
            }
            detailAdapter.updateLookups(subjectNames, timetableById);
            rebuildSubjectFilterChips();
            renderCalendarAndDetails();
        });

        repository.observeAllTimetableEntries().observe(this, entries -> {
            timetableById.clear();
            if (entries != null) {
                for (TimetableEntryEntity e : entries) {
                    timetableById.put(e.id, e);
                }
            }
            detailAdapter.updateLookups(subjectNames, timetableById);
        });

        repository.observeAllAttendance().observe(this, records -> {
            allRecords = records != null ? records : new ArrayList<>();
            renderCalendarAndDetails();
        });
    }

    private void shiftMonth(int delta) {
        Calendar cal = Calendar.getInstance();
        cal.set(displayYear, displayMonth, 1);
        cal.add(Calendar.MONTH, delta);
        displayYear = cal.get(Calendar.YEAR);
        displayMonth = cal.get(Calendar.MONTH);
        renderCalendarAndDetails();
    }

    private void rebuildSubjectFilterChips() {
        binding.chipGroupSubjects.removeAllViews();

        Chip allChip = createFilterChip(getString(R.string.calendar_all_subjects), null);
        int allId = View.generateViewId();
        allChip.setId(allId);
        binding.chipGroupSubjects.addView(allChip);

        int checkedId = allId;
        for (SubjectEntity s : subjects) {
            Chip chip = createFilterChip(s.name, s.id);
            int cid = View.generateViewId();
            chip.setId(cid);
            binding.chipGroupSubjects.addView(chip);
            if (selectedSubjectFilter != null && selectedSubjectFilter == s.id) {
                checkedId = cid;
            }
        }
        binding.chipGroupSubjects.check(checkedId);
    }

    private Chip createFilterChip(String label, @Nullable Long subjectId) {
        Chip chip = new Chip(this);
        chip.setText(label);
        chip.setCheckable(true);
        chip.setCheckedIconVisible(false);
        chip.setOnClickListener(v -> {
            selectedSubjectFilter = subjectId;
            renderCalendarAndDetails();
        });
        return chip;
    }

    private void renderCalendarAndDetails() {
        Calendar monthCal = Calendar.getInstance();
        monthCal.set(displayYear, displayMonth, 1);
        binding.textMonthLabel.setText(
                new SimpleDateFormat("MMMM yyyy", Locale.getDefault()).format(monthCal.getTime())
        );

        MonthlyStats stats = AttendanceCalendarEngine.computeMonthlyStats(
                displayYear, displayMonth, allRecords, selectedSubjectFilter
        );
        binding.textCalStatRecorded.setText(String.valueOf(stats.totalRecorded));
        binding.textCalStatPresent.setText(String.valueOf(stats.presentCount));
        binding.textCalStatAbsent.setText(String.valueOf(stats.absentCount));
        binding.textCalStatPercent.setText(
                stats.totalRecorded > 0
                        ? String.format(Locale.US, "%.1f%%", stats.percentage)
                        : getString(R.string.home_time_dash)
        );

        List<CalendarCell> cells = AttendanceCalendarEngine.buildMonthGrid(
                displayYear, displayMonth, todayIso, allRecords, selectedSubjectFilter
        );
        dayAdapter.submitCells(cells, selectedIsoDate);

        binding.textSelectedDateHeader.setText(selectedIsoDate);
        List<SubjectAttendanceEntity> dayRecords = AttendanceCalendarEngine.filterRecordsForDate(
                selectedIsoDate, allRecords, selectedSubjectFilter
        );
        detailAdapter.submitList(dayRecords);
        boolean empty = dayRecords.isEmpty();
        binding.recyclerDateDetails.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textDateDetailsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void applySystemBarAppearance() {
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean isLight = nightModeFlags != Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(isLight);
            controller.setAppearanceLightNavigationBars(isLight);
        }
    }
}
