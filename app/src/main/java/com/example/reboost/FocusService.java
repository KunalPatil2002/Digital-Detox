package com.example.reboost;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;

import androidx.core.app.NotificationCompat;

import java.util.ArrayList;
import java.util.List;
import java.util.SortedMap;
import java.util.TreeMap;

public class FocusService extends Service {

    private static final String CHANNEL_ID = "FocusServiceChannel";
    private final Handler handler = new Handler();
    private ArrayList<String> allowedApps;
    private String launcherPackageName;

    @Override
    public void onCreate() {
        super.onCreate();
        createNotificationChannel();
        // Get the default launcher package name
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        ResolveInfo resolveInfo = getPackageManager().resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY);
        if (resolveInfo != null) {
            launcherPackageName = resolveInfo.activityInfo.packageName;
        }
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        if (intent != null) {
            allowedApps = intent.getStringArrayListExtra("allowedApps");
        }
        
        Intent notificationIntent = new Intent(this, FocusActivity.class);
        PendingIntent pendingIntent = PendingIntent.getActivity(this, 0, notificationIntent, PendingIntent.FLAG_IMMUTABLE);

        Notification notification = new NotificationCompat.Builder(this, CHANNEL_ID)
                .setContentTitle("Focus Mode Active")
                .setContentText("App access is restricted.")
                .setSmallIcon(R.mipmap.ic_launcher) // Replace with your app icon
                .setContentIntent(pendingIntent)
                .build();

        startForeground(1, notification);

        handler.post(this::checkForegroundApp);
        return START_STICKY;
    }

    @Override
    public void onDestroy() {
        super.onDestroy();
        handler.removeCallbacksAndMessages(null); // Stop all pending checks
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    private void checkForegroundApp() {
        String foregroundApp = getForegroundApp();
        if (foregroundApp != null && !isAppAllowed(foregroundApp)) {
            Intent intent = new Intent(this, FocusActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT | Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            intent.putExtra("show_warning", true);
            startActivity(intent);
        }
        handler.postDelayed(this::checkForegroundApp, 100);
    }

    private boolean isAppAllowed(String packageName) {
        if (packageName.equals(getPackageName())) {
            return true;
        }

        if (launcherPackageName != null && packageName.equals(launcherPackageName)) {
            return false;
        }

        if (allowedApps == null) {
            return false;
        }

        for (String allowedApp : allowedApps) {
            if (allowedApp.equals(packageName)) {
                return true;
            }
        }
        return false;
    }

    private String getForegroundApp() {
        String currentApp = null;
        UsageStatsManager usm = (UsageStatsManager) this.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usm != null) {
            long time = System.currentTimeMillis();
            List<UsageStats> appList = usm.queryUsageStats(UsageStatsManager.INTERVAL_DAILY, time - 1000 * 1000, time);
            if (appList != null && appList.size() > 0) {
                SortedMap<Long, UsageStats> mySortedMap = new TreeMap<>();
                for (UsageStats usageStats : appList) {
                    mySortedMap.put(usageStats.getLastTimeUsed(), usageStats);
                }
                if (!mySortedMap.isEmpty()) {
                    currentApp = mySortedMap.get(mySortedMap.lastKey()).getPackageName();
                }
            }
        }
        return currentApp;
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            NotificationChannel serviceChannel = new NotificationChannel(
                    CHANNEL_ID,
                    "Focus Service Channel",
                    NotificationManager.IMPORTANCE_DEFAULT
            );
            NotificationManager manager = getSystemService(NotificationManager.class);
            if (manager != null) {
                manager.createNotificationChannel(serviceChannel);
            }
        }
    }
}
