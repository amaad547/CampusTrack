package com.campustrack.app.ui.campus;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import com.campustrack.app.R;

import java.util.Locale;

/**
 * Lightweight local coordinate & geofence radius preview.
 * Avoids requiring Google Maps SDK / API keys for the initial release.
 */
public class GeofencePreviewView extends View {

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint ringPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint outerRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pinPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private boolean hasCoordinates = false;
    private double latitude;
    private double longitude;
    private float radiusMeters = 150f;

    public GeofencePreviewView(Context context) {
        super(context);
        init(context);
    }

    public GeofencePreviewView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init(context);
    }

    public GeofencePreviewView(Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
        super(context, attrs, defStyleAttr);
        init(context);
    }

    private void init(Context context) {
        float density = context.getResources().getDisplayMetrics().density;
        float scaledDensity = context.getResources().getDisplayMetrics().scaledDensity;

        fillPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary_container));
        fillPaint.setStyle(Paint.Style.FILL);
        fillPaint.setAlpha(110);

        ringPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));
        ringPaint.setStyle(Paint.Style.STROKE);
        ringPaint.setStrokeWidth(2f * density);

        outerRingPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_outline));
        outerRingPaint.setStyle(Paint.Style.STROKE);
        outerRingPaint.setStrokeWidth(1.2f * density);
        outerRingPaint.setPathEffect(new DashPathEffect(new float[]{6f * density, 5f * density}, 0f));

        pinPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_primary));
        pinPaint.setStyle(Paint.Style.FILL);

        labelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface));
        labelPaint.setTextSize(12f * scaledDensity);
        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setFakeBoldText(true);

        subLabelPaint.setColor(ContextCompat.getColor(context, R.color.md_theme_on_surface_variant));
        subLabelPaint.setTextSize(11f * scaledDensity);
        subLabelPaint.setTextAlign(Paint.Align.CENTER);
    }

    public void updatePreview(boolean hasCoords, double lat, double lng, float radiusMeters) {
        this.hasCoordinates = hasCoords;
        this.latitude = lat;
        this.longitude = lng;
        this.radiusMeters = radiusMeters;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float density = getResources().getDisplayMetrics().density;
        float cx = getWidth() / 2f;
        float cy = (getHeight() - 32f * density) / 2f;
        float maxRadius = Math.min(cx, cy) - 12f * density;
        if (maxRadius <= 0) {
            return;
        }

        // Scale visual ring subtly between 45% and 95% of preview bounds
        float normalized = Math.max(0f, Math.min(1f, (radiusMeters - 50f) / 950f));
        float circleRadius = maxRadius * (0.45f + 0.48f * normalized);

        canvas.drawCircle(cx, cy, maxRadius * 0.96f, outerRingPaint);
        canvas.drawCircle(cx, cy, circleRadius, fillPaint);
        canvas.drawCircle(cx, cy, circleRadius, ringPaint);
        canvas.drawCircle(cx, cy, 6f * density, pinPaint);

        String radiusLabel = String.format(Locale.US, "%.0f m radius", radiusMeters);
        canvas.drawText(radiusLabel, cx, getHeight() - 20f * density, labelPaint);

        String coordsText = hasCoordinates
                ? String.format(Locale.US, "%.5f, %.5f", latitude, longitude)
                : getContext().getString(R.string.campus_setup_coords_placeholder);
        canvas.drawText(coordsText, cx, getHeight() - 4f * density, subLabelPaint);
    }
}
