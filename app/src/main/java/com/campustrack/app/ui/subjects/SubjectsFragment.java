package com.campustrack.app.ui.subjects;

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
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.DialogAddSubjectBinding;
import com.campustrack.app.databinding.FragmentSubjectsBinding;
import com.campustrack.app.ui.timetable.TimetableActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Subjects list screen connected to Room via {@link SubjectsViewModel}.
 * Handles empty database state gracefully with no fabricated records.
 */
public class SubjectsFragment extends Fragment {

    private FragmentSubjectsBinding binding;
    private SubjectsViewModel viewModel;
    private SubjectAdapter adapter;
    private final Map<Long, String> subjectNamesById = new HashMap<>();
    private List<TimetableEntryEntity> latestTodayEntries;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSubjectsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        viewModel = new ViewModelProvider(this).get(SubjectsViewModel.class);
        adapter = new SubjectAdapter();
        adapter.setOnSubjectClickListener(subject -> {
            Intent intent = new Intent(requireContext(), SubjectDetailActivity.class);
            intent.putExtra(SubjectDetailActivity.EXTRA_SUBJECT_ID, subject.id);
            startActivity(intent);
        });

        binding.recyclerSubjects.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSubjects.setAdapter(adapter);

        viewModel.getActiveSubjects().observe(getViewLifecycleOwner(), subjects -> {
            adapter.submitList(subjects);
            subjectNamesById.clear();
            if (subjects != null) {
                for (SubjectEntity s : subjects) {
                    subjectNamesById.put(s.id, s.name);
                }
            }
            renderTodayTimetable();
            boolean isEmpty = subjects == null || subjects.isEmpty();
            binding.recyclerSubjects.setVisibility(isEmpty ? View.GONE : View.VISIBLE);
            binding.layoutSubjectsEmpty.setVisibility(isEmpty ? View.VISIBLE : View.GONE);
        });

        viewModel.getTodayTimetable().observe(getViewLifecycleOwner(), entries -> {
            latestTodayEntries = entries;
            renderTodayTimetable();
        });

        binding.fabAddSubject.setOnClickListener(v -> showAddSubjectDialog());
        binding.cardTodayTimetable.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TimetableActivity.class))
        );
        binding.buttonSubjectsTimetable.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TimetableActivity.class))
        );
    }

    private void renderTodayTimetable() {
        if (binding == null) {
            return;
        }
        if (latestTodayEntries == null || latestTodayEntries.isEmpty()) {
            binding.textTodayTimetable.setText(R.string.timetable_today_empty);
            return;
        }
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < latestTodayEntries.size(); i++) {
            TimetableEntryEntity entry = latestTodayEntries.get(i);
            String name = subjectNamesById.get(entry.subjectId);
            if (name == null) {
                name = "Subject";
            }
            if (i > 0) {
                sb.append("\n");
            }
            sb.append(entry.startTime).append("–").append(entry.endTime).append("  ").append(name);
            if (entry.periodLabel != null && !entry.periodLabel.isEmpty()) {
                sb.append(" (").append(entry.periodLabel).append(")");
            }
        }
        binding.textTodayTimetable.setText(sb.toString());
    }

    private void showAddSubjectDialog() {
        DialogAddSubjectBinding dialogBinding =
                DialogAddSubjectBinding.inflate(getLayoutInflater());

        AlertDialog dialog = new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.subjects_add)
                .setView(dialogBinding.getRoot())
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String name = dialogBinding.editSubjectName.getText() != null
                            ? dialogBinding.editSubjectName.getText().toString().trim()
                            : "";
                    String code = dialogBinding.editSubjectCode.getText() != null
                            ? dialogBinding.editSubjectCode.getText().toString().trim()
                            : "";

                    if (name.isEmpty()) {
                        dialogBinding.layoutSubjectName.setError(
                                getString(R.string.error_subject_name_required)
                        );
                        return;
                    }
                    dialogBinding.layoutSubjectName.setError(null);
                    boolean autoEnabled = dialogBinding.switchAutoAttendance.isChecked();

                    viewModel.addSubject(name, code, autoEnabled, new SubjectRepository.ResultCallback() {
                        @Override
                        public void onSuccess() {
                            if (getView() != null) {
                                getView().post(() -> {
                                    if (binding != null) {
                                        Snackbar.make(
                                                binding.getRoot(),
                                                R.string.subjects_saved_message,
                                                Snackbar.LENGTH_SHORT
                                        ).show();
                                    }
                                });
                            }
                        }

                        @Override
                        public void onError(String message, boolean isDuplicate) {
                            if (getView() != null && message != null) {
                                getView().post(() -> {
                                    if (binding != null) {
                                        Snackbar.make(
                                                binding.getRoot(),
                                                message,
                                                Snackbar.LENGTH_LONG
                                        ).show();
                                    }
                                });
                            }
                        }
                    });
                    dialog.dismiss();
                }));

        dialog.show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
