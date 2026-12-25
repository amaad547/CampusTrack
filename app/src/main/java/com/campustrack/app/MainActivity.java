package com.campustrack.app;

import android.content.res.Configuration;
import android.os.Bundle;

import androidx.annotation.IdRes;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.fragment.app.Fragment;

import com.campustrack.app.data.update.AppUpdateManager;
import com.campustrack.app.databinding.ActivityMainBinding;
import com.campustrack.app.domain.model.UpdateInfo;
import com.campustrack.app.location.AutoAttendanceEvaluator;
import com.campustrack.app.ui.analytics.AnalyticsFragment;
import com.campustrack.app.ui.dashboard.HomeFragment;
import com.campustrack.app.ui.history.HistoryFragment;
import com.campustrack.app.ui.settings.SettingsFragment;
import com.campustrack.app.ui.subjects.SubjectsFragment;
import com.campustrack.app.ui.update.UpdateDialogHelper;

/**
 * Top-level navigation host for CampusTrack.
 * Keeps UI logic lightweight and delegates each section to its own Fragment.
 */
public class MainActivity extends AppCompatActivity {

    private static final String KEY_SELECTED_TAB = "selected_tab";

    private ActivityMainBinding binding;
    private int currentTabId = R.id.nav_home;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityMainBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());

        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.main, (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            binding.fragmentContainer.setPadding(
                    systemBars.left, systemBars.top, systemBars.right, 0
            );
            binding.bottomNavigation.setPadding(
                    systemBars.left, 0, systemBars.right, systemBars.bottom
            );
            return insets;
        });

        binding.bottomNavigation.setOnItemSelectedListener(item -> {
            int itemId = item.getItemId();
            if (itemId == currentTabId && getSupportFragmentManager().findFragmentById(R.id.fragment_container) != null) {
                return true;
            }
            showTab(itemId);
            return true;
        });

        binding.bottomNavigation.setOnItemReselectedListener(item -> {
            if (getSupportFragmentManager().getBackStackEntryCount() > 0) {
                getSupportFragmentManager().popBackStack(
                        null,
                        androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
                );
            }
        });

        if (savedInstanceState != null) {
            currentTabId = savedInstanceState.getInt(KEY_SELECTED_TAB, R.id.nav_home);
            binding.bottomNavigation.setSelectedItemId(currentTabId);
        } else {
            showTab(R.id.nav_home);
            // Non-blocking background check respecting 24-hour cooldown & dismissed version
            AppUpdateManager.checkForUpdate(this, false, new AppUpdateManager.UpdateCheckCallback() {
                @Override
                public void onUpdateAvailable(@NonNull UpdateInfo info, long installedCode, @NonNull String installedName) {
                    UpdateDialogHelper.showUpdateDialog(MainActivity.this, info, installedName, true);
                }

                @Override
                public void onUpToDate(long installedCode, @NonNull String installedName) {
                    // Silent for automatic checks
                }

                @Override
                public void onError(@NonNull String message) {
                    // Silent for automatic checks
                }
            });
        }
    }

    public void navigateToTab(@IdRes int tabId) {
        binding.bottomNavigation.setSelectedItemId(tabId);
    }

    /**
     * Switches to the Settings tab and opens the Student Profile screen directly.
     */
    public void openProfileSettings() {
        currentTabId = R.id.nav_settings;
        binding.bottomNavigation.setSelectedItemId(R.id.nav_settings);
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.fade_slide_in, R.anim.fade_out, R.anim.fade_slide_in, R.anim.fade_out)
                .replace(R.id.fragment_container, new com.campustrack.app.ui.settings.ProfileSettingsFragment())
                .addToBackStack(com.campustrack.app.ui.settings.SettingsFragment.BACK_STACK_TAG)
                .commit();
    }

    private void showTab(@IdRes int tabId) {
        currentTabId = tabId;
        getSupportFragmentManager().popBackStackImmediate(
                null,
                androidx.fragment.app.FragmentManager.POP_BACK_STACK_INCLUSIVE
        );
        Fragment fragment = createFragmentForTab(tabId);
        getSupportFragmentManager()
                .beginTransaction()
                .setCustomAnimations(R.anim.fade_slide_in, R.anim.fade_out)
                .replace(R.id.fragment_container, fragment)
                .commit();
    }

    private Fragment createFragmentForTab(@IdRes int tabId) {
        if (tabId == R.id.nav_history) {
            return new HistoryFragment();
        } else if (tabId == R.id.nav_subjects) {
            return new SubjectsFragment();
        } else if (tabId == R.id.nav_analytics) {
            return new AnalyticsFragment();
        } else if (tabId == R.id.nav_settings) {
            return new SettingsFragment();
        }
        return new HomeFragment();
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

    @Override
    protected void onResume() {
        super.onResume();
        AutoAttendanceEvaluator.verifyLocationAndEvaluate(this);
    }

    @Override
    protected void onSaveInstanceState(@NonNull Bundle outState) {
        super.onSaveInstanceState(outState);
        outState.putInt(KEY_SELECTED_TAB, currentTabId);
    }
}
