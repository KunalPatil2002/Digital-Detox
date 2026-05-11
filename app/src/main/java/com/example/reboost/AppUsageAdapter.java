package com.example.reboost;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Filter;
import android.widget.Filterable;
import android.widget.ImageView;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AppUsageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> implements Filterable {

    private List<AppUsageInfo> appUsageList;
    private List<AppUsageInfo> appUsageListFull;
    private Context context;
    private OnAppClickListener listener;
    private OnIgnoredHeaderClickListener ignoredListener;

    public interface OnAppClickListener {
        void onAppClick(AppUsageInfo app);
    }

    public interface OnIgnoredHeaderClickListener {
        void onIgnoredHeaderClick();
    }

    public AppUsageAdapter(Context context, List<AppUsageInfo> appUsageList, 
                           OnAppClickListener listener, OnIgnoredHeaderClickListener ignoredListener) {
        this.context = context;
        this.appUsageList = new ArrayList<>(appUsageList);
        this.appUsageListFull = new ArrayList<>(this.appUsageList);
        this.listener = listener;
        this.ignoredListener = ignoredListener;
    }

    @Override
    public int getItemViewType(int position) {
        return appUsageList.get(position).type;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        LayoutInflater inflater = LayoutInflater.from(parent.getContext());
        if (viewType == AppUsageInfo.TYPE_SUMMARY) {
            return new SummaryViewHolder(inflater.inflate(R.layout.usage_tracker, parent, false));
        } else if (viewType == AppUsageInfo.TYPE_IGNORED_HEADER) {
            return new IgnoredHeaderViewHolder(inflater.inflate(R.layout.ignored_apps_header, parent, false));
        } else if (viewType == AppUsageInfo.TYPE_SECTION_HEADER) {
            return new SectionHeaderViewHolder(inflater.inflate(R.layout.item_section_header, parent, false));
        } else {
            return new AppViewHolder(inflater.inflate(R.layout.list_item_app, parent, false));
        }
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        AppUsageInfo item = appUsageList.get(position);

        if (holder instanceof SummaryViewHolder) {
            SummaryViewHolder h = (SummaryViewHolder) holder;
            h.donutView.setUsagePercentages(item.pProd, item.pDist, item.pOther);
            long total = item.distractingTime + item.productiveTime + item.otherTime;
            h.tvTotal.setText(formatMillis(total));
            h.tvDist.setText(formatMillis(item.distractingTime));
            h.tvProd.setText(formatMillis(item.productiveTime));
            h.tvOther.setText(formatMillis(item.otherTime));
        } else if (holder instanceof IgnoredHeaderViewHolder) {
            IgnoredHeaderViewHolder h = (IgnoredHeaderViewHolder) holder;
            h.tvTitle.setText("Show Ignored Apps (" + item.ignoredCount + ")");
            h.ivArrow.setRotation(item.isExpanded ? 180 : 0);
            h.itemView.setOnClickListener(v -> ignoredListener.onIgnoredHeaderClick());
        } else if (holder instanceof SectionHeaderViewHolder) {
            ((SectionHeaderViewHolder) holder).tvTitle.setText(item.header);
        } else if (holder instanceof AppViewHolder) {
            AppViewHolder h = (AppViewHolder) holder;
            h.tvName.setText(item.getAppName());
            h.tvTime.setText(formatMillis(item.getUsageTime()));
            
            // Apply category-based color to timing
            String category = item.getCategory();
            if ("productive".equals(category)) {
                h.tvTime.setTextColor(Color.GREEN);
            } else if ("distracting".equals(category)) {
                h.tvTime.setTextColor(Color.parseColor("#FFA500")); // Orange
            } else {
                h.tvTime.setTextColor(Color.GRAY);
            }

            if (item.appIcon != null) h.ivIcon.setImageDrawable(item.appIcon);
            else h.ivIcon.setImageResource(R.mipmap.ic_launcher);
            h.itemView.setOnClickListener(v -> listener.onAppClick(item));
        }
    }

    @Override
    public int getItemCount() {
        return appUsageList.size();
    }

    public void updateList(List<AppUsageInfo> newList) {
        this.appUsageListFull = new ArrayList<>(newList);
        this.appUsageList.clear();
        this.appUsageList.addAll(newList);
        notifyDataSetChanged();
    }

    private String formatMillis(long millis) {
        long minutes = (millis / (1000 * 60)) % 60;
        long hours = (millis / (1000 * 60 * 60));
        return hours > 0 ? String.format(Locale.getDefault(), "%dh %dm", hours, minutes) : String.format(Locale.getDefault(), "%dm", minutes);
    }

    @Override
    public Filter getFilter() {
        return new Filter() {
            @Override
            protected FilterResults performFiltering(CharSequence constraint) {
                List<AppUsageInfo> filteredList = new ArrayList<>();
                if (constraint == null || constraint.length() == 0) {
                    filteredList.addAll(appUsageListFull);
                } else {
                    String pattern = constraint.toString().toLowerCase().trim();
                    for (AppUsageInfo item : appUsageListFull) {
                        if (item.type == AppUsageInfo.TYPE_APP && item.getAppName().toLowerCase().contains(pattern)) {
                            filteredList.add(item);
                        } else if (item.type != AppUsageInfo.TYPE_APP) {
                            filteredList.add(item);
                        }
                    }
                }
                FilterResults results = new FilterResults();
                results.values = filteredList;
                return results;
            }
            @Override
            protected void publishResults(CharSequence constraint, FilterResults results) {
                appUsageList.clear();
                appUsageList.addAll((List) results.values);
                notifyDataSetChanged();
            }
        };
    }

    static class AppViewHolder extends RecyclerView.ViewHolder {
        ImageView ivIcon;
        TextView tvName, tvTime;
        AppViewHolder(View v) {
            super(v);
            ivIcon = v.findViewById(R.id.ivAppIcon);
            tvName = v.findViewById(R.id.tvAppName);
            tvTime = v.findViewById(R.id.tvUsageTime);
        }
    }

    static class SummaryViewHolder extends RecyclerView.ViewHolder {
        CustomDonutView donutView;
        TextView tvTotal, tvDist, tvProd, tvOther;
        SummaryViewHolder(View v) {
            super(v);
            donutView = v.findViewById(R.id.donut_view);
            tvTotal = v.findViewById(R.id.tv_total_usage);
            tvDist = v.findViewById(R.id.tv_distracting_time);
            tvProd = v.findViewById(R.id.tv_productive_time);
            tvOther = v.findViewById(R.id.tv_other_time);
        }
    }

    static class IgnoredHeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        ImageView ivArrow;
        IgnoredHeaderViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvIgnoredCount);
            ivArrow = v.findViewById(R.id.ivIgnoredArrow);
        }
    }

    static class SectionHeaderViewHolder extends RecyclerView.ViewHolder {
        TextView tvTitle;
        SectionHeaderViewHolder(View v) {
            super(v);
            tvTitle = v.findViewById(R.id.tvSectionHeader);
        }
    }
}
