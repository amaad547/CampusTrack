package com.campustrack.app.ui.dashboard;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.campustrack.app.R;
import com.campustrack.app.databinding.ItemRecentActivityBinding;
import com.campustrack.app.ui.common.SamplePreviewData.CampusSessionItem;
import com.campustrack.app.ui.common.SamplePreviewData.SessionStatus;

import java.util.List;

/**
 * Adapter displaying recent campus activity items on the Home Dashboard.
 */
public class RecentActivityAdapter extends RecyclerView.Adapter<RecentActivityAdapter.ViewHolder> {

    private final List<CampusSessionItem> items;

    public RecentActivityAdapter(List<CampusSessionItem> items) {
        this.items = items;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        ItemRecentActivityBinding binding = ItemRecentActivityBinding.inflate(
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
        private final ItemRecentActivityBinding binding;

        ViewHolder(ItemRecentActivityBinding binding) {
            super(binding.getRoot());
            this.binding = binding;
        }

        void bind(CampusSessionItem item) {
            Context context = binding.getRoot().getContext();
            binding.textDate.setText(item.dateLabel);
            binding.textTimes.setText(item.entryTime + " – " + item.exitTime + " · " + item.duration);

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

            binding.textStatusBadge.setText(badgeTextRes);
            binding.textStatusBadge.setTextColor(fgColor);
            binding.textStatusBadge.setBackgroundTintList(ColorStateList.valueOf(bgColor));
            binding.imageStatusIcon.setImageTintList(ColorStateList.valueOf(fgColor));
            binding.imageStatusIcon.setBackgroundTintList(ColorStateList.valueOf(bgColor));
        }
    }
}
