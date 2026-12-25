package com.campustrack.app.ui.predictor;

import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.preferences.AttendancePreferences;
import com.campustrack.app.data.repository.SubjectRepository;
import com.campustrack.app.databinding.ActivityAttendancePredictorBinding;
import com.campustrack.app.databinding.DialogPredictionDetailBinding;
import com.campustrack.app.domain.usecase.AnalyticsCalculator;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.TrendPoint;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionResult;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionStatus;
import com.campustrack.app.ui.common.AnimationUtils;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.snackbar.Snackbar;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Displays read-only overall and per-subject attendance predictions
 * computed from persisted Room records.
 */
public class AttendancePredictorActivity extends AppCompatActivity {

    private ActivityAttendancePredictorBinding binding;
    private PredictorSubjectAdapter adapter;
    private List<SubjectEntity> currentSubjects = new ArrayList<>();
    private int targetPercent;
    private int simAttendCount = 0;
    private int simMissCount = 0;
    private static final int MAX_SIM_CLASSES = 30;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        binding = ActivityAttendancePredictorBinding.inflate(getLayoutInflater());
        setContentView(binding.getRoot());
        applySystemBarAppearance();

        ViewCompat.setOnApplyWindowInsetsListener(binding.getRoot(), (v, insets) -> {
            Insets bars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(bars.left, bars.top, bars.right, bars.bottom);
            return insets;
        });

        binding.toolbar.setNavigationOnClickListener(v -> getOnBackPressedDispatcher().onBackPressed());

        targetPercent = AttendancePreferences.getTargetPercent(this);
        adapter = new PredictorSubjectAdapter();
        adapter.setOnSubjectClickListener(this::showDetailDialog);

        binding.recyclerPredictorSubjects.setLayoutManager(new LinearLayoutManager(this));
        binding.recyclerPredictorSubjects.setAdapter(adapter);

        binding.buttonChangeTarget.setOnClickListener(v -> showTargetDialog());
        binding.buttonAttendMinus.setOnClickListener(v -> {
            if (simAttendCount > 0) {
                simAttendCount--;
                renderScenario();
            }
        });
        binding.buttonAttendPlus.setOnClickListener(v -> {
            if (simAttendCount < MAX_SIM_CLASSES) {
                simAttendCount++;
                renderScenario();
            }
        });
        binding.buttonMissMinus.setOnClickListener(v -> {
            if (simMissCount > 0) {
                simMissCount--;
                renderScenario();
            }
        });
        binding.buttonMissPlus.setOnClickListener(v -> {
            if (simMissCount < MAX_SIM_CLASSES) {
                simMissCount++;
                renderScenario();
            }
        });
        binding.buttonScenarioReset.setOnClickListener(v -> {
            simAttendCount = 0;
            simMissCount = 0;
            renderScenario();
        });

