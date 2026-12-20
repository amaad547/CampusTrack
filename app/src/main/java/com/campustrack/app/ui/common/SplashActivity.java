package com.campustrack.app.ui.common;

import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsControllerCompat;

import com.campustrack.app.MainActivity;
import com.campustrack.app.data.local.AppDatabase;
import com.campustrack.app.data.local.entity.UserProfileEntity;
import com.campustrack.app.databinding.ActivitySplashBinding;
import com.campustrack.app.ui.profile.ProfileSetupActivity;

/**
 * Lightweight branded splash screen displaying the full CampusTrack logo,
 * subtle developer credit, and routing first-time users to Profile Setup.
 */
public class SplashActivity extends AppCompatActivity {

    private static final long SPLASH_DELAY_MILLIS = 950L;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private boolean hasProfile = false;
    private boolean profileChecked = false;
    private boolean delayElapsed = false;

    private final Runnable timerRunnable = () -> {
        delayElapsed = true;
        navigateIfReady();
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        ActivitySplashBinding binding = ActivitySplashBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        binding.cardSplashLogo.setAlpha(0f);
        binding.cardSplashLogo.animate()
                .alpha(1f)
                .setDuration(420L)
                .start();

        AppDatabase.databaseWriteExecutor.execute(() -> {
            UserProfileEntity profile = AppDatabase.getInstance(getApplicationContext())
                    .userProfileDao()
                    .getProfileSync();
            runOnUiThread(() -> {
                hasProfile = (profile != null);
                profileChecked = true;
                navigateIfReady();
            });
        });

        handler.postDelayed(timerRunnable, SPLASH_DELAY_MILLIS);
    }

    private void navigateIfReady() {
        if (!profileChecked || !delayElapsed || isFinishing() || isDestroyed()) {
            return;
        }
        Intent next = hasProfile
                ? new Intent(this, MainActivity.class)
                : new Intent(this, ProfileSetupActivity.class);
        startActivity(next);
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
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
    protected void onDestroy() {
        super.onDestroy();
        handler.removeCallbacks(timerRunnable);
    }
}
