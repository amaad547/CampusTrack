package com.campustrack.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.campustrack.app.R;
import com.campustrack.app.data.backup.BackupManager;
import com.campustrack.app.data.backup.BackupManager.BackupPreview;
import com.campustrack.app.data.preferences.BackupPreferences;
import com.campustrack.app.databinding.FragmentSettingsBackupBinding;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;

public class BackupRestoreSettingsFragment extends Fragment {

    private FragmentSettingsBackupBinding binding;

    private final ActivityResultLauncher<String> createBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.CreateDocument("application/json"),
                    uri -> {
                        if (uri == null) return;
                        BackupManager.exportBackupToUri(requireContext(), uri, new BackupManager.ExportCallback() {
                            @Override
                            public void onSuccess(@NonNull String fileName, long sizeBytes) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        updateBackupSummary();
                                        if (binding != null) {
                                            Snackbar.make(binding.getRoot(), getString(R.string.backup_success_format, fileName), Snackbar.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }

                            @Override
                            public void onError(@NonNull String message) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        updateBackupSummary();
                                        if (binding != null) {
                                            Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }
                        });
                    }
            );

    private final ActivityResultLauncher<String[]> openBackupLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.OpenDocument(),
                    uri -> {
                        if (uri == null) return;
                        BackupManager.readAndValidateBackup(requireContext(), uri, new BackupManager.ValidateCallback() {
                            @Override
                            public void onValid(@NonNull BackupPreview preview) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> showRestorePreviewDialog(preview));
                                }
                            }

                            @Override
                            public void onInvalid(@NonNull String errorMessage) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (binding != null) {
                                            Snackbar.make(binding.getRoot(), errorMessage, Snackbar.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }
                        });
                    }
            );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsBackupBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        binding.buttonCreateBackup.setOnClickListener(v ->
                createBackupLauncher.launch(BackupManager.suggestedBackupFileName())
        );
        binding.buttonRestoreBackup.setOnClickListener(v ->
                openBackupLauncher.launch(new String[]{"application/json", "*/*"})
        );
        updateBackupSummary();
    }

    private void updateBackupSummary() {
        if (binding == null) return;
        long lastTime = BackupPreferences.getLastBackupTime(requireContext());
        if (lastTime <= 0L) {
            binding.textLastBackup.setText(R.string.backup_last_none);
            binding.textLastBackupMeta.setVisibility(View.GONE);
            return;
        }
        String timeStr = new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date(lastTime));
        String status = BackupPreferences.getLastBackupStatus(requireContext());
        binding.textLastBackup.setText(getString(R.string.backup_last_format, timeStr, status != null ? status : "Unknown"));

        String name = BackupPreferences.getLastBackupName(requireContext());
        long size = BackupPreferences.getLastBackupSize(requireContext());
        if (name != null) {
            String meta = size >= 0 ? getString(R.string.backup_file_size_format, name, formatFileSize(size)) : name;
            binding.textLastBackupMeta.setText(meta);
            binding.textLastBackupMeta.setVisibility(View.VISIBLE);
        } else {
            binding.textLastBackupMeta.setVisibility(View.GONE);
        }
    }

    private void showRestorePreviewDialog(@NonNull BackupPreview preview) {
        if (binding == null || !isAdded()) return;
        String created = preview.createdAt > 0L
                ? new SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault()).format(new Date(preview.createdAt))
                : "Unknown";
        String profileLabel = getString(preview.hasProfile ? R.string.backup_yes : R.string.backup_no);
        String message = getString(
                R.string.backup_preview_body_format,
                created, preview.appVersion, preview.subjectCount, preview.attendanceCount, preview.timetableCount, profileLabel
        );

        new MaterialAlertDialogBuilder(requireContext())
                .setTitle(R.string.backup_preview_title)
                .setMessage(message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.backup_restore_confirm, (d, w) ->
                        BackupManager.restoreBackup(requireContext(), preview, new BackupManager.RestoreCallback() {
                            @Override
                            public void onSuccess() {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (binding != null) {
                                            Snackbar.make(binding.getRoot(), R.string.backup_restore_success, Snackbar.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }

                            @Override
                            public void onError(@NonNull String errorMessage) {
                                if (getActivity() != null) {
                                    getActivity().runOnUiThread(() -> {
                                        if (binding != null) {
                                            Snackbar.make(binding.getRoot(), errorMessage, Snackbar.LENGTH_LONG).show();
                                        }
                                    });
                                }
                            }
                        }))
                .show();
    }

    private String formatFileSize(long bytes) {
        return bytes < 1024 ? (bytes + " B") : String.format(Locale.US, "%.1f KB", bytes / 1024.0);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
