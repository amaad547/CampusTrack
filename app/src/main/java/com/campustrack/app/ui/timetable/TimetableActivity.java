package com.campustrack.app.ui.timetable;

import android.app.TimePickerDialog;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.widget.ArrayAdapter;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.ActivityTimetableBinding;
import com.campustrack.app.databinding.DialogTimetableEditorBinding;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine;
import com.campustrack.app.domain.usecase.SmartTimetableEngine;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.DaySummary;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.ScheduleSlot;
import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Weekly Timetable screen (Monday–Sunday) with multi-day schedule creation,
 * editing, deletion, free-period gaps, overlap warnings, and live countdown banner.
 */
public class TimetableActivity extends AppCompatActivity {

    private static final long REFRESH_INTERVAL_MILLIS = 60_000L;

    private ActivityTimetableBinding binding;
    private SubjectRepository repository;
    private WeeklyTimetableAdapter adapter;

    private final List<SubjectEntity> subjects = new ArrayList<>();
    private final Map<Long, String> subjectNames = new HashMap<>();
    private List<TimetableEntryEntity> allEntries = new ArrayList<>();
    private int selectedIsoDay = 1;

    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            renderSelectedDay();
            clockHandler.postDelayed(this, REFRESH_INTERVAL_MILLIS);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityTimetableBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = new SubjectRepository(this);
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        adapter = new WeeklyTimetableAdapter();
        adapter.setListener(new WeeklyTimetableAdapter.OnScheduleActionListener() {
            @Override
            public void onEdit(TimetableEntryEntity entry) {
                showScheduleEditorDialog(entry);
            }

            @Override
            public void onDelete(TimetableEntryEntity entry) {
                confirmDelete(entry);
            }
        });
        binding.recyclerWeeklyTimetable.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerWeeklyTimetable.setAdapter(adapter);

        selectedIsoDay = getTodayIsoDay();
        binding.chipGroupDays.check(chipIdForIsoDay(selectedIsoDay));

