package com.campustrack.app.ui.common;

import android.animation.ValueAnimator;
import android.content.Context;
import android.provider.Settings;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.NonNull;

import com.google.android.material.progressindicator.LinearProgressIndicator;

/**
 * Lightweight animation helper respecting the user's Android system animation settings.
 */
public final class AnimationUtils {

    public static final long CHART_ANIM_DURATION_MS = 280L;
    public static final long PROGRESS_ANIM_DURATION_MS = 260L;

    private AnimationUtils() {
    }

    /**
     * Returns true when system animations are enabled (animator duration scale > 0).
     */
    public static boolean areAnimationsEnabled(@NonNull Context context) {
        try {
            float scale = Settings.Global.getFloat(
                    context.getContentResolver(),
                    Settings.Global.ANIMATOR_DURATION_SCALE,
                    1.0f
            );
            return scale > 0f;
        } catch (Exception ignored) {
            return true;
        }
    }

    /**
     * Smoothly animates a {@link LinearProgressIndicator} to {@code targetProgress} (0–100).
     */
    public static void animateProgress(@NonNull LinearProgressIndicator indicator, int targetProgress) {
        int clamped = Math.max(0, Math.min(100, targetProgress));
        if (!areAnimationsEnabled(indicator.getContext())) {
            indicator.setProgress(clamped);
            return;
        }
        int start = indicator.getProgress();
        if (start == clamped) {
            return;
        }
        ValueAnimator animator = ValueAnimator.ofInt(start, clamped);
        animator.setDuration(PROGRESS_ANIM_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> indicator.setProgress((int) a.getAnimatedValue()));
        animator.start();
    }
}
