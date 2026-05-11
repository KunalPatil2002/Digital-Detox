package com.example.reboost;

import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.appcompat.widget.SearchView;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class AppUsageActivity extends AppCompatActivity implements AppUsageAdapter.OnAppClickListener, AppUsageAdapter.OnIgnoredHeaderClickListener {

    private static final String TAG = "AppUsageActivity";
    private TabLayout tabLayout;
    private ImageButton btnPrevious, btnNext;
    private TextView tvDateDisplay;
    private ProgressBar loadingBar;
    private RecyclerView rvMain;
    private SearchView searchView;

    private Calendar currentDisplayDate;
    private boolean isWeeklyMode = false;
    private boolean isIgnoredExpanded = false;
    private SimpleDateFormat displayDateFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());

    private Map<String, String> userAppCategories = new HashMap<>();
    private Map<String, Long> activeRemoteLimits = new HashMap<>();
    private List<AppUsageInfo> fullDisplayList = new ArrayList<>();
    private AppUsageAdapter mainAdapter;
    
    private String targetUserId; 
    private FirebaseFirestore firestore;
    private List<Map<String, String>> childInstalledApps = new ArrayList<>();

    private final Handler refreshHandler = new Handler(Looper.getMainLooper());
    private final Runnable refreshRunnable = new Runnable() {
        @Override
        public void run() {
            loadData();
            refreshHandler.postDelayed(this, 30000);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_app_usage);

        firestore = FirebaseFirestore.getInstance();
        targetUserId = getIntent().getStringExtra("TARGET_USER_ID");

        initViews();
        setupTabs();
        setupNavigation();
        setupSearch();

        currentDisplayDate = Calendar.getInstance();
        updateDateDisplay();
        loadUserCategories();
        
        if (targetUserId != null) {
            fetchChildInstalledApps();
        }
    }

    private void fetchChildInstalledApps() {
        firestore.collection("users").document(targetUserId).get()
                .addOnSuccessListener(snapshot -> {
                    if (snapshot.exists()) {
                        Object apps = snapshot.get("installedApps");
                        if (apps instanceof List) {
                            childInstalledApps = (List<Map<String, String>>) apps;
                        }
                        
                        Object limits = snapshot.get("remoteAppLimits");
                        if (limits instanceof Map) {
                            Map<String, Object> map = (Map<String, Object>) limits;
                            activeRemoteLimits.clear();
                            for (Map.Entry<String, Object> entry : map.entrySet()) {
                                if (entry.getValue() instanceof Number) {
                                    activeRemoteLimits.put(entry.getKey().replace("_", "."), ((Number) entry.getValue()).longValue());
                                }
                            }
                        }
                        loadData();
                    }
                });
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (targetUserId != null || hasUsageStatsPermission()) {
            refreshHandler.post(refreshRunnable);
        } else {
            showUsageAccessDialog();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        refreshHandler.removeCallbacks(refreshRunnable);
    }

    private void initViews() {
        tvDateDisplay = findViewById(R.id.tvDateDisplay);
        tabLayout = findViewById(R.id.tabLayout);
        btnPrevious = findViewById(R.id.btnPrevious);
        btnNext = findViewById(R.id.btnNext);
        loadingBar = findViewById(R.id.loadingBar);
        rvMain = findViewById(R.id.rvMain);
        searchView = findViewById(R.id.searchView);

        rvMain.setLayoutManager(new LinearLayoutManager(this));
        mainAdapter = new AppUsageAdapter(this, fullDisplayList, this, this);
        rvMain.setAdapter(mainAdapter);
    }

    private boolean hasUsageStatsPermission() {
        AppOpsManager appOps = (AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        int mode = appOps.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS, android.os.Process.myUid(), getPackageName());
        return mode == AppOpsManager.MODE_ALLOWED;
    }

    private void showUsageAccessDialog() {
        new AlertDialog.Builder(this)
                .setTitle("Usage Access Required")
                .setMessage("Please enable Usage Access to track screen time.")
                .setPositiveButton("Go to Settings", (dialog, which) -> startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)))
                .setNegativeButton("Cancel", (dialog, which) -> finish())
                .show();
    }

    private void loadUserCategories() {
        String uid = (targetUserId != null) ? targetUserId : FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseDatabase.getInstance().getReference("users")
                .child(uid)
                .child("app_categories")
                .addValueEventListener(new ValueEventListener() {
                    @Override
                    public void onDataChange(DataSnapshot snapshot) {
                        userAppCategories.clear();
                        for (DataSnapshot ds : snapshot.getChildren()) {
                            userAppCategories.put(ds.getKey(), ds.getValue(String.class));
                        }
                        loadData();
                    }
                    @Override public void onCancelled(DatabaseError error) {}
                });
    }

    @Override
    public void onAppClick(AppUsageInfo app) {
        if (targetUserId != null) {
            showRemoteLimitDialog(app);
        } else {
            String[] categories = {"Distracting", "Productive", "Others", "Ignore"};
            new AlertDialog.Builder(this)
                    .setTitle("Category for " + app.getAppName())
                    .setItems(categories, (dialog, which) -> saveAppCategory(app.getPackageName(), categories[which].toLowerCase()))
                    .show();
        }
    }

    private void showRemoteLimitDialog(AppUsageInfo app) {
        EditText input = new EditText(this);
        Long currentLimit = activeRemoteLimits.get(app.getPackageName());
        if (currentLimit != null && currentLimit > 0) {
            input.setText(String.valueOf(currentLimit));
        }
        input.setHint("Minutes per day");
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);

        new AlertDialog.Builder(this)
                .setTitle("Remote Limit for " + app.getAppName())
                .setMessage("Enter daily limit in minutes (0 to remove):")
                .setView(input)
                .setPositiveButton("Save", (dialog, which) -> {
                    String timeStr = input.getText().toString();
                    if (!timeStr.isEmpty()) {
                        saveRemoteLimit(app.getPackageName(), Integer.parseInt(timeStr));
                    }
                })
                .setNegativeButton("Cancel", null)
                .show();
    }

    private void saveRemoteLimit(String pkg, int minutes) {
        firestore.collection("users").document(targetUserId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    Map<String, Object> remoteAppLimits = (Map<String, Object>) documentSnapshot.get("remoteAppLimits");
                    if (remoteAppLimits == null) remoteAppLimits = new HashMap<>();
                    
                    if (minutes <= 0) {
                        remoteAppLimits.remove(pkg.replace(".", "_"));
                        activeRemoteLimits.remove(pkg);
                    } else {
                        remoteAppLimits.put(pkg.replace(".", "_"), minutes);
                        activeRemoteLimits.put(pkg, (long) minutes);
                    }
                    
                    firestore.collection("users").document(targetUserId)
                            .update("remoteAppLimits", remoteAppLimits)
                            .addOnSuccessListener(aVoid -> {
                                Toast.makeText(this, "Remote Limit Updated!", Toast.LENGTH_SHORT).show();
                                loadData(); // Refresh UI
                            });
                });
    }

    @Override
    public void onIgnoredHeaderClick() {
        isIgnoredExpanded = !isIgnoredExpanded;
        loadData();
    }

    private void saveAppCategory(String packageName, String category) {
        String uid = (targetUserId != null) ? targetUserId : FirebaseAuth.getInstance().getUid();
        if (uid == null) return;

        FirebaseDatabase.getInstance().getReference("users")
                .child(uid)
                .child("app_categories")
                .child(packageName.replace(".", "_"))
                .setValue(category);
    }

    private void setupSearch() {
        searchView.setOnQueryTextListener(new SearchView.OnQueryTextListener() {
            @Override
            public boolean onQueryTextSubmit(String query) {
                mainAdapter.getFilter().filter(query);
                return false;
            }
            @Override
            public boolean onQueryTextChange(String newText) {
                mainAdapter.getFilter().filter(newText);
                return false;
            }
        });
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                isWeeklyMode = tab.getPosition() == 1;
                updateDateDisplay();
                loadData();
            }
            @Override public void onTabUnselected(TabLayout.Tab tab) {}
            @Override public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupNavigation() {
        btnPrevious.setOnClickListener(v -> {
            currentDisplayDate.add(isWeeklyMode ? Calendar.WEEK_OF_YEAR : Calendar.DAY_OF_YEAR, -1);
            updateDateDisplay();
            loadData();
        });
        btnNext.setOnClickListener(v -> {
            currentDisplayDate.add(isWeeklyMode ? Calendar.WEEK_OF_YEAR : Calendar.DAY_OF_YEAR, 1);
            updateDateDisplay();
            loadData();
        });
    }

    private void updateDateDisplay() {
        if (isWeeklyMode) {
            Calendar start = (Calendar) currentDisplayDate.clone();
            start.set(Calendar.DAY_OF_WEEK, start.getFirstDayOfWeek());
            Calendar end = (Calendar) start.clone();
            end.add(Calendar.DAY_OF_WEEK, 6);
            SimpleDateFormat fmt = new SimpleDateFormat("MMM d", Locale.getDefault());
            tvDateDisplay.setText(fmt.format(start.getTime()) + " - " + fmt.format(end.getTime()));
        } else {
            Calendar today = Calendar.getInstance();
            if (isSameDay(currentDisplayDate, today)) tvDateDisplay.setText("Today");
            else tvDateDisplay.setText(displayDateFormat.format(currentDisplayDate.getTime()));
        }
    }

    private void loadData() {
        if (targetUserId != null) {
            loadRemoteUsage();
        } else {
            loadLocalUsage();
        }
    }

    private void loadRemoteUsage() {
        if (loadingBar != null) loadingBar.setVisibility(View.VISIBLE);
        
        firestore.collection("users").document(targetUserId).get()
                .addOnSuccessListener(documentSnapshot -> {
                    if (documentSnapshot.exists()) {
                        Map<String, Object> currentUsage = (Map<String, Object>) documentSnapshot.get("currentUsage");
                        if (currentUsage != null) {
                            processRemoteData(currentUsage);
                        }
                    }
                    if (loadingBar != null) loadingBar.setVisibility(View.GONE);
                })
                .addOnFailureListener(e -> {
                    if (loadingBar != null) loadingBar.setVisibility(View.GONE);
                });
    }

    private void processRemoteData(Map<String, Object> currentUsage) {
        long d = getLong(currentUsage, "distractingMillis");
        long p = getLong(currentUsage, "productiveMillis");
        long o = getLong(currentUsage, "otherMillis");
        List<Map<String, Object>> detailedList = (List<Map<String, Object>>) currentUsage.get("detailedList");

        List<AppUsageInfo> active = new ArrayList<>();
        List<AppUsageInfo> ignored = new ArrayList<>();
        PackageManager pm = getPackageManager();

        Map<String, Boolean> usageIncluded = new HashMap<>();

        if (detailedList != null) {
            for (Map<String, Object> entry : detailedList) {
                String pkg = (String) entry.get("packageName");
                String appName = (String) entry.get("appName"); 
                long time = getLong(entry, "usageTime");
                String cat = (String) entry.get("category");

                if (appName == null) appName = pkg;
                
                Drawable icon = ContextCompat.getDrawable(this, R.mipmap.ic_launcher);
                try {
                    ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                    icon = pm.getApplicationIcon(ai);
                } catch (Exception ignored_error) {}

                AppUsageInfo info = new AppUsageInfo(icon, appName, pkg, time, cat);
                Long limit = activeRemoteLimits.get(pkg);
                if (limit != null) info.remoteLimitMinutes = limit;
                
                if ("ignore".equals(cat)) ignored.add(info);
                else active.add(info);
                
                usageIncluded.put(pkg, true);
            }
        }

        Collections.sort(active, (a1, a2) -> Long.compare(a2.getUsageTime(), a1.getUsageTime()));
        Collections.sort(ignored, (a1, a2) -> a1.getAppName().compareToIgnoreCase(a2.getAppName()));

        fullDisplayList.clear();
        long total = d + p + o;
        fullDisplayList.add(new AppUsageInfo(d, p, o, total > 0 ? (float)p/total : 0, total > 0 ? (float)d/total : 0, total > 0 ? (float)o/total : 0));
        fullDisplayList.add(new AppUsageInfo(ignored.size(), isIgnoredExpanded));
        if (isIgnoredExpanded) fullDisplayList.addAll(ignored);
        fullDisplayList.add(new AppUsageInfo("Recently Used Apps", AppUsageInfo.TYPE_SECTION_HEADER));
        fullDisplayList.addAll(active);
        
        // Add All Child Apps section for easy limit setting
        if (!childInstalledApps.isEmpty()) {
            fullDisplayList.add(new AppUsageInfo("Manage Limits (All Apps)", AppUsageInfo.TYPE_SECTION_HEADER));
            for (Map<String, String> app : childInstalledApps) {
                String pkg = app.get("packageName");
                if (usageIncluded.containsKey(pkg)) continue; // Skip if already in the usage list
                
                String name = app.get("appName");
                AppUsageInfo info = new AppUsageInfo(null, name, pkg, 0, "others");
                Long limit = activeRemoteLimits.get(pkg);
                if (limit != null) info.remoteLimitMinutes = limit;
                fullDisplayList.add(info);
            }
        }

        mainAdapter.updateList(fullDisplayList);
    }

    private long getLong(Map<String, Object> map, String key) {
        Object val = map.get(key);
        if (val instanceof Long) return (Long) val;
        if (val instanceof Integer) return ((Integer) val).longValue();
        return 0L;
    }

    private void loadLocalUsage() {
        UsageStatsManager usm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        PackageManager pm = getPackageManager();
        
        long start, end;
        Calendar cal = (Calendar) currentDisplayDate.clone();
        cal.set(Calendar.HOUR_OF_DAY, 0); cal.set(Calendar.MINUTE, 0); cal.set(Calendar.SECOND, 0);
        start = cal.getTimeInMillis();
        cal.set(Calendar.HOUR_OF_DAY, 23); cal.set(Calendar.MINUTE, 59); cal.set(Calendar.SECOND, 59);
        end = cal.getTimeInMillis();

        if (end > System.currentTimeMillis()) end = System.currentTimeMillis();

        UsageEvents events = usm.queryEvents(start, end);
        Map<String, Long> aggregated = new HashMap<>();
        Map<String, Long> open = new HashMap<>();

        while (events.hasNextEvent()) {
            UsageEvents.Event e = new UsageEvents.Event();
            events.getNextEvent(e);
            if (e.getEventType() == UsageEvents.Event.MOVE_TO_FOREGROUND) open.put(e.getPackageName(), e.getTimeStamp());
            else if (e.getEventType() == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                if (open.containsKey(e.getPackageName())) {
                    aggregated.put(e.getPackageName(), aggregated.getOrDefault(e.getPackageName(), 0L) + (e.getTimeStamp() - open.get(e.getPackageName())));
                    open.remove(e.getPackageName());
                }
            }
        }
        for (String p : open.keySet()) aggregated.put(p, aggregated.getOrDefault(p, 0L) + (end - open.get(p)));

        List<AppUsageInfo> active = new ArrayList<>();
        List<AppUsageInfo> ignored = new ArrayList<>();
        long d = 0, p = 0, o = 0;

        for (PackageInfo info : pm.getInstalledPackages(0)) {
            if (pm.getLaunchIntentForPackage(info.packageName) == null) continue;
            String pkg = info.packageName;
            long time = aggregated.getOrDefault(pkg, 0L);
            String cat = userAppCategories.getOrDefault(pkg.replace(".", "_"), "others");
            Drawable icon = info.applicationInfo.loadIcon(pm);
            String name = info.applicationInfo.loadLabel(pm).toString();
            AppUsageInfo au = new AppUsageInfo(icon, name, pkg, time, cat);

            if ("ignore".equals(cat)) ignored.add(au);
            else {
                active.add(au);
                if ("distracting".equals(cat)) d += time;
                else if ("productive".equals(cat)) p += time;
                else if (time > 0) o += time;
            }
        }

        Collections.sort(active, (a1, a2) -> Long.compare(a2.getUsageTime(), a1.getUsageTime()));
        Collections.sort(ignored, (a1, a2) -> a1.getAppName().compareToIgnoreCase(a2.getAppName()));

        fullDisplayList.clear();
        long total = d + p + o;
        fullDisplayList.add(new AppUsageInfo(d, p, o, total > 0 ? (float)p/total : 0, total > 0 ? (float)d/total : 0, total > 0 ? (float)o/total : 0));
        fullDisplayList.add(new AppUsageInfo(ignored.size(), isIgnoredExpanded));
        if (isIgnoredExpanded) fullDisplayList.addAll(ignored);
        fullDisplayList.add(new AppUsageInfo("All Apps", AppUsageInfo.TYPE_SECTION_HEADER));
        fullDisplayList.addAll(active);

        mainAdapter.updateList(fullDisplayList);
    }

    private boolean isSameDay(Calendar c1, Calendar c2) {
        return c1.get(Calendar.YEAR) == c2.get(Calendar.YEAR) && c1.get(Calendar.DAY_OF_YEAR) == c2.get(Calendar.DAY_OF_YEAR);
    }
}
