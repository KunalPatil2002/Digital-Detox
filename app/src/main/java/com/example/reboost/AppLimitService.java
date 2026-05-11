package com.example.reboost;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Build;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import android.content.BroadcastReceiver;
import android.content.IntentFilter;

public class AppLimitService extends Service {

    private static final String TAG = "AppLimitService";
    private static final String CHANNEL_ID = "AppLimitServiceChannel";
    private static final long CHECK_INTERVAL = 5000;

    private Handler handler = new Handler(Looper.getMainLooper());

    private AppLimitDao appLimitDao;

    private FirebaseFirestore firestore;

    private ListenerRegistration remoteLimitsListener;

    private FirebaseAuth.AuthStateListener authStateListener;

    private Map<String, Long> remoteLimits =
            new HashMap<>();

    private Map<String, String> appCategories =
            new HashMap<>();

    private SharedPreferences remotePrefs;

    private String deviceId;

    private final BroadcastReceiver syncReceiver =
            new BroadcastReceiver() {

                @Override
                public void onReceive(
                        Context context,
                        Intent intent
                ) {

                    Log.d(TAG,
                            "FORCE SYNC RECEIVED");

                    FirebaseUser user =
                            FirebaseAuth.getInstance()
                                    .getCurrentUser();

                    if (user != null) {

                        detachRemoteListeners();

                        attachRemoteListeners(
                                user.getUid()
                        );

                        checkAppUsageAndSync();
                    }
                }
            };

    @Override
    public void onCreate() {

        super.onCreate();

        appLimitDao =
                AppDatabase.getDatabase(this)
                        .appLimitDao();

        firestore =
                FirebaseFirestore.getInstance();

        remotePrefs =
                getSharedPreferences(
                        "RemoteAppLimits",
                        MODE_PRIVATE
                );

        loadCachedLimits();

        registerReceiver(
                syncReceiver,
                new IntentFilter(
                        SyncConstants.ACTION_FORCE_SYNC
                ),
                Context.RECEIVER_NOT_EXPORTED
        );

        deviceId =
                Settings.Secure.getString(
                        getContentResolver(),
                        Settings.Secure.ANDROID_ID
                );

        createNotificationChannel();

        startForeground(
                1,
                getNotification(
                        "Protecting your focus..."
                )
        );

        authStateListener = firebaseAuth -> {

            FirebaseUser user =
                    firebaseAuth.getCurrentUser();

            if (user != null) {

                attachRemoteListeners(
                        user.getUid()
                );

            } else {

                detachRemoteListeners();
            }
        };

        FirebaseAuth.getInstance()
                .addAuthStateListener(
                        authStateListener
                );
    }

    private void attachRemoteListeners(
            String uid
    ) {

        if (remoteLimitsListener != null) {
            return;
        }

        Log.d(
                TAG,
                "Attaching real-time listeners for UID: "
                        + uid
        );

        FirebaseDatabase.getInstance()
                .getReference("users")
                .child(uid)
                .child("app_categories")

                .addValueEventListener(
                        new ValueEventListener() {

                            @Override
                            public void onDataChange(
                                    DataSnapshot snapshot
                            ) {

                                appCategories.clear();

                                for (DataSnapshot ds
                                        : snapshot.getChildren()) {

                                    appCategories.put(
                                            ds.getKey(),
                                            ds.getValue(
                                                    String.class
                                            )
                                    );
                                }

                                checkAppUsageAndSync();
                            }

                            @Override
                            public void onCancelled(
                                    DatabaseError error
                            ) {
                            }
                        });

        remoteLimitsListener =
                firestore.collection("users")
                        .document(uid)

                        .addSnapshotListener(
                                MetadataChanges.INCLUDE,
                                (snapshot, e) -> {

                                    if (e != null) {

                                        Log.e(
                                                TAG,
                                                "Firestore listen failed",
                                                e
                                        );

                                        return;
                                    }

                                    if (snapshot != null
                                            && snapshot.exists()) {

                                        Object limitsObj =
                                                snapshot.get(
                                                        "remoteAppLimits"
                                                );

                                        if (limitsObj instanceof Map) {

                                            Map<String, Object> map =
                                                    (Map<String, Object>)
                                                            limitsObj;

                                            saveLimitsLocally(map);

                                            remoteLimits.clear();

                                            for (Map.Entry<String, Object>
                                                    entry
                                                    : map.entrySet()) {

                                                if (entry.getValue()
                                                        instanceof Number) {

                                                    String pkg =
                                                            entry.getKey()
                                                                    .replace(
                                                                            "_",
                                                                            "."
                                                                    );

                                                    remoteLimits.put(
                                                            pkg,
                                                            ((Number)
                                                                    entry.getValue())
                                                                    .longValue()
                                                    );
                                                }
                                            }

                                            Log.d(
                                                    TAG,
                                                    "Remote limits updated instantly. Count: "
                                                            + remoteLimits.size()
                                            );

                                            checkAppUsageAndSync();
                                        }
                                    }
                                });
    }