        binding.chipGroupDays.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                selectedIsoDay = isoDayForChipId(checkedIds.get(0));
                renderSelectedDay();
            }
        });

        binding.fabAddClass.setOnClickListener(v -> {
            if (subjects.isEmpty()) {
                Snackbar.make(binding.getRoot(), R.string.timetable_no_subjects, Snackbar.LENGTH_LONG).show();
                return;
            }
            showScheduleEditorDialog(null);
        });

        repository.observeActiveSubjects().observe(this, list -> {
            subjects.clear();
            subjectNames.clear();
            if (list != null) {
                subjects.addAll(list);
                for (SubjectEntity s : list) {
                    subjectNames.put(s.id, s.name);
                }
            }
            renderSelectedDay();
        });

        repository.observeAllTimetableEntries().observe(this, entries -> {
            allEntries = entries != null ? entries : new ArrayList<>();
            binding.toolbar.setSubtitle(getString(R.string.timetable_weekly_subtitle_format, allEntries.size()));
            renderSelectedDay();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        renderSelectedDay();
        clockHandler.postDelayed(clockRunnable, REFRESH_INTERVAL_MILLIS);
    }

    @Override
    protected void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }

    private void renderSelectedDay() {
        List<TimetableEntryEntity> dayEntries = new ArrayList<>();
        for (TimetableEntryEntity e : allEntries) {
            if (e.dayOfWeek == selectedIsoDay) {
                dayEntries.add(e);
            }
        }

        Calendar cal = Calendar.getInstance();
        int currentMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        boolean isToday = (selectedIsoDay == getTodayIsoDay());

        List<ScheduleSlot> slots = SmartTimetableEngine.buildDaySchedule(
                dayEntries, subjectNames, currentMinutes, isToday
        );
        adapter.submitList(slots);

        boolean empty = slots.isEmpty();
        binding.recyclerWeeklyTimetable.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.layoutTimetableEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);

        if (isToday && !dayEntries.isEmpty()) {
            DaySummary summary = SmartTimetableEngine.computeTodaySummary(
                    dayEntries, subjectNames, currentMinutes
            );
            String banner;
            if (summary.ongoingSlot != null) {
                banner = getString(
                        R.string.timetable_home_now_format,
                        summary.ongoingSlot.subjectName,
                        summary.ongoingSlot.startTime,
                        summary.ongoingSlot.endTime
                );
            } else if (summary.nextClass != null) {
                banner = getString(
                        R.string.timetable_home_next_format,
                        summary.nextClass.subjectName,
                        SmartTimetableEngine.formatCountdown(summary.nextClass.minutesUntilStart),
                        summary.nextClass.entry.startTime
                );
            } else {
                banner = getString(R.string.timetable_home_no_more);
            }
            binding.textTodayBanner.setText(banner);
            binding.cardTodayBanner.setVisibility(View.VISIBLE);
        } else {
            binding.cardTodayBanner.setVisibility(View.GONE);
        }
    }

    private void showScheduleEditorDialog(@Nullable TimetableEntryEntity editing) {
        if (subjects.isEmpty()) {
            Snackbar.make(binding.getRoot(), R.string.timetable_no_subjects, Snackbar.LENGTH_LONG).show();
            return;
        }

        DialogTimetableEditorBinding dBinding = DialogTimetableEditorBinding.inflate(getLayoutInflater());
        List<String> subjectLabels = new ArrayList<>();
        int initialSubjectIdx = 0;
        for (int i = 0; i < subjects.size(); i++) {
            SubjectEntity s = subjects.get(i);
            subjectLabels.add(s.name);
            if (editing != null && s.id == editing.subjectId) {
                initialSubjectIdx = i;
            }
        }
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, subjectLabels
        );
        dBinding.spinnerSubject.setAdapter(spinnerAdapter);
        dBinding.spinnerSubject.setSelection(initialSubjectIdx);

        Chip[] dayChips = {
                dBinding.editDayMon, dBinding.editDayTue, dBinding.editDayWed,
                dBinding.editDayThu, dBinding.editDayFri, dBinding.editDaySat, dBinding.editDaySun
        };

        if (editing != null) {
            dBinding.chipGroupEditDays.setSingleSelection(true);
            int idx = Math.max(0, Math.min(6, editing.dayOfWeek - 1));
            dayChips[idx].setChecked(true);
        } else {
            int idx = Math.max(0, Math.min(6, selectedIsoDay - 1));
            dayChips[idx].setChecked(true);
        }

        final String[] startTime = {editing != null ? editing.startTime : "09:00"};
        final String[] endTime = {editing != null ? editing.endTime : "10:00"};
        dBinding.buttonStartTime.setText(startTime[0]);
        dBinding.buttonEndTime.setText(endTime[0]);

        if (editing != null && editing.periodLabel != null) {
            dBinding.editRoomNumber.setText(editing.periodLabel);
        }

        dBinding.buttonStartTime.setOnClickListener(v -> {
            int mins = Math.max(0, AutoAttendanceEngine.parseMinutesOfDay(startTime[0]));
            pickTime(mins / 60, mins % 60, val -> {
                startTime[0] = val;
                dBinding.buttonStartTime.setText(val);
            });
        });
        dBinding.buttonEndTime.setOnClickListener(v -> {
            int mins = Math.max(0, AutoAttendanceEngine.parseMinutesOfDay(endTime[0]));
            pickTime(mins / 60, mins % 60, val -> {
                endTime[0] = val;
                dBinding.buttonEndTime.setText(val);
            });
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(editing != null ? R.string.timetable_edit_class : R.string.timetable_add_class)
                .setView(dBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (!AutoAttendanceEngine.isValidTimeRange(startTime[0], endTime[0])) {
                        Snackbar.make(binding.getRoot(), R.string.timetable_invalid_range, Snackbar.LENGTH_LONG).show();
                        return;
                    }

                    List<Integer> selectedDays = new ArrayList<>();
                    for (int i = 0; i < dayChips.length; i++) {
                        if (dayChips[i].isChecked()) {
                            selectedDays.add(i + 1);
                        }
                    }
                    if (selectedDays.isEmpty()) {
                        Snackbar.make(binding.getRoot(), R.string.timetable_select_one_day, Snackbar.LENGTH_SHORT).show();
                        return;
                    }

                    long subjectId = subjects.get(dBinding.spinnerSubject.getSelectedItemPosition()).id;
                    String room = dBinding.editRoomNumber.getText() != null
                            ? dBinding.editRoomNumber.getText().toString().trim()
                            : null;

                    if (editing != null) {
                        editing.subjectId = subjectId;
                        editing.dayOfWeek = selectedDays.get(0);
                        editing.startTime = startTime[0];
                        editing.endTime = endTime[0];
                        editing.periodLabel = (room == null || room.isEmpty()) ? null : room;
                        repository.updateTimetableEntry(editing, (saved, skipped, overlap, error) ->
                                runOnUiThread(() -> {
                                    if (error != null) {
                                        Snackbar.make(binding.getRoot(), error, Snackbar.LENGTH_LONG).show();
                                    } else {
                                        Snackbar.make(
                                                binding.getRoot(),
                                                overlap
                                                        ? R.string.timetable_saved_with_overlap
                                                        : R.string.timetable_saved,
                                                Snackbar.LENGTH_LONG
                                        ).show();
                                        dialog.dismiss();
                                    }
                                }));
                    } else {
                        repository.addTimetableEntriesForDays(
                                subjectId, selectedDays, startTime[0], endTime[0], room,
                                (saved, skipped, overlap, error) -> runOnUiThread(() -> {
                                    if (error != null) {
                                        Snackbar.make(binding.getRoot(), error, Snackbar.LENGTH_LONG).show();
                                    } else if (saved == 0 && skipped > 0) {
                                        Snackbar.make(binding.getRoot(), R.string.timetable_duplicate_skipped, Snackbar.LENGTH_LONG).show();
                                    } else {
                                        String msg = overlap
                                                ? getString(R.string.timetable_saved_with_overlap)
                                                : getString(R.string.timetable_saved_count_format, saved);
                                        Snackbar.make(binding.getRoot(), msg, Snackbar.LENGTH_LONG).show();
                                        dialog.dismiss();
                                    }
                                })
                        );
                    }
                }));

        dialog.show();
    }

    private void confirmDelete(TimetableEntryEntity entry) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.timetable_delete_title)
                .setMessage(R.string.timetable_delete_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.session_edit_delete, (d, w) -> {
                    repository.deleteTimetableEntry(entry);
                    Snackbar.make(binding.getRoot(), R.string.timetable_deleted_message, Snackbar.LENGTH_SHORT).show();
                })
                .show();
    }

    private interface OnTimeSelected {
        void onSelected(String formatted);
    }

    private void pickTime(int hour, int minute, OnTimeSelected callback) {
        new TimePickerDialog(
                this,
                (view, h, m) -> callback.onSelected(String.format(Locale.US, "%02d:%02d", h, m)),
                hour,
                minute,
                true
        ).show();
    }

    private int getTodayIsoDay() {
        int calDay = Calendar.getInstance().get(Calendar.DAY_OF_WEEK);
        return calDay == Calendar.SUNDAY ? 7 : (calDay - 1);
    }

    private int chipIdForIsoDay(int isoDay) {
        switch (isoDay) {
            case 2: return R.id.chip_day_tue;
            case 3: return R.id.chip_day_wed;
            case 4: return R.id.chip_day_thu;
            case 5: return R.id.chip_day_fri;
            case 6: return R.id.chip_day_sat;
            case 7: return R.id.chip_day_sun;
            default: return R.id.chip_day_mon;
        }
    }

    private int isoDayForChipId(int chipId) {
        if (chipId == R.id.chip_day_tue) return 2;
        if (chipId == R.id.chip_day_wed) return 3;
        if (chipId == R.id.chip_day_thu) return 4;
        if (chipId == R.id.chip_day_fri) return 5;
        if (chipId == R.id.chip_day_sat) return 6;
        if (chipId == R.id.chip_day_sun) return 7;
        return 1;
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
