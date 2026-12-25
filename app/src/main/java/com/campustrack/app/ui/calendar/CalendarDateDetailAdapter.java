package com.campustrack.app.ui.calendar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.databinding.ItemCalendarDetailBinding;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Displays attendance record details for the date selected in {@link AttendanceCalendarActivity}.
 */
public class CalendarDateDetailAdapter extends RecyclerView.Adapter<CalendarDateDetailAdapter.ViewHolder> {

    private final List<SubjectAttendanceEntity> items = new ArrayList<>();
    private final Map<Long, String> subjectNames = new HashMap<>();
    private final Map<Long, TimetableEntryEntity> timetableById = new HashMap<>();

    public void updateLookups(Map<Long, String> names, Map<Long, TimetableEntryEntity> timetable) {
        subjectNames.clear();
        if (names != null) {
            subjectNames.putAll(names);
        }
        timetableById.clear();
        if (timetable != null) {
            timetableById.putAll(timetable);
        }
        notifyDataSetChanged();
    }

    public void submitList(List<SubjectAttendanceEntity> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarDetailBinding binding = ItemCalendarDetailBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), subjectNames, timetableById);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCalendarDetailBinding binding;

        ViewHolder(ItemCalendarDetailBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(
                SubjectAttendanceEntity record,
                Map<Long, String> subjectNames,
                Map<Long, TimetableEntryEntity> timetableById
        ) {
            Context context = binding.getRoot().getContext();
            String subjectName = subjectNames.get(record.subjectId);
            binding.textDetailSubject.setText(subjectName != null ? subjectName : "Subject");

            StringBuilder meta = new StringBuilder();
            if (record.timetableEntryId != null) {
                TimetableEntryEntity slot = timetableById.get(record.timetableEntryId);
                if (slot != null) {
                    meta.append(slot.startTime).append("–").append(slot.endTime);
                }
            }
            if (record.markedTimestamp != null && record.markedTimestamp > 0L) {
                if (meta.length() > 0) {
                    meta.append(" · ");
                }
                meta.append(new SimpleDateFormat("hh:mm a", Locale.getDefault())
                        .format(new Date(record.markedTimestamp)));
            }
            String sourceLabel = context.getString(
                    record.source == EventSource.AUTO_GEOFENCE
                            ? R.string.attendance_source_auto
                            : R.string.attendance_source_manual
            );
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(sourceLabel);
            binding.textDetailMeta.setText(meta.toString());

            if (record.manuallyEdited) {
                StringBuilder corr = new StringBuilder(context.getString(R.string.attendance_source_corrected));
                if (record.originalSource == EventSource.AUTO_GEOFENCE) {
                    corr.append(" (was auto)");
                }
                if (record.correctionReason != null && !record.correctionReason.trim().isEmpty()) {
                    corr.append(" · ").append(record.correctionReason.trim());
                }
                binding.textDetailCorrection.setText(corr.toString());
                binding.textDetailCorrection.setVisibility(View.VISIBLE);
            } else {
                binding.textDetailCorrection.setVisibility(View.GONE);
            }

            int labelRes;
            int fgRes;
            int bgRes;
            if (record.manuallyEdited) {
                labelRes = R.string.attendance_badge_manual_correction;
                fgRes = R.color.md_theme_primary;
                bgRes = R.color.md_theme_primary_container;
            } else if (record.status == AttendanceStatus.PRESENT
                    && record.source == EventSource.AUTO_GEOFENCE) {
                labelRes = R.string.attendance_badge_auto_present;
                fgRes = R.color.status_positive;
                bgRes = R.color.status_positive_container;
            } else if (record.status == AttendanceStatus.PRESENT) {
                labelRes = R.string.attendance_badge_manual_present;
                fgRes = R.color.status_positive;
                bgRes = R.color.status_positive_container;
            } else if (record.status == AttendanceStatus.ABSENT) {
                labelRes = R.string.attendance_status_absent;
                fgRes = R.color.status_danger;
                bgRes = R.color.status_danger_container;
            } else {
                labelRes = R.string.attendance_status_cancelled;
                fgRes = R.color.status_neutral;
                bgRes = R.color.status_neutral_container;
            }

            binding.textDetailBadge.setText(labelRes);
            binding.textDetailBadge.setTextColor(ContextCompat.getColor(context, fgRes));
            binding.textDetailBadge.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, bgRes))
            );
        }
    }
}