    private void saveLimitsLocally(
            Map<String, Object> limits
    ) {

        SharedPreferences.Editor editor =
                remotePrefs.edit();

        editor.clear();

        if (limits != null) {

            for (Map.Entry<String, Object>
                    entry
                    : limits.entrySet()) {

                if (entry.getValue()
                        instanceof Number) {

                    editor.putLong(
                            entry.getKey(),
                            ((Number)
                                    entry.getValue())
                                    .longValue()
                    );
                }
            }
        }

        editor.commit();
    }

    private void loadCachedLimits() {

        Map<String, ?> all =
                remotePrefs.getAll();

        remoteLimits.clear();

        for (Map.Entry<String, ?> entry
                : all.entrySet()) {

            if (entry.getValue()
                    instanceof Long) {

                String pkg =
                        entry.getKey()
                                .replace("_", ".");

                remoteLimits.put(
                        pkg,
                        (Long) entry.getValue()
                );
            }
        }

        Log.d(
                TAG,
                "Loaded cached limits: "
                        + remoteLimits.size()
        );
    }

    private void detachRemoteListeners() {

        if (remoteLimitsListener != null) {

            remoteLimitsListener.remove();

            remoteLimitsListener = null;
        }
    }

    @Override
    public int onStartCommand(
            Intent intent,
            int flags,
            int startId
    ) {

        handler.removeCallbacks(
                checkUsageRunnable
        );

        handler.post(
                checkUsageRunnable
        );

        return START_STICKY;
    }

    private Runnable checkUsageRunnable =
            new Runnable() {

                @Override
                public void run() {

                    checkAppUsageAndSync();

                    handler.postDelayed(
                            this,
                            CHECK_INTERVAL
                    );
                }
            };

    private void checkAppUsageAndSync() {

        new Thread(() -> {

            UsageStatsManager usm =
                    (UsageStatsManager)
                            getSystemService(
                                    Context.USAGE_STATS_SERVICE
                            );

            PackageManager pm =
                    getPackageManager();

            Calendar cal =
                    Calendar.getInstance();

            cal.set(
                    Calendar.HOUR_OF_DAY,
                    0
            );

            cal.set(
                    Calendar.MINUTE,
                    0
            );

            cal.set(
                    Calendar.SECOND,
                    0
            );

            long startTime =
                    cal.getTimeInMillis();

            long endTime =
                    System.currentTimeMillis();

            Map<String, UsageStats> stats =
                    usm.queryAndAggregateUsageStats(
                            startTime,
                            endTime
                    );

            String foregroundApp =
                    getForegroundApp(stats);

            long dist = 0;
            long prod = 0;
            long other = 0;

            List<Map<String, Object>>
                    details =
                    new ArrayList<>();

            for (PackageInfo info
                    : pm.getInstalledPackages(0)) {

                if (pm.getLaunchIntentForPackage(
                        info.packageName
                ) == null) {
                    continue;
                }

                String pkg =
                        info.packageName;

                long time =
                        stats.containsKey(pkg)
                                ? stats.get(pkg)
                                .getTotalTimeInForeground()
                                : 0;

                if (pkg.equals(
                        foregroundApp
                )) {

                    Long rLimit =
                            remoteLimits.get(pkg);

                    if (rLimit != null
                            && time / 60000
                            >= rLimit) {

                        Log.d(
                                TAG,
                                "Blocking app due to remote limit: "
                                        + pkg
                        );

                        blockApp(pkg);
                    }

                    AppLimit lLimit =
                            appLimitDao
                                    .getLimitByPackage(
                                            pkg
                                    );

                    if (lLimit != null
                            && lLimit.isEnabled()
                            && time / 60000
                            >= lLimit
                            .getDailyLimitMinutes()) {

                        blockApp(pkg);
                    }
                }

                if (time > 0) {

                    String cat =
                            appCategories.getOrDefault(
                                    pkg.replace(".", "_"),
                                    "others"
                            );

                    if ("ignore".equals(cat)) {
                        continue;
                    }

                    Map<String, Object> detail =
                            new HashMap<>();

                    detail.put(
                            "packageName",
                            pkg
                    );

                    detail.put(
                            "appName",
                            info.applicationInfo
                                    .loadLabel(pm)
                                    .toString()
                    );

                    detail.put(
                            "usageTime",
                            time
                    );

                    detail.put(
                            "category",
                            cat
                    );

                    details.add(detail);

                    if ("distracting".equals(cat)) {
                        dist += time;
                    } else if ("productive".equals(cat)) {
                        prod += time;
                    } else {
                        other += time;
                    }
                }
            }

            syncToCloud(
                    dist,
                    prod,
                    other,
                    details
            );

        }).start();
    }

