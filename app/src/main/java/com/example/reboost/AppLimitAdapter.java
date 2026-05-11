package com.example.reboost;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public class AppLimitAdapter extends RecyclerView.Adapter<AppLimitAdapter.AppViewHolder> {
    private List<AppLimitViewModel.AppUsageDisplay> apps = new ArrayList<>();
    private OnAppClickListener listener;

    public interface OnAppClickListener {
        void onAppClick(AppLimitViewModel.AppUsageDisplay app);
    }

    public AppLimitAdapter(OnAppClickListener listener) {
        this.listener = listener;
    }

    public void setApps(List<AppLimitViewModel.AppUsageDisplay> apps) {
        this.apps = apps;
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public AppViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.item_app_limit, parent, false);
        return new AppViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull AppViewHolder holder, int position) {
        AppLimitViewModel.AppUsageDisplay app = apps.get(position);
        holder.appName.setText(app.appName);
        holder.appIcon.setImageDrawable(app.icon);
        
        long minutes = app.usageTimeMillis / (1000 * 60);
        holder.usageTime.setText(String.format(Locale.getDefault(), "Today: %d min", minutes));

        holder.setLimitBtn.setOnClickListener(v -> listener.onAppClick(app));
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    static class AppViewHolder extends RecyclerView.ViewHolder {
        ImageView appIcon;
        TextView appName, usageTime;
        Button setLimitBtn;

        AppViewHolder(@NonNull View itemView) {
            super(itemView);
            appIcon = itemView.findViewById(R.id.app_icon);
            appName = itemView.findViewById(R.id.app_name);
            usageTime = itemView.findViewById(R.id.usage_time);
            setLimitBtn = itemView.findViewById(R.id.set_limit_btn);
        }
    }
}
