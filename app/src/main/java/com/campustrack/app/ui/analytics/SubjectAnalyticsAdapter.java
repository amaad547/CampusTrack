package com.campustrack.app.ui.analytics;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.databinding.ItemSubjectAnalyticsBinding;
import com.campustrack.app.domain.usecase.AttendanceCalculator;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Adapter displaying subject-wise attendance bars and target guidance from Room.
 */
public class SubjectAnalyticsAdapter extends RecyclerView.Adapter<SubjectAnalyticsAdapter.ViewHolder> {

    private final List<SubjectEntity> items = new ArrayList<>();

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
        ItemSubjectAnalyticsBinding binding = ItemSubjectAnalyticsBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemSubjectAnalyticsBinding binding;

        ViewHolder(ItemSubjectAnalyticsBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SubjectEntity item) {
            Context context = binding.getRoot().getContext();
            int absent = Math.max(0, item.totalClasses - item.attendedClasses);
            double percent = AttendanceCalculator.calculatePercentage(item.attendedClasses, absent);
            int needed = AttendanceCalculator.calculateClassesNeeded(item.attendedClasses, absent, 0.75);
            boolean hasClasses = item.totalClasses > 0;
            boolean onTrack = !hasClasses || percent >= 75.0;

            int color = ContextCompat.getColor(
                    context,
                    !hasClasses
                            ? R.color.status_neutral
                            : (onTrack ? R.color.md_theme_primary : R.color.status_warning)
            );

            binding.textAnalyticsSubjectName.setText(item.name);
            binding.textAnalyticsSubjectPercent.setText(String.format(Locale.US, "%.1f%%", percent));
            binding.textAnalyticsSubjectPercent.setTextColor(color);

            binding.progressAnalyticsSubject.setProgress((int) Math.round(percent));
            binding.progressAnalyticsSubject.setIndicatorColor(color);

            if (!hasClasses) {
                binding.textAnalyticsGuidance.setText(R.string.subject_detail_no_classes);
                binding.textAnalyticsGuidance.setTextColor(
                        ContextCompat.getColor(context, R.color.md_theme_on_surface_variant)
                );
            } else if (needed > 0) {
                binding.textAnalyticsGuidance.setText(
                        context.getString(R.string.analytics_needed_format, needed)
                );
                binding.textAnalyticsGuidance.setTextColor(
                        ContextCompat.getColor(context, R.color.status_warning)
                );
            } else {
                binding.textAnalyticsGuidance.setText(R.string.analytics_safe_margin);
                binding.textAnalyticsGuidance.setTextColor(
                        ContextCompat.getColor(context, R.color.status_positive)
                );
            }
        }
    }
}
