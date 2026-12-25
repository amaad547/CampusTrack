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
import com.campustrack.app.domain.usecase.AnalyticsCalculator.SubjectComparisonPoint;
import com.campustrack.app.ui.common.AnimationUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Custom animated horizontal bar chart comparing attendance percentages across subjects
 * with a vertical target guideline.
 */
public class SubjectComparisonBarView extends View {

    private final Paint trackPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint barPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private List<SubjectComparisonPoint> points = Collections.emptyList();
    private float targetPercent = 75f;
    private float animProgress = 1f;
    private ValueAnimator animator;

    public SubjectComparisonBarView(Context context) {
        super(context);
        init(context);
    }

    public SubjectComparisonBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public SubjectComparisonBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float sp = context.getResources().getDisplayMetrics().scaledDensity;

        trackPaint.setColor(ContextCompat.getColor(context, R.color.chart_track));
        trackPaint.setStyle(Paint.Style.FILL);
        barPaint.setStyle(Paint.Style.FILL);

        targetPaint.setColor(ContextCompat.getColor(context, R.color.chart_target_line));
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setStrokeWidth(1.3f * density);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{5f * density, 4f * density}, 0f));

        labelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface));
        labelPaint.setTextSize(12f * sp);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        valuePaint.setTextSize(11f * sp);
        valuePaint.setTextAlign(Paint.Align.RIGHT);
        valuePaint.setFakeBoldText(true);
    }

    public void setData(List<SubjectComparisonPoint> newPoints, float targetPercent) {
        this.points = newPoints != null ? newPoints : Collections.emptyList();
        this.targetPercent = Math.max(1f, Math.min(100f, targetPercent));
        requestLayout();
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
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        float density = getResources().getDisplayMetrics().density;
        int rowHeight = Math.round(34f * density);
        int desiredHeight = Math.max(rowHeight, points.size() * rowHeight + Math.round(6f * density));
        int width = MeasureSpec.getSize(widthMeasureSpec);
        setMeasuredDimension(width, resolveSize(desiredHeight, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (points.isEmpty()) {
            return;
        }

        float density = getResources().getDisplayMetrics().density;
        float rowHeight = 34f * density;
        float barHeight = 6f * density;
        float radius = 3f * density;
        float width = getWidth();

        int positive = ContextCompat.getColor(getContext(), R.color.status_positive);
        int warning = ContextCompat.getColor(getContext(), R.color.status_warning);
        int danger = ContextCompat.getColor(getContext(), R.color.status_danger);

        float targetX = width * (targetPercent / 100f);

        for (int i = 0; i < points.size(); i++) {
            SubjectComparisonPoint p = points.get(i);
            float top = i * rowHeight + 2f * density;

            String name = p.name.length() > 26 ? p.name.substring(0, 25) + "…" : p.name;
            canvas.drawText(name, 0f, top + 12f * density, labelPaint);

            String pctText = String.format(Locale.US, "%.0f%%", p.percentage);
            canvas.drawText(pctText, width, top + 12f * density, valuePaint);

            float barTop = top + 19f * density;
            float barBottom = barTop + barHeight;

            rect.set(0f, barTop, width, barBottom);
            canvas.drawRoundRect(rect, radius, radius, trackPaint);

            float clamped = Math.max(0f, Math.min(100f, p.percentage));
            float filledWidth = width * (clamped / 100f) * animProgress;
            if (clamped >= targetPercent) {
                barPaint.setColor(positive);
            } else if (clamped >= targetPercent - 10f) {
                barPaint.setColor(warning);
            } else {
                barPaint.setColor(danger);
            }
            if (filledWidth > 0f) {
                rect.set(0f, barTop, filledWidth, barBottom);
                canvas.drawRoundRect(rect, radius, radius, barPaint);
            }
        }

        // Draw target dashed vertical guideline across all bars
        canvas.drawLine(targetX, 18f * density, targetX, points.size() * rowHeight, targetPaint);
    }
}
