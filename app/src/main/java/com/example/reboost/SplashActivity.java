package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

public class SplashActivity extends AppCompatActivity {

    private static final String TAG = "SplashActivity";

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_splash);

        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        SharedPreferences prefs = getSharedPreferences("APP_PREF", MODE_PRIVATE);
        boolean onboardingDone = prefs.getBoolean("onboarding_done", false);

        if (!onboardingDone) {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                startActivity(new Intent(SplashActivity.this, OnboardingActivity.class));
                finish();
            }, 1000);
            return;
        }

        if (user != null) {
            String cachedRole = prefs.getString("user_role", "");
            if (!cachedRole.isEmpty()) {
                redirectBasedOnRole(cachedRole);
            } else {
                // User logged in but role not cached (e.g., first launch on new device)
                // Fetch it once and cache it
                fetchRoleAndRedirect(user.getUid());
            }
        } else {
            new Handler(Looper.getMainLooper()).postDelayed(() -> {
                startActivity(new Intent(SplashActivity.this, LoginActivity.class));
                finish();
            }, 800);
        }
    }

    private void fetchRoleAndRedirect(String uid) {
        FirebaseFirestore.getInstance().collection("users").document(uid).get()
                .addOnSuccessListener(documentSnapshot -> {
                    String role = "child"; // Default
                    if (documentSnapshot.exists()) {
                        String r = documentSnapshot.getString("role");
                        if (r != null) role = r;
                    }
                    
                    // Cache it
                    getSharedPreferences("APP_PREF", MODE_PRIVATE).edit()
                            .putString("user_role", role)
                            .apply();
                            
                    redirectBasedOnRole(role);
                })
                .addOnFailureListener(e -> {
                    Log.e(TAG, "Failed to fetch role", e);
                    // Fallback to MainActivity
                    startActivity(new Intent(this, MainActivity.class));
                    finish();
                });
    }

    private void redirectBasedOnRole(String role) {
        Intent intent;
        if ("parent".equalsIgnoreCase(role)) {
            intent = new Intent(this, ParentDashboardActivity.class);
        } else if ("child".equalsIgnoreCase(role)) {
            intent = new Intent(this, ChildDashboardActivity.class);
        } else {
            intent = new Intent(this, MainActivity.class);
        }
        startActivity(intent);
        finish();
    }
}