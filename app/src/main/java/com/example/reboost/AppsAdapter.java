package com.example.reboost;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.List;

public class AppsAdapter extends RecyclerView.Adapter<AppsAdapter.ViewHolder> {

    private final List<AppInfo> apps;

    public AppsAdapter(List<AppInfo> apps) {
        this.apps = apps;
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.list_item_app, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        AppInfo app = apps.get(position);
        
        // Load icon on demand using Glide to prevent OOM
        try {
            Glide.with(holder.itemView.getContext())
                .load(holder.itemView.getContext().getPackageManager().getApplicationIcon(app.getPackageName()))
                .into(holder.icon);
        } catch (Exception e) {
            holder.icon.setImageResource(R.mipmap.ic_launcher);
        }

        holder.appName.setText(app.getAppName());
        holder.appCheckbox.setOnCheckedChangeListener(null); // Clear previous listener
        holder.appCheckbox.setChecked(app.isSelected());

        holder.itemView.setOnClickListener(v -> {
            holder.appCheckbox.toggle();
        });
        
        holder.appCheckbox.setOnCheckedChangeListener((buttonView, isChecked) -> {
            app.setSelected(isChecked);
        });
    }

    @Override
    public int getItemCount() {
        return apps.size();
    }

    public static class ViewHolder extends RecyclerView.ViewHolder {
        ImageView icon;
        TextView appName;
        CheckBox appCheckbox;

        public ViewHolder(View itemView) {
            super(itemView);
            icon = itemView.findViewById(R.id.app_icon);
            appName = itemView.findViewById(R.id.app_name);
            appCheckbox = itemView.findViewById(R.id.app_checkbox);
        }
    }
}
