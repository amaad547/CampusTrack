package com.campustrack.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.fragment.app.FragmentManager;

import com.campustrack.app.R;
import com.campustrack.app.data.update.AppUpdateManager;
import com.campustrack.app.databinding.FragmentSettingsBinding;
import com.campustrack.app.domain.model.UpdateInfo;
import com.campustrack.app.ui.update.UpdateDialogHelper;

/**
 * Clean Settings overview presenting 7 dedicated category cards.
 * Each category opens its own subpage while keeping Settings selected
 * in the bottom navigation bar.
 */
public class SettingsFragment extends Fragment {

    public static final String BACK_STACK_TAG = "settings_subpage";

    private FragmentSettingsBinding binding;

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

        binding.cardCatProfile.setOnClickListener(v -> openSubpage(new ProfileSettingsFragment()));
        binding.cardCatAppearance.setOnClickListener(v -> openSubpage(new AppearanceSettingsFragment()));
        binding.cardCatCampus.setOnClickListener(v -> openSubpage(new CampusTrackingSettingsFragment()));
        binding.cardCatNotifications.setOnClickListener(v -> openSubpage(new NotificationsSettingsFragment()));
        binding.cardCatBackup.setOnClickListener(v -> openSubpage(new BackupRestoreSettingsFragment()));
        binding.cardCatData.setOnClickListener(v -> openSubpage(new DataManagementSettingsFragment()));
        binding.cardCatUpdates.setOnClickListener(v -> checkForUpdatesManually());
        binding.cardCatAbout.setOnClickListener(v -> openSubpage(new AboutSettingsFragment()));
    }

    private void checkForUpdatesManually() {
        if (binding == null || !isAdded()) {
            return;
        }
        binding.cardCatUpdates.setEnabled(false);
        UpdateDialogHelper.showFeedback(requireActivity(), binding.getRoot(), getString(R.string.update_checking));
        AppUpdateManager.checkForUpdate(requireContext(), true, new AppUpdateManager.UpdateCheckCallback() {
            @Override
            public void onUpdateAvailable(@NonNull UpdateInfo info, long installedCode, @NonNull String installedName) {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.cardCatUpdates.setEnabled(true);
                UpdateDialogHelper.showUpdateDialog(requireActivity(), info, installedName, false);
            }

            @Override
            public void onUpToDate(long installedCode, @NonNull String installedName) {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.cardCatUpdates.setEnabled(true);
                UpdateDialogHelper.showFeedback(
                        requireActivity(),
                        binding.getRoot(),
                        getString(R.string.update_up_to_date_format, installedName)
                );
            }

            @Override
            public void onError(@NonNull String message) {
                if (binding == null || !isAdded()) {
                    return;
                }
                binding.cardCatUpdates.setEnabled(true);
                UpdateDialogHelper.showFeedback(requireActivity(), binding.getRoot(), message);
            }
        });
    }

    private void openSubpage(@NonNull Fragment fragment) {
        FragmentManager fm = getParentFragmentManager();
        Fragment current = fm.findFragmentById(R.id.fragment_container);
        if (current != null && current.getClass().equals(fragment.getClass())) {
            return;
        }
        fm.beginTransaction()
                .setCustomAnimations(
                        R.anim.fade_slide_in,
                        R.anim.fade_out,
                        R.anim.fade_slide_in,
                        R.anim.fade_out
                )
                .replace(R.id.fragment_container, fragment)
                .addToBackStack(BACK_STACK_TAG)
                .commit();
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
