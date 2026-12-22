package com.campustrack.app.ui.history;

import android.app.TimePickerDialog;
import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.databinding.DialogEditSessionBinding;
import com.campustrack.app.databinding.FragmentHistoryBinding;
import com.campustrack.app.domain.model.ReviewStatus;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.ui.calendar.AttendanceCalendarActivity;
import com.campustrack.app.ui.common.SamplePreviewData.CampusSessionItem;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Campus visit history screen backed by Room via {@link HistoryViewModel}.
 * Allows users to inspect and manually correct incomplete/reviewable sessions
 * while preserving original event source metadata.
 */
public class HistoryFragment extends Fragment {

    private static final long WEEK_MILLIS = TimeUnit.DAYS.toMillis(7);

    private FragmentHistoryBinding binding;
    private HistoryViewModel viewModel;
    private CampusSessionAdapter adapter;
    private List<CampusSessionEntity> allSessions = new ArrayList<>();
    private final List<CampusSessionEntity> filteredEntities = new ArrayList<>();
    private int currentFilterId = R.id.chip_filter_all;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHistoryBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(HistoryViewModel.class);
        adapter = new CampusSessionAdapter();
        adapter.setOnSessionClickListener(position -> {
            if (position >= 0 && position < filteredEntities.size()) {
                showEditSessionDialog(filteredEntities.get(position));
            }
        });

        binding.recyclerHistory.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerHistory.setAdapter(adapter);

