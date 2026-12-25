package com.campustrack.app.ui.analytics;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.transition.AutoTransition;
import androidx.transition.TransitionManager;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.preferences.AttendancePreferences;
import com.campustrack.app.databinding.FragmentAnalyticsBinding;
import com.campustrack.app.domain.usecase.AnalyticsCalculator;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.AttendanceHighlights;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.DistributionStats;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.FilteredStats;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.MonthlyCampusStats;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.MonthlyComparisonPoint;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.SubjectComparisonPoint;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.TimeFilter;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.TrendPoint;
import com.campustrack.app.ui.calendar.AttendanceCalendarActivity;
import com.campustrack.app.ui.common.AnimationUtils;
import com.campustrack.app.ui.predictor.AttendancePredictorActivity;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Compact Analytics screen displaying live metrics and real-data charts computed from Room records,
 * with secondary insights tucked inside a collapsible section (collapsed by default).
 */
public class AnalyticsFragment extends Fragment {

    private FragmentAnalyticsBinding binding;
    private SubjectAnalyticsAdapter adapter;
    private List<SubjectEntity> latestSubjects = Collections.emptyList();
    private List<SubjectAttendanceEntity> latestRecords = Collections.emptyList();
    private TimeFilter activeFilter = TimeFilter.ALL_TIME;
    private int targetPercent = AttendancePreferences.DEFAULT_TARGET_PERCENT;
    private boolean insightsExpanded = false;

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentAnalyticsBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        targetPercent = AttendancePreferences.getTargetPercent(requireContext());
        updateTargetLabels();

        AnalyticsViewModel viewModel = new ViewModelProvider(this).get(AnalyticsViewModel.class);
        adapter = new SubjectAnalyticsAdapter();

        binding.recyclerSubjectAnalytics.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerSubjectAnalytics.setAdapter(adapter);

