package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.util.Log;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Random;

public class ChildDashboardActivity
        extends AppCompatActivity {

    private static final String TAG =
            "ChildDashboard";

    private TextView tvLinkingCode,
            tvLinkedStatus;

    private Button btnGoToMain,
            btnLogoutChild;

    private FirebaseFirestore db;

    private FirebaseAuth mAuth;

    private String userId;

    private ListenerRegistration statusListener;

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_child_dashboard
        );

        tvLinkingCode =
                findViewById(
                        R.id.tvLinkingCode
                );

        tvLinkedStatus =
                findViewById(
                        R.id.tvLinkedStatus
                );

        btnGoToMain =
                findViewById(
                        R.id.btnGoToMain
                );

        btnLogoutChild =
                findViewById(
                        R.id.btnLogoutChild
                );

        db =
                FirebaseFirestore.getInstance();

        mAuth =
                FirebaseAuth.getInstance();

        FirebaseUser user =
                mAuth.getCurrentUser();

        if (user != null) {

            userId =
                    user.getUid();

            // FORCE GLOBAL SYNC
            sendBroadcast(
                    new Intent(
                            SyncConstants.ACTION_FORCE_SYNC
                    )
            );

            verifyRoleAndRedirect();

            checkOrGenerateCode();

            listenToLinkStatus();

            // IMPORTANT:
            // Prevent Android from sleeping services
            requestBatteryOptimizationDisable();

        } else {

            goToLogin();
        }

        btnGoToMain.setOnClickListener(v -> {

            Intent intent =
                    new Intent(
                            this,
                            MainActivity.class
                    );

            intent.putExtra(
                    "USER_ROLE",
                    "child"
            );

            startActivity(intent);
        });

        btnLogoutChild.setOnClickListener(
                v -> logoutChild()
        );
    }

    private void verifyRoleAndRedirect() {

        db.collection("users")
                .document(userId)

                .get()

                .addOnSuccessListener(doc -> {

                    if (doc.exists()) {

                        String role =
                                doc.getString(
                                        "role"
                                );

                        if ("parent".equalsIgnoreCase(
                                role
                        )) {

                            getSharedPreferences(
                                    "APP_PREF",
                                    MODE_PRIVATE
                            )

                                    .edit()

                                    .putString(
                                            "user_role",
                                            "parent"
                                    )

                                    .commit();

                            // FORCE GLOBAL SYNC
                            sendBroadcast(
                                    new Intent(
                                            SyncConstants.ACTION_FORCE_SYNC
                                    )
                            );

                            startActivity(
                                    new Intent(
                                            this,
                                            ParentDashboardActivity.class
                                    )
                            );

                            finish();
                        }
                    }
                });
    }

    private void logoutChild() {

        mAuth.signOut();

        SharedPreferences prefs =
                getSharedPreferences(
                        "APP_PREF",
                        MODE_PRIVATE
                );

        prefs.edit()

                .remove("user_role")

                .remove("parent_id")

                .commit();

        // FORCE GLOBAL SYNC
        sendBroadcast(
                new Intent(
                        SyncConstants.ACTION_FORCE_SYNC
                )
        );

        goToLogin();
    }

    private void goToLogin() {

        Intent intent =
                new Intent(
                        this,
                        LoginActivity.class
                );

        intent.setFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK
                        | Intent.FLAG_ACTIVITY_CLEAR_TASK
        );

        startActivity(intent);

        finish();
    }

    // IMPORTANT:
    // Ask Android to ignore battery optimization
    private void requestBatteryOptimizationDisable() {

        PowerManager pm =
                (PowerManager)
                        getSystemService(
                                POWER_SERVICE
                        );

        String packageName =
                getPackageName();

        if (pm != null
                && !pm.isIgnoringBatteryOptimizations(
                packageName
        )) {

            try {

                Intent intent =
                        new Intent(
                                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS
                        );

                intent.setData(
                        Uri.parse(
                                "package:" + packageName
                        )
                );

                startActivity(intent);

            } catch (Exception e) {

                Log.e(
                        TAG,
                        "Battery optimization request failed",
                        e
                );
            }
        }
    }

    private void checkOrGenerateCode() {

        db.collection("users")
                .document(userId)

                .get()

                .addOnSuccessListener(
                        documentSnapshot -> {

                            if (documentSnapshot.exists()) {

                                String code =
                                        documentSnapshot.getString(
                                                "linkingCode"
                                        );

                                if (code == null) {

                                    code =
                                            generateRandomCode();

                                    db.collection("users")
                                            .document(userId)

                                            .update(
                                                    "linkingCode",
                                                    code
                                            );
                                }

                                tvLinkingCode.setText(code);
                            }
                        });
    }

    private void listenToLinkStatus() {

        statusListener =
                db.collection("users")
                        .document(userId)

                        .addSnapshotListener(
                                (snapshot, e) -> {

                                    if (e != null) {

                                        Log.e(
                                                TAG,
                                                "Link status listener failed",
                                                e
                                        );

                                        return;
                                    }

                                    if (snapshot != null
                                            && snapshot.exists()) {

                                        String parentId =
                                                snapshot.getString(
                                                        "parentId"
                                                );

                                        if (parentId != null) {

                                            // IMPORTANT:
                                            // Save instantly for services
                                            getSharedPreferences(
                                                    "APP_PREF",
                                                    MODE_PRIVATE
                                            )

                                                    .edit()

                                                    .putString(
                                                            "parent_id",
                                                            parentId
                                                    )

                                                    .commit();

                                            // FORCE IMMEDIATE RULE REFRESH
                                            sendBroadcast(
                                                    new Intent(
                                                            SyncConstants.ACTION_FORCE_SYNC
                                                    )
                                            );

                                            Log.d(
                                                    TAG,
                                                    "Parent linked instantly: "
                                                            + parentId
                                            );

                                            tvLinkedStatus.setText(
                                                    "Status: Linked to Parent ("
                                                            + parentId.substring(0, 5)
                                                            + "...)"
                                            );

                                            tvLinkedStatus.setTextColor(
                                                    getResources().getColor(
                                                            android.R.color.holo_green_light
                                                    )
                                            );

                                        } else {

                                            // Remove cached parent ID instantly
                                            getSharedPreferences(
                                                    "APP_PREF",
                                                    MODE_PRIVATE
                                            )

                                                    .edit()

                                                    .remove("parent_id")

                                                    .commit();

                                            // FORCE SYNC AGAIN
                                            sendBroadcast(
                                                    new Intent(
                                                            SyncConstants.ACTION_FORCE_SYNC
                                                    )
                                            );

                                            Log.d(
                                                    TAG,
                                                    "Parent unlinked"
                                            );

                                            tvLinkedStatus.setText(
                                                    "Status: Not Linked"
                                            );

                                            tvLinkedStatus.setTextColor(
                                                    getResources().getColor(
                                                            android.R.color.holo_red_light
                                                    )
                                            );
                                        }
                                    }
                                });
    }

    private String generateRandomCode() {

        Random r =
                new Random();

        int n =
                100000 + r.nextInt(900000);

        return String.valueOf(n);
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (statusListener != null) {

            statusListener.remove();
        }
    }
}