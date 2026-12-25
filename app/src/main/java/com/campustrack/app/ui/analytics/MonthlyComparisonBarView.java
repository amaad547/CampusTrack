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
import com.campustrack.app.domain.usecase.AnalyticsCalculator.MonthlyComparisonPoint;
import com.campustrack.app.ui.common.AnimationUtils;

import java.util.Collections;
import java.util.List;

/**
 * Custom animated grouped bar chart comparing Present vs. Absent classes month-by-month.
 */
public class MonthlyComparisonBarView extends View {

    private final Paint presentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint absentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valuePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();

    private List<MonthlyComparisonPoint> points = Collections.emptyList();
    private float animProgress = 1f;
    private ValueAnimator animator;

    public MonthlyComparisonBarView(Context context) {
        super(context);
        init(context);
    }

    public MonthlyComparisonBarView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public MonthlyComparisonBarView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float sp = context.getResources().getDisplayMetrics().scaledDensity;

        presentPaint.setColor(ContextCompat.getColor(context, R.color.status_positive));
        presentPaint.setStyle(Paint.Style.FILL);

        absentPaint.setColor(ContextCompat.getColor(context, R.color.status_danger));
        absentPaint.setStyle(Paint.Style.FILL);

        gridPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_outline_subtle));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f * density);

        labelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        labelPaint.setTextSize(11f * sp);
        labelPaint.setTextAlign(Paint.Align.CENTER);

        valuePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        valuePaint.setTextSize(10f * sp);
        valuePaint.setTextAlign(Paint.Align.CENTER);
        valuePaint.setFakeBoldText(true);
    }

    public void setData(List<MonthlyComparisonPoint> newPoints) {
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

        int maxVal = 1;
        for (MonthlyComparisonPoint p : points) {
            maxVal = Math.max(maxVal, Math.max(p.presentCount, p.absentCount));
        }

        float density = getResources().getDisplayMetrics().density;
        float topPad = 20f * density;
        float bottomPad = 26f * density;
        float chartBottom = getHeight() - bottomPad;
        float chartHeight = Math.max(1f, chartBottom - topPad);
        float radius = 5f * density;

        canvas.drawLine(0f, chartBottom, getWidth(), chartBottom, gridPaint);
        canvas.drawLine(0f, topPad + chartHeight * 0.5f, getWidth(), topPad + chartHeight * 0.5f, gridPaint);

        int count = points.size();
        float slotWidth = (float) getWidth() / count;
        float barWidth = Math.min(slotWidth * 0.28f, 16f * density);
        float gap = 4f * density;

        for (int i = 0; i < count; i++) {
            MonthlyComparisonPoint p = points.get(i);
            float centerX = (i + 0.5f) * slotWidth;

            float presentHeight = (p.presentCount / (float) maxVal) * chartHeight * animProgress;
            float pLeft = centerX - gap / 2f - barWidth;
            float pRight = centerX - gap / 2f;
            float pTop = chartBottom - presentHeight;
            if (p.presentCount > 0) {
                rect.set(pLeft, pTop, pRight, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, presentPaint);
                if (animProgress > 0.85f) {
                    canvas.drawText(String.valueOf(p.presentCount), (pLeft + pRight) / 2f, pTop - 4f * density, valuePaint);
                }
            }

            float absentHeight = (p.absentCount / (float) maxVal) * chartHeight * animProgress;
            float aLeft = centerX + gap / 2f;
            float aRight = centerX + gap / 2f + barWidth;
            float aTop = chartBottom - absentHeight;
            if (p.absentCount > 0) {
                rect.set(aLeft, aTop, aRight, chartBottom);
                canvas.drawRoundRect(rect, radius, radius, absentPaint);
                if (animProgress > 0.85f) {
                    canvas.drawText(String.valueOf(p.absentCount), (aLeft + aRight) / 2f, aTop - 4f * density, valuePaint);
                }
            }

            canvas.drawText(p.monthLabel, centerX, getHeight() - 6f * density, labelPaint);
        }
    }
}
