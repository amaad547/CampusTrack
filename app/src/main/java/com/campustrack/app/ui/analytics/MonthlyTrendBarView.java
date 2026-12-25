package com.campustrack.app.ui.analytics;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.campustrack.app.R;
import com.campustrack.app.ui.common.AnimationUtils;
import com.campustrack.app.ui.common.SamplePreviewData.MonthlyTrendPoint;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Lightweight custom View rendering rounded monthly attendance trend bars
 * with a 75% target guideline. Avoids introducing third-party chart libraries.
 */
public class MonthlyTrendBarView extends View {

    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetLinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private List<MonthlyTrendPoint> points = Collections.emptyList();
    private float animProgress = 1f;
    private ValueAnimator animator;

    public MonthlyTrendBarView(Context context) {
        super(context);
        init(context);
    }

    public MonthlyTrendBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MonthlyTrendBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;

        trackPaint.setColor(ContextCompat.getColor(context, R.color.chart_track));
        trackPaint.setStyle(Paint.Style.FILL);

        barPaint.setStyle(Paint.Style.FILL);

        targetLinePaint.setColor(ContextCompat.getColor(context, R.color.chart_target_line));
        targetLinePaint.setStyle(Paint.Style.STROKE);
        targetLinePaint.setStrokeWidth(1.2f * density);
        targetLinePaint.setPathEffect(new DashPathEffect(new float[]{6f * density, 5f * density}, 0f));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        labelPaint.setTextSize(12f * scaledDensity);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface));
        valuePaint.setTextSize(11f * scaledDensity);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setFakeBoldText(true);
    }

    public void setData(List<MonthlyTrendPoint> newPoints) {
        this.points = newPoints != null ? newPoints : Collections.emptyList();
        if (animator != null) {
            animator.cancel();
        }
        if (!AnimationUtils.areAnimationsEnabled(getContext()) || points.isEmpty()) {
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
        if (points.isEmpty()) {
            return;
        }

        int width = getWidth();
        int height = getHeight();
        float density = getResources().getDisplayMetrics().density;

        float topPadding = 22f * density;
        float bottomPadding = 26f * density;
        float chartTop = topPadding;
        float chartBottom = height - bottomPadding;
        float chartHeight = Math.max(1f, chartBottom - chartTop);
        float cornerRadius = 8f * density;

        // Draw 75% dashed target reference line
        float targetY = chartBottom - (0.75f * chartHeight);
        canvas.drawLine(0f, targetY, width, targetY, targetLinePaint);

        int count = points.size();
        float slotWidth = (float) width / count;
        float barWidth = Math.min(slotWidth * 0.48f, 34f * density);

        int primaryColor = ContextCompat.getColor(getContext(), R.color.md_theme_primary);
        int warningColor = ContextCompat.getColor(getContext(), R.color.status_warning);

        for (int i = 0; i < count; i++) {
            MonthlyTrendPoint point = points.get(i);
            float centerX = (i + 0.5f) * slotWidth;
            float left = centerX - (barWidth / 2f);
            float right = centerX + (barWidth / 2f);

            // Track background
            rect.set(left, chartTop, right, chartBottom);
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, trackPaint);

            // Data bar
            float clamped = Math.max(0f, Math.min(100f, point.percentage));
            float barTop = chartBottom - ((clamped / 100f) * chartHeight * animProgress);
            barPaint.setColor(clamped >= 75f ? primaryColor : warningColor);
            rect.set(left, barTop, right, chartBottom);
            canvas.drawRoundRect(rect, cornerRadius, cornerRadius, barPaint);

            // Value above bar
            if (animProgress > 0.85f) {
                String valueText = String.format(Locale.US, "%.0f%%", clamped);
                canvas.drawText(valueText, centerX, Math.max(12f * density, barTop - 6f * density), valuePaint);
            }

            // Month label below bar
            canvas.drawText(point.monthLabel, centerX, height - 6f * density, labelPaint);
        }
    }
}