        binding.buttonOpenCalendar.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AttendanceCalendarActivity.class))
        );

        viewModel.getAllSessions().observe(getViewLifecycleOwner(), sessions -> {
            allSessions = sessions != null ? sessions : new ArrayList<>();
            applyFilter(currentFilterId);
        });

        binding.chipGroupFilters.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (!checkedIds.isEmpty()) {
                currentFilterId = checkedIds.get(0);
                applyFilter(currentFilterId);
            }
        });
    }

    private void applyFilter(int checkedId) {
        long weekCutoff = System.currentTimeMillis() - WEEK_MILLIS;
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM", Locale.getDefault());
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", Locale.getDefault());
        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

        filteredEntities.clear();
        List<CampusSessionItem> filtered = new ArrayList<>();
        for (CampusSessionEntity entity : allSessions) {
            boolean matchesWeek = entity.entryTimestamp >= weekCutoff;
            boolean needsReview = entity.sessionStatus == SessionStatus.INCOMPLETE
                    || entity.sessionStatus == SessionStatus.NEEDS_REVIEW;

            if (checkedId == R.id.chip_filter_week && !matchesWeek) {
                continue;
            }
            if (checkedId == R.id.chip_filter_review && !needsReview) {
                continue;
            }

            filteredEntities.add(entity);

            Date entryDate = new Date(entity.entryTimestamp);
            String exitLabel = entity.exitTimestamp != null
                    ? timeFmt.format(new Date(entity.exitTimestamp))
                    : getString(entity.sessionStatus == SessionStatus.ACTIVE
                    ? R.string.status_active
                    : R.string.campus_status_unknown);
            String durationLabel = entity.durationMillis != null
                    ? formatDuration(entity.durationMillis)
                    : getString(R.string.campus_status_unknown);

            filtered.add(new CampusSessionItem(
                    dateFmt.format(entryDate),
                    dayFmt.format(entryDate),
                    timeFmt.format(entryDate),
                    exitLabel,
                    durationLabel,
                    mapStatus(entity.sessionStatus),
                    matchesWeek
            ));
        }

        adapter.submitList(filtered);
        boolean isEmpty = filtered.isEmpty();
        binding.recyclerHistory.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
        binding.layoutHistoryEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
    }

    private void showEditSessionDialog(CampusSessionEntity session) {
        DialogEditSessionBinding dialogBinding = DialogEditSessionBinding.inflate(getLayoutInflater());
        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());

        final long[] editedEntry = {session.entryTimestamp};
        final Long[] editedExit = {session.exitTimestamp};

        String exitSourceName = session.exitSource != null ? session.exitSource.name() : "NONE";
        dialogBinding.textEditSources.setText(
                getString(R.string.session_edit_sources_format, session.entrySource.name(), exitSourceName)
        );
        dialogBinding.textEditManualFlag.setVisibility(session.manuallyEdited ? View.VISIBLE : View.GONE);

        Runnable refreshTimes = () -> {
            dialogBinding.textEditEntryValue.setText(timeFmt.format(new Date(editedEntry[0])));
            dialogBinding.textEditExitValue.setText(
                    editedExit[0] != null
                            ? timeFmt.format(new Date(editedExit[0]))
                            : getString(R.string.home_time_dash)
            );
        };
        refreshTimes.run();

        if (session.sessionStatus == SessionStatus.COMPLETED) {
            dialogBinding.radioCompleted.setChecked(true);
        } else if (session.sessionStatus == SessionStatus.INCOMPLETE) {
            dialogBinding.radioIncomplete.setChecked(true);
        } else {
            dialogBinding.radioReview.setChecked(true);
        }

        dialogBinding.buttonPickEntry.setOnClickListener(v -> pickTime(editedEntry[0], newMillis -> {
            editedEntry[0] = newMillis;
            refreshTimes.run();
        }));

        dialogBinding.buttonPickExit.setOnClickListener(v -> {
            long base = editedExit[0] != null ? editedExit[0] : editedEntry[0];
            pickTime(base, newMillis -> {
                editedExit[0] = newMillis;
                dialogBinding.radioCompleted.setChecked(true);
                refreshTimes.run();
            });
        });

        dialogBinding.buttonClearExit.setOnClickListener(v -> {
            editedExit[0] = null;
            dialogBinding.radioIncomplete.setChecked(true);
            refreshTimes.run();
        });

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.session_edit_title)
                .setView(dialogBinding.getRoot())
                .setNeutralButton(R.string.session_edit_delete, (d, w) -> confirmDeleteSession(session))
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    if (editedExit[0] != null && editedExit[0] < editedEntry[0]) {
                        Snackbar.make(binding.getRoot(), R.string.session_edit_invalid_order, Snackbar.LENGTH_LONG).show();
                        return;
                    }

                    session.entryTimestamp = editedEntry[0];
                    session.exitTimestamp = editedExit[0];
                    session.durationMillis = editedExit[0] != null ? (editedExit[0] - editedEntry[0]) : null;
                    session.manuallyEdited = true;

                    if (dialogBinding.radioCompleted.isChecked() && editedExit[0] != null) {
                        session.sessionStatus = SessionStatus.COMPLETED;
                        session.reviewStatus = ReviewStatus.RESOLVED;
                    } else if (dialogBinding.radioIncomplete.isChecked()) {
                        session.sessionStatus = SessionStatus.INCOMPLETE;
                        session.reviewStatus = ReviewStatus.PENDING;
                    } else {
                        session.sessionStatus = SessionStatus.NEEDS_REVIEW;
                        session.reviewStatus = ReviewStatus.PENDING;
                    }

                    viewModel.updateSession(session, (success, msg) -> {
                        if (getView() != null) {
                            getView().post(() -> {
                                if (binding != null) {
                                    Snackbar.make(
                                            binding.getRoot(),
                                            success ? getString(R.string.session_edit_saved) : String.valueOf(msg),
                                            Snackbar.LENGTH_SHORT
                                    ).show();
                                }
                            });
                        }
                    });
                    dialog.dismiss();
                }));

        dialog.show();
    }

    private void confirmDeleteSession(CampusSessionEntity session) {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.session_edit_delete_title)
                .setMessage(R.string.session_edit_delete_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.session_edit_delete, (d, w) -> {
                    viewModel.deleteSession(session);
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.session_edit_deleted, Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private interface OnTimePicked {
        void onPicked(long newMillis);
    }

    private void pickTime(long baseMillis, OnTimePicked callback) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(baseMillis);
        new TimePickerDialog(
                requireContext(),
                (view, hourOfDay, minute) -> {
                    cal.set(Calendar.HOUR_OF_DAY, hourOfDay);
                    cal.set(Calendar.MINUTE, minute);
                    cal.set(Calendar.SECOND, 0);
                    cal.set(Calendar.MILLISECOND, 0);
                    callback.onPicked(cal.getTimeInMillis());
                },
                cal.get(Calendar.HOUR_OF_DAY),
                cal.get(Calendar.MINUTE),
                false
        ).show();
    }

    private com.campustrack.app.ui.common.SamplePreviewData.SessionStatus mapStatus(SessionStatus s) {
        if (s == SessionStatus.ACTIVE) {
            return com.campustrack.app.ui.common.SamplePreviewData.SessionStatus.ACTIVE;
        } else if (s == SessionStatus.INCOMPLETE) {
            return com.campustrack.app.ui.common.SamplePreviewData.SessionStatus.INCOMPLETE;
        } else if (s == SessionStatus.NEEDS_REVIEW) {
            return com.campustrack.app.ui.common.SamplePreviewData.SessionStatus.NEEDS_REVIEW;
        }
        return com.campustrack.app.ui.common.SamplePreviewData.SessionStatus.COMPLETED;
    }

    private String formatDuration(long millis) {
        long hours = TimeUnit.MILLISECONDS.toHours(millis);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60;
        return String.format(Locale.US, "%dh %02dm", hours, minutes);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
