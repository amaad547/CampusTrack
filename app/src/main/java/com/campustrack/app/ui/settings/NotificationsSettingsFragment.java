package com.campustrack.app.ui.settings;

import android.Manifest;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.campustrack.app.R;
import com.campustrack.app.data.preferences.NotificationPreferences;
import com.campustrack.app.databinding.FragmentSettingsNotificationsBinding;
import com.google.android.material.snackbar.Snackbar;

public class NotificationsSettingsFragment extends Fragment {

    private FragmentSettingsNotificationsBinding binding;

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (!granted && binding != null) {
                            Snackbar.make(binding.getRoot(), R.string.settings_notif_permission_needed, Snackbar.LENGTH_LONG).show();
                        }
                    }
            );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsNotificationsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        binding.switchEntryExitAlerts.setChecked(NotificationPreferences.areEntryExitAlertsEnabled(requireContext()));
        binding.switchEntryExitAlerts.setOnCheckedChangeListener((b, checked) -> {
            NotificationPreferences.setEntryExitAlertsEnabled(requireContext(), checked);
            if (checked) requestPermissionIfNeeded();
        });

        binding.switchReviewAlerts.setChecked(NotificationPreferences.areReviewAlertsEnabled(requireContext()));
        binding.switchReviewAlerts.setOnCheckedChangeListener((b, checked) -> {
            NotificationPreferences.setReviewAlertsEnabled(requireContext(), checked);
            if (checked) requestPermissionIfNeeded();
        });

        binding.switchLowAttendanceAlerts.setChecked(NotificationPreferences.areLowAttendanceAlertsEnabled(requireContext()));
        binding.switchLowAttendanceAlerts.setOnCheckedChangeListener((b, checked) -> {
            NotificationPreferences.setLowAttendanceAlertsEnabled(requireContext(), checked);
            if (checked) requestPermissionIfNeeded();
        });

        binding.switchAttendanceReminders.setChecked(NotificationPreferences.areAttendanceRemindersEnabled(requireContext()));
        binding.switchAttendanceReminders.setOnCheckedChangeListener((b, checked) -> {
            NotificationPreferences.setAttendanceRemindersEnabled(requireContext(), checked);
            if (checked) requestPermissionIfNeeded();
        });

        binding.switchAutoAttendanceAlerts.setChecked(NotificationPreferences.areAutoAttendanceAlertsEnabled(requireContext()));
        binding.switchAutoAttendanceAlerts.setOnCheckedChangeListener((b, checked) -> {
            NotificationPreferences.setAutoAttendanceAlertsEnabled(requireContext(), checked);
            if (checked) requestPermissionIfNeeded();
        });
    }

    private void requestPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
