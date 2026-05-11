package com.example.reboost;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.View;
import android.widget.Button;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SwitchCompat;
import androidx.cardview.widget.CardView;
import androidx.core.content.ContextCompat;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public class MainActivity extends AppCompatActivity {

    private TextView tvGreeting, tvScreenTime, tvSleepTime;
    private TextView tvTotalUsage, tvDistractingTime, tvProductiveTime, tvOtherTime;
    private CustomDonutView donutView;
    private SharedPreferences prefs;
    private SwitchCompat switchSleepMode;
    private Button btnStartFocus;
    private CardView cardUsageTracker, cardSleep;

    private FirebaseFirestore firestore;
    private Map<String, String> userAppCategories = new HashMap<>();
    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            updateUsageUI();
            refreshHandler.postDelayed(this, 15000); 
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        firestore = FirebaseFirestore.getInstance();
        
        checkAndRequestPermissions();
        startAppLimitService();

        initViews();
        setupNavigation();
        loadSleepPreferences();
        loadUserCategories(); 
        updateTotalFocusTime();
        syncInstalledAppsToCloud();
    }

    private void syncInstalledAppsToCloud() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        PackageManager pm = getPackageManager();
        List<PackageInfo> apps = pm.getInstalledPackages(0);
        List<Map<String, String>> appList = new ArrayList<>();

        for (PackageInfo app : apps) {
            if (pm.getLaunchIntentForPackage(app.packageName) != null) {
                Map<String, String> appInfo = new HashMap<>();
                appInfo.put("packageName", app.packageName);
                appInfo.put("appName", app.applicationInfo.loadLabel(pm).toString());
                appList.add(appInfo);
            }
        }
        firestore.collection("users").document(user.getUid()).update("installedApps", appList);
    }

    private void initViews() {
        tvGreeting = findViewById(R.id.tvGreeting);
        tvScreenTime = findViewById(R.id.tvScreenTime);
        btnStartFocus = findViewById(R.id.btnStartFocus);
        cardSleep = findViewById(R.id.cardSleep);
        cardUsageTracker = findViewById(R.id.cardUsageTracker);
        tvSleepTime = findViewById(R.id.tvSleepTime);
        switchSleepMode = findViewById(R.id.switchSleepMode);
        donutView = findViewById(R.id.donut_view);
        tvTotalUsage = findViewById(R.id.tv_total_usage);
        tvDistractingTime = findViewById(R.id.tv_distracting_time);
        tvProductiveTime = findViewById(R.id.tv_productive_time);
        tvOtherTime = findViewById(R.id.tv_other_time);
        
        prefs = getSharedPreferences("SleepModePrefs", MODE_PRIVATE);
        btnStartFocus.setOnClickListener(v -> startActivity(new Intent(this, FocusActivity.class)));
        cardSleep.setOnClickListener(v -> Toast.makeText(this, "Set sleep time logic...", Toast.LENGTH_SHORT).show());
        cardUsageTracker.setOnClickListener(v -> startActivity(new Intent(this, AppUsageActivity.class)));
    }

    private void loadUserCategories() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        FirebaseDatabase.getInstance().getReference("users").child(user.getUid()).child("app_categories")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        userAppCategories.clear();
                        for (DataSnapshot ds : snapshot.getChildren()) userAppCategories.put(ds.getKey(), ds.getValue(String.class));
                        updateUsageUI(); 
                    }
                    @Override public void onCancelled(DatabaseError error) {}
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        updateUsageUI(); 
        refreshHandler.post(refreshRunnable);
    }

    @Override
    protected void onPause() {
        super.onPause();
        refreshHandler.removeCallbacks(refreshRunnable);
    }

    private void updateUsageUI() {
        if (!hasUsageStatsPermission()) return;
        new Thread(() -> {
            UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
            if (usm == null) return;

            PackageManager pm = getPackageManager();
            Calendar cal = Calendar.getInstance();
            cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0);
            long startTime = cal.getTimeInMillis();
            long endTime = System.currentTimeMillis();

            Map<String, UsageStats> stats = usm.queryAndAggregateUsageStats(startTime, endTime);
            
            long dist = 0, prod = 0, other = 0;
            if (stats != null) {
                for (PackageInfo info : pm.getInstalledPackages(0)) {
                    if (pm.getLaunchIntentForPackage(info.packageName) == null) continue;
                    long time = stats.containsKey(info.packageName) ? stats.get(info.packageName).getTotalTimeInForeground() : 0;
                    String cat = userAppCategories.getOrDefault(info.packageName.replace(".", "_"), "others");
                    if ("ignore".equals(cat)) continue;
                    if ("distracting".equals(cat)) dist += time;
                    else if ("productive".equals(cat)) prod += time;
                    else other += time;
                }
            }

            final long fTotal = dist + prod + other;
            final long fDist = dist, fProd = prod, fOther = other;
            runOnUiThread(() -> {
                if (donutView != null) donutView.setUsagePercentages(fTotal > 0 ? (float)fProd/fTotal : 0, fTotal > 0 ? (float)fDist/fTotal : 0, fTotal > 0 ? (float)fOther/fTotal : 0);
                if (tvTotalUsage != null) tvTotalUsage.setText(formatMillis(fTotal));
                if (tvDistractingTime != null) tvDistractingTime.setText(formatMillis(fDist));
                if (tvProductiveTime != null) tvProductiveTime.setText(formatMillis(fProd));
                if (tvOtherTime != null) tvOtherTime.setText(formatMillis(fOther));
                if (tvScreenTime != null) tvScreenTime.setText("Today's Screen Time: " + formatMillis(fTotal));
            });
        }).start();
    }

    private String formatMillis(long millis) {
        long minutes = (millis / 60000) % 60;
        long hours = (millis / 3600000);
        return hours + "h " + minutes + "m";
    }

    private void setupNavigation() {
        BottomNavigationView nav = findViewById(R.id.bottom_navigation);
        nav.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == R.id.nav_home) return true;
            if (id == R.id.nav_block) startActivity(new Intent(this, BlockActivity.class));
            else if (id == R.id.nav_forest) startActivity(new Intent(this, ForestActivity.class));
            else if (id == R.id.nav_analytics) startActivity(new Intent(this, AnalyticsActivity.class));
            else if (id == R.id.nav_profile) startActivity(new Intent(this, ProfileActivity.class));
            return true;
        });

        switchSleepMode.setOnCheckedChangeListener((v, isChecked) -> {
            if (isChecked && !hasWriteSecureSettingsPermission()) {
                showPermissionDialog(); v.setChecked(false);
            } else {
                prefs.edit().putBoolean("sleep_enabled", isChecked).apply();
            }
        });
    }

    private boolean hasUsageStatsPermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        return appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
    }

    private void checkAndRequestPermissions() {
        if (!hasUsageStatsPermission()) {
            new AlertDialog.Builder(this).setTitle("Permission Required").setMessage("Enable Usage Access to track time.")
                    .setPositiveButton("Settings", (d, w) -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS))).show();
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(this)) {
            new AlertDialog.Builder(this).setTitle("Permission Required").setMessage("Enable Display Over Other Apps.")
                    .setPositiveButton("Settings", (d, w) -> startActivity(new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName())))).show();
        }
    }

    private void showPermissionDialog() {
        new AlertDialog.Builder(this).setTitle("ADB Permission Needed")
                .setMessage("Run: adb shell pm grant " + getPackageName() + " android.permission.WRITE_SECURE_SETTINGS").setPositiveButton("OK", null).show();
    }

    private boolean hasWriteSecureSettingsPermission() {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.M || checkSelfPermission(android.Manifest.permission.WRITE_SECURE_SETTINGS) == PackageManager.PERMISSION_GRANTED;
    }

    private void startAppLimitService() {
        Intent si = new Intent(this, AppLimitService.class);
        if (Build.VERSION.SDK_INT >= 26) ContextCompat.startForegroundService(this, si); else startService(si);
    }

    private void loadSleepPreferences() {
        switchSleepMode.setChecked(prefs.getBoolean("sleep_enabled", false));
    }

    private void updateTotalFocusTime() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        Calendar cal = Calendar.getInstance();
        String today = cal.get(Calendar.YEAR) + "-" + (cal.get(Calendar.MONTH) + 1) + "-" + cal.get(Calendar.DAY_OF_MONTH);
        FirebaseDatabase.getInstance().getReference("users").child(user.getUid()).child("sessions").child(today)
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        long total = 0;
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            Long d = ds.child("durationMillis").getValue(Long.class);
                            if (d != null) total += d;
                        }
                        long m = (total / 60000) % 60;
                        long h = (total / 3600000);
                        if (tvScreenTime != null) tvScreenTime.setText("Today's Focus: " + h + "h " + m + "m");
                    }
                    @Override public void onCancelled(DatabaseError error) {}
                });
    }
}
