package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

public class LimitExceededActivity extends AppCompatActivity {
    private TextInputEditText pinInput;
    private TextInputLayout pinLayout;
    private Button btnEmergency, btnGoHome;
    private LinearLayout breathContainer;
    private TextView tvBreathTimer;
    private String packageName;
    private SharedPreferences prefs;

    private static final String PREFS_NAME = "EmergencyPrefs";
    private static final String KEY_EMERGENCY_COUNT = "emergency_count";
    private static final String KEY_UNBLOCK_UNTIL = "unblock_until_";

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.limit_exceeded_activity);

        packageName = getIntent().getStringExtra("PACKAGE_NAME");
        prefs = getSharedPreferences(PREFS_NAME, MODE_PRIVATE);

        pinInput = findViewById(R.id.pin_input);
        pinLayout = findViewById(R.id.pin_layout);
        btnEmergency = findViewById(R.id.btn_emergency);
        btnGoHome = findViewById(R.id.btn_go_home);
        breathContainer = findViewById(R.id.breath_container);
        tvBreathTimer = findViewById(R.id.tv_breath_timer);

        updateEmergencyButtonText();

        btnEmergency.setOnClickListener(v -> handleEmergencyClick());
        btnGoHome.setOnClickListener(v -> exitApp());
    }

    private void updateEmergencyButtonText() {
        int count = prefs.getInt(KEY_EMERGENCY_COUNT, 5);
        btnEmergency.setText("Emergency Use (" + count + " left)");
        if (count <= 0) {
            btnEmergency.setEnabled(false);
            btnEmergency.setAlpha(0.5f);
        }
    }

    private void handleEmergencyClick() {
        String pin = pinInput.getText().toString();
        // Default PIN for demonstration
        if ("1234".equals(pin)) {
            startBreathingExercise();
        } else {
            Toast.makeText(this, "Incorrect PIN", Toast.LENGTH_SHORT).show();
        }
    }

    private void startBreathingExercise() {
        pinLayout.setVisibility(View.GONE);
        btnEmergency.setVisibility(View.GONE);
        btnGoHome.setVisibility(View.GONE);
        breathContainer.setVisibility(View.VISIBLE);

        new CountDownTimer(6000, 1000) {
            @Override
            public void onTick(long millisUntilFinished) {
                tvBreathTimer.setText(String.valueOf(millisUntilFinished / 1000));
            }

            @Override
            public void onFinish() {
                grantEmergencyAccess();
            }
        }.start();
    }

    private void grantEmergencyAccess() {
        int count = prefs.getInt(KEY_EMERGENCY_COUNT, 5);
        if (count > 0) {
            prefs.edit().putInt(KEY_EMERGENCY_COUNT, count - 1).apply();
            
            // Set unblock timestamp for this specific app (current time + 2 minutes)
            long unblockUntil = System.currentTimeMillis() + (2 * 60 * 1000);
            prefs.edit().putLong(KEY_UNBLOCK_UNTIL + packageName, unblockUntil).apply();
            
            Toast.makeText(this, "Access granted for 2 minutes", Toast.LENGTH_LONG).show();
            finish();
        }
    }

    private void exitApp() {
        Intent intent = new Intent(Intent.ACTION_MAIN);
        intent.addCategory(Intent.CATEGORY_HOME);
        intent.setFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        startActivity(intent);
        finish();
    }

    @Override
    public void onBackPressed() {
        exitApp();
    }
}
