package com.example.reboost;

import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.bumptech.glide.Glide;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class SelectAppActivity extends AppCompatActivity {

    private RecyclerView recyclerView;
    private ProgressBar progressBar;
    private Button btnConfirm;
    private List<AppInfo> appList = new ArrayList<>();
    private SelectableAppAdapter adapter;
    private ExecutorService executorService = Executors.newSingleThreadExecutor();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_select_app);

        recyclerView = findViewById(R.id.apps_list);
        progressBar = findViewById(R.id.loadingBar);
        btnConfirm = findViewById(R.id.btnConfirmSelection);
        
        recyclerView.setLayoutManager(new LinearLayoutManager(this));
        adapter = new SelectableAppAdapter(appList);
        recyclerView.setAdapter(adapter);

        loadApps();

        btnConfirm.setOnClickListener(v -> {
            ArrayList<String> selectedPackages = new ArrayList<>();
            for (AppInfo app : appList) {
                if (app.isSelected()) {
                    selectedPackages.add(app.getPackageName());
                }
            }
            
            Intent resultIntent = new Intent();
            resultIntent.putStringArrayListExtra("selectedPackages", selectedPackages);
            setResult(RESULT_OK, resultIntent);
            finish();
        });
    }

    private void loadApps() {
        progressBar.setVisibility(View.VISIBLE);
        executorService.execute(() -> {
            PackageManager pm = getPackageManager();
            List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            List<AppInfo> tempInfos = new ArrayList<>();
            for (ApplicationInfo app : apps) {
                if ((app.flags & ApplicationInfo.FLAG_SYSTEM) == 0 && pm.getLaunchIntentForPackage(app.packageName) != null) {
                    String name = (String) pm.getApplicationLabel(app);
                    tempInfos.add(new AppInfo(name, 0, app.packageName));
                }
            }
            Collections.sort(tempInfos, (a1, a2) -> a1.getAppName().compareToIgnoreCase(a2.getAppName()));

            runOnUiThread(() -> {
                progressBar.setVisibility(View.GONE);
                appList.clear();
                appList.addAll(tempInfos);
                adapter.notifyDataSetChanged();
            });
        });
    }

    class SelectableAppAdapter extends RecyclerView.Adapter<SelectableAppAdapter.ViewHolder> {

        private final List<AppInfo> apps;

        public SelectableAppAdapter(List<AppInfo> apps) {
            this.apps = apps;
        }

        @NonNull
        @Override
        public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
            View view = LayoutInflater.from(parent.getContext()).inflate(R.layout.selectable_app_item, parent, false);
            return new ViewHolder(view);
        }

        @Override
        public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
            AppInfo app = apps.get(position);
            
            // Load icon on demand using Glide to prevent OOM
            try {
                Glide.with(SelectAppActivity.this)
                    .load(getPackageManager().getApplicationIcon(app.getPackageName()))
                    .into(holder.icon);
            } catch (Exception e) {
                holder.icon.setImageResource(R.mipmap.ic_launcher);
            }

            holder.appName.setText(app.getAppName());
            holder.checkBox.setChecked(app.isSelected());

            View.OnClickListener toggleSelection = v -> {
                app.setSelected(!app.isSelected());
                notifyItemChanged(position);
            };

            holder.itemView.setOnClickListener(toggleSelection);
            holder.checkBox.setOnClickListener(toggleSelection);
        }

        @Override
        public int getItemCount() {
            return apps.size();
        }

        public class ViewHolder extends RecyclerView.ViewHolder {
            ImageView icon;
            TextView appName;
            CheckBox checkBox;

            public ViewHolder(View itemView) {
                super(itemView);
                icon = itemView.findViewById(R.id.app_icon);
                appName = itemView.findViewById(R.id.app_name);
                checkBox = itemView.findViewById(R.id.app_checkbox);
            }
        }
    }
}
