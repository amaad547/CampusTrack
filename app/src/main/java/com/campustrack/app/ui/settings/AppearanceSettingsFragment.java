package com.campustrack.app.ui.settings;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.campustrack.app.R;
import com.campustrack.app.data.preferences.ThemePreferences;
import com.campustrack.app.databinding.FragmentSettingsAppearanceBinding;

public class AppearanceSettingsFragment extends Fragment {

    private FragmentSettingsAppearanceBinding binding;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsAppearanceBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        int currentMode = ThemePreferences.getThemeMode(requireContext());
        if (currentMode == ThemePreferences.MODE_LIGHT) {
            binding.radioThemeLight.setChecked(true);
        } else if (currentMode == ThemePreferences.MODE_DARK) {
            binding.radioThemeDark.setChecked(true);
        } else {
            binding.radioThemeSystem.setChecked(true);
        }

        binding.radioGroupTheme.setOnCheckedChangeListener((group, checkedId) -> {
            int newMode = ThemePreferences.MODE_SYSTEM;
            if (checkedId == R.id.radio_theme_light) {
                newMode = ThemePreferences.MODE_LIGHT;
            } else if (checkedId == R.id.radio_theme_dark) {
                newMode = ThemePreferences.MODE_DARK;
            }
            if (newMode != ThemePreferences.getThemeMode(requireContext())) {
                ThemePreferences.setThemeMode(requireContext(), newMode);
            }
        });
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
