package com.campustrack.app.ui.settings;

import android.app.Activity;
import android.content.Intent;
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
import com.campustrack.app.data.local.entity.UserProfileEntity;
import com.campustrack.app.data.repository.UserProfileRepository;
import com.campustrack.app.databinding.FragmentSettingsProfileBinding;
import com.campustrack.app.ui.profile.ProfileSetupActivity;
import com.google.android.material.snackbar.Snackbar;

public class ProfileSettingsFragment extends Fragment {

    private FragmentSettingsProfileBinding binding;

    private final ActivityResultLauncher<Intent> editProfileLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() == Activity.RESULT_OK && binding != null) {
                            Snackbar.make(binding.getRoot(), R.string.profile_saved_message, Snackbar.LENGTH_SHORT).show();
                        }
                    }
            );

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container, @Nullable Bundle savedInstanceState) {
        binding = FragmentSettingsProfileBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);
        binding.toolbar.setNavigationOnClickListener(v -> requireActivity().getOnBackPressedDispatcher().onBackPressed());

        new UserProfileRepository(requireContext()).observeProfile()
                .observe(getViewLifecycleOwner(), this::renderProfile);

        binding.buttonEditProfile.setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), ProfileSetupActivity.class);
            intent.putExtra(ProfileSetupActivity.EXTRA_IS_EDIT_MODE, true);
            editProfileLauncher.launch(intent);
        });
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

        binding.textProfileAcademic.setText(
                profile.courseBranch + " · " + getString(R.string.profile_semester_format, profile.currentSemester)
        );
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

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