        binding.buttonAnalyticsPredictor.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AttendancePredictorActivity.class))
        );
        binding.buttonAnalyticsCalendar.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AttendanceCalendarActivity.class))
        );

        binding.chipGroupAnalyticsFilter.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.chip_filter_weekly)) {
                activeFilter = TimeFilter.WEEKLY;
            } else if (checkedIds.contains(R.id.chip_filter_monthly)) {
                activeFilter = TimeFilter.MONTHLY;
            } else {
                activeFilter = TimeFilter.ALL_TIME;
            }
            renderAllCharts();
        });

        // Collapsed by default; chevron points down/right depending on state
        binding.iconInsightsChevron.setRotation(0f);
        binding.layoutInsightsToggle.setOnClickListener(v -> toggleDetailedInsights());

        viewModel.getActiveSubjects().observe(getViewLifecycleOwner(), subjects -> {
            latestSubjects = subjects != null ? subjects : Collections.emptyList();
            renderSubjectHighlightsAndList();
            renderAllCharts();
        });
        viewModel.getAllAttendance().observe(getViewLifecycleOwner(), records -> {
            latestRecords = records != null ? records : Collections.emptyList();
            renderAllCharts();
        });
        viewModel.getAllSessions().observe(getViewLifecycleOwner(), this::renderMonthlyCampusStats);
    }

    private void toggleDetailedInsights() {
        insightsExpanded = !insightsExpanded;
        if (AnimationUtils.areAnimationsEnabled(requireContext())) {
            AutoTransition transition = new AutoTransition();
            transition.setDuration(200L);
            TransitionManager.beginDelayedTransition(binding.layoutAnalyticsRoot, transition);
            binding.iconInsightsChevron.animate()
                    .rotation(insightsExpanded ? 90f : 0f)
                    .setDuration(180L)
                    .start();
        } else {
            binding.iconInsightsChevron.setRotation(insightsExpanded ? 90f : 0f);
        }
        binding.layoutDetailedInsights.setVisibility(insightsExpanded ? View.VISIBLE : View.GONE);
    }

    @Override
    public void onResume() {
        super.onResume();
        if (binding == null) {
            return;
        }
        int newTarget = AttendancePreferences.getTargetPercent(requireContext());
        if (newTarget != targetPercent) {
            targetPercent = newTarget;
            updateTargetLabels();
            renderSubjectHighlightsAndList();
            renderAllCharts();
        }
    }

    private void updateTargetLabels() {
        binding.textAnalyticsTargetBadge.setText(getString(R.string.analytics_target_badge_format, targetPercent));
        binding.textComparisonSubtitle.setText(getString(R.string.analytics_target_badge_format, targetPercent));
    }

    private void renderSubjectHighlightsAndList() {
        AttendanceHighlights h = AnalyticsCalculator.computeAttendanceHighlights(latestSubjects, targetPercent);
        binding.textAnalyticsHighest.setText(
                h.highestSubject != null ? h.highestSubject.name : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsLowest.setText(
                h.lowestSubject != null ? h.lowestSubject.name : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsBelowTarget.setText(String.valueOf(h.belowTargetCount));

        adapter.submitList(latestSubjects);
        boolean empty = latestSubjects.isEmpty();
        binding.recyclerSubjectAnalytics.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textAnalyticsSubjectsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderAllCharts() {
        if (binding == null) {
            return;
        }
        String todayIso = new SimpleDateFormat("yyyy-MM-dd", Locale.US).format(new Date());
        List<SubjectAttendanceEntity> filtered = AnalyticsCalculator.filterRecordsByRange(
                latestRecords, activeFilter, todayIso
        );

        // 1. Compact Overview (Overall %, Present, Absent)
        FilteredStats stats = AnalyticsCalculator.computeFilteredStats(filtered);
        binding.textAnalyticsOverallValue.setText(
                stats.totalConducted > 0
                        ? String.format(Locale.US, "%.1f%%", stats.overallPercentage)
                        : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsPresent.setText(String.valueOf(stats.presentCount));
        binding.textAnalyticsAbsent.setText(String.valueOf(stats.absentCount));
        binding.textAnalyticsTotalMeta.setText(
                getString(R.string.analytics_distribution_total_format, stats.totalConducted)
        );

        // 2. Attendance Trend Line Chart
        List<TrendPoint> trendPoints;
        if (activeFilter == TimeFilter.WEEKLY) {
            binding.textTrendSubtitle.setText(R.string.analytics_filter_weekly);
            trendPoints = AnalyticsCalculator.computeWeeklyTrendLine(latestRecords, 8);
        } else if (activeFilter == TimeFilter.MONTHLY) {
            binding.textTrendSubtitle.setText(R.string.analytics_filter_monthly);
            trendPoints = AnalyticsCalculator.computeMonthlyTrendLine(latestRecords, 6);
        } else {
            binding.textTrendSubtitle.setText(R.string.analytics_filter_all_time);
            trendPoints = AnalyticsCalculator.computeMonthlyTrendLine(latestRecords, 24);
        }
        boolean trendEmpty = trendPoints.isEmpty();
        binding.viewTrendLineChart.setVisibility(trendEmpty ? View.GONE : View.VISIBLE);
        binding.textTrendEmpty.setVisibility(trendEmpty ? View.VISIBLE : View.GONE);
        if (!trendEmpty) {
            binding.viewTrendLineChart.setData(trendPoints, targetPercent);
        }

        // 3. Subject Performance horizontal bars
        List<SubjectComparisonPoint> comparisons =
                AnalyticsCalculator.computeSubjectComparisonFromRecords(latestSubjects, filtered);
        boolean noComp = comparisons.isEmpty();
        binding.viewSubjectComparison.setVisibility(noComp ? View.GONE : View.VISIBLE);
        binding.textComparisonEmpty.setVisibility(noComp ? View.VISIBLE : View.GONE);
        if (!noComp) {
            binding.viewSubjectComparison.setData(comparisons, targetPercent);
        }

        // 4. Monthly Summary (Present vs. Absent chart)
        List<MonthlyComparisonPoint> monthlyPoints = AnalyticsCalculator.computeMonthlyComparison(
                activeFilter == TimeFilter.ALL_TIME ? latestRecords : filtered,
                activeFilter == TimeFilter.ALL_TIME ? 12 : 6
        );
        boolean monthlyEmpty = monthlyPoints.isEmpty();
        binding.viewMonthlyComparison.setVisibility(monthlyEmpty ? View.GONE : View.VISIBLE);
        binding.textMonthlyPvEmpty.setVisibility(monthlyEmpty ? View.VISIBLE : View.GONE);
        if (!monthlyEmpty) {
            binding.viewMonthlyComparison.setData(monthlyPoints);
        }

        // 5. Detailed Insights: Distribution Donut
        DistributionStats dist = AnalyticsCalculator.computeDistribution(filtered);
        boolean distEmpty = dist.totalCount == 0;
        binding.layoutDistributionContent.setVisibility(distEmpty ? View.GONE : View.VISIBLE);
        binding.textDistributionEmpty.setVisibility(distEmpty ? View.VISIBLE : View.GONE);
        if (!distEmpty) {
            binding.viewDistributionDonut.setData(dist);
            binding.textDistPresent.setText(getString(R.string.analytics_present_label) + ": " + dist.presentCount);
            binding.textDistAbsent.setText(getString(R.string.analytics_absent_label) + ": " + dist.absentCount);
            binding.textDistCancelled.setText(getString(R.string.analytics_cancelled_label) + ": " + dist.cancelledCount);
        }
    }

    private void renderMonthlyCampusStats(List<CampusSessionEntity> sessions) {
        Calendar cal = Calendar.getInstance();
        MonthlyCampusStats stats = AnalyticsCalculator.computeMonthlyCampusStats(
                sessions, cal.get(Calendar.YEAR), cal.get(Calendar.MONTH)
        );
        binding.textMonthlyVisits.setText(String.valueOf(stats.visitCount));
        if (stats.completedSessionCount > 0 && stats.averageDurationMillis > 0L) {
            long hours = TimeUnit.MILLISECONDS.toHours(stats.averageDurationMillis);
            long minutes = TimeUnit.MILLISECONDS.toMinutes(stats.averageDurationMillis) % 60;
            binding.textMonthlyAvgDuration.setText(
                    String.format(Locale.US, "%dh %02dm", hours, minutes)
            );
        } else {
            binding.textMonthlyAvgDuration.setText(R.string.home_time_dash);
        }
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        binding = null;
    }
}
