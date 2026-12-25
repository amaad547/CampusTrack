package com.campustrack.app.ui.dashboard;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.campustrack.app.MainActivity;
import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.CampusSessionEntity;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.data.preferences.AttendancePreferences;
import com.campustrack.app.data.preferences.GeofencePreferences;
import com.campustrack.app.databinding.FragmentHomeBinding;
import com.campustrack.app.domain.model.SessionStatus;
import com.campustrack.app.domain.usecase.AttendanceCalculator;
import com.campustrack.app.domain.usecase.CampusSessionEngine;
import com.campustrack.app.domain.usecase.CampusSessionEngine.DailySummary;
import com.campustrack.app.domain.usecase.ProfileValidator;
import com.campustrack.app.domain.usecase.SmartTimetableEngine;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.DaySummary;
import com.campustrack.app.ui.calendar.AttendanceCalendarActivity;
import com.campustrack.app.ui.campus.CampusSetupActivity;
import com.campustrack.app.ui.common.AnimationUtils;
import com.campustrack.app.ui.common.SamplePreviewData;
import com.campustrack.app.ui.common.SamplePreviewData.CampusSessionItem;
import com.campustrack.app.ui.predictor.AttendancePredictorActivity;
import com.campustrack.app.ui.subjects.SubjectAdapter;
import com.campustrack.app.ui.subjects.SubjectDetailActivity;
import com.campustrack.app.ui.timetable.TimetableActivity;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * Home Dashboard displaying personalized header, overall attendance overview,
 * quick actions, today's classes, subject overview, compact campus presence,
 * and recent campus activity.
 */
public class HomeFragment extends Fragment {

    private static final int MAX_OVERVIEW_SUBJECTS = 4;

