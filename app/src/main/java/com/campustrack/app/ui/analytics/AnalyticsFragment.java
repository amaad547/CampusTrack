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

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.databinding.FragmentAnalyticsBinding;
import com.campustrack.app.domain.usecase.AnalyticsCalculator;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.AttendanceHighlights;
import com.campustrack.app.domain.usecase.AnalyticsCalculator.MonthlyCampusStats;
import com.campustrack.app.ui.calendar.AttendanceCalendarActivity;
import com.campustrack.app.ui.common.SamplePreviewData.MonthlyTrendPoint;
import com.campustrack.app.ui.predictor.AttendancePredictorActivity;

import java.util.Calendar;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

/**
 * Analytics screen displaying live metrics calculated from persisted Room records.
 */
public class AnalyticsFragment extends Fragment {

    private static final double TARGET_PERCENT = 75.0;

    private FragmentAnalyticsBinding binding;
    private SubjectAnalyticsAdapter adapter;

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

        viewModel.getActiveSubjects().observe(getViewLifecycleOwner(), this::renderSubjects);
        viewModel.getAllAttendance().observe(getViewLifecycleOwner(), this::renderMonthlyTrend);
        viewModel.getTotalCancelled().observe(getViewLifecycleOwner(), count ->
                binding.textAnalyticsCancelled.setText(String.valueOf(count != null ? count : 0))
        );
        viewModel.getAllSessions().observe(getViewLifecycleOwner(), this::renderMonthlyCampusStats);
    }

    private void renderSubjects(List<SubjectEntity> subjects) {
        AttendanceHighlights h = AnalyticsCalculator.computeAttendanceHighlights(subjects, TARGET_PERCENT);

        binding.textAnalyticsOverallValue.setText(
                h.totalCounted > 0
                        ? String.format(Locale.US, "%.1f%%", h.overallPercentage)
                        : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsPresent.setText(String.valueOf(h.totalPresent));
        binding.textAnalyticsAbsent.setText(String.valueOf(h.totalAbsent));

        binding.textAnalyticsHighest.setText(
                h.highestSubject != null ? h.highestSubject.name : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsLowest.setText(
                h.lowestSubject != null ? h.lowestSubject.name : getString(R.string.home_time_dash)
        );
        binding.textAnalyticsBelowTarget.setText(String.valueOf(h.belowTargetCount));

        adapter.submitList(subjects);
        boolean empty = subjects == null || subjects.isEmpty();
        binding.recyclerSubjectAnalytics.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textAnalyticsSubjectsEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
    }

    private void renderMonthlyTrend(List<SubjectAttendanceEntity> records) {
        List<MonthlyTrendPoint> points = AnalyticsCalculator.computeMonthlyAttendanceTrend(records, 6);
        boolean empty = points.isEmpty();
        binding.viewMonthlyTrend.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textTrendEmpty.setVisibility(empty ? View.VISIBLE : View.GONE);
        if (!empty) {
            binding.viewMonthlyTrend.setData(points);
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
