package com.campustrack.app.ui.subjects;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectAttendanceEntity;
import com.campustrack.app.databinding.ItemAttendanceRecordBinding;
import com.campustrack.app.domain.model.AttendanceStatus;
import com.campustrack.app.domain.model.EventSource;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Displays manually recorded attendance entries for a subject.
 */
public class AttendanceRecordAdapter extends RecyclerView.Adapter<AttendanceRecordAdapter.ViewHolder> {

    public interface OnRecordClickListener {
        void onRecordClick(SubjectAttendanceEntity record);
    }

    private final List<SubjectAttendanceEntity> items = new ArrayList<>();
    @Nullable
    private OnRecordClickListener listener;

    public void setOnRecordClickListener(@Nullable OnRecordClickListener listener) {
        this.listener = listener;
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
        ItemAttendanceRecordBinding binding = ItemAttendanceRecordBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemAttendanceRecordBinding binding;

        ViewHolder(ItemAttendanceRecordBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SubjectAttendanceEntity record, @Nullable OnRecordClickListener listener) {
            Context context = binding.getRoot().getContext();
            SimpleDateFormat timeFmt = new SimpleDateFormat("hh:mm a", Locale.getDefault());
            String dateText = record.periodSlot > 0
                    ? record.classDate + " · Period " + record.periodSlot
                    : record.classDate;
            if (record.markedTimestamp != null && record.markedTimestamp > 0L) {
                dateText += " · " + timeFmt.format(new Date(record.markedTimestamp));
            }
            binding.textRecordDate.setText(dateText);

            StringBuilder meta = new StringBuilder();
            if (record.manuallyEdited) {
                meta.append(context.getString(R.string.attendance_source_corrected));
                if (record.originalSource == EventSource.AUTO_GEOFENCE) {
                    meta.append(" (was auto)");
                }
            } else if (record.source == EventSource.AUTO_GEOFENCE) {
                meta.append(context.getString(R.string.attendance_source_auto));
            } else {
                meta.append(context.getString(R.string.attendance_source_manual));
            }
            if (record.notes != null && !record.notes.trim().isEmpty()) {
                meta.append(" · ").append(record.notes.trim());
            }
            if (record.correctionReason != null && !record.correctionReason.trim().isEmpty()) {
                meta.append(" · Reason: ").append(record.correctionReason.trim());
            }
            binding.textRecordNotes.setText(meta.toString());
            binding.textRecordNotes.setVisibility(View.VISIBLE);

            int labelRes;
            int fgColor;
            int bgColor;
            if (record.manuallyEdited) {
                labelRes = R.string.attendance_badge_manual_correction;
                fgColor = ContextCompat.getColor(context, R.color.md_theme_primary);
                bgColor = ContextCompat.getColor(context, R.color.md_theme_primary_container);
            } else if (record.status == AttendanceStatus.PRESENT
                    && record.source == EventSource.AUTO_GEOFENCE) {
                labelRes = R.string.attendance_badge_auto_present;
                fgColor = ContextCompat.getColor(context, R.color.status_positive);
                bgColor = ContextCompat.getColor(context, R.color.status_positive_container);
            } else if (record.status == AttendanceStatus.PRESENT) {
                labelRes = R.string.attendance_badge_manual_present;
                fgColor = ContextCompat.getColor(context, R.color.status_positive);
                bgColor = ContextCompat.getColor(context, R.color.status_positive_container);
            } else if (record.status == AttendanceStatus.ABSENT) {
                labelRes = R.string.attendance_status_absent;
                fgColor = ContextCompat.getColor(context, R.color.status_danger);
                bgColor = ContextCompat.getColor(context, R.color.status_danger_container);
            } else {
                labelRes = R.string.attendance_status_cancelled;
                fgColor = ContextCompat.getColor(context, R.color.status_neutral);
                bgColor = ContextCompat.getColor(context, R.color.status_neutral_container);
            }

            binding.textRecordStatus.setText(labelRes);
            binding.textRecordStatus.setTextColor(fgColor);
            binding.textRecordStatus.setBackgroundTintList(ColorStateList.valueOf(bgColor));

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onRecordClick(record);
                }
            });
        }
    }
}
