package com.campustrack.app.ui.update;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;

import com.campustrack.app.R;
import com.campustrack.app.data.preferences.UpdatePreferences;
import com.campustrack.app.data.update.AppUpdateManager;
import com.campustrack.app.data.update.AppUpdateManager.DownloadHandle;
import com.campustrack.app.databinding.DialogAppUpdateBinding;
import com.campustrack.app.domain.model.UpdateInfo;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.io.File;
import java.util.Locale;

/**
 * Presents the optional native Material update dialog, handles background APK download
 * progress, guides Android 8+ install-unknown-apps permission when needed, and launches
 * the standard Android Package Installer after SHA-256 verification succeeds.
 */
public final class UpdateDialogHelper {

    private UpdateDialogHelper() {
    }

    public static void showUpdateDialog(
            @NonNull Activity activity,
            @NonNull UpdateInfo info,
            @NonNull String installedName,
            boolean isAutoPrompt
    ) {
        if (activity.isFinishing() || activity.isDestroyed()) {
            return;
        }

        DialogAppUpdateBinding dBinding = DialogAppUpdateBinding.inflate(activity.getLayoutInflater());
        dBinding.textUpdateVersion.setText(activity.getString(R.string.update_latest_version_format, info.versionName));
        dBinding.textUpdateCurrentVersion.setText(
                activity.getString(R.string.update_current_version_format, installedName)
        );
        dBinding.textUpdateReleaseNotes.setText(
                info.releaseNotes.isEmpty()
                        ? activity.getString(R.string.update_release_notes_empty)
                        : info.releaseNotes
        );

        final DownloadHandle[] activeDownload = {null};
        final File[] verifiedApk = {null};

        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(R.string.update_dialog_title)
                .setView(dBinding.getRoot())
                .setCancelable(true)
                .setNegativeButton(R.string.update_btn_later, null)
                .setPositiveButton(R.string.update_btn_now, null)
                .create();

        dialog.setOnCancelListener(d -> {
            if (activeDownload[0] != null) {
                activeDownload[0].cancel();
            } else if (isAutoPrompt) {
                UpdatePreferences.setDismissedVersionCode(activity, info.versionCode);
            }
        });

        dialog.setOnShowListener(d -> {
            dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setOnClickListener(v -> {
                if (activeDownload[0] != null) {
                    activeDownload[0].cancel();
                } else if (isAutoPrompt) {
                    UpdatePreferences.setDismissedVersionCode(activity, info.versionCode);
                }
                dialog.dismiss();
            });

            dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
                // If APK is already downloaded and SHA-256 verified, proceed directly to install.
                if (verifiedApk[0] != null && verifiedApk[0].exists()) {
                    proceedToInstall(activity, verifiedApk[0], dialog, dBinding);
                    return;
                }
                startDownload(activity, info, dialog, dBinding, activeDownload, verifiedApk);
            });
        });

        dialog.show();
    }

    private static void startDownload(
            @NonNull Activity activity,
            @NonNull UpdateInfo info,
            @NonNull AlertDialog dialog,
            @NonNull DialogAppUpdateBinding dBinding,
            @NonNull DownloadHandle[] activeDownload,
            @NonNull File[] verifiedApk
    ) {
        dBinding.textUpdateError.setVisibility(View.GONE);
        dBinding.layoutUpdateProgress.setVisibility(View.VISIBLE);
        dBinding.progressUpdateDownload.setIndeterminate(true);
        dBinding.textUpdateProgressStatus.setText(R.string.update_downloading_starting);

        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(false);
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(R.string.common_cancel);

        activeDownload[0] = AppUpdateManager.downloadApk(
                activity,
                info,
                new AppUpdateManager.DownloadCallback() {
                    @Override
                    public void onProgress(int percent, long downloadedBytes, long totalBytes) {
                        if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                            return;
                        }
                        dBinding.progressUpdateDownload.setIndeterminate(false);
                        dBinding.progressUpdateDownload.setProgress(percent);
                        double downMb = downloadedBytes / (1024.0 * 1024.0);
                        double totalMb = totalBytes / (1024.0 * 1024.0);
                        dBinding.textUpdateProgressStatus.setText(String.format(
                                Locale.US,
                                "%d%% (%.1f / %.1f MB)",
                                percent, downMb, totalMb
                        ));
                    }

                    @Override
                    public void onSuccess(@NonNull File apkFile) {
                        activeDownload[0] = null;
                        verifiedApk[0] = apkFile;
                        if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                            return;
                        }
                        dBinding.progressUpdateDownload.setIndeterminate(false);
                        dBinding.progressUpdateDownload.setProgress(100);
                        dBinding.textUpdateProgressStatus.setText(R.string.update_verified_ready);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(R.string.update_btn_install);
                        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(R.string.update_btn_later);

                        proceedToInstall(activity, apkFile, dialog, dBinding);
                    }

                    @Override
                    public void onError(@NonNull String message) {
                        activeDownload[0] = null;
                        if (activity.isFinishing() || activity.isDestroyed() || !dialog.isShowing()) {
                            return;
                        }
                        dBinding.layoutUpdateProgress.setVisibility(View.GONE);
                        dBinding.textUpdateError.setText(message);
                        dBinding.textUpdateError.setVisibility(View.VISIBLE);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setEnabled(true);
                        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setText(R.string.update_btn_retry);
                        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setText(R.string.update_btn_later);
                    }

                    @Override
                    public void onCancelled() {
                        activeDownload[0] = null;
                    }
                }
        );
    }

    private static void proceedToInstall(
            @NonNull Activity activity,
            @NonNull File apkFile,
            @NonNull AlertDialog updateDialog,
            @NonNull DialogAppUpdateBinding dBinding
    ) {
        if (!AppUpdateManager.canInstallPackages(activity)) {
            new MaterialAlertDialogBuilder(activity)
                    .setTitle(R.string.update_permission_title)
                    .setMessage(R.string.update_permission_message)
                    .setNegativeButton(R.string.common_cancel, null)
                    .setPositiveButton(R.string.update_permission_open_settings, (d, w) -> {
                        try {
                            activity.startActivity(AppUpdateManager.createUnknownSourcesSettingsIntent(activity));
                        } catch (ActivityNotFoundException e) {
                            showFeedback(activity, null, activity.getString(R.string.update_install_failed));
                        }
                    })
                    .show();
            return;
        }

        boolean launched = AppUpdateManager.launchPackageInstaller(activity, apkFile);
        if (launched) {
            updateDialog.dismiss();
        } else {
            dBinding.textUpdateError.setText(R.string.update_install_failed);
            dBinding.textUpdateError.setVisibility(View.VISIBLE);
        }
    }

    public static void showFeedback(@NonNull Activity activity, @Nullable View anchor, @NonNull String message) {
        View target = anchor != null ? anchor : activity.findViewById(android.R.id.content);
        if (target != null && !activity.isFinishing() && !activity.isDestroyed()) {
            Snackbar.make(target, message, Snackbar.LENGTH_SHORT).show();
        }
    }
}
