package com.campustrack.app.ui.timetable;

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
import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.databinding.ItemFreePeriodBinding;
import com.campustrack.app.databinding.ItemWeeklyScheduleBinding;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.ScheduleSlot;
import com.campustrack.app.domain.usecase.SmartTimetableEngine.SlotStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Displays chronological class schedule cards and free-period separators
 * for the selected weekday.
 */
public class WeeklyTimetableAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {

    private static final int TYPE_CLASS = 0;
    private static final int TYPE_FREE_PERIOD = 1;

    public interface OnScheduleActionListener {
        void onEdit(TimetableEntryEntity entry);
        void onDelete(TimetableEntryEntity entry);
    }

    private final List<ScheduleSlot> items = new ArrayList<>();
    @Nullable
    private OnScheduleActionListener listener;

    public void setListener(@Nullable OnScheduleActionListener listener) {
        this.listener = listener;
    }

    public void submitList(List<ScheduleSlot> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @Override
    public int getItemViewType(int position) {
        return items.get(position).isFreePeriod ? TYPE_FREE_PERIOD : TYPE_CLASS;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == TYPE_FREE_PERIOD) {
            return new FreePeriodHolder(ItemFreePeriodBinding.inflate(inflater, parent, false));
        }
        return new ClassHolder(ItemWeeklyScheduleBinding.inflate(inflater, parent, false));
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        ScheduleSlot slot = items.get(position);
        if (holder instanceof FreePeriodHolder) {
            ((FreePeriodHolder) holder).bind(slot);
        } else if (holder instanceof ClassHolder) {
            ((ClassHolder) holder).bind(slot, listener);
        }
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class FreePeriodHolder extends RecyclerView.ViewHolder {
        private final ItemFreePeriodBinding binding;

        FreePeriodHolder(ItemFreePeriodBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ScheduleSlot slot) {
            Context context = binding.getRoot().getContext();
            binding.textFreePeriod.setText(
                    context.getString(R.string.timetable_free_period_format, slot.durationMinutes)
            );
        }
    }

    static class ClassHolder extends RecyclerView.ViewHolder {
        private final ItemWeeklyScheduleBinding binding;

        ClassHolder(ItemWeeklyScheduleBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(ScheduleSlot slot, @Nullable OnScheduleActionListener listener) {
            Context context = binding.getRoot().getContext();
            TimetableEntryEntity entry = slot.entry;

            binding.textSlotStart.setText(slot.startTime);
            binding.textSlotEnd.setText(slot.endTime);
            binding.textSlotSubject.setText(slot.subjectName);

            if (entry != null && entry.periodLabel != null && !entry.periodLabel.trim().isEmpty()) {
                binding.textSlotRoom.setText(entry.periodLabel.trim());
                binding.textSlotRoom.setVisibility(View.VISIBLE);
            } else {
                binding.textSlotRoom.setVisibility(View.GONE);
            }

            int statusRes;
            int fgColor;
            int bgColor;
            int strokeWidthPx;
            int strokeColor;

            if (slot.status == SlotStatus.ONGOING) {
                statusRes = R.string.timetable_status_now;
                fgColor = ContextCompat.getColor(context, R.color.status_positive);
                bgColor = ContextCompat.getColor(context, R.color.status_positive_container);
                strokeWidthPx = (int) (1.5f * context.getResources().getDisplayMetrics().density);
                strokeColor = fgColor;
            } else if (slot.status == SlotStatus.UPCOMING) {
                statusRes = R.string.timetable_status_upcoming;
                fgColor = ContextCompat.getColor(context, R.color.md_theme_primary);
                bgColor = ContextCompat.getColor(context, R.color.md_theme_primary_container);
                strokeWidthPx = (int) (1f * context.getResources().getDisplayMetrics().density);
                strokeColor = ContextCompat.getColor(context, R.color.md_theme_outline_subtle);
            } else if (slot.status == SlotStatus.ENDED) {
                statusRes = R.string.timetable_status_ended;
                fgColor = ContextCompat.getColor(context, R.color.status_neutral);
                bgColor = ContextCompat.getColor(context, R.color.status_neutral_container);
                strokeWidthPx = (int) (1f * context.getResources().getDisplayMetrics().density);
                strokeColor = ContextCompat.getColor(context, R.color.md_theme_outline_subtle);
            } else {
                statusRes = R.string.timetable_status_scheduled;
                fgColor = ContextCompat.getColor(context, R.color.md_theme_secondary);
                bgColor = ContextCompat.getColor(context, R.color.md_theme_secondary_container);
                strokeWidthPx = (int) (1f * context.getResources().getDisplayMetrics().density);
                strokeColor = ContextCompat.getColor(context, R.color.md_theme_outline_subtle);
            }

            binding.textSlotStatus.setText(statusRes);
            binding.textSlotStatus.setTextColor(fgColor);
            binding.textSlotStatus.setBackgroundTintList(ColorStateList.valueOf(bgColor));
            binding.viewSlotAccent.setBackgroundColor(fgColor);
            binding.cardScheduleRoot.setStrokeWidth(strokeWidthPx);
            binding.cardScheduleRoot.setStrokeColor(strokeColor);

            binding.textSlotOverlap.setVisibility(slot.hasOverlapConflict ? View.VISIBLE : View.GONE);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null && entry != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onEdit(entry);
                }
            });
            binding.buttonSlotDelete.setOnClickListener(v -> {
                if (listener != null && entry != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onDelete(entry);
                }
            });
        }
    }
}