    private FragmentHomeBinding binding;
    private DashboardViewModel viewModel;
    private SubjectAdapter subjectAdapter;
    private final Map<Long, String> subjectNamesById = new HashMap<>();
    private List<TimetableEntryEntity> todayEntries = new ArrayList<>();
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            renderTodayClasses();
            clockHandler.postDelayed(this, 60_000L);
        }
    };

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        binding = FragmentHomeBinding.inflate(inflater, container, false);
        return binding.getRoot();
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle savedInstanceState) {
        super.onViewCreated(view, savedInstanceState);

        SimpleDateFormat headerDateFmt = new SimpleDateFormat("EEEE, d MMM", Locale.getDefault());
        binding.textHomeDate.setText(headerDateFmt.format(new Date()));

        viewModel = new ViewModelProvider(this).get(DashboardViewModel.class);
        binding.recyclerRecentActivity.setLayoutManager(new LinearLayoutManager(requireContext()));

        subjectAdapter = new SubjectAdapter();
        subjectAdapter.setOnSubjectClickListener(subject -> {
            Intent intent = new Intent(requireContext(), SubjectDetailActivity.class);
            intent.putExtra(SubjectDetailActivity.EXTRA_SUBJECT_ID, subject.id);
            startActivity(intent);
        });
        binding.recyclerHomeSubjects.setLayoutManager(new LinearLayoutManager(requireContext()));
        binding.recyclerHomeSubjects.setAdapter(subjectAdapter);

        binding.buttonProfileShortcut.setOnClickListener(v -> {
            if (getActivity() instanceof MainActivity) {
                ((MainActivity) getActivity()).openProfileSettings();
            }
        });
        binding.cardActionCampusSetup.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), CampusSetupActivity.class))
        );
        binding.textViewAllHistory.setOnClickListener(v -> navigateTo(R.id.nav_history));
        binding.textViewAllSubjects.setOnClickListener(v -> navigateTo(R.id.nav_subjects));
        binding.textViewTimetable.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TimetableActivity.class))
        );
        binding.cardTodayClasses.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TimetableActivity.class))
        );
        binding.cardQuickTimetable.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), TimetableActivity.class))
        );
        binding.cardQuickCalendar.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AttendanceCalendarActivity.class))
        );
        binding.cardQuickPredictor.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AttendancePredictorActivity.class))
        );

        viewModel.getActiveLocation().observe(getViewLifecycleOwner(), location -> {
            if (location != null) {
                binding.textCampusName.setText(location.name);
            } else {
                binding.textCampusName.setText(R.string.home_no_campus_configured);
            }
        });

        viewModel.getAllSessions().observe(getViewLifecycleOwner(), this::renderSessions);
        viewModel.getActiveSubjects().observe(getViewLifecycleOwner(), subjects -> {
            subjectNamesById.clear();
            if (subjects != null) {
                for (SubjectEntity s : subjects) {
                    subjectNamesById.put(s.id, s.name);
                }
            }
            renderAttendanceSummary(subjects);
            renderSubjectOverview(subjects);
            renderTodayClasses();
        });
        viewModel.getTodayTimetable().observe(getViewLifecycleOwner(), entries -> {
            todayEntries = entries != null ? entries : new ArrayList<>();
            renderTodayClasses();
        });

        viewModel.getUserProfile().observe(getViewLifecycleOwner(), profile -> {
            if (profile != null) {
                String firstName = ProfileValidator.extractFirstName(profile.fullName);
                if (!firstName.isEmpty()) {
                    binding.textGreeting.setText(getString(R.string.home_greeting_named, firstName));
                    return;
                }
            }
            binding.textGreeting.setText(R.string.home_greeting);
        });
    }

    private void renderSubjectOverview(List<SubjectEntity> subjects) {
        if (subjects == null || subjects.isEmpty()) {
            binding.recyclerHomeSubjects.setVisibility(View.GONE);
            binding.textHomeSubjectsEmpty.setVisibility(View.VISIBLE);
            return;
        }
        int limit = Math.min(MAX_OVERVIEW_SUBJECTS, subjects.size());
        subjectAdapter.submitList(new ArrayList<>(subjects.subList(0, limit)));
        binding.recyclerHomeSubjects.setVisibility(View.VISIBLE);
        binding.textHomeSubjectsEmpty.setVisibility(View.GONE);
    }

    private void renderSessions(List<CampusSessionEntity> sessions) {
        long now = System.currentTimeMillis();
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(now);
        cal.set(Calendar.HOUR_OF_DAY, 0);
        cal.set(Calendar.MINUTE, 0);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        long startOfDay = cal.getTimeInMillis();
        long endOfDay = startOfDay + TimeUnit.DAYS.toMillis(1);

        DailySummary summary = CampusSessionEngine.computeDailySummary(sessions, startOfDay, endOfDay, now);
        SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());
        SimpleDateFormat dateFmt = new SimpleDateFormat("dd MMM", Locale.getDefault());
        SimpleDateFormat dayFmt = new SimpleDateFormat("EEE", Locale.getDefault());

        String prefStatus = GeofencePreferences.getCampusStatus(requireContext());
        if (summary.hasActiveSession || GeofencePreferences.STATUS_INSIDE.equals(prefStatus)) {
            setStatusPill(R.string.campus_status_inside, R.color.status_positive, R.color.status_positive_container);
        } else if (GeofencePreferences.STATUS_OUTSIDE.equals(prefStatus)) {
            setStatusPill(R.string.campus_status_outside, R.color.status_neutral, R.color.status_neutral_container);
        } else {
            setStatusPill(R.string.campus_status_unknown, R.color.status_neutral, R.color.status_neutral_container);
        }

        binding.textHomeEntry.setText(
                summary.lastEntryTimestamp != null
                        ? timeFmt.format(new Date(summary.lastEntryTimestamp))
                        : getString(R.string.home_time_dash)
        );
        if (summary.hasActiveSession) {
            binding.textHomeExit.setText(R.string.status_active);
            binding.textHomeExit.setTextColor(ContextCompat.getColor(requireContext(), R.color.status_positive));
        } else {
            binding.textHomeExit.setText(
                    summary.lastExitTimestamp != null
                            ? timeFmt.format(new Date(summary.lastExitTimestamp))
                            : getString(R.string.home_time_dash)
            );
            binding.textHomeExit.setTextColor(ContextCompat.getColor(requireContext(), R.color.md_theme_on_surface));
        }

        long displayDuration = summary.getTotalDisplayDurationMillis();
        if (displayDuration > 0L) {
            String formatted = formatDuration(displayDuration);
            binding.textHomeDuration.setText(
                    summary.hasActiveSession
                            ? getString(R.string.home_duration_estimated_format, formatted)
                            : formatted
            );
        } else {
            binding.textHomeDuration.setText(R.string.home_time_dash);
        }

        binding.textHomeVisitsToday.setText(String.valueOf(summary.visitsToday));
        binding.textHomeSessionState.setText(getSessionStatusLabel(summary.currentSessionStatus));

        List<CampusSessionItem> recent = new ArrayList<>();
        if (sessions != null) {
            int limit = Math.min(3, sessions.size());
            for (int i = 0; i < limit; i++) {
                CampusSessionEntity entity = sessions.get(i);
                Date entryDate = new Date(entity.entryTimestamp);
                String exitLabel = entity.exitTimestamp != null
                        ? timeFmt.format(new Date(entity.exitTimestamp))
                        : getString(entity.sessionStatus == SessionStatus.ACTIVE
                        ? R.string.status_active
                        : R.string.campus_status_unknown);
                String durationLabel = entity.durationMillis != null
                        ? formatDuration(entity.durationMillis)
                        : getString(R.string.campus_status_unknown);
                recent.add(new CampusSessionItem(
                        dateFmt.format(entryDate),
                        dayFmt.format(entryDate),
                        timeFmt.format(entryDate),
                        exitLabel,
                        durationLabel,
                        mapStatus(entity.sessionStatus),
                        entity.entryTimestamp >= now - TimeUnit.DAYS.toMillis(7)
                ));
            }
        }

        boolean empty = recent.isEmpty();
        binding.recyclerRecentActivity.setVisibility(empty ? View.GONE : View.VISIBLE);
        binding.textHomeEmptyActivity.setVisibility(empty ? View.VISIBLE : View.GONE);
        binding.recyclerRecentActivity.setAdapter(new RecentActivityAdapter(recent));
    }

    private void renderAttendanceSummary(List<SubjectEntity> subjects) {
        int targetPct = AttendancePreferences.getTargetPercent(requireContext());
        if (subjects == null || subjects.isEmpty()) {
            binding.textHomeOverallAttendance.setText(R.string.home_time_dash);
            binding.textHomeAttendanceCounts.setText(R.string.home_no_subjects_yet);
            binding.progressHomeOverall.setProgress(0);
            setTargetPill(getString(R.string.analytics_target_badge_format, targetPct),
                    R.color.md_theme_on_surface_variant, R.color.status_neutral_container);
            return;
        }

        int totalPresent = 0;
        int totalCounted = 0;
        for (SubjectEntity s : subjects) {
            totalPresent += s.attendedClasses;
            totalCounted += s.totalClasses;
        }
        int totalAbsent = Math.max(0, totalCounted - totalPresent);

        if (totalCounted == 0) {
            binding.textHomeOverallAttendance.setText(R.string.home_time_dash);
            binding.textHomeAttendanceCounts.setText(
                    getString(R.string.home_subjects_count_format, subjects.size())
            );
            binding.progressHomeOverall.setProgress(0);
            setTargetPill(getString(R.string.analytics_target_badge_format, targetPct),
                    R.color.md_theme_on_surface_variant, R.color.status_neutral_container);
            return;
        }

        double pct = AttendanceCalculator.calculatePercentage(totalPresent, totalAbsent);
        boolean onTarget = pct >= targetPct;
        binding.textHomeOverallAttendance.setText(String.format(Locale.US, "%.1f%%", pct));
        binding.textHomeAttendanceCounts.setText(
                getString(R.string.home_attendance_counts_format, totalPresent, totalCounted)
        );
        int fgRes = onTarget ? R.color.status_positive : R.color.status_warning;
        int bgRes = onTarget ? R.color.status_positive_container : R.color.status_warning_container;
        binding.progressHomeOverall.setIndicatorColor(ContextCompat.getColor(requireContext(), fgRes));
        AnimationUtils.animateProgress(binding.progressHomeOverall, (int) Math.round(pct));
        setTargetPill(getString(R.string.analytics_target_badge_format, targetPct), fgRes, bgRes);
    }

    private void setTargetPill(String text, int fgRes, int bgRes) {
        binding.textHomeOverallTarget.setText(text);
        binding.textHomeOverallTarget.setTextColor(ContextCompat.getColor(requireContext(), fgRes));
        binding.textHomeOverallTarget.setBackgroundTintList(
                ColorStateList.valueOf(ContextCompat.getColor(requireContext(), bgRes))
        );
    }

    private void setStatusPill(int textRes, int fgRes, int bgRes) {
        int fg = ContextCompat.getColor(requireContext(), fgRes);
        int bg = ContextCompat.getColor(requireContext(), bgRes);
        binding.textCampusStatus.setText(textRes);
        binding.textCampusStatus.setTextColor(fg);
        binding.viewStatusDot.setBackgroundTintList(ColorStateList.valueOf(fg));
        binding.layoutStatusPill.setBackgroundTintList(ColorStateList.valueOf(bg));
    }

    private int getSessionStatusLabel(@Nullable SessionStatus status) {
        if (status == SessionStatus.ACTIVE) {
            return R.string.status_active;
        } else if (status == SessionStatus.COMPLETED) {
            return R.string.status_completed;
        } else if (status == SessionStatus.INCOMPLETE) {
            return R.string.status_incomplete;
        } else if (status == SessionStatus.NEEDS_REVIEW) {
            return R.string.status_needs_review;
        }
        return R.string.campus_status_unknown;
    }

    private SamplePreviewData.SessionStatus mapStatus(SessionStatus s) {
        if (s == SessionStatus.ACTIVE) {
            return SamplePreviewData.SessionStatus.ACTIVE;
        } else if (s == SessionStatus.INCOMPLETE) {
            return SamplePreviewData.SessionStatus.INCOMPLETE;
        } else if (s == SessionStatus.NEEDS_REVIEW) {
            return SamplePreviewData.SessionStatus.NEEDS_REVIEW;
        }
        return SamplePreviewData.SessionStatus.COMPLETED;
    }

    private String formatDuration(long millis) {
        long hours = TimeUnit.MILLISECONDS.toHours(millis);
        long minutes = TimeUnit.MILLISECONDS.toMinutes(millis) % 60;
        return String.format(Locale.US, "%dh %02dm", hours, minutes);
    }

    private void navigateTo(int tabId) {
        if (getActivity() instanceof MainActivity) {
            ((MainActivity) getActivity()).navigateToTab(tabId);
        }
    }

    @Override
    public void onResume() {
        super.onResume();
        SimpleDateFormat headerDateFmt = new SimpleDateFormat("EEEE, d MMM", Locale.getDefault());
        binding.textHomeDate.setText(headerDateFmt.format(new Date()));
        renderTodayClasses();
        clockHandler.postDelayed(clockRunnable, 60_000L);
    }

    @Override
    public void onPause() {
        super.onPause();
        clockHandler.removeCallbacks(clockRunnable);
    }

    private void renderTodayClasses() {
        if (binding == null) {
            return;
        }
        if (todayEntries == null || todayEntries.isEmpty()) {
            binding.textHomeCurrentClass.setText(R.string.timetable_home_empty);
            binding.textHomeCurrentClass.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.md_theme_on_surface_variant)
            );
            binding.textHomeNextClass.setVisibility(View.GONE);
            binding.textHomeTodayTimings.setVisibility(View.GONE);
            binding.textHomeClassCounts.setVisibility(View.GONE);
            return;
        }

        Calendar cal = Calendar.getInstance();
        int nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE);
        DaySummary summary = SmartTimetableEngine.computeTodaySummary(
                todayEntries, subjectNamesById, nowMinutes
        );

        if (summary.ongoingSlot != null) {
            binding.textHomeCurrentClass.setText(getString(
                    R.string.timetable_home_now_format,
                    summary.ongoingSlot.subjectName,
                    summary.ongoingSlot.startTime,
                    summary.ongoingSlot.endTime
            ));
            binding.textHomeCurrentClass.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.status_positive)
            );
        } else if (summary.nextClass != null) {
            binding.textHomeCurrentClass.setText(getString(
                    R.string.timetable_home_next_format,
                    summary.nextClass.subjectName,
                    SmartTimetableEngine.formatCountdown(summary.nextClass.minutesUntilStart),
                    summary.nextClass.entry.startTime
            ));
            binding.textHomeCurrentClass.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.md_theme_primary)
            );
        } else {
            binding.textHomeCurrentClass.setText(R.string.timetable_home_no_more);
            binding.textHomeCurrentClass.setTextColor(
                    ContextCompat.getColor(requireContext(), R.color.md_theme_on_surface)
            );
        }

        if (summary.ongoingSlot != null && summary.nextClass != null) {
            binding.textHomeNextClass.setText(getString(
                    R.string.timetable_home_next_format,
                    summary.nextClass.subjectName,
                    SmartTimetableEngine.formatCountdown(summary.nextClass.minutesUntilStart),
                    summary.nextClass.entry.startTime
            ));
            binding.textHomeNextClass.setVisibility(View.VISIBLE);
        } else {
            binding.textHomeNextClass.setVisibility(View.GONE);
        }

        // Compact class timings preview (up to 4 classes)
        StringBuilder timings = new StringBuilder();
        int showCount = Math.min(4, todayEntries.size());
        for (int i = 0; i < showCount; i++) {
            TimetableEntryEntity e = todayEntries.get(i);
            String name = subjectNamesById.get(e.subjectId);
            if (name == null) {
                name = "Class";
            }
            if (i > 0) {
                timings.append('\n');
            }
            timings.append(e.startTime).append(" – ").append(e.endTime).append("  ").append(name);
        }
        binding.textHomeTodayTimings.setText(timings.toString());
        binding.textHomeTodayTimings.setVisibility(View.VISIBLE);

        binding.textHomeClassCounts.setText(getString(
                R.string.timetable_home_counts_format,
                summary.endedCount,
                summary.ongoingCount,
                summary.upcomingCount
        ));
        binding.textHomeClassCounts.setVisibility(View.VISIBLE);
    }

    @Override
    public void onDestroyView() {
        super.onDestroyView();
        clockHandler.removeCallbacks(clockRunnable);
        binding = null;
    }
}
