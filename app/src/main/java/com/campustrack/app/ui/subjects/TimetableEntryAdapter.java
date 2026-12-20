package com.campustrack.app.ui.subjects;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.data.local.entity.TimetableEntryEntity;
import com.campustrack.app.databinding.ItemTimetableEntryBinding;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying weekly timetable entries for a subject.
 */
public class TimetableEntryAdapter extends RecyclerView.Adapter<TimetableEntryAdapter.ViewHolder> {

    public interface OnDeleteClickListener {
        void onDelete(TimetableEntryEntity entry);
    }

    private static final String[] DAY_NAMES = {
            "", "Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun"
    };

    private final List<TimetableEntryEntity> items = new ArrayList<>();
    @Nullable
    private OnDeleteClickListener deleteListener;

    public void setOnDeleteClickListener(@Nullable OnDeleteClickListener listener) {
        this.deleteListener = listener;
    }

    public void submitList(List<TimetableEntryEntity> newItems) {
        items.clear();
        if (newItems != null) {
            items.addAll(newItems);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemTimetableEntryBinding binding = ItemTimetableEntryBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), deleteListener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemTimetableEntryBinding binding;

        ViewHolder(ItemTimetableEntryBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(TimetableEntryEntity entry, @Nullable OnDeleteClickListener listener) {
            String day = (entry.dayOfWeek >= 1 && entry.dayOfWeek <= 7) ? DAY_NAMES[entry.dayOfWeek] : "Day";
            binding.textPeriodDayTime.setText(day + " · " + entry.startTime + " – " + entry.endTime);

            if (entry.periodLabel != null && !entry.periodLabel.trim().isEmpty()) {
                binding.textPeriodLabel.setText(entry.periodLabel.trim());
                binding.textPeriodLabel.setVisibility(View.VISIBLE);
            } else {
                binding.textPeriodLabel.setVisibility(View.GONE);
            }

            binding.buttonDeletePeriod.setOnClickListener(v -> {
                if (listener != null && getAdapterPosition() != RecyclerView.NO_POSITION) {
                    listener.onDelete(entry);
                }
            });
        }
    }
}
