package com.example.reboost;

import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.graphics.drawable.Drawable;
import android.media.MediaPlayer;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.Log;
import android.view.LayoutInflater;
import android.view.View;
import android.view.accessibility.AccessibilityManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.NumberPicker;
import android.widget.ProgressBar;
import android.widget.RadioButton;
import android.widget.RadioGroup;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.SetOptions;

import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class FocusActivity extends AppCompatActivity {

    private static final String TAG = "FocusActivity";
    private static final String DB_URL = "https://reboot-a4c2e-default-rtdb.firebaseio.com/";

    public enum Mode { TIMER, STOPWATCH, POMODORO }
    private Mode currentMode = Mode.TIMER;

    private TextView timerTextView, focusTimerLabel, totalFocusTimeTextView;
    private LinearLayout mainControlsLayout;
    private Button setButton, startPauseButton, resetButton, breakButton, endBreakButton, btnDebugComplete;
    private ProgressBar progressBar;

    private CountDownTimer timer, breakTimer;
    private long startTimeInMillis = 25 * 60 * 1000;
    private long timeLeftInMillis, mainTimerResumeTimeInMillis; 

    private Handler stopwatchHandler = new Handler(Looper.getMainLooper());
    private long timeInMilliseconds, timeSwapBuff, updatedTime, startTime;

    private boolean timerRunning, onBreak;
    
    private ArrayList<AppInfo> allowedApps = new ArrayList<>();
    private RecyclerView allowedAppsRecyclerView;
    private AllowedAppsAdapter allowedAppsAdapter;
    private MediaPlayer startSoundPlayer, endSoundPlayer;
    private AppDatabase db;
    private ExecutorService databaseExecutor;
    private String currentSessionLabel = "";
    private FirebaseFirestore firestore;
    private AlertDialog setDialog;

    private final ActivityResultLauncher<Intent> selectAppLauncher = registerForActivityResult(
            new ActivityResultContracts.StartActivityForResult(),
            result -> {
                if (result.getResultCode() == RESULT_OK && result.getData() != null) {
                    ArrayList<String> selectedPkgs = result.getData().getStringArrayListExtra("selectedPackages");
                    if (selectedPkgs != null) {
                        updateAllowedAppsList(selectedPkgs);
                        showSetDialog();
                    }
                }
            }
    );

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.focus_home);

        db = AppDatabase.getDatabase(this);
        firestore = FirebaseFirestore.getInstance();
        databaseExecutor = Executors.newSingleThreadExecutor();

        initViews();
        setupClickListeners();
        setupBackPressed();
        resetTimer();
        updateTotalFocusTime();
    }

    private void initViews() {
        timerTextView = findViewById(R.id.timerTextView);
        focusTimerLabel = findViewById(R.id.focusTimerLabel);
        totalFocusTimeTextView = findViewById(R.id.totalFocusTimeTextView);
        mainControlsLayout = findViewById(R.id.mainControlsLayout);
        setButton = findViewById(R.id.setButton);
        startPauseButton = findViewById(R.id.startPauseButton);
        resetButton = findViewById(R.id.resetButton);
        breakButton = findViewById(R.id.breakButton);
        endBreakButton = findViewById(R.id.endBreakButton);
        btnDebugComplete = findViewById(R.id.btnDebugComplete);
        progressBar = findViewById(R.id.progressBar);
        allowedAppsRecyclerView = findViewById(R.id.allowedAppsRecyclerView);

        allowedAppsRecyclerView.setLayoutManager(new LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false));
        allowedAppsAdapter = new AllowedAppsAdapter(this, allowedApps);
        allowedAppsRecyclerView.setAdapter(allowedAppsAdapter);

        startSoundPlayer = MediaPlayer.create(this, R.raw.focus_start_sound);
        endSoundPlayer = MediaPlayer.create(this, R.raw.focus_end_sound);
    }

    private void setupClickListeners() {
        setButton.setOnClickListener(v -> showSetDialog());
        startPauseButton.setOnClickListener(v -> {
            if (timerRunning) pauseTimer();
            else if (isAccessibilityServiceEnabled()) startTimer();
            else requestAccessibilityPermission();
        });
        resetButton.setOnClickListener(v -> resetTimerWithSave());
        breakButton.setOnClickListener(v -> showBreakConfirmationDialog());
        endBreakButton.setOnClickListener(v -> endBreak());
        
        if (btnDebugComplete != null) {
            btnDebugComplete.setOnClickListener(v -> saveSession(25 * 60 * 1000));
        }
    }

    private void showBreakConfirmationDialog() {
        new AlertDialog.Builder(this).setTitle("Take a Break?")
                .setMessage("Session will pause and blocking will stop.")
                .setPositiveButton("Break", (d, w) -> startBreak()).setNegativeButton("Cancel", null).show();
    }

    private void setupBackPressed() {
        getOnBackPressedDispatcher().addCallback(this, new OnBackPressedCallback(true) {
            @Override public void handleOnBackPressed() {
                if (timerRunning) Toast.makeText(FocusActivity.this, "Focus session active!", Toast.LENGTH_SHORT).show();
                else { setEnabled(false); finish(); }
            }
        });
    }

    private void saveSession(long duration) {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) {
            Toast.makeText(this, "Login required to save forest!", Toast.LENGTH_SHORT).show();
            return;
        }

        Calendar cal = Calendar.getInstance();
        String dateKey = cal.get(Calendar.YEAR) + "-" + (cal.get(Calendar.MONTH) + 1) + "-" + cal.get(Calendar.DAY_OF_MONTH);

        Map<String, Object> forestData = new HashMap<>();
        forestData.put("focusMillis", FieldValue.increment(duration));
        forestData.put("timestamp", FieldValue.serverTimestamp());

        firestore.collection("users").document(user.getUid())
                .collection("daily_forest").document(dateKey)
                .set(forestData, SetOptions.merge())
                .addOnSuccessListener(aVoid -> {
                    Log.d(TAG, "Firestore sync success");
                    Toast.makeText(this, "Forest Updated! 🌲", Toast.LENGTH_SHORT).show();
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Firestore sync failed", e);
                });

        final long finalDuration = duration;
        final String label = currentSessionLabel.isEmpty() ? "Unlabeled" : currentSessionLabel;
        DatabaseReference rtdbRef = FirebaseDatabase.getInstance(DB_URL).getReference("users").child(user.getUid()).child("sessions").child(dateKey);
        rtdbRef.push().setValue(new FocusSession(System.currentTimeMillis() - duration, finalDuration, label));

        if(databaseExecutor != null) databaseExecutor.execute(() -> {
            db.focusSessionDao().insert(new FocusSession(System.currentTimeMillis() - duration, finalDuration, label));
            runOnUiThread(this::updateTotalFocusTime);
        });
    }

    private void resetTimerWithSave() {
        long duration = (currentMode == Mode.STOPWATCH) ? updatedTime : (startTimeInMillis - timeLeftInMillis);
        if (duration > 1000) saveSession(duration);
        resetTimer();
    }

    private void resetTimer() {
        pauseTimer();
        if (breakTimer != null) breakTimer.cancel();
        onBreak = false;
        focusTimerLabel.setText(currentSessionLabel.isEmpty() ? "FOCUS TIMER" : currentSessionLabel);
        if (currentMode == Mode.STOPWATCH) {
            timeInMilliseconds = timeSwapBuff = updatedTime = startTime = 0L;
            progressBar.setVisibility(View.INVISIBLE);
        } else {
            timeLeftInMillis = startTimeInMillis;
            progressBar.setVisibility(View.VISIBLE);
        }
        allowedAppsRecyclerView.setVisibility(allowedApps.isEmpty() ? View.GONE : View.VISIBLE);
        updateTimerDisplay();
        updateUIState();
    }

    private void startTimer() {
        if (startSoundPlayer != null) startSoundPlayer.start();
        if (!allowedApps.isEmpty()) allowedAppsRecyclerView.setVisibility(View.VISIBLE);
        FocusAccessibilityService.activateFocusMode(getPackageNames(allowedApps), currentMode);
        if (currentMode == Mode.STOPWATCH) startStopwatch(); else startCountdown();
        timerRunning = true; updateUIState();
    }

    private void pauseTimer() {
        FocusAccessibilityService.deactivateFocusMode();
        if (currentMode == Mode.STOPWATCH) pauseStopwatch(); else pauseCountdown();
        timerRunning = false; updateUIState();
    }

    private void startBreak() {
        if (currentMode == Mode.STOPWATCH) pauseStopwatch(); else { pauseCountdown(); mainTimerResumeTimeInMillis = timeLeftInMillis; }
        FocusAccessibilityService.deactivateFocusMode();
        timerRunning = false; onBreak = true;
        focusTimerLabel.setText("BREAK TIME"); updateUIState();
        breakTimer = new CountDownTimer(5 * 60 * 1000, 1000) {
            @Override public void onTick(long m) { timeLeftInMillis = m; updateTimerDisplay(); }
            @Override public void onFinish() { if (currentMode == Mode.POMODORO) resumeMainSession(); else resetTimer(); }
        }.start();
    }

    private void endBreak() { if (breakTimer != null) breakTimer.cancel(); resumeMainSession(); }

    private void resumeMainSession() {
        onBreak = false; focusTimerLabel.setText(currentSessionLabel.isEmpty() ? "FOCUS TIMER" : currentSessionLabel);
        if (currentMode == Mode.TIMER || currentMode == Mode.POMODORO) timeLeftInMillis = mainTimerResumeTimeInMillis;
        startTimer();
    }

    private void updateUIState() {
        mainControlsLayout.setVisibility(onBreak ? View.GONE : View.VISIBLE);
        endBreakButton.setVisibility(onBreak ? View.VISIBLE : View.GONE);
        setButton.setVisibility(timerRunning ? View.GONE : View.VISIBLE);
        resetButton.setVisibility(timerRunning ? View.GONE : View.VISIBLE);
        startPauseButton.setText(timerRunning ? "Pause" : "Start");
        breakButton.setVisibility(timerRunning ? View.VISIBLE : View.GONE);
    }

    private void startCountdown() {
        timer = new CountDownTimer(timeLeftInMillis, 1000) {
            @Override public void onTick(long m) { timeLeftInMillis = m; updateTimerDisplay(); }
            @Override public void onFinish() { if (endSoundPlayer != null) endSoundPlayer.start(); saveSession(startTimeInMillis); if (currentMode == Mode.POMODORO) startBreak(); else resetTimer(); }
        }.start();
    }

    private void pauseCountdown() { if (timer != null) timer.cancel(); }
    private void startStopwatch() { startTime = System.currentTimeMillis(); stopwatchHandler.postDelayed(stopwatchRunnable, 0); }
    private void pauseStopwatch() { timeSwapBuff += timeInMilliseconds; stopwatchHandler.removeCallbacks(stopwatchRunnable); }

    private void updateTimerDisplay() {
        int h = (int) (timeLeftInMillis / 3600000);
        int m = (int) (timeLeftInMillis % 3600000) / 60000;
        int s = (int) (timeLeftInMillis % 60000) / 1000;
        
        String timeText;
        if (h > 0) {
            timeText = String.format(Locale.getDefault(), "%d:%02d:%02d", h, m, s);
        } else {
            timeText = String.format(Locale.getDefault(), "%02d:%02d", m, s);
        }
        timerTextView.setText(timeText);
        
        if(currentMode != Mode.STOPWATCH) progressBar.setProgress((int) (timeLeftInMillis * 100 / startTimeInMillis));
    }
    
    private Runnable stopwatchRunnable = new Runnable() {
        @Override public void run() {
            timeInMilliseconds = System.currentTimeMillis() - startTime;
            updatedTime = timeSwapBuff + timeInMilliseconds;
            timeLeftInMillis = updatedTime; updateTimerDisplay();
            stopwatchHandler.postDelayed(this, 0);
        }
    };
    
    private void updateTotalFocusTime() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;
        Calendar cal = Calendar.getInstance();
        String today = cal.get(Calendar.YEAR) + "-" + (cal.get(Calendar.MONTH) + 1) + "-" + cal.get(Calendar.DAY_OF_MONTH);
        FirebaseDatabase.getInstance(DB_URL).getReference("users").child(user.getUid()).child("sessions").child(today)
            .addValueEventListener(new com.google.firebase.database.ValueEventListener() {
                @Override public void onDataChange(com.google.firebase.database.DataSnapshot s) {
                    long total = 0;
                    for (com.google.firebase.database.DataSnapshot ds : s.getChildren()) {
                        Long d = ds.child("durationMillis").getValue(Long.class);
                        if (d != null) total += d;
                    }
                    final long finalT = total;
                    runOnUiThread(() -> {
                        String timeStr = (finalT/3600000) + "h " + (finalT%3600000/60000) + "m";
                        if (totalFocusTimeTextView != null) totalFocusTimeTextView.setText("Today's Focus: " + timeStr);
                    });
                }
                @Override public void onCancelled(com.google.firebase.database.DatabaseError e) {}
            });
    }

    private void updateAllowedAppsList(List<String> packageNames) {
        allowedApps.clear();
        PackageManager pm = getPackageManager();
        for (String pkg : packageNames) {
            try {
                ApplicationInfo ai = pm.getApplicationInfo(pkg, 0);
                allowedApps.add(new AppInfo(pm.getApplicationLabel(ai).toString(), 0, pkg));
            } catch (Exception e) {}
        }
        allowedAppsAdapter.notifyDataSetChanged();
        allowedAppsRecyclerView.setVisibility(allowedApps.isEmpty() ? View.GONE : View.VISIBLE);
    }

    private void showSetDialog() {
        if (setDialog != null && setDialog.isShowing()) return;

        AlertDialog.Builder builder = new AlertDialog.Builder(this);
        View dialogView = getLayoutInflater().inflate(R.layout.dialog_set_timer, null);
        final EditText labelEt = dialogView.findViewById(R.id.sessionLabelEditText);
        final RadioGroup modeRg = dialogView.findViewById(R.id.modeSelector);
        final NumberPicker hP = dialogView.findViewById(R.id.dialogHoursPicker);
        final NumberPicker mP = dialogView.findViewById(R.id.dialogMinutesPicker);
        final Button selectBtn = dialogView.findViewById(R.id.selectAppsButton);

        hP.setMinValue(0); hP.setMaxValue(23);
        mP.setMinValue(0); mP.setMaxValue(59);

        labelEt.setText(currentSessionLabel);
        hP.setValue((int) (startTimeInMillis / 3600000));
        mP.setValue((int) ((startTimeInMillis % 3600000) / 60000));

        selectBtn.setOnClickListener(v -> {
            currentSessionLabel = labelEt.getText().toString().trim();
            if (modeRg.getCheckedRadioButtonId() == R.id.radioTimer) {
                startTimeInMillis = (hP.getValue() * 3600L + mP.getValue() * 60L) * 1000;
            }
            if (setDialog != null) setDialog.dismiss();
            selectAppLauncher.launch(new Intent(this, SelectAppActivity.class));
        });

        builder.setView(dialogView).setPositiveButton("Set", (d, id) -> {
            currentSessionLabel = labelEt.getText().toString().trim();
            if (modeRg.getCheckedRadioButtonId() == R.id.radioTimer) {
                currentMode = Mode.TIMER; startTimeInMillis = (hP.getValue() * 3600L + mP.getValue() * 60L) * 1000;
            } else if (modeRg.getCheckedRadioButtonId() == R.id.radioPomodoro) {
                currentMode = Mode.POMODORO; startTimeInMillis = 25 * 60 * 1000;
            } else currentMode = Mode.STOPWATCH;
            resetTimer();
        }).setNegativeButton("Cancel", null);
        
        setDialog = builder.create();
        setDialog.show();
    }

    private ArrayList<String> getPackageNames(List<AppInfo> apps) {
        ArrayList<String> pkgs = new ArrayList<>();
        for (AppInfo a : apps) pkgs.add(a.getPackageName());
        return pkgs;
    }

    private boolean isAccessibilityServiceEnabled() {
        AccessibilityManager am = (AccessibilityManager) getSystemService(Context.ACCESSIBILITY_SERVICE);
        List<AccessibilityServiceInfo> list = am.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK);
        for (AccessibilityServiceInfo s : list) {
            if (s.getResolveInfo().serviceInfo.packageName.equals(getPackageName()) && s.getResolveInfo().serviceInfo.name.equals(FocusAccessibilityService.class.getName())) return true;
        }
        return false;
    }

    private void requestAccessibilityPermission() {
        new AlertDialog.Builder(this).setTitle("Permission Required").setMessage("Accessibility permissions are required to block apps.")
            .setPositiveButton("Go to Settings", (d, w) -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))).setNegativeButton("Cancel", null).show();
    }
}