    private void syncToCloud(
            long dist,
            long prod,
            long other,
            List<Map<String, Object>> details
    ) {

        FirebaseUser user =
                FirebaseAuth.getInstance()
                        .getCurrentUser();

        if (user == null) {
            return;
        }

        Map<String, Object> data =
                new HashMap<>();

        data.put(
                "distractingMillis",
                dist
        );

        data.put(
                "productiveMillis",
                prod
        );

        data.put(
                "otherMillis",
                other
        );

        data.put(
                "detailedList",
                details
        );

        data.put(
                "lastUpdated",
                System.currentTimeMillis()
        );

        firestore.collection("users")
                .document(user.getUid())
                .update(
                        "currentUsage",
                        data
                );
    }

    private String getForegroundApp(
            Map<String, UsageStats> stats
    ) {

        String fg = "";

        long last = 0;

        for (UsageStats s
                : stats.values()) {

            if (s.getLastTimeUsed()
                    > last) {

                fg =
                        s.getPackageName();

                last =
                        s.getLastTimeUsed();
            }
        }

        return fg;
    }

    private void blockApp(
            String packageName
    ) {

        Intent intent =
                new Intent(
                        this,
                        LimitExceededActivity.class
                );

        intent.putExtra(
                "PACKAGE_NAME",
                packageName
        );

        intent.addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TOP
        );

        startActivity(intent);
    }

    private Notification getNotification(
            String text
    ) {

        return new NotificationCompat.Builder(
                this,
                CHANNEL_ID
        )

                .setContentTitle(
                        "Reboost Protection"
                )

                .setContentText(text)

                .setSmallIcon(
                        R.drawable.reboot_icon
                )

                .setPriority(
                        NotificationCompat.PRIORITY_LOW
                )

                .build();
    }

    private void createNotificationChannel() {

        if (Build.VERSION.SDK_INT >= 26) {

            NotificationChannel sc =
                    new NotificationChannel(
                            CHANNEL_ID,
                            "App Limit Service",
                            NotificationManager.IMPORTANCE_LOW
                    );

            NotificationManager nm =
                    getSystemService(
                            NotificationManager.class
                    );

            if (nm != null) {
                nm.createNotificationChannel(sc);
            }
        }
    }

    @Override
    public void onDestroy() {

        handler.removeCallbacks(
                checkUsageRunnable
        );

        if (authStateListener != null) {

            FirebaseAuth.getInstance()
                    .removeAuthStateListener(
                            authStateListener
                    );
        }

        detachRemoteListeners();

        unregisterReceiver(syncReceiver);

        super.onDestroy();
    }

    @Nullable
    @Override
    public IBinder onBind(
            Intent intent
    ) {
        return null;
    }
}