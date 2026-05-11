package com.example.reboost;

import android.content.Intent;
import android.os.Bundle;
import android.provider.Settings;
import android.view.View;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

public class AppLimitActivity extends AppCompatActivity {
    private AppLimitViewModel viewModel;
    private AppLimitAdapter adapter;
    private ProgressBar progressBar;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_limits);

        progressBar = findViewById(R.id.loading);
        RecyclerView recyclerView = findViewById(R.id.rv_apps);
        recyclerView.setLayoutManager(new LinearLayoutManager(this));

        viewModel = new ViewModelProvider(this).get(AppLimitViewModel.class);

        adapter = new AppLimitAdapter(app -> showLimitDialog(app));
        recyclerView.setAdapter(adapter);

        viewModel.getInstalledApps().observe(this, apps -> {
            adapter.setApps(apps);
            progressBar.setVisibility(View.GONE);
        });

        viewModel.loadInstalledApps();

        checkPermissions();
        
        startLimitService();
    }

    private void checkPermissions() {
        if (!UsageUtils.hasUsageStatsPermission(this)) {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
        }
        if (!Settings.canDrawOverlays(this)) {
            startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION));
        }
    }

    private void showLimitDialog(AppLimitViewModel.AppUsageDisplay app) {
        EditText input = new EditText(this);
        input.setHint("Minutes per day");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(this)
                .setTitle("Set limit for " + app.appName)
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    String val = input.getText().toString();
                    if (!val.isEmpty()) {
                        viewModel.saveLimit(app.packageName, Long.parseLong(val));
                        Toast.makeText(this, "Limit set", Toast.LENGTH_SHORT).show();
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }
    
    private void startLimitService() {
        Intent serviceIntent = new Intent(this, AppLimitService.class);
        startService(serviceIntent);
    }
}
