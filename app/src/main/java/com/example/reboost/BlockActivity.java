package com.example.reboost;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.drawable.Drawable;
import android.os.AsyncTask;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public class BlockActivity extends AppCompatActivity {

    private static final String TAG = "BlockActivity";
    private static final String PREFS_NAME = "BlockPrefs";
    public static final String KEY_YOUTUBE_BLOCKED = "youtube_shorts_blocked";
    public static final String KEY_INSTAGRAM_BLOCKED = "instagram_reels_blocked";
    public static final String KEY_YOUTUBE_UNBLOCKED_UNTIL = "youtube_unblocked_until";
    public static final String KEY_INSTAGRAM_UNBLOCKED_UNTIL = "instagram_unblocked_until";

    private SharedPreferences blockPrefs;
    private SwitchMaterial switchYouTubeShorts, switchInstagramReels;
    private TextView tvYouTubeShortsStatus, tvInstagramReelsStatus, tvAccessibilityStatus, tvNoLimits;
    private Button btnUnblockYouTubeShorts, btnUnblockInstagramReels, btnAddAppLimit;
    private CountDownTimer youtubeTimer, instagramTimer;
    private RecyclerView limitedAppsRecyclerView;
    private SwipeRefreshLayout swipeRefreshLayout;
    private AppDatabase db;
    
    private FirebaseFirestore firestore;
    private FirebaseAuth mAuth;
    private ListenerRegistration settingsListener;
    private boolean isStrictModeActive = false;
    private boolean isSyncingFromRemote = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_block);

        blockPrefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);
        db = AppDatabase.getDatabase(this);
        firestore = FirebaseFirestore.getInstance();
        mAuth = FirebaseAuth.getInstance();

        swipeRefreshLayout = findViewById(R.id.swipeRefreshLayout);
        tvAccessibilityStatus = findViewById(R.id.tv_accessibility_status);
        switchYouTubeShorts = findViewById(R.id.switch_youtube_shorts);
        tvYouTubeShortsStatus = findViewById(R.id.tv_youtube_shorts_status);
        btnUnblockYouTubeShorts = findViewById(R.id.btn_unblock_youtube_shorts);
        switchInstagramReels = findViewById(R.id.switch_instagram_reels);
        tvInstagramReelsStatus = findViewById(R.id.tv_instagram_reels_status);
        btnUnblockInstagramReels = findViewById(R.id.btn_unblock_instagram_reels);
        limitedAppsRecyclerView = findViewById(R.id.limited_apps_list);
        limitedAppsRecyclerView.setLayoutManager(new LinearLayoutManager(this));
        btnAddAppLimit = findViewById(R.id.btn_add_app_limit);
        tvNoLimits = findViewById(R.id.tv_no_limits);

        setupShortsBlocking();
        listenToRemoteSettings();

        swipeRefreshLayout.setOnRefreshListener(this::forceRefreshSettings);

        btnAddAppLimit.setOnClickListener(v -> {
            if (isStrictModeActive) {
                Toast.makeText(this, "Settings are locked by Parent", Toast.LENGTH_SHORT).show();
                return;
            }
            startActivity(new Intent(this, AppLimitActivity.class));
        });
        
        checkAccessibilityPermission();
    }

    private void forceRefreshSettings() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) {
            swipeRefreshLayout.setRefreshing(false);
            return;
        }

        Log.d(TAG, "Force refreshing rules from cloud...");
        firestore.collection("users").document(user.getUid()).get()
            .addOnCompleteListener(task -> {
                // Ensure spinner stops with a small delay to handle animation states
                new Handler(Looper.getMainLooper()).postDelayed(() -> {
                    if (swipeRefreshLayout != null) swipeRefreshLayout.setRefreshing(false);
                }, 500);
                
                if (task.isSuccessful() && task.getResult() != null) {
                    com.google.firebase.firestore.DocumentSnapshot snapshot = task.getResult();
                    if (snapshot.exists()) {
                        handleSnapshot(snapshot);
                        Toast.makeText(this, "Rules Synced", Toast.LENGTH_SHORT).show();
                    }
                } else {
                    Log.e(TAG, "Refresh failed", task.getException());
                    Toast.makeText(this, "Sync Failed: check network", Toast.LENGTH_SHORT).show();
                }
            });
    }

    private void listenToRemoteSettings() {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user == null) return;

        settingsListener = firestore.collection("users").document(user.getUid())
                .addSnapshotListener(MetadataChanges.INCLUDE, (snapshot, e) -> {
                    if (e != null || snapshot == null || !snapshot.exists()) return;
                    handleSnapshot(snapshot);
                });
    }

    private void handleSnapshot(com.google.firebase.firestore.DocumentSnapshot snapshot) {
        // Run all UI logic on Main Thread to prevent loop race conditions
        runOnUiThread(() -> {
            isSyncingFromRemote = true;
            try {
                Boolean remoteMaster = snapshot.getBoolean("shortsBlocked");
                Boolean remoteYT = snapshot.getBoolean("shortsBlocked");
                Boolean remoteIG = snapshot.getBoolean("shortsBlocked");
                Boolean remoteStrict = snapshot.getBoolean("strictMode");

                if (remoteStrict != null) {
                    isStrictModeActive = remoteStrict;
                    applyStrictModeUI(isStrictModeActive);
                }
                
                SharedPreferences.Editor editor = blockPrefs.edit();
                if (Boolean.TRUE.equals(remoteMaster)) {
                    editor.putBoolean(KEY_YOUTUBE_BLOCKED, true).putBoolean(KEY_INSTAGRAM_BLOCKED, true);
                } else {
                    if (remoteYT != null) editor.putBoolean(KEY_YOUTUBE_BLOCKED, remoteYT);
                    if (remoteIG != null) editor.putBoolean(KEY_INSTAGRAM_BLOCKED, remoteIG);
                }
                editor.commit(); 
                
                // Update UI Switches
                switchYouTubeShorts.setChecked(blockPrefs.getBoolean(KEY_YOUTUBE_BLOCKED, false));
                switchInstagramReels.setChecked(blockPrefs.getBoolean(KEY_INSTAGRAM_BLOCKED, false));
                
                updateYouTubeUI();
                updateInstagramUI();
                loadLimitedApps();
                
            } catch (Exception e) {
                Log.e(TAG, "Error parsing snapshot", e);
            } finally {
                isSyncingFromRemote = false;
            }
        });
    }

    private void applyStrictModeUI(boolean active) {
        switchYouTubeShorts.setEnabled(!active);
        switchInstagramReels.setEnabled(!active);
        btnUnblockYouTubeShorts.setEnabled(!active);
        btnUnblockInstagramReels.setEnabled(!active);
        btnAddAppLimit.setEnabled(!active);
        
        if (active) {
            tvAccessibilityStatus.setText("PARENTAL CONTROL: ACTIVE");
            tvAccessibilityStatus.setBackgroundColor(Color.parseColor("#311B92"));
            tvAccessibilityStatus.setTextColor(Color.WHITE);
        } else {
            updateAccessibilityStatus();
        }
    }

    @Override protected void onResume() { super.onResume(); updateAccessibilityStatus(); loadLimitedApps(); }

    private void checkAccessibilityPermission() {
        if (!isAccessibilityServiceEnabled()) {
            new AlertDialog.Builder(this).setTitle("Permission Required").setMessage("Accessibility Service is needed for Parental Rules to work.")
                    .setPositiveButton("Settings", (dialog, which) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).show();
        }
    }

    private void setupShortsBlocking() {
        switchYouTubeShorts.setOnCheckedChangeListener((v, isChecked) -> { 
            if (!isSyncingFromRemote && !isStrictModeActive) { 
                blockPrefs.edit().putBoolean(KEY_YOUTUBE_BLOCKED, isChecked).commit(); 
                updateYouTubeUI(); 
                updateFirestoreRule("shortsBlocked", isChecked);
            } 
        });
        switchInstagramReels.setOnCheckedChangeListener((v, isChecked) -> { 
            if (!isSyncingFromRemote && !isStrictModeActive) { 
                blockPrefs.edit().putBoolean(KEY_INSTAGRAM_BLOCKED, isChecked).commit(); 
                updateInstagramUI(); 
                updateFirestoreRule("shortsBlocked", isChecked);
            } 
        });
        btnUnblockYouTubeShorts.setOnClickListener(v -> { if (!isStrictModeActive) showDurationDialog(KEY_YOUTUBE_UNBLOCKED_UNTIL, this::updateYouTubeUI); });
        btnUnblockInstagramReels.setOnClickListener(v -> { if (!isStrictModeActive) showDurationDialog(KEY_INSTAGRAM_UNBLOCKED_UNTIL, this::updateInstagramUI); });
    }

    private void updateFirestoreRule(String key, boolean blocked) {
        FirebaseUser user = mAuth.getCurrentUser();
        if (user != null) {
            firestore.collection("users").document(user.getUid()).update(key, blocked);
        }
    }

    private void updateYouTubeUI() {
        boolean blocked = blockPrefs.getBoolean(KEY_YOUTUBE_BLOCKED, false);
        btnUnblockYouTubeShorts.setVisibility(blocked ? View.VISIBLE : View.GONE);
        tvYouTubeShortsStatus.setVisibility(blocked ? View.VISIBLE : View.GONE);
        if (blocked) startTimer(youtubeTimer, tvYouTubeShortsStatus, KEY_YOUTUBE_UNBLOCKED_UNTIL, "Shorts are blocked");
        else tvYouTubeShortsStatus.setText("Shorts blocking is OFF");
    }

    private void updateInstagramUI() {
        boolean blocked = blockPrefs.getBoolean(KEY_INSTAGRAM_BLOCKED, false);
        btnUnblockInstagramReels.setVisibility(blocked ? View.VISIBLE : View.GONE);
        tvInstagramReelsStatus.setVisibility(blocked ? View.VISIBLE : View.GONE);
        if (blocked) startTimer(instagramTimer, tvInstagramReelsStatus, KEY_INSTAGRAM_UNBLOCKED_UNTIL, "Reels are blocked");
        else tvInstagramReelsStatus.setText("Reels blocking is OFF");
    }

    private void startTimer(CountDownTimer timer, TextView statusView, String prefKey, String blockedText) {
        if (timer != null) timer.cancel();
        long remaining = blockPrefs.getLong(prefKey, 0) - System.currentTimeMillis();
        if (remaining > 0) {
            timer = new CountDownTimer(remaining, 1000) {
                @Override public void onTick(long m) { statusView.setText(String.format(Locale.getDefault(), "Unblocked for: %02d:%02d", m/60000, (m/1000)%60)); }
                @Override public void onFinish() { statusView.setText(blockedText); }
            }.start();
            if (prefKey.equals(KEY_YOUTUBE_UNBLOCKED_UNTIL)) youtubeTimer = timer; else instagramTimer = timer;
        } else { statusView.setText(blockedText); }
    }

    private void showDurationDialog(String prefKey, Runnable uiUpdater) {
        final CharSequence[] durations = {"5 min", "10 min", "30 min"};
        final long[] millis = {300000, 600000, 1800000};
        new AlertDialog.Builder(this).setTitle("Unblock for").setItems(durations, (d, i) -> {
            blockPrefs.edit().putLong(prefKey, System.currentTimeMillis() + millis[i]).commit();
            uiUpdater.run();
        }).show();
    }

    private void updateAccessibilityStatus() {
        if (isStrictModeActive) return;
        boolean active = isAccessibilityServiceEnabled();
        tvAccessibilityStatus.setText(active ? "Accessibility: ACTIVE" : "Accessibility: INACTIVE");
        tvAccessibilityStatus.setBackgroundColor(active ? Color.parseColor("#C8E6C9") : Color.parseColor("#FFCDD2"));
        tvAccessibilityStatus.setTextColor(active ? Color.parseColor("#388E3C") : Color.parseColor("#D32F2F"));
    }

    private boolean isAccessibilityServiceEnabled() {
        final String service = getPackageName() + "/" + FocusAccessibilityService.class.getCanonicalName();
        try {
            int enabled = Settings.Secure.getInt(getContentResolver(), Settings.Secure.ACCESSIBILITY_ENABLED);
            if (enabled == 1) {
                String setting = Settings.Secure.getString(getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
                return setting != null && setting.toLowerCase().contains(service.toLowerCase());
            }
        } catch (Exception e) {}
        return false;
    }

    private void loadLimitedApps() {
        new AsyncTask<Void, Void, List<AppLimitInfo>>() {
            @Override protected List<AppLimitInfo> doInBackground(Void... v) {
                List<AppLimitInfo> list = new ArrayList<>();
                PackageManager pm = getPackageManager();
                for (AppLimit limit : db.appLimitDao().getActiveLimits()) {
                    try {
                        ApplicationInfo app = pm.getApplicationInfo(limit.getPackageName(), 0);
                        list.add(new AppLimitInfo(limit.getPackageName(), (String)pm.getApplicationLabel(app), pm.getApplicationIcon(app), limit.getDailyLimitMinutes(), UsageUtils.getAppUsageTime(BlockActivity.this, limit.getPackageName()), false));
                    } catch (Exception e) {}
                }
                return list;
            }
            @Override protected void onPostExecute(List<AppLimitInfo> list) {
                tvNoLimits.setVisibility(list.isEmpty() ? View.VISIBLE : View.GONE);
                limitedAppsRecyclerView.setAdapter(new LimitedAppsAdapter(list));
            }
        }.execute();
    }

    static class AppLimitInfo {
        String pkg, name; Drawable icon; long limitMin, usageMs; boolean isRemote;
        AppLimitInfo(String p, String n, Drawable i, long l, long u, boolean r) { pkg=p; name=n; icon=i; limitMin=l; usageMs=u; isRemote=r; }
    }

    class LimitedAppsAdapter extends RecyclerView.Adapter<LimitedAppsAdapter.ViewHolder> {
        private List<AppLimitInfo> items;
        LimitedAppsAdapter(List<AppLimitInfo> items) { this.items = items; }
        @NonNull @Override public ViewHolder onCreateViewHolder(@NonNull ViewGroup p, int t) { return new ViewHolder(LayoutInflater.from(p.getContext()).inflate(R.layout.item_app_limit, p, false)); }
        @Override public void onBindViewHolder(@NonNull ViewHolder h, int p) {
            AppLimitInfo item = items.get(p);
            h.name.setText(item.name);
            h.icon.setImageDrawable(item.icon);
            h.usage.setText(String.format("Used: %d/%d min", item.usageMs/60000, item.limitMin));
            h.btnSet.setOnClickListener(v -> { if (!isStrictModeActive) showEditDialog(item); });
        }
        @Override public int getItemCount() { return items.size(); }
        class ViewHolder extends RecyclerView.ViewHolder {
            ImageView icon; TextView name, usage; Button btnSet;
            ViewHolder(View v) { super(v); icon=v.findViewById(R.id.app_icon); name=v.findViewById(R.id.app_name); usage=v.findViewById(R.id.usage_time); btnSet=v.findViewById(R.id.set_limit_btn); }
        }
    }

    private void showEditDialog(AppLimitInfo item) {
        EditText input = new EditText(this); input.setText(String.valueOf(item.limitMin)); input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER);
        new AlertDialog.Builder(this).setTitle("Edit Limit").setView(input).setPositiveButton("Update", (d, w) -> {
            new Thread(() -> { db.appLimitDao().insert(new AppLimit(item.pkg, Long.parseLong(input.getText().toString()), true)); runOnUiThread(this::loadLimitedApps); }).start();
        }).setNeutralButton("Delete", (d, w) -> { new Thread(() -> { db.appLimitDao().delete(item.pkg); runOnUiThread(this::loadLimitedApps); }).start(); }).show();
    }

    @Override protected void onDestroy() { super.onDestroy(); if (settingsListener != null) settingsListener.remove(); }
}
