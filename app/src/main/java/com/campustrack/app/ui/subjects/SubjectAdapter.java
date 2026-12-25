package com.campustrack.app.ui.subjects;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.data.preferences.AttendancePreferences;
import com.campustrack.app.databinding.ItemSubjectCardBinding;
import com.campustrack.app.domain.usecase.AttendanceCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Clean separator-based list adapter displaying persisted subjects from Room
 * with attendance progress against the configured target percentage.
 */
public class SubjectAdapter extends RecyclerView.Adapter<SubjectAdapter.ViewHolder> {

    public interface OnSubjectClickListener {
        void onSubjectClick(SubjectEntity subject);
    }

    private final List<SubjectEntity> items = new ArrayList<>();
    @Nullable
    private OnSubjectClickListener listener;

    public void setOnSubjectClickListener(@Nullable OnSubjectClickListener listener) {
        this.listener = listener;
    }

    public void submitList(List<SubjectEntity> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemSubjectCardBinding binding = ItemSubjectCardBinding.inflate(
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
        private final ItemSubjectCardBinding binding;

        ViewHolder(ItemSubjectCardBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SubjectEntity item, @Nullable OnSubjectClickListener listener) {
            Context context = binding.getRoot().getContext();
            int targetPct = AttendancePreferences.getTargetPercent(context);
            int absent = Math.max(0, item.totalClasses - item.attendedClasses);
            double percent = AttendanceCalculator.calculatePercentage(item.attendedClasses, absent);
            boolean hasClasses = item.totalClasses > 0;
            boolean onTrack = !hasClasses || percent >= targetPct;

            int accentColor = ContextCompat.getColor(
                    context,
                    !hasClasses
                            ? R.color.status_neutral
                            : (onTrack ? R.color.status_positive : R.color.status_warning)
            );

            binding.textSubjectName.setText(item.name);
            String modeTag = context.getString(
                    item.autoAttendanceEnabled ? R.string.subject_auto_badge : R.string.subject_manual_badge
            );
            String subtitle = (item.code != null && !item.code.isEmpty())
                    ? item.code + " · " + modeTag
                    : modeTag;
            binding.textSubjectCode.setText(subtitle);
            binding.textSubjectPercentage.setText(
                    hasClasses ? String.format(Locale.US, "%.1f%%", percent) : context.getString(R.string.home_time_dash)
            );
            binding.textSubjectPercentage.setTextColor(accentColor);

            binding.progressSubject.setProgress(hasClasses ? (int) Math.round(percent) : 0);
            binding.progressSubject.setIndicatorColor(accentColor);

            binding.textSubjectCounts.setText(
                    context.getString(R.string.subjects_attended_format, item.attendedClasses, item.totalClasses)
            );

            binding.textSubjectStatus.setText(
                    !hasClasses
                            ? context.getString(R.string.subject_detail_target_format, targetPct)
                            : context.getString(onTrack ? R.string.subjects_on_track : R.string.subjects_below_target)
            );
            binding.textSubjectStatus.setTextColor(accentColor);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onSubjectClick(item);
                }
            });
        }
    }
}
