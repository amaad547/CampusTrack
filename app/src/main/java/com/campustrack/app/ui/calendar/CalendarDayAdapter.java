package com.campustrack.app.ui.calendar;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.databinding.ItemCalendarDayBinding;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.CalendarCell;
import com.campustrack.app.domain.usecase.AttendanceCalendarEngine.DayStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Renders the 7-column monthly attendance calendar grid.
 */
public class CalendarDayAdapter extends RecyclerView.Adapter<CalendarDayAdapter.ViewHolder> {

    public interface OnDayClickListener {
        void onDayClick(@NonNull String isoDate);
    }

    private final List<CalendarCell> cells = new ArrayList<>();
    @Nullable
    private String selectedIsoDate;
    @Nullable
    private OnDayClickListener listener;

    public void setOnDayClickListener(@Nullable OnDayClickListener listener) {
        this.listener = listener;
    }

    public void submitCells(@NonNull List<CalendarCell> newCells, @Nullable String selectedDate) {
        this.cells.clear();
        this.cells.addAll(newCells);
        this.selectedIsoDate = selectedDate;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCalendarDayBinding binding = ItemCalendarDayBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(cells.get(position), selectedIsoDate, listener);
    }

    @Override
    public int getItemCount() {
        return cells.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCalendarDayBinding binding;

        ViewHolder(ItemCalendarDayBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(CalendarCell cell, @Nullable String selectedDate, @Nullable OnDayClickListener listener) {
            Context context = binding.getRoot().getContext();
            if (cell.dayOfMonth <= 0 || cell.isoDate == null) {
                binding.cardCalendarDay.setVisibility(View.INVISIBLE);
                binding.getRoot().setOnClickListener(null);
                return;
            }

            binding.cardCalendarDay.setVisibility(View.VISIBLE);
            binding.textDayNumber.setText(String.valueOf(cell.dayOfMonth));

            boolean isSelected = cell.isoDate.equals(selectedDate);
            if (isSelected) {
                binding.cardCalendarDay.setCardBackgroundColor(
                        ContextCompat.getColor(context, R.color.md_theme_primary_container)
                );
                binding.cardCalendarDay.setStrokeColor(
                        ContextCompat.getColor(context, R.color.md_theme_primary)
                );
            } else if (cell.isToday) {
                binding.cardCalendarDay.setCardBackgroundColor(
                        ContextCompat.getColor(context, android.R.color.transparent)
                );
                binding.cardCalendarDay.setStrokeColor(
                        ContextCompat.getColor(context, R.color.md_theme_primary)
                );
            } else {
                binding.cardCalendarDay.setCardBackgroundColor(
                        ContextCompat.getColor(context, android.R.color.transparent)
                );
                binding.cardCalendarDay.setStrokeColor(
                        ContextCompat.getColor(context, android.R.color.transparent)
                );
            }

            binding.textDayNumber.setTypeface(null, (cell.isToday || isSelected) ? Typeface.BOLD : Typeface.NORMAL);
            binding.textDayNumber.setTextColor(ContextCompat.getColor(
                    context,
                    isSelected ? R.color.md_theme_on_primary_container : R.color.md_theme_on_surface
            ));

            int dotColorRes;
            if (cell.status == DayStatus.PRESENT) {
                dotColorRes = R.color.status_positive;
            } else if (cell.status == DayStatus.ABSENT) {
                dotColorRes = R.color.status_danger;
            } else if (cell.status == DayStatus.MIXED) {
                dotColorRes = R.color.status_warning;
            } else {
                dotColorRes = R.color.status_neutral;
            }
            binding.viewDayDot.setBackgroundTintList(
                    ColorStateList.valueOf(ContextCompat.getColor(context, dotColorRes))
            );
            binding.viewDayDot.setAlpha(cell.status == DayStatus.NO_RECORD ? 0.25f : 1f);

            binding.getRoot().setOnClickListener(v -> {
                if (listener != null && cell.isoDate != null) {
                    listener.onDayClick(cell.isoDate);
                }
            });
        }
    }
}