        new SubjectRepository(this).observeActiveSubjects().observe(this, subjects -> {
            currentSubjects = subjects != null ? subjects : new ArrayList<>();
            renderAll();
        });
    }

    private void renderAll() {
        binding.textTargetValue.setText(getString(R.string.predictor_target_format, targetPercent));

        PredictionResult overall = AttendancePredictorEngine.predictOverall(currentSubjects, targetPercent);
        binding.textOverallCounts.setText(getString(
                R.string.predictor_counts_format,
                overall.present,
                overall.totalConducted,
                overall.targetPercent
        ));

        int indicatorColorRes;
        String message;
        if (overall.status == PredictionStatus.NO_RECORDS) {
            indicatorColorRes = R.color.status_neutral;
            binding.textOverallPercent.setText(R.string.home_time_dash);
            message = getString(R.string.predictor_no_records);
        } else if (overall.status == PredictionStatus.ON_TARGET) {
            indicatorColorRes = R.color.status_positive;
            binding.textOverallPercent.setText(String.format(Locale.US, "%.1f%%", overall.currentPercentage));
            message = getString(R.string.predictor_achieved) + " "
                    + (overall.canMissClasses > 0
                    ? getString(R.string.predictor_can_miss_format, overall.canMissClasses, overall.targetPercent)
                    : getString(R.string.predictor_can_miss_none, overall.targetPercent));
        } else if (overall.status == PredictionStatus.UNREACHABLE) {
            indicatorColorRes = R.color.status_warning;
            binding.textOverallPercent.setText(String.format(Locale.US, "%.1f%%", overall.currentPercentage));
            message = getString(R.string.predictor_unreachable);
        } else {
            indicatorColorRes = R.color.status_danger;
            binding.textOverallPercent.setText(String.format(Locale.US, "%.1f%%", overall.currentPercentage));
            message = getString(R.string.predictor_need_format, overall.requiredClasses, overall.targetPercent);
        }

        int color = ContextCompat.getColor(this, indicatorColorRes);
        binding.textOverallPercent.setTextColor(color);
        AnimationUtils.animateProgress(
                binding.progressOverallPredictor,
                (int) Math.round(overall.currentPercentage)
        );
        binding.progressOverallPredictor.setIndicatorColor(color);
        binding.textOverallMessage.setText(message);

        renderScenario();

        adapter.submit(currentSubjects, targetPercent);
        boolean empty = currentSubjects.isEmpty();
        binding.recyclerPredictorSubjects.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textPredictorEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderScenario() {
        binding.textAttendCount.setText(String.valueOf(simAttendCount));
        binding.textMissCount.setText(String.valueOf(simMissCount));

        PredictionResult overall = AttendancePredictorEngine.predictOverall(currentSubjects, targetPercent);
        List<TrendPoint> curve = AnalyticsCalculator.computePredictionCurve(
                overall.present, overall.totalConducted, simAttendCount, simMissCount
        );
        boolean empty = curve.isEmpty();
        binding.viewPredictionChart.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textScenarioResult.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textScenarioEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (!empty) {
            TrendPoint last = curve.get(curve.size() - 1);
            int projTotal = last.presentCount + last.absentCount;
            binding.textScenarioResult.setText(getString(
                    R.string.predictor_scenario_result_format,
                    simAttendCount, simMissCount, last.percentage, last.presentCount, projTotal
            ));
            binding.textScenarioResult.setTextColor(ContextCompat.getColor(
                    this,
                    last.percentage >= targetPercent ? R.color.status_positive : R.color.status_danger
            ));
            binding.viewPredictionChart.setData(curve, targetPercent);
        }
    }

    private void showDetailDialog(SubjectEntity subject, PredictionResult r) {
        DialogPredictionDetailBinding dBinding = DialogPredictionDetailBinding.inflate(getLayoutInflater());
        dBinding.textDialogCurrentPct.setText(
                r.totalConducted > 0
                        ? String.format(Locale.US, "%.1f%%", r.currentPercentage)
                        : getString(R.string.home_time_dash)
        );
        dBinding.textDialogTargetPct.setText(getString(R.string.predictor_target_format, r.targetPercent));

        if (r.status == PredictionStatus.NO_RECORDS) {
            dBinding.textDialogSummary.setText(R.string.predictor_no_records);
            dBinding.textDialogProjectedLabel.setVisibility(View.GONE);
            dBinding.textDialogProjectedValue.setVisibility(View.GONE);
            dBinding.textDialogFormula.setVisibility(View.GONE);
        } else if (r.status == PredictionStatus.ON_TARGET) {
            String summary = getString(R.string.predictor_achieved) + "\n"
                    + (r.canMissClasses > 0
                    ? getString(R.string.predictor_can_miss_format, r.canMissClasses, r.targetPercent)
                    : getString(R.string.predictor_can_miss_none, r.targetPercent));
            dBinding.textDialogSummary.setText(summary);
            dBinding.textDialogProjectedLabel.setVisibility(View.GONE);
            dBinding.textDialogProjectedValue.setVisibility(View.GONE);
            dBinding.textDialogFormula.setText(getString(
                    R.string.predictor_detail_formula_above,
                    r.present, r.targetPercent, r.totalConducted, r.canMissClasses
            ));
            dBinding.textDialogFormula.setVisibility(View.VISIBLE);
        } else if (r.status == PredictionStatus.UNREACHABLE) {
            dBinding.textDialogSummary.setText(R.string.predictor_unreachable);
            dBinding.textDialogProjectedLabel.setVisibility(View.GONE);
            dBinding.textDialogProjectedValue.setVisibility(View.GONE);
            dBinding.textDialogFormula.setVisibility(View.GONE);
        } else {
            dBinding.textDialogSummary.setText(
                    getString(R.string.predictor_need_format, r.requiredClasses, r.targetPercent)
            );
            dBinding.textDialogProjectedLabel.setVisibility(View.VISIBLE);
            dBinding.textDialogProjectedValue.setVisibility(View.VISIBLE);
            dBinding.textDialogProjectedValue.setText(String.format(Locale.US, "%.1f%%", r.projectedPercentage));
            dBinding.textDialogFormula.setText(getString(
                    R.string.predictor_detail_formula_below,
                    r.targetPercent, r.totalConducted, r.present, r.requiredClasses
            ));
            dBinding.textDialogFormula.setVisibility(View.VISIBLE);
        }

        new MaterialAlertDialogBuilder(this)
                .setTitle(subject.name)
                .setView(dBinding.getRoot())
                .setPositiveButton(R.string.common_close, null)
                .show();
    }

    private void showTargetDialog() {
        EditText input = new EditText(this);
        input.setInputType(InputType.TYPE_CLASS_NUMBER);
        input.setText(String.valueOf(targetPercent));
        input.setSelection(input.getText().length());

        FrameLayout container = new FrameLayout(this);
        int pad = getResources().getDimensionPixelSize(R.dimen.spacing_2xl);
        container.setPadding(pad, pad / 2, pad, 0);
        container.addView(input);

        AlertDialog dialog = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.predictor_target_dialog_title)
                .setView(container)
                .setNegativeButton(R.string.common_cancel, null)
                .setPositiveButton(R.string.common_save, null)
                .create();

        dialog.setOnShowListener(d -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String raw = input.getText().toString().trim();
                    try {
                        int val = Integer.parseInt(raw);
                        if (val < AttendancePreferences.MIN_TARGET_PERCENT
                                || val > AttendancePreferences.MAX_TARGET_PERCENT) {
                            Snackbar.make(binding.getRoot(), R.string.predictor_target_invalid, Snackbar.LENGTH_SHORT).show();
                            return;
                        }
                        targetPercent = val;
                        AttendancePreferences.setTargetPercent(this, val);
                        renderAll();
                        dialog.dismiss();
                    } catch (NumberFormatException e) {
                        Snackbar.make(binding.getRoot(), R.string.predictor_target_invalid, Snackbar.LENGTH_SHORT).show();
                    }
                }));
        dialog.show();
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
