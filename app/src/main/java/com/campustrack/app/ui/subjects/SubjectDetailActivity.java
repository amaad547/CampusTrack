package com.campustrack.app.ui.subjects;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;
import android.widget.ArrayAdapter;

import com.campustrack.app.data.preferences.AttendancePreferences;
import com.campustrack.app.ui.common.AnimationUtils;
import com.campustrack.app.ui.predictor.AttendancePredictorActivity;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.ActivitySubjectDetailBinding;
import com.campustrack.app.databinding.DialogAddSubjectBinding;
import com.campustrack.app.databinding.DialogAddTimetableBinding;
import com.campustrack.app.databinding.DialogRecordAttendanceBinding;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.usecase.AttendanceCalculator;
import com.campustrack.app.domain.usecase.AutoAttendanceEngine;
import com.campustrack.app.notification.CampusNotificationHelper;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

/**
 * Displays actual attendance, 75% target projections, weekly timetable periods,
 * and manually recorded attendance history for a single subject.
 */
public class SubjectDetailActivity extends AppCompatActivity {

    public static final String EXTRA_SUBJECT_ID = "extra_subject_id";

    private ActivitySubjectDetailBinding binding;
    private SubjectRepository repository;
    private long subjectId;
    private SubjectEntity currentSubject;
    private boolean pendingLowAttendanceCheck = false;
    private AttendanceRecordAdapter historyAdapter;
    private TimetableEntryAdapter timetableAdapter;
    private List<SubjectAttendanceEntity> allRecords = Collections.emptyList();
    private AttendanceStatus activeStatusFilter = null; // null = All

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivitySubjectDetailBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        subjectId = getIntent().getLongExtra(EXTRA_SUBJECT_ID, -1L);
        if (subjectId <= 0L) {
            finish();
            return;
        }

        repository = new SubjectRepository(this);
        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        historyAdapter = new AttendanceRecordAdapter();
        historyAdapter.setOnRecordClickListener(this::showEditAttendanceDialog);
        binding.recyclerAttendanceHistory.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerAttendanceHistory.setAdapter(historyAdapter);

        timetableAdapter = new TimetableEntryAdapter();
        timetableAdapter.setOnDeleteClickListener(entry -> repository.deleteTimetableEntry(entry));
        binding.recyclerTimetable.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerTimetable.setAdapter(timetableAdapter);

