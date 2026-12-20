package com.campustrack.app.ui.profile;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.campustrack.app.MainActivity;
import com.campustrack.app.R;
import com.campustrack.app.data.repository.UserProfileRepository;
import com.campustrack.app.databinding.ActivityProfileSetupBinding;
import com.campustrack.app.domain.usecase.ProfileValidator;
import com.google.android.material.snackbar.Snackbar;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

/**
 * Handles both first-time student profile onboarding and editing an existing profile.
 * All profile data stays strictly local in Room.
 */
public class ProfileSetupActivity extends AppCompatActivity {

    public static final String EXTRA_IS_EDIT_MODE = "extra_is_edit_mode";

    private ActivityProfileSetupBinding binding;
    private UserProfileRepository repository;
    private boolean isEditMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityProfileSetupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.profileScrollRoot, (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        repository = new UserProfileRepository(this);
        isEditMode = getIntent().getBooleanExtra(EXTRA_IS_EDIT_MODE, false);

        if (isEditMode) {
            binding.textProfileTitle.setText(R.string.profile_edit_title);
            binding.textProfileSubtitle.setText(R.string.profile_edit_subtitle);
            binding.buttonSaveProfile.setText(R.string.profile_save_changes);
            binding.buttonCancelProfile.setVisibility(View.VISIBLE);
            binding.buttonCancelProfile.setOnClickListener(v -> finish());

            repository.observeProfile().observe(this, profile -> {
                if (profile != null) {
                    binding.editFullName.setText(profile.fullName);
                    binding.editCollegeName.setText(profile.collegeName);
                    binding.editCourseBranch.setText(profile.courseBranch);
                    binding.editSemester.setText(profile.currentSemester);
                    if (profile.studentId != null) {
                        binding.editStudentId.setText(profile.studentId);
                    }
                    if (profile.email != null) {
                        binding.editEmail.setText(profile.email);
                    }
                }
            });
        }

        binding.buttonSaveProfile.setOnClickListener(v -> validateAndSave());
    }

    private void validateAndSave() {
        String fullName = textOf(binding.editFullName);
        String college = textOf(binding.editCollegeName);
        String course = textOf(binding.editCourseBranch);
        String semester = textOf(binding.editSemester);
        String studentId = textOf(binding.editStudentId);
        String email = textOf(binding.editEmail);

        boolean valid = true;
        valid &= checkRequired(binding.layoutFullName, fullName);
        valid &= checkRequired(binding.layoutCollegeName, college);
        valid &= checkRequired(binding.layoutCourseBranch, course);
        valid &= checkRequired(binding.layoutSemester, semester);

        if (!ProfileValidator.isOptionalEmailValid(email)) {
            binding.layoutEmail.setError(getString(R.string.profile_error_email));
            valid = false;
        } else {
            binding.layoutEmail.setError(null);
        }

        if (!valid) {
            return;
        }

        binding.buttonSaveProfile.setEnabled(false);
        repository.saveProfile(
                fullName,
                college,
                course,
                semester,
                studentId,
                email,
                (success, error) -> runOnUiThread(() -> {
                    if (!success) {
                        binding.buttonSaveProfile.setEnabled(true);
                        Snackbar.make(
                                binding.getRoot(),
                                error != null ? error : getString(R.string.profile_error_required),
                                Snackbar.LENGTH_LONG
                        ).show();
                        return;
                    }
                    if (isEditMode) {
                        setResult(RESULT_OK);
                        finish();
                    } else {
                        Intent intent = new Intent(this, MainActivity.class);
                        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
                        startActivity(intent);
                        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                        finish();
                    }
                })
        );
    }

    private boolean checkRequired(TextInputLayout layout, String value) {
        if (!ProfileValidator.isRequiredValid(value)) {
            layout.setError(getString(R.string.profile_error_required));
            return false;
        }
        layout.setError(null);
        return true;
    }

    private String textOf(TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    private void applySystemBarAppearance() {
        int nightModeFlags = getResources().getConfiguration().uiMode & Configuration.UI_MODE_NIGHT_MASK;
        boolean isLight = nightModeFlags != Configuration.UI_MODE_NIGHT_YES;
        WindowInsetsControllerCompat controller =
                WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView());
        if (controller != null) {
            controller.setAppearanceLightStatusBars(isLight);
            controller.setAppearanceLightNavigationBars(isLight);
        }
    }
}
