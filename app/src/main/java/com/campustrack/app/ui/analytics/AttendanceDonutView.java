package com.campustrack.app.ui.analytics;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.campustrack.app.R;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.DistributionStats;
import com.campustrack.app.ui.common.AnimationUtils;

/**
 * Custom animated donut chart showing the distribution of Present, Absent,
 * and Cancelled attendance records.
 */
public class AttendanceDonutView extends View {

    private final Paint arcPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerValuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint centerLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF oval = new RectF();

    private DistributionStats stats = new DistributionStats(0, 0, 0);
    private float animProgress = 1f;
    private ValueAnimator animator;

    public AttendanceDonutView(Context context) {
        super(context);
        init(context);
    }

    public AttendanceDonutView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AttendanceDonutView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float sp = context.getResources().getDisplayMetrics().scaledDensity;

        arcPaint.setStyle(Paint.Style.STROKE);
        arcPaint.setStrokeWidth(16f * density);
        arcPaint.setStrokeCap(Paint.Cap.BUTT);

        trackPaint.setColor(ContextCompat.getColor(context, R.color.chart_track));
        trackPaint.setStyle(Paint.Style.STROKE);
        trackPaint.setStrokeWidth(16f * density);

        centerValuePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface));
        centerValuePaint.setTextSize(20f * sp);
        centerValuePaint.setTextAlign(Paint.Align.CENTER);
        centerValuePaint.setFakeBoldText(true);

        centerLabelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        centerLabelPaint.setTextSize(11f * sp);
        centerLabelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void setData(DistributionStats newStats) {
        this.stats = newStats != null ? newStats : new DistributionStats(0, 0, 0);
        if (animator != null) {
            animator.cancel();
        }
        if (!AnimationUtils.areAnimationsEnabled(getContext()) || stats.totalCount == 0) {
            animProgress = 1f;
            invalidate();
            return;
        }
        animProgress = 0f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(AnimationUtils.CHART_ANIM_DURATION_MS);
        animator.setInterpolator(new DecelerateInterpolator());
        animator.addUpdateListener(a -> {
            animProgress = (float) a.getAnimatedValue();
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) {
            animator.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float stroke = 16f * density;
        float size = Math.min(getWidth(), getHeight());
        float half = size / 2f;
        float cx = getWidth() / 2f;
        float cy = getHeight() / 2f;
        float radius = half - stroke / 2f - 4f * density;
        oval.set(cx - radius, cy - radius, cx + radius, cy + radius);

        canvas.drawOval(oval, trackPaint);

        if (stats.totalCount > 0) {
            float totalSweep = 360f * animProgress;
            float startAngle = -90f;
            float gap = 2f;

            float presentSweep = (stats.presentCount / (float) stats.totalCount) * totalSweep;
            float absentSweep = (stats.absentCount / (float) stats.totalCount) * totalSweep;
            float cancelledSweep = (stats.cancelledCount / (float) stats.totalCount) * totalSweep;

            int segments = (stats.presentCount > 0 ? 1 : 0)
                    + (stats.absentCount > 0 ? 1 : 0)
                    + (stats.cancelledCount > 0 ? 1 : 0);
            float effectiveGap = segments > 1 ? gap : 0f;

            if (stats.presentCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.status_positive));
                canvas.drawArc(oval, startAngle, Math.max(0f, presentSweep - effectiveGap), false, arcPaint);
                startAngle += presentSweep;
            }
            if (stats.absentCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.status_danger));
                canvas.drawArc(oval, startAngle, Math.max(0f, absentSweep - effectiveGap), false, arcPaint);
                startAngle += absentSweep;
            }
            if (stats.cancelledCount > 0) {
                arcPaint.setColor(ContextCompat.getColor(getContext(), R.color.status_neutral));
                canvas.drawArc(oval, startAngle, Math.max(0f, cancelledSweep - effectiveGap), false, arcPaint);
            }
        }

        canvas.drawText(String.valueOf(stats.totalCount), cx, cy + 4f * density, centerValuePaint);
        canvas.drawText(getContext().getString(R.string.analytics_donut_label), cx, cy + 20f * density, centerLabelPaint);
    }
}
