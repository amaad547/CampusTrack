package com.campustrack.app.ui.campus;

import android.Manifest;
import android.content.Intent;
import android.content.res.Configuration;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.provider.Settings;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.CampusLocationEntity;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.data.repository.CampusRepository;
import com.campustrack.app.databinding.ActivityCampusSetupBinding;
import com.campustrack.app.location.GeofenceManager;
import com.campustrack.app.location.LocationPermissionHelper;
import com.campustrack.app.location.LocationValidator;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.Locale;

/**
 * Configures the user's campus location, geofence radius, progressive permissions,
 * and tracking on/off toggle.
 */
public class CampusSetupActivity extends AppCompatActivity {

    private ActivityCampusSetupBinding binding;
    private CampusRepository campusRepository;
    private GeofenceManager geofenceManager;
    private CampusLocationEntity existingLocation;
    private boolean updatingSwitchInternally = false;
    private boolean pendingFetchLocation = false;
    private boolean pendingRegisterAfterPermission = false;

    private final ActivityResultLauncher<String[]> foregroundPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestMultiplePermissions(),
                    result -> {
                        updateStatusUi();
                        if (LocationPermissionHelper.hasFineLocationPermission(this)) {
                            if (pendingFetchLocation) {
                                pendingFetchLocation = false;
                                fetchCurrentLocationNow();
                            } else if (pendingRegisterAfterPermission) {
                                pendingRegisterAfterPermission = false;
                                promptBackgroundPermissionIfNeededThenSave();
                            }
                        } else {
                            pendingFetchLocation = false;
                            pendingRegisterAfterPermission = false;
                            showSnackbar(getString(R.string.campus_setup_status_no_permission));
                        }
                    }
            );

    private final ActivityResultLauncher<String> backgroundPermissionLauncher =
            registerForActivityResult(
                    new ActivityResultContracts.RequestPermission(),
                    granted -> {
                        updateStatusUi();
                        if (granted && existingLocation != null) {
                            registerGeofence(existingLocation);
                        }
                    }
            );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityCampusSetupBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        campusRepository = new CampusRepository(this);
        geofenceManager = new GeofenceManager(this);

        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        updateRadiusLabel(binding.sliderRadius.getValue());
        binding.sliderRadius.addOnChangeListener((slider, value, fromUser) -> {
            updateRadiusLabel(value);
            refreshPreview();
        });

        TextWatcher coordsWatcher = new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) { }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) { }

            @Override
            public void afterTextChanged(Editable s) {
                refreshPreview();
            }
        };
        binding.editLatitude.addTextChangedListener(coordsWatcher);
        binding.editLongitude.addTextChangedListener(coordsWatcher);

        binding.buttonUseCurrentLocation.setOnClickListener(v -> onUseCurrentLocationClicked());
        binding.buttonSaveCampus.setOnClickListener(v -> onSaveClicked());
        binding.buttonBackgroundPermission.setOnClickListener(v -> showBackgroundPermissionRationale());

        binding.switchTracking.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (updatingSwitchInternally) {
                return;
            }
            if (isChecked) {
                if (existingLocation != null) {
                    if (LocationPermissionHelper.hasFineLocationPermission(this)) {
                        registerGeofence(existingLocation);
                    } else {
                        pendingRegisterAfterPermission = true;
                        showForegroundPermissionRationale();
                    }
                } else {
                    setTrackingSwitch(false);
                    showSnackbar(getString(R.string.campus_setup_error_coords));
                }
            } else {
                geofenceManager.removeCampusGeofence(new GeofenceManager.RegistrationCallback() {
                    @Override
                    public void onSuccess() {
                        runOnUiThread(() -> {
                            updateStatusUi();
                            showSnackbar(getString(R.string.campus_setup_tracking_off));
                        });
                    }

                    @Override
                    public void onError(String message) {
                        runOnUiThread(() -> {
                            updateStatusUi();
                            showSnackbar(message);
                        });
                    }
                });
            }
        });

        campusRepository.observeActiveLocation().observe(this, location -> {
            existingLocation = location;
            if (location != null) {
                binding.editCampusName.setText(location.name);
                binding.editLatitude.setText(String.format(Locale.US, "%.6f", location.latitude));
                binding.editLongitude.setText(String.format(Locale.US, "%.6f", location.longitude));
                float clamped = Math.max(50f, Math.min(1000f, location.radiusMeters));
                binding.sliderRadius.setValue(Math.round(clamped / 25f) * 25f);
                updateRadiusLabel(binding.sliderRadius.getValue());
            }
            refreshPreview();
            updateStatusUi();
        });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateStatusUi();
    }

    private void onUseCurrentLocationClicked() {
        if (LocationPermissionHelper.hasFineLocationPermission(this)) {
            fetchCurrentLocationNow();
        } else {
            pendingFetchLocation = true;
            showForegroundPermissionRationale();
        }
    }

    private void fetchCurrentLocationNow() {
        showSnackbar(getString(R.string.campus_setup_locating));
        geofenceManager.fetchCurrentLocation(new GeofenceManager.LocationCallback() {
            @Override
            public void onLocation(double latitude, double longitude, float accuracyMeters) {
                runOnUiThread(() -> {
                    binding.editLatitude.setText(String.format(Locale.US, "%.6f", latitude));
                    binding.editLongitude.setText(String.format(Locale.US, "%.6f", longitude));
                    refreshPreview();
                    showSnackbar(getString(R.string.campus_setup_accuracy_format, Math.round(accuracyMeters)));
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> showSnackbar(message));
            }
        });
    }

    private void onSaveClicked() {
        String name = textOf(binding.editCampusName);
        if (!LocationValidator.isValidName(name)) {
            binding.layoutCampusName.setError(getString(R.string.campus_setup_error_name));
            return;
        }
        binding.layoutCampusName.setError(null);

        Double lat = parseDouble(textOf(binding.editLatitude));
        Double lng = parseDouble(textOf(binding.editLongitude));
        if (lat == null || lng == null
                || !LocationValidator.isValidLatitude(lat)
                || !LocationValidator.isValidLongitude(lng)) {
            showSnackbar(getString(R.string.campus_setup_error_coords));
            return;
        }

        float radius = LocationValidator.clampRadius(binding.sliderRadius.getValue());

        if (existingLocation != null) {
            new MaterialAlertDialogBuilder(this)
                    .setTitle(R.string.campus_setup_replace_title)
                    .setMessage(R.string.campus_setup_replace_message)
                    .setNegativeButton(R.string.common_cancel, null)
                    .setPositiveButton(R.string.campus_setup_replace_confirm, (d, w) ->
                            saveCampus(name, lat, lng, radius))
                    .show();
        } else {
            saveCampus(name, lat, lng, radius);
        }
    }

    private void saveCampus(String name, double lat, double lng, float radius) {
        long now = System.currentTimeMillis();
        CampusLocationEntity entity = existingLocation != null
                ? existingLocation
                : new CampusLocationEntity(name, lat, lng, radius, true, now, now);
        entity.name = name;
        entity.latitude = lat;
        entity.longitude = lng;
        entity.radiusMeters = radius;
        entity.isActive = true;
        entity.updatedAt = now;

        campusRepository.saveActiveLocation(entity, (success, message) -> runOnUiThread(() -> {
            if (!success) {
                showSnackbar(message != null ? message : getString(R.string.campus_setup_error_coords));
                return;
            }
            if (LocationPermissionHelper.hasFineLocationPermission(this)) {
                registerGeofence(entity);
            } else {
                showSnackbar(getString(R.string.campus_setup_saved_only));
                pendingRegisterAfterPermission = true;
                showForegroundPermissionRationale();
            }
        }));
    }

    private void registerGeofence(CampusLocationEntity location) {
        geofenceManager.registerCampusGeofence(location, new GeofenceManager.RegistrationCallback() {
            @Override
            public void onSuccess() {
                runOnUiThread(() -> {
                    updateStatusUi();
                    showSnackbar(getString(R.string.campus_setup_saved_registered));
                    if (LocationPermissionHelper.requiresSeparateBackgroundPermission()
                            && !LocationPermissionHelper.hasBackgroundLocationPermission(CampusSetupActivity.this)
                            && !GeofencePreferences.wasBackgroundPermissionPrompted(CampusSetupActivity.this)) {
                        showBackgroundPermissionRationale();
                    }
                });
            }

            @Override
            public void onError(String message) {
                runOnUiThread(() -> {
                    updateStatusUi();
                    showSnackbar(message);
                });
            }
        });
    }

    private void promptBackgroundPermissionIfNeededThenSave() {
        if (existingLocation != null) {
            registerGeofence(existingLocation);
        }
    }

    private void showForegroundPermissionRationale() {
        boolean alreadyPrompted = GeofencePreferences.wasForegroundPermissionPrompted(this);
        boolean shouldShowRationale = shouldShowRequestPermissionRationale(Manifest.permission.ACCESS_FINE_LOCATION);

        if (alreadyPrompted && !shouldShowRationale) {
            openAppSettingsDialog();
            return;
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.campus_setup_perm_fg_title)
                .setMessage(R.string.campus_setup_perm_fg_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.campus_setup_perm_continue, (d, w) -> {
                    GeofencePreferences.markForegroundPermissionPrompted(this);
                    foregroundPermissionLauncher.launch(new String[]{
                            Manifest.permission.ACCESS_FINE_LOCATION,
                            Manifest.permission.ACCESS_COARSE_LOCATION
                    });
                })
                .show();
    }

    private void showBackgroundPermissionRationale() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) {
            return;
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.campus_setup_perm_bg_title)
                .setMessage(R.string.campus_setup_perm_bg_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.campus_setup_perm_continue, (d, w) -> {
                    GeofencePreferences.markBackgroundPermissionPrompted(this);
                    backgroundPermissionLauncher.launch(Manifest.permission.ACCESS_BACKGROUND_LOCATION);
                })
                .show();
    }

    private void openAppSettingsDialog() {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.campus_setup_perm_fg_title)
                .setMessage(R.string.campus_setup_perm_fg_message)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.campus_setup_open_settings, (d, w) -> {
                    Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
                    intent.setData(Uri.fromParts("package", getPackageName(), null));
                    startActivity(intent);
                })
                .show();
    }

    private void updateStatusUi() {
        boolean tracking = GeofencePreferences.isTrackingEnabled(this);
        boolean hasFine = LocationPermissionHelper.hasFineLocationPermission(this);
        boolean hasBg = LocationPermissionHelper.hasBackgroundLocationPermission(this);
        boolean locEnabled = LocationPermissionHelper.isLocationServicesEnabled(this);
        String lastError = GeofencePreferences.getLastError(this);

        setTrackingSwitch(tracking && hasFine);

        if (!hasFine) {
            binding.textTrackingStatus.setText(R.string.campus_setup_status_no_permission);
            binding.textTrackingStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning));
            binding.buttonBackgroundPermission.setVisibility(View.GONE);
        } else if (!locEnabled) {
            binding.textTrackingStatus.setText(R.string.campus_setup_status_location_off);
            binding.textTrackingStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning));
            binding.buttonBackgroundPermission.setVisibility(View.GONE);
        } else if (tracking && !hasBg) {
            binding.textTrackingStatus.setText(R.string.campus_setup_status_bg_needed);
            binding.textTrackingStatus.setTextColor(ContextCompat.getColor(this, R.color.status_warning));
            binding.buttonBackgroundPermission.setVisibility(View.VISIBLE);
        } else if (tracking) {
            binding.textTrackingStatus.setText(R.string.campus_setup_status_active);
            binding.textTrackingStatus.setTextColor(ContextCompat.getColor(this, R.color.status_positive));
            binding.buttonBackgroundPermission.setVisibility(View.GONE);
        } else {
            binding.textTrackingStatus.setText(R.string.campus_setup_status_disabled);
            binding.textTrackingStatus.setTextColor(ContextCompat.getColor(this, R.color.md_theme_on_surface_variant));
            binding.buttonBackgroundPermission.setVisibility(View.GONE);
        }

        if (lastError != null && !lastError.isEmpty()) {
            binding.textTrackingError.setText(lastError);
            binding.textTrackingError.setVisibility(View.VISIBLE);
        } else {
            binding.textTrackingError.setVisibility(View.GONE);
        }
    }

    private void setTrackingSwitch(boolean checked) {
        updatingSwitchInternally = true;
        binding.switchTracking.setChecked(checked);
        updatingSwitchInternally = false;
    }

    private void updateRadiusLabel(float radius) {
        binding.textRadiusValue.setText(getString(R.string.campus_setup_radius_format, Math.round(radius)));
    }

    private void refreshPreview() {
        Double lat = parseDouble(textOf(binding.editLatitude));
        Double lng = parseDouble(textOf(binding.editLongitude));
        boolean valid = lat != null && lng != null
                && LocationValidator.isValidLatitude(lat)
                && LocationValidator.isValidLongitude(lng);
        binding.viewGeofencePreview.updatePreview(
                valid,
                valid ? lat : 0.0,
                valid ? lng : 0.0,
                binding.sliderRadius.getValue()
        );
    }

    private String textOf(com.google.android.material.textfield.TextInputEditText editText) {
        return editText.getText() != null ? editText.getText().toString().trim() : "";
    }

    private Double parseDouble(String raw) {
        if (raw.isEmpty()) {
            return null;
        }
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void showSnackbar(String message) {
        Snackbar.make(binding.getRoot(), message, Snackbar.LENGTH_LONG).show();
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
