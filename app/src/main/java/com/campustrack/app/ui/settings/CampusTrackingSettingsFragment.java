package com.campustrack.app.ui.settings;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;

import com.campustrack.app.R;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.databinding.FragmentSettingsCampusBinding;
import com.campustrack.app.location.LocationPermissionHelper;
import com.campustrack.app.ui.campus.CampusSetupActivity;

public class CampusTrackingSettingsFragment extends Fragment {

    private FragmentSettingsCampusBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsCampusBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        binding.buttonOpenCampusSetup.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CampusSetupActivity.class))
        );

        new CampusRepository(requireContext()).observeActiveLocation()
                .observe(getViewLifecycleOwner(), location -> {
                    if (binding == null) {
                        return;
                    }
                    if (location == null) {
                        binding.textCampusName.setText(R.string.home_no_campus_configured);
                        binding.textCampusCoords.setVisibility(View.GONE);
                    } else {
                        binding.textCampusName.setText(location.name);
                        binding.textCampusCoords.setText(getString(
                                R.string.settings_campus_coords_format,
                                location.latitude,
                                location.longitude,
                                location.radiusMeters
                        ));
                        binding.textCampusCoords.setVisibility(View.VISIBLE);
                    }
                });
    }

    @Override
    public void onResume() {
        super.onResume();
        updateStatus();
    }

    private void updateStatus() {
        if (binding == null) {
            return;
        }
        boolean enabled = GeofencePreferences.isTrackingEnabled(requireContext());
        boolean hasFine = LocationPermissionHelper.hasFineLocationPermission(requireContext());
        if (enabled && hasFine) {
            binding.textCampusStatus.setText(R.string.campus_setup_status_active);
            binding.textCampusStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_positive));
        } else if (enabled) {
            binding.textCampusStatus.setText(R.string.campus_setup_status_no_permission);
            binding.textCampusStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_warning));
        } else {
            binding.textCampusStatus.setText(R.string.campus_setup_status_disabled);
            binding.textCampusStatus.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_on_surface_variant));
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