        binding.buttonRecordAttendance.setOnClickListener(v -> showRecordAttendanceDialog());
        binding.buttonAddPeriod.setOnClickListener(v -> showAddTimetableDialog());
        binding.buttonEditSubject.setOnClickListener(v -> showEditSubjectDialog());
        binding.buttonDeleteSubject.setOnClickListener(v -> confirmDeleteSubject());
        binding.textOpenPredictor.setOnClickListener(v ->
                startActivity(new Intent(this, AttendancePredictorActivity.class))
        );
        binding.chipGroupHistoryFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_att_present)) {
                activeStatusFilter = AttendanceStatus.PRESENT;
            } else if (checkedIds.contains(R.id.chip_att_absent)) {
                activeStatusFilter = AttendanceStatus.ABSENT;
            } else if (checkedIds.contains(R.id.chip_att_cancelled)) {
                activeStatusFilter = AttendanceStatus.CANCELLED;
            } else {
                activeStatusFilter = null;
            }
            renderFilteredHistory();
        });

        repository.observeSubjectById(subjectId).observe(this, subject -> {
            if (subject == null) {
                return;
            }
            currentSubject = subject;
            renderSubject(subject);
            if (pendingLowAttendanceCheck) {
                pendingLowAttendanceCheck = false;
                if (subject.totalClasses > 0) {
                    int absent = Math.max(0, subject.totalClasses - subject.attendedClasses);
                    double pct = AttendanceCalculator.calculatePercentage(subject.attendedClasses, absent);
                    int targetPct = AttendancePreferences.getTargetPercent(this);
                    if (pct < targetPct) {
                        CampusNotificationHelper.notifyLowAttendance(
                                this, subject.id, subject.name, pct
                        );
                    }
                }
            }
        });

        repository.observeAttendanceForSubject(subjectId).observe(this, records -> {
            allRecords = records != null ? records : Collections.emptyList();
            renderFilteredHistory();
        });

        repository.observeTimetableForSubject(subjectId).observe(this, entries -> {
            timetableAdapter.submitList(entries);
            boolean empty = entries == null || entries.isEmpty();
            binding.recyclerTimetable.setVisibility(empty ? View.GONE : View.VISIBLE);
            binding.textTimetableEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        });
    }

    private void renderFilteredHistory() {
        List<SubjectAttendanceEntity> filtered;
        if (activeStatusFilter == null) {
            filtered = allRecords;
        } else {
            filtered = new ArrayList<>();
            for (SubjectAttendanceEntity r : allRecords) {
                if (r.status == activeStatusFilter) {
                    filtered.add(r);
                }
            }
        }
        historyAdapter.submitList(filtered);
        boolean empty = filtered.isEmpty();
        binding.recyclerAttendanceHistory.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textAttendanceEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (empty) {
            binding.textAttendanceEmpty.setText(
                    allRecords.isEmpty()
                            ? R.string.subject_detail_history_empty
                            : R.string.attendance_filter_empty
            );
        }
    }

    private void renderSubject(SubjectEntity subject) {
        binding.toolbar.setTitle(subject.name);
        binding.toolbar.setSubtitle(subject.code);

        int targetPct = AttendancePreferences.getTargetPercent(this);
        double targetDecimal = targetPct / 100.0;
        binding.textDetailTargetBadge.setText(getString(R.string.subject_detail_target_format, targetPct));

        int present = subject.attendedClasses;
        int total = subject.totalClasses;
        int absent = Math.max(0, total - present);
        double pct = AttendanceCalculator.calculatePercentage(present, absent);

        int accentColor = ContextCompat.getColor(
                this,
                total == 0
                        ? R.color.status_neutral
                        : (pct >= targetPct ? R.color.status_positive : R.color.status_warning)
        );

        binding.textDetailPercentage.setText(
                total > 0 ? String.format(Locale.US, "%.1f%%", pct) : getString(R.string.home_time_dash)
        );
        binding.textDetailPercentage.setTextColor(accentColor);
        binding.progressDetail.setIndicatorColor(accentColor);
        AnimationUtils.animateProgress(binding.progressDetail, total > 0 ? (int) Math.round(pct) : 0);

        binding.textDetailTotal.setText(String.valueOf(total));
        binding.textDetailPresent.setText(String.valueOf(present));
        binding.textDetailAbsent.setText(String.valueOf(absent));

        if (total == 0) {
            binding.textDetailProjection.setText(R.string.subject_detail_no_classes);
        } else if (pct >= targetPct) {
            int canMiss = AttendanceCalculator.calculateClassesCanMiss(present, absent, targetDecimal);
            if (canMiss > 0) {
                binding.textDetailProjection.setText(
                        getString(R.string.subject_detail_can_miss_target_format, canMiss, targetPct)
                );
            } else {
                binding.textDetailProjection.setText(
                        getString(R.string.subject_detail_can_miss_zero_target_format, targetPct)
                );
            }
        } else {
            int needed = AttendanceCalculator.calculateClassesNeeded(present, absent, targetDecimal);
            binding.textDetailProjection.setText(
                    getString(R.string.subject_detail_need_target_format, Math.max(0, needed), targetPct)
            );
        }
    }

    private void showRecordAttendanceDialog() {
        DialogRecordAttendanceBinding dBinding = DialogRecordAttendanceBinding.inflate(getLayoutInflater());
        Calendar cal = Calendar.getInstance();
        SimpleDateFormat isoFmt = new SimpleDateFormat("yyyy-MM-dd", Locale.US);
        final String[] selectedDate = {isoFmt.format(cal.getTime())};
        dBinding.textAttendanceDate.setText(selectedDate[0]);

        dBinding.buttonPickDate.setOnClickListener(v -> new DatePickerDialog(
                this,
                (view, year, month, dayOfMonth) -> {
                    cal.set(year, month, dayOfMonth);
                    selectedDate[0] = isoFmt.format(cal.getTime());
                    dBinding.textAttendanceDate.setText(selectedDate[0]);
                },
                cal.get(Calendar.YEAR),
                cal.get(Calendar.MONTH),
                cal.get(Calendar.DAY_OF_MONTH)
        ).show());

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.subject_detail_record_btn)
                .setView(dBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    AttendanceStatus status = getSelectedStatus(dBinding);
                    int slot = parseSlot(dBinding.editPeriodSlot.getText() != null
                            ? dBinding.editPeriodSlot.getText().toString()
                            : "0");
                    String notes = dBinding.editAttendanceNotes.getText() != null
                            ? dBinding.editAttendanceNotes.getText().toString().trim()
                            : null;

                    repository.recordAttendance(
                            subjectId, null, selectedDate[0], slot, status,
                            (notes == null || notes.isEmpty()) ? null : notes,
                            new SubjectRepository.ResultCallback() {
                                @Override
                                public void onSuccess() {
                                    pendingLowAttendanceCheck = (status == AttendanceStatus.ABSENT);
                                    runOnUiThread(() -> {
                                        showSnackbar(getString(R.string.attendance_saved));
                                        dialog.dismiss();
                                    });
                                }

                                @Override
                                public void onError(String message, boolean isDuplicate) {
                                    runOnUiThread(() -> showSnackbar(
                                            message != null ? message : "Could not save attendance."
                                    ));
                                }
                            }
                    );
                }));
        dialog.show();
    }

    private void showEditAttendanceDialog(SubjectAttendanceEntity record) {
        DialogRecordAttendanceBinding dBinding = DialogRecordAttendanceBinding.inflate(getLayoutInflater());
        dBinding.textAttendanceDate.setText(record.classDate);
        dBinding.buttonPickDate.setVisibility(View.GONE);
        dBinding.editPeriodSlot.setText(String.valueOf(record.periodSlot));
        dBinding.editPeriodSlot.setEnabled(false);
        dBinding.layoutCorrectionReason.setVisibility(View.VISIBLE);
        if (record.notes != null) {
            dBinding.editAttendanceNotes.setText(record.notes);
        }
        if (record.correctionReason != null) {
            dBinding.editCorrectionReason.setText(record.correctionReason);
        }

        if (record.status == AttendanceStatus.ABSENT) {
            dBinding.radioAbsent.setChecked(true);
        } else if (record.status == AttendanceStatus.CANCELLED) {
            dBinding.radioCancelled.setChecked(true);
        } else {
            dBinding.radioPresent.setChecked(true);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.attendance_edit_title)
                .setView(dBinding.getRoot())
                .setNeutralButton(R.string.session_edit_delete, (d, w) -> {
                    repository.deleteAttendanceRecord(record);
                    showSnackbar(getString(R.string.attendance_deleted));
                })
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, (d, w) -> {
                    AttendanceStatus newStatus = getSelectedStatus(dBinding);
                    String newNotes = dBinding.editAttendanceNotes.getText() != null
                            ? dBinding.editAttendanceNotes.getText().toString().trim()
                            : null;
                    String reason = dBinding.editCorrectionReason.getText() != null
                            ? dBinding.editCorrectionReason.getText().toString().trim()
                            : null;
                    new MaterialAlertDialogBuilder(this)
                            .setTitle(R.string.attendance_confirm_change_title)
                            .setMessage(R.string.attendance_confirm_change_message)
                            .setNegativeButton(R.string.common_cancel, null)
                            .setPositiveButton(R.string.attendance_confirm_change_btn, (cd, cw) ->
                                    repository.updateAttendanceRecord(
                                            record,
                                            newStatus,
                                            (newNotes == null || newNotes.isEmpty()) ? null : newNotes,
                                            (reason == null || reason.isEmpty()) ? null : reason,
                                            new SubjectRepository.ResultCallback() {
                                                @Override
                                                public void onSuccess() {
                                                    pendingLowAttendanceCheck = (newStatus == AttendanceStatus.ABSENT);
                                                    runOnUiThread(() -> showSnackbar(getString(R.string.attendance_updated)));
                                                }

                                                @Override
                                                public void onError(String message, boolean isDuplicate) {
                                                    runOnUiThread(() -> showSnackbar(String.valueOf(message)));
                                                }
                                            }
                                    ))
                            .show();
                })
                .show();
    }

    private void showAddTimetableDialog() {
        DialogAddTimetableBinding dBinding = DialogAddTimetableBinding.inflate(getLayoutInflater());
        String[] days = {"Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday", "Sunday"};
        ArrayAdapter<String> spinnerAdapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_dropdown_item, days
        );
        dBinding.spinnerDayOfWeek.setAdapter(spinnerAdapter);

        final String[] startTime = {"09:00"};
        final String[] endTime = {"10:00"};
        dBinding.buttonPickStart.setText(startTime[0]);
        dBinding.buttonPickEnd.setText(endTime[0]);

        dBinding.buttonPickStart.setOnClickListener(v -> pickTime(9, 0, val -> {
            startTime[0] = val;
            dBinding.buttonPickStart.setText(val);
        }));
        dBinding.buttonPickEnd.setOnClickListener(v -> pickTime(10, 0, val -> {
            endTime[0] = val;
            dBinding.buttonPickEnd.setText(val);
        }));

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.timetable_add_title)
                .setView(dBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, (d, w) -> {
                    if (!AutoAttendanceEngine.isValidTimeRange(startTime[0], endTime[0])) {
                        showSnackbar(getString(R.string.timetable_invalid_range));
                        return;
                    }
                    int dayIso = dBinding.spinnerDayOfWeek.getSelectedItemPosition() + 1;
                    String label = dBinding.editPeriodLabel.getText() != null
                            ? dBinding.editPeriodLabel.getText().toString().trim()
                            : null;
                    repository.addTimetableEntry(
                            subjectId, dayIso, startTime[0], endTime[0], label,
                            new SubjectRepository.ResultCallback() {
                                @Override
                                public void onSuccess() {
                                    runOnUiThread(() -> showSnackbar(getString(R.string.timetable_saved)));
                                }

                                @Override
                                public void onError(String message, boolean isDuplicate) {
                                    runOnUiThread(() -> showSnackbar(String.valueOf(message)));
                                }
                            }
                    );
                })
                .show();
    }

    private void showEditSubjectDialog() {
        if (currentSubject == null) {
            return;
        }
        DialogAddSubjectBinding dBinding = DialogAddSubjectBinding.inflate(getLayoutInflater());
        dBinding.editSubjectName.setText(currentSubject.name);
        if (currentSubject.code != null) {
            dBinding.editSubjectCode.setText(currentSubject.code);
        }
        dBinding.switchAutoAttendance.setChecked(currentSubject.autoAttendanceEnabled);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.subject_detail_edit)
                .setView(dBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = dBinding.editSubjectName.getText() != null
                            ? dBinding.editSubjectName.getText().toString().trim()
                            : "";
                    String code = dBinding.editSubjectCode.getText() != null
                            ? dBinding.editSubjectCode.getText().toString().trim()
                            : "";
                    if (name.isEmpty()) {
                        dBinding.layoutSubjectName.setError(getString(R.string.error_subject_name_required));
                        return;
                    }
                    currentSubject.name = name;
                    currentSubject.code = code.isEmpty() ? null : code;
                    currentSubject.autoAttendanceEnabled = dBinding.switchAutoAttendance.isChecked();
                    repository.updateSubject(currentSubject, new SubjectRepository.ResultCallback() {
                        @Override
                        public void onSuccess() {
                            runOnUiThread(() -> {
                                showSnackbar(getString(R.string.subjects_saved_message));
                                dialog.dismiss();
                            });
                        }

                        @Override
                        public void onError(String message, boolean isDuplicate) {
                            runOnUiThread(() -> showSnackbar(String.valueOf(message)));
                        }
                    });
                }));
        dialog.show();
    }

    private void confirmDeleteSubject() {
        if (currentSubject == null) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.subject_detail_delete_title)
                .setMessage(R.string.subject_detail_delete_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.session_edit_delete, (d, w) -> {
                    repository.deleteSubject(currentSubject);
                    finish();
                })
                .show();
    }

    private AttendanceStatus getSelectedStatus(DialogRecordAttendanceBinding dBinding) {
        if (dBinding.radioAbsent.isChecked()) {
            return AttendanceStatus.ABSENT;
        } else if (dBinding.radioCancelled.isChecked()) {
            return AttendanceStatus.CANCELLED;
        }
        return AttendanceStatus.PRESENT;
    }

    private int parseSlot(String raw) {
        try {
            return Math.max(0, Integer.parseInt(raw.trim()));
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    private interface OnTimeSelected {
        void onSelected(String formatted);
    }

    private void pickTime(int defaultHour, int defaultMinute, OnTimeSelected callback) {
        new TimePickerDialog(
                this,
                (view, hourOfDay, minute) ->
                        callback.onSelected(String.format(Locale.US, "%02d:%02d", hourOfDay, minute)),
                defaultHour,
                defaultMinute,
                true
        ).show();
    }

    private void showSnackbar(String message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_SHORT).show();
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
