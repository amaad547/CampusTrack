package com.campustrack.app.ui.analytics;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.campustrack.app.R;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.TrendPoint;
import com.campustrack.app.ui.common.AnimationUtils;

import java.util.Collections;
import java.util.List;
import java.util.Locale;

/**
 * Custom animated line chart displaying attendance percentage over time (weekly/monthly)
 * or hypothetical predictor scenario curves, with a configurable target guideline.
 */
public class AttendanceLineChartView extends View {

    private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint gridPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint targetPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint axisTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint valueTextPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path linePath = new Path();
    private final Path fillPath = new Path();

    private List<TrendPoint> points = Collections.emptyList();
    private float targetPercent = 75f;
    private float animProgress = 1f;
    private int selectedIndex = -1;
    private ValueAnimator animator;

    public AttendanceLineChartView(Context context) {
        super(context);
        init(context);
    }

    public AttendanceLineChartView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public AttendanceLineChartView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float sp = context.getResources().getDisplayMetrics().scaledDensity;

        int primary = ContextCompat.getColor(context, R.color.md_theme_primary);
        linePaint.setColor(primary);
        linePaint.setStyle(Paint.Style.STROKE);
        linePaint.setStrokeWidth(2.4f * density);
        linePaint.setStrokeCap(Paint.Cap.ROUND);
        linePaint.setStrokeJoin(Paint.Join.ROUND);

        fillPaint.setStyle(Paint.Style.FILL);

        dotPaint.setColor(primary);
        dotPaint.setStyle(Paint.Style.FILL);

        dotStrokePaint.setColor(ContextCompat.getColor(context, R.color.md_theme_surface));
        dotStrokePaint.setStyle(Paint.Style.STROKE);
        dotStrokePaint.setStrokeWidth(2f * density);

        gridPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_outline_subtle));
        gridPaint.setStyle(Paint.Style.STROKE);
        gridPaint.setStrokeWidth(1f * density);

        targetPaint.setColor(ContextCompat.getColor(context, R.color.chart_target_line));
        targetPaint.setStyle(Paint.Style.STROKE);
        targetPaint.setStrokeWidth(1.3f * density);
        targetPaint.setPathEffect(new DashPathEffect(new float[]{6f * density, 5f * density}, 0f));

        axisTextPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        axisTextPaint.setTextSize(11f * sp);

        valueTextPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface));
        valueTextPaint.setTextSize(10f * sp);
        valueTextPaint.setTextAlign(Paint.Align.CENTER);
        valueTextPaint.setFakeBoldText(true);
    }

    public void setData(List<TrendPoint> newPoints, float targetPercent) {
        this.points = newPoints != null ? newPoints : Collections.emptyList();
        this.targetPercent = Math.max(1f, Math.min(100f, targetPercent));
        this.selectedIndex = -1;
        updateContentDescription();
        startEntryAnimation();
    }

    private void updateContentDescription() {
        if (points.isEmpty()) {
            setContentDescription("Attendance trend chart with no data");
            return;
        }
        TrendPoint last = points.get(points.size() - 1);
        setContentDescription(String.format(
                Locale.US,
                "Attendance trend chart with %d points. Latest %s is %.1f percent.",
                points.size(), last.label, last.percentage
        ));
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (points.isEmpty()) {
            return super.onTouchEvent(event);
        }
        int action = event.getActionMasked();
        if (action == MotionEvent.ACTION_DOWN || action == MotionEvent.ACTION_MOVE) {
            float density = getResources().getDisplayMetrics().density;
            float chartLeft = 36f * density;
            float chartRight = getWidth() - 14f * density;
            float chartWidth = Math.max(1f, chartRight - chartLeft);
            float touchX = Math.max(chartLeft, Math.min(chartRight, event.getX()));
            int count = points.size();
            int nearest = count == 1 ? 0 : Math.round(((touchX - chartLeft) / chartWidth) * (count - 1));
            nearest = Math.max(0, Math.min(count - 1, nearest));
            if (nearest != selectedIndex) {
                selectedIndex = nearest;
                invalidate();
            }
            if (action == MotionEvent.ACTION_DOWN) {
                performClick();
            }
            return true;
        }
        return super.onTouchEvent(event);
    }

    @Override
    public boolean performClick() {
        return super.performClick();
    }

    private void startEntryAnimation() {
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

        float density = getResources().getDisplayMetrics().density;
        float leftPad = 36f * density;
        float rightPad = 14f * density;
        float topPad = 20f * density;
        float bottomPad = 26f * density;

        float chartLeft = leftPad;
        float chartRight = getWidth() - rightPad;
        float chartTop = topPad;
        float chartBottom = getHeight() - bottomPad;
        float chartWidth = Math.max(1f, chartRight - chartLeft);
        float chartHeight = Math.max(1f, chartBottom - chartTop);

        // Horizontal gridlines (0%, 50%, 100%)
        axisTextPaint.setTextAlign(Paint.Align.RIGHT);
        for (int pct : new int[]{0, 50, 100}) {
            float y = chartBottom - (pct / 100f) * chartHeight;
            canvas.drawLine(chartLeft, y, chartRight, y, gridPaint);
            canvas.drawText(pct + "%", leftPad - 6f * density, y + 4f * density, axisTextPaint);
        }

        // Target dashed line
        float targetY = chartBottom - (targetPercent / 100f) * chartHeight;
        canvas.drawLine(chartLeft, targetY, chartRight, targetY, targetPaint);

        int count = points.size();
        float[] xs = new float[count];
        float[] ys = new float[count];
        for (int i = 0; i < count; i++) {
            float fraction = count == 1 ? 0.5f : (float) i / (count - 1);
            xs[i] = chartLeft + fraction * chartWidth;
            float clamped = Math.max(0f, Math.min(100f, points.get(i).percentage));
            float targetPointY = chartBottom - (clamped / 100f) * chartHeight;
            ys[i] = chartBottom - (chartBottom - targetPointY) * animProgress;
        }

        // Build line & fill paths
        linePath.reset();
        fillPath.reset();
        linePath.moveTo(xs[0], ys[0]);
        fillPath.moveTo(xs[0], chartBottom);
        fillPath.lineTo(xs[0], ys[0]);
        for (int i = 1; i < count; i++) {
            linePath.lineTo(xs[i], ys[i]);
            fillPath.lineTo(xs[i], ys[i]);
        }
        fillPath.lineTo(xs[count - 1], chartBottom);
        fillPath.close();

        int primary = ContextCompat.getColor(getContext(), R.color.md_theme_primary);
        int topFill = (primary & 0x00FFFFFF) | 0x33000000;
        int bottomFill = (primary & 0x00FFFFFF) | 0x03000000;
        fillPaint.setShader(new LinearGradient(0f, chartTop, 0f, chartBottom, topFill, bottomFill, Shader.TileMode.CLAMP));

        if (count > 1) {
            canvas.drawPath(fillPath, fillPaint);
            canvas.drawPath(linePath, linePaint);
        }

        // Draw points & labels (avoid crowding X-axis if many points)
        int labelStep = count <= 7 ? 1 : (int) Math.ceil(count / 6.0);
        int warning = ContextCompat.getColor(getContext(), R.color.status_warning);
        axisTextPaint.setTextAlign(Paint.Align.CENTER);

        for (int i = 0; i < count; i++) {
            TrendPoint p = points.get(i);
            boolean isSelected = (i == selectedIndex);
            dotPaint.setColor(p.percentage >= targetPercent ? primary : warning);
            float dotRadius = isSelected ? 6.5f * density : 4f * density;
            if (isSelected) {
                canvas.drawLine(xs[i], chartTop, xs[i], chartBottom, gridPaint);
            }
            canvas.drawCircle(xs[i], ys[i], dotRadius, dotPaint);
            canvas.drawCircle(xs[i], ys[i], dotRadius, dotStrokePaint);

            boolean showLabel = (i % labelStep == 0) || (i == count - 1) || isSelected;
            if (showLabel) {
                canvas.drawText(p.label, xs[i], getHeight() - 6f * density, axisTextPaint);
                if (isSelected || (animProgress > 0.85f && count <= 8 && selectedIndex < 0)) {
                    String readout = isSelected
                            ? String.format(Locale.US, "%s: %.1f%%", p.label, p.percentage)
                            : String.format(Locale.US, "%.0f%%", p.percentage);
                    canvas.drawText(
                            readout,
                            isSelected ? Math.max(chartLeft + 28f * density, Math.min(chartRight - 28f * density, xs[i])) : xs[i],
                            Math.max(12f * density, ys[i] - 11f * density),
                            valueTextPaint
                    );
                }
            }
        }
    }
}
