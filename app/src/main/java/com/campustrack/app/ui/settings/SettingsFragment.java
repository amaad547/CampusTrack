package com.campustrack.app.ui.settings;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.pm.PackageInfo;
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
import com.campustrack.app.data.local.entity.UserProfileEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.data.preferences.NotificationPreferences;
import com.campustrack.app.data.preferences.ThemePreferences;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.data.repository.UserProfileRepository;
import com.campustrack.app.databinding.FragmentSettingsBinding;
import com.campustrack.app.ui.campus.CampusSetupActivity;
import com.campustrack.app.ui.profile.ProfileSetupActivity;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

/**
 * Settings screen providing persistent Theme selection (System / Light / Dark),
 * campus setup navigation, per-category notification toggles with Android 13+
 * permission handling, and data management controls.
 */
public class SettingsFragment extends Fragment {

    private FragmentSettingsBinding binding;

    private final ActivityResultLauncher<Intent> editProfileLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && binding != null) {
                            Snackbar.make(
                                    binding.getRoot(),
                                    R.string.profile_saved_message,
                                    Snackbar.LENGTH_SHORT
                            ).show();
                        }
                    }
            );

    private final ActivityResultLauncher<String> notificationPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        if (!granted && binding != null) {
                            Snackbar.make(
                                    binding.getRoot(),
                                    R.string.settings_notif_permission_needed,
                                    Snackbar.LENGTH_LONG
                            ).show();
                        }
                    }
            );

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentSettingsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        updateThemeLabel();
        bindAboutVersion();

        new UserProfileRepository(requireContext()).observeProfile()
                .observe(getViewLifecycleOwner(), this::renderProfile);

        binding.buttonEditProfile.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ProfileSetupActivity.class);
            intent.putExtra(ProfileSetupActivity.EXTRA_IS_EDIT_MODE, true);
            editProfileLauncher.launch(intent);
        });

        binding.rowTheme.setOnClickListener(v -> showThemeDialog());
        binding.rowCampusLocation.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CampusSetupActivity.class))
        );
        binding.rowGeofenceRadius.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CampusSetupActivity.class))
        );

        binding.switchEntryExitAlerts.setChecked(
                NotificationPreferences.areEntryExitAlertsEnabled(requireContext())
        );
        binding.switchEntryExitAlerts.setOnCheckedChangeListener((button, isChecked) -> {
            NotificationPreferences.setEntryExitAlertsEnabled(requireContext(), isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        binding.switchReviewAlerts.setChecked(
                NotificationPreferences.areReviewAlertsEnabled(requireContext())
        );
        binding.switchReviewAlerts.setOnCheckedChangeListener((button, isChecked) -> {
            NotificationPreferences.setReviewAlertsEnabled(requireContext(), isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        binding.switchLowAttendanceAlerts.setChecked(
                NotificationPreferences.areLowAttendanceAlertsEnabled(requireContext())
        );
        binding.switchLowAttendanceAlerts.setOnCheckedChangeListener((button, isChecked) -> {
            NotificationPreferences.setLowAttendanceAlertsEnabled(requireContext(), isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        binding.switchAttendanceReminders.setChecked(
                NotificationPreferences.areAttendanceRemindersEnabled(requireContext())
        );
        binding.switchAttendanceReminders.setOnCheckedChangeListener((button, isChecked) -> {
            NotificationPreferences.setAttendanceRemindersEnabled(requireContext(), isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        binding.switchAutoAttendanceAlerts.setChecked(
                NotificationPreferences.areAutoAttendanceAlertsEnabled(requireContext())
        );
        binding.switchAutoAttendanceAlerts.setOnCheckedChangeListener((button, isChecked) -> {
            NotificationPreferences.setAutoAttendanceAlertsEnabled(requireContext(), isChecked);
            if (isChecked) {
                requestNotificationPermissionIfNeeded();
            }
        });

        binding.rowClearHistory.setOnClickListener(v -> confirmClearHistory());
        binding.rowClearAttendance.setOnClickListener(v -> confirmClearAttendance());
    }

    private void renderProfile(@Nullable UserProfileEntity profile) {
        if (binding == null) {
            return;
        }
        if (profile == null) {
            binding.textProfileName.setText(R.string.profile_not_set);
            binding.textProfileCollege.setVisibility(View.GONE);
            binding.textProfileAcademic.setVisibility(View.GONE);
            binding.textProfileOptional.setVisibility(View.GONE);
            return;
        }
        binding.textProfileName.setText(profile.fullName);
        binding.textProfileCollege.setText(profile.collegeName);
        binding.textProfileCollege.setVisibility(View.VISIBLE);

        String academic = profile.courseBranch + " · "
                + getString(R.string.profile_semester_format, profile.currentSemester);
        binding.textProfileAcademic.setText(academic);
        binding.textProfileAcademic.setVisibility(View.VISIBLE);

        StringBuilder opt = new StringBuilder();
        if (profile.studentId != null && !profile.studentId.isEmpty()) {
            opt.append(getString(R.string.profile_id_format, profile.studentId));
        }
        if (profile.email != null && !profile.email.isEmpty()) {
            if (opt.length() > 0) {
                opt.append(" · ");
            }
            opt.append(profile.email);
        }
        if (opt.length() > 0) {
            binding.textProfileOptional.setText(opt.toString());
            binding.textProfileOptional.setVisibility(View.VISIBLE);
        } else {
            binding.textProfileOptional.setVisibility(View.GONE);
        }
    }

    private void bindAboutVersion() {
        try {
            PackageInfo info = requireContext().getPackageManager()
                    .getPackageInfo(requireContext().getPackageName(), 0);
            long versionCode = Build.VERSION.SDK_INT >= Build.VERSION_CODES.P
                    ? info.getLongVersionCode()
                    : info.versionCode;
            String versionName = info.versionName != null ? info.versionName : "1.0";
            binding.textAboutVersion.setText(
                    getString(R.string.about_version_format, versionName, versionCode)
            );
        } catch (PackageManager.NameNotFoundException e) {
            binding.textAboutVersion.setText(R.string.settings_about_sub);
        }
    }

    private void requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
                && ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void updateThemeLabel() {
        int mode = ThemePreferences.getThemeMode(requireContext());
        if (mode == ThemePreferences.MODE_LIGHT) {
            binding.textThemeValue.setText(R.string.settings_theme_light);
        } else if (mode == ThemePreferences.MODE_DARK) {
            binding.textThemeValue.setText(R.string.settings_theme_dark);
        } else {
            binding.textThemeValue.setText(R.string.settings_theme_system);
        }
    }

    private void showThemeDialog() {
        final int[] modes = {
                ThemePreferences.MODE_SYSTEM,
                ThemePreferences.MODE_LIGHT,
                ThemePreferences.MODE_DARK
        };
        final CharSequence[] labels = {
                getString(R.string.settings_theme_system),
                getString(R.string.settings_theme_light),
                getString(R.string.settings_theme_dark)
        };

        int currentMode = ThemePreferences.getThemeMode(requireContext());
        int checkedIndex = 0;
        for (int i = 0; i < modes.length; i++) {
            if (modes[i] == currentMode) {
                checkedIndex = i;
                break;
            }
        }

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_theme_title)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    ThemePreferences.setThemeMode(requireContext(), modes[which]);
                    updateThemeLabel();
                    dialog.dismiss();
                })
                .setNegativeButton(R.string.common_cancel, null)
                .show();
    }

    private void showAboutDialog() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_about_title)
                .setMessage(R.string.settings_about_message)
                .setPositiveButton(R.string.common_close, null)
                .show();
    }

    private void confirmClearHistory() {
        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.settings_clear_history_title)
                .setMessage(R.string.settings_clear_history_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.settings_clear_confirm, (d, w) -> {
                    new CampusRepository(requireContext()).clearAllSessions();
                    GeofencePreferences.setCampusStatus(
                            requireContext(),
                            GeofencePreferences.STATUS_UNKNOWN,
                            System.currentTimeMillis()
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
