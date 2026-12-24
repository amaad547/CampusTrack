package com.campustrack.app.ui.predictor;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.data.local.entity.SubjectEntity;
import com.campustrack.app.databinding.ItemPredictorSubjectBinding;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionResult;
import com.campustrack.app.domain.usecase.AttendancePredictorEngine.PredictionStatus;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Displays per-subject attendance predictions.
 */
public class PredictorSubjectAdapter extends RecyclerView.Adapter<PredictorSubjectAdapter.ViewHolder> {

    public interface OnSubjectClickListener {
        void onSubjectClick(@NonNull SubjectEntity subject, @NonNull PredictionResult prediction);
    }

    private final List<SubjectEntity> items = new ArrayList<>();
    private int targetPercent = 75;
    @Nullable
    private OnSubjectClickListener listener;

    public void setOnSubjectClickListener(@Nullable OnSubjectClickListener listener) {
        this.listener = listener;
    }

    public void submit(@Nullable List<SubjectEntity> subjects, int targetPercent) {
        this.items.clear();
        if (subjects != null) {
            this.items.addAll(subjects);
        }
        this.targetPercent = targetPercent;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        return new ViewHolder(ItemPredictorSubjectBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        ));
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), targetPercent, listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemPredictorSubjectBinding binding;

        ViewHolder(ItemPredictorSubjectBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(SubjectEntity subject, int targetPercent, @Nullable OnSubjectClickListener listener) {
            Context context = binding.getRoot().getContext();
            int absent = Math.max(0, subject.totalClasses - subject.attendedClasses);
            PredictionResult result = AttendancePredictorEngine.predict(
                    subject.attendedClasses, absent, targetPercent
            );

            binding.textPredSubjectName.setText(subject.name);
            binding.textPredCounts.setText(context.getString(
                    R.string.predictor_counts_format,
                    result.present,
                    result.totalConducted,
                    result.targetPercent
            ));

            int badgeTextRes;
            int fgRes;
            int bgRes;
            String message;

            if (result.status == PredictionStatus.NO_RECORDS) {
                badgeTextRes = R.string.predictor_status_none;
                fgRes = R.color.status_neutral;
                bgRes = R.color.status_neutral_container;
                binding.textPredPercent.setText(R.string.home_time_dash);
                message = context.getString(R.string.predictor_no_records);
            } else if (result.status == PredictionStatus.ON_TARGET) {
                badgeTextRes = R.string.predictor_status_on_target;
                fgRes = R.color.status_positive;
                bgRes = R.color.status_positive_container;
                binding.textPredPercent.setText(String.format(Locale.US, "%.1f%%", result.currentPercentage));
                message = result.canMissClasses > 0
                        ? context.getString(R.string.predictor_can_miss_format, result.canMissClasses, result.targetPercent)
                        : context.getString(R.string.predictor_can_miss_none, result.targetPercent);
            } else if (result.status == PredictionStatus.UNREACHABLE) {
                badgeTextRes = R.string.predictor_status_unreachable;
                fgRes = R.color.status_warning;
                bgRes = R.color.status_warning_container;
                binding.textPredPercent.setText(String.format(Locale.US, "%.1f%%", result.currentPercentage));
                message = context.getString(R.string.predictor_unreachable);
            } else {
                badgeTextRes = R.string.predictor_status_below;
                fgRes = R.color.status_danger;
                bgRes = R.color.status_danger_container;
                binding.textPredPercent.setText(String.format(Locale.US, "%.1f%%", result.currentPercentage));
                message = context.getString(R.string.predictor_need_format, result.requiredClasses, result.targetPercent);
            }

            int fgColor = ContextCompat.getColor(context, fgRes);
            int bgColor = ContextCompat.getColor(context, bgRes);

            binding.textPredStatusBadge.setText(badgeTextRes);
            binding.textPredStatusBadge.setTextColor(fgColor);
            binding.textPredStatusBadge.setBackgroundTintList(ColorStateList.valueOf(bgColor));
            binding.textPredPercent.setTextColor(fgColor);
            binding.progressPredSubject.setProgress((int) Math.round(result.currentPercentage));
            binding.progressPredSubject.setIndicatorColor(fgColor);
            binding.textPredMessage.setText(message);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onSubjectClick(subject, result);
                }
            });
        }
    }
}
