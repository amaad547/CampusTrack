package com.campustrack.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.campustrack.app.R;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.FragmentSettingsDataBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

public class DataManagementSettingsFragment extends Fragment {

    private FragmentSettingsDataBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsDataBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        binding.buttonClearHistory.setOnClickListener(v -> confirmClearHistory());
        binding.buttonClearAttendance.setOnClickListener(v -> confirmClearAttendance());
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_clear_history_title)
                .setMessage(R.string.settings_clear_history_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.settings_clear_confirm, (d, w) -> {
                    new CampusRepository(requireContext()).clearAllSessions();
                    GeofencePreferences.setCampusStatus(
                            requireContext(), GeofencePreferences.STATUS_UNKNOWN, System.currentTimeMillis()
                    );
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.settings_clear_history_done, Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    private void confirmClearAttendance() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_clear_attendance_title)
                .setMessage(R.string.settings_clear_attendance_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.settings_clear_confirm, (d, w) -> {
                    new SubjectRepository(requireContext()).clearAllSubjectsAndAttendance();
                    if (binding != null) {
                        Snackbar.make(binding.getRoot(), R.string.settings_clear_attendance_done, Snackbar.LENGTH_SHORT).show();
                    }
                })
                .show();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
