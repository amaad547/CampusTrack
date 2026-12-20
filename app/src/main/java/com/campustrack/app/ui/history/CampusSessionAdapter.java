package com.campustrack.app.ui.history;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.databinding.ItemCampusSessionBinding;
import com.campustrack.app.ui.common.SamplePreviewData.CampusSessionItem;
import com.campustrack.app.ui.common.SamplePreviewData.SessionStatus;

import java.util.ArrayList;
import java.util.List;

/**
 * Adapter displaying campus session records on the History screen.
 */
public class CampusSessionAdapter extends RecyclerView.Adapter<CampusSessionAdapter.ViewHolder> {

    public interface OnSessionClickListener {
        void onSessionClick(int position);
    }

    private final List<CampusSessionItem> items = new ArrayList<>();
    @Nullable
    private OnSessionClickListener clickListener;

    public void setOnSessionClickListener(@Nullable OnSessionClickListener listener) {
        this.clickListener = listener;
    }

    public void submitList(List<CampusSessionItem> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemCampusSessionBinding binding = ItemCampusSessionBinding.inflate(
                LayoutInflater.from(parent.getContext()),
                parent,
                false
        );
        return new ViewHolder(binding);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), clickListener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        private final ItemCampusSessionBinding binding;

        ViewHolder(ItemCampusSessionBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(CampusSessionItem item, @Nullable OnSessionClickListener listener) {
            Context context = binding.getRoot().getContext();
            binding.textSessionDate.setText(item.dateLabel);
            binding.textSessionEntry.setText(item.entryTime);
            binding.textSessionExit.setText(item.exitTime);
            binding.textSessionDuration.setText(item.duration);

            int badgeTextRes;
            int fgColor;
            int bgColor;

            if (item.status == SessionStatus.ACTIVE) {
                badgeTextRes = R.string.status_active;
                fgColor = ContextCompat.getColor(context, R.color.status_positive);
                bgColor = ContextCompat.getColor(context, R.color.status_positive_container);
            } else if (item.status == SessionStatus.INCOMPLETE) {
                badgeTextRes = R.string.status_incomplete;
                fgColor = ContextCompat.getColor(context, R.color.status_warning);
                bgColor = ContextCompat.getColor(context, R.color.status_warning_container);
            } else if (item.status == SessionStatus.NEEDS_REVIEW) {
                badgeTextRes = R.string.status_needs_review;
                fgColor = ContextCompat.getColor(context, R.color.status_warning);
                bgColor = ContextCompat.getColor(context, R.color.status_warning_container);
            } else {
                badgeTextRes = R.string.status_completed;
                fgColor = ContextCompat.getColor(context, R.color.md_theme_primary);
                bgColor = ContextCompat.getColor(context, R.color.md_theme_primary_container);
            }

            binding.textSessionStatus.setText(badgeTextRes);
            binding.textSessionStatus.setTextColor(fgColor);
            binding.textSessionStatus.setBackgroundTintList(ColorStateList.valueOf(bgColor));

            binding.getRoot().setOnClickListener(v -> {
                int pos = getAdapterPosition();
                if (listener != null && pos != RecyclerView.NO_POSITION) {
                    listener.onSessionClick(pos);
                }
            });
        }
    }
}
