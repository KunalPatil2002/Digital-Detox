package com.example.reboost;

import android.app.Application;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;

import androidx.annotation.NonNull;
import androidx.lifecycle.AndroidViewModel;
import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppLimitViewModel extends AndroidViewModel {
    private AppLimitRepository repository;
    private LiveData<List<AppLimit>> allLimits;
    private MutableLiveData<List<AppUsageDisplay>> installedApps = new MutableLiveData<>();
    private final ExecutorService executorService = Executors.newFixedThreadPool(2);

    public AppLimitViewModel(@NonNull Application application) {
        super(application);
        repository = new AppLimitRepository(application);
        allLimits = repository.getAllLimits();
    }

    public LiveData<List<AppLimit>> getAllLimits() {
        return allLimits;
    }

    public LiveData<List<AppUsageDisplay>> getInstalledApps() {
        return installedApps;
    }

    public void loadInstalledApps() {
        executorService.execute(() -> {
            List<AppUsageDisplay> list = new ArrayList<>();
            PackageManager pm = getApplication().getPackageManager();
            UsageStatsManager usm = (UsageStatsManager) getApplication().getSystemService(Context.USAGE_STATS_SERVICE);

            Calendar calendar = Calendar.getInstance();
            calendar.set(Calendar.HOUR_OF_DAY, 0);
            calendar.set(Calendar.MINUTE, 0);
            calendar.set(Calendar.SECOND, 0);
            long startTime = calendar.getTimeInMillis();
            long endTime = System.currentTimeMillis();

            Map<String, UsageStats> stats = usm.queryAndAggregateUsageStats(startTime, endTime);

            List<ApplicationInfo> apps = pm.getInstalledApplications(PackageManager.GET_META_DATA);
            for (ApplicationInfo app : apps) {
                if (pm.getLaunchIntentForPackage(app.packageName) != null) {
                    String name = (String) pm.getApplicationLabel(app);
                    Drawable icon = pm.getApplicationIcon(app);
                    long usageTime = 0;
                    if (stats.containsKey(app.packageName)) {
                        usageTime = stats.get(app.packageName).getTotalTimeInForeground();
                    }
                    list.add(new AppUsageDisplay(app.packageName, name, icon, usageTime));
                }
            }
            installedApps.postValue(list);
        });
    }

    public void saveLimit(String packageName, long minutes) {
        repository.insert(new AppLimit(packageName, minutes, true));
    }

    public static class AppUsageDisplay {
        public String packageName;
        public String appName;
        public Drawable icon;
        public long usageTimeMillis;

        public AppUsageDisplay(String packageName, String appName, Drawable icon, long usageTimeMillis) {
            this.packageName = packageName;
            this.appName = appName;
            this.icon = icon;
            this.usageTimeMillis = usageTimeMillis;
        }
    }
}
