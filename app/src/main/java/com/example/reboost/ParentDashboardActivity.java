package com.example.reboost;

import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;

import java.util.Map;

public class ParentDashboardActivity
        extends AppCompatActivity {

    private static final String TAG =
            "ParentDashboard";

    private TextView tvWelcomeParent,
            tvTotalUsage,
            tvDistractingTime,
            tvProductiveTime,
            tvOtherTime;

    private EditText etLinkCode;

    private Button btnLinkChild,
            btnLogoutParent,
            btnManageChildApps,
            btnViewChildForest;

    private LinearLayout layoutMonitoring;

    private CustomDonutView donutView;

    private SwitchMaterial switchBlockShortsRemote,
            switchStrictModeRemote;

    private FirebaseFirestore db;

    private FirebaseAuth mAuth;

    private String userId;

    private String linkedChildId;

    private ListenerRegistration childUsageListener,
            remoteSettingsListener;

    private boolean isUpdatingRemote =
            false;

    @Override
    protected void onCreate(
            Bundle savedInstanceState
    ) {

        super.onCreate(savedInstanceState);

        setContentView(
                R.layout.activity_parent_dashboard
        );

        db =
                FirebaseFirestore.getInstance();

        mAuth =
                FirebaseAuth.getInstance();

        FirebaseUser user =
                mAuth.getCurrentUser();

        initViews();

        if (user != null) {

            userId =
                    user.getUid();

            // FORCE GLOBAL SYNC
            sendBroadcast(
                    new Intent(
                            SyncConstants.ACTION_FORCE_SYNC
                    )
            );

            checkLinkedChild();
        }

        btnLinkChild.setOnClickListener(
                v -> linkChildAccount()
        );

        btnManageChildApps.setOnClickListener(
                v -> openChildDetails()
        );

        donutView.setOnClickListener(
                v -> openChildDetails()
        );

        btnViewChildForest.setOnClickListener(
                v -> {

                    if (linkedChildId != null) {

                        Intent intent =
                                new Intent(
                                        this,
                                        ForestActivity.class
                                );

                        intent.putExtra(
                                "TARGET_USER_ID",
                                linkedChildId
                        );

                        startActivity(intent);

                    } else {

                        Toast.makeText(
                                this,
                                "No child linked yet",
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                });

        btnLogoutParent.setOnClickListener(
                v -> logoutUser()
        );

        setupRemoteControls();
    }

    private void logoutUser() {

        mAuth.signOut();

        getSharedPreferences(
                "APP_PREF",
                MODE_PRIVATE
        )

                .edit()

                .remove("user_role")

                .commit();

        // FORCE GLOBAL SYNC
        sendBroadcast(
                new Intent(
                        SyncConstants.ACTION_FORCE_SYNC
                )
        );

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

    private void setupRemoteControls() {

        switchBlockShortsRemote
                .setOnCheckedChangeListener(
                        (buttonView, isChecked) -> {

                            if (isUpdatingRemote) {
                                return;
                            }

                            updateChildSetting(
                                    "shortsBlocked",
                                    isChecked
                            );
                        });

        switchStrictModeRemote
                .setOnCheckedChangeListener(
                        (buttonView, isChecked) -> {

                            if (isUpdatingRemote) {
                                return;
                            }

                            updateChildSetting(
                                    "strictMode",
                                    isChecked
                            );
                        });
    }

    private void updateChildSetting(
            String key,
            boolean value
    ) {

        if (linkedChildId == null) {

            Toast.makeText(
                    this,
                    "No child linked",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        Log.d(
                TAG,
                "Updating child setting -> "
                        + key
                        + " = "
                        + value
        );

        db.collection("users")
                .document(linkedChildId)

                .update(
                        key,
                        value
                )

                .addOnSuccessListener(aVoid -> {

                    Log.d(
                            TAG,
                            "Child setting synced instantly"
                    );

                    // FORCE GLOBAL RULE REFRESH
                    sendBroadcast(
                            new Intent(
                                    SyncConstants.ACTION_FORCE_SYNC
                            )
                    );

                    Toast.makeText(
                            this,
                            "Child settings synced",
                            Toast.LENGTH_SHORT
                    ).show();

                })

                .addOnFailureListener(e -> {

                    Log.e(
                            TAG,
                            "Sync failed",
                            e
                    );

                    Toast.makeText(
                            this,
                            "Sync failed",
                            Toast.LENGTH_SHORT
                    ).show();
                });
    }

    private void openChildDetails() {

        if (linkedChildId != null) {

            Intent intent =
                    new Intent(
                            this,
                            AppUsageActivity.class
                    );

            intent.putExtra(
                    "TARGET_USER_ID",
                    linkedChildId
            );

            startActivity(intent);

        } else {

            Toast.makeText(
                    this,
                    "No child linked yet",
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private void initViews() {

        tvWelcomeParent =
                findViewById(
                        R.id.tvWelcomeParent
                );

        etLinkCode =
                findViewById(
                        R.id.etLinkCode
                );

        btnLinkChild =
                findViewById(
                        R.id.btnLinkChild
                );

        btnLogoutParent =
                findViewById(
                        R.id.btnLogoutParent
                );

        layoutMonitoring =
                findViewById(
                        R.id.layoutMonitoring
                );

        btnViewChildForest =
                findViewById(
                        R.id.btnViewChildForest
                );

        donutView =
                findViewById(
                        R.id.donut_view
                );

        tvTotalUsage =
                findViewById(
                        R.id.tv_total_usage
                );

        tvDistractingTime =
                findViewById(
                        R.id.tv_distracting_time
                );

        tvProductiveTime =
                findViewById(
                        R.id.tv_productive_time
                );

        tvOtherTime =
                findViewById(
                        R.id.tv_other_time
                );

        btnManageChildApps =
                findViewById(
                        R.id.btnManageChildApps
                );

        switchBlockShortsRemote =
                findViewById(
                        R.id.switchBlockShortsRemote
                );

        switchStrictModeRemote =
                findViewById(
                        R.id.switchStrictModeRemote
                );
    }

    private void checkLinkedChild() {

        db.collection("users")
                .document(userId)

                .get()

                .addOnSuccessListener(
                        documentSnapshot -> {

                            if (documentSnapshot.exists()) {

                                linkedChildId =
                                        documentSnapshot.getString(
                                                "childId"
                                        );

                                String parentName =
                                        documentSnapshot.getString(
                                                "name"
                                        );

                                if (parentName != null) {

                                    tvWelcomeParent.setText(
                                            "Welcome, "
                                                    + parentName
                                    );
                                }

                                if (linkedChildId != null) {

                                    // SAVE LOCALLY FOR FAST ACCESS
                                    getSharedPreferences(
                                            "APP_PREF",
                                            MODE_PRIVATE
                                    )

                                            .edit()

                                            .putString(
                                                    "linked_child_id",
                                                    linkedChildId
                                            )

                                            .commit();

                                    // FORCE GLOBAL REFRESH
                                    sendBroadcast(
                                            new Intent(
                                                    SyncConstants.ACTION_FORCE_SYNC
                                            )
                                    );

                                    showMonitoringUI();

                                    syncRemoteControlSwitches();
                                }
                            }
                        });
    }

    private void syncRemoteControlSwitches() {

        if (linkedChildId == null) {
            return;
        }

        if (remoteSettingsListener != null) {

            remoteSettingsListener.remove();
        }

        remoteSettingsListener =
                db.collection("users")
                        .document(linkedChildId)

                        .addSnapshotListener(
                                (snapshot, e) -> {

                                    if (snapshot != null
                                            && snapshot.exists()) {

                                        isUpdatingRemote = true;

                                        Boolean shorts =
                                                snapshot.getBoolean(
                                                        "shortsBlocked"
                                                );

                                        Boolean strict =
                                                snapshot.getBoolean(
                                                        "strictMode"
                                                );

                                        if (shorts != null) {

                                            switchBlockShortsRemote
                                                    .setChecked(shorts);
                                        }

                                        if (strict != null) {

                                            switchStrictModeRemote
                                                    .setChecked(strict);
                                        }

                                        isUpdatingRemote = false;
                                    }
                                });
    }

    private void linkChildAccount() {

        String code =
                etLinkCode.getText()
                        .toString()
                        .trim();

        if (code.isEmpty()
                || code.length() != 6) {

            Toast.makeText(
                    this,
                    "Please enter a valid 6-digit code",
                    Toast.LENGTH_SHORT
            ).show();

            return;
        }

        db.collection("users")

                .whereEqualTo(
                        "role",
                        "child"
                )

                .whereEqualTo(
                        "linkingCode",
                        code
                )

                .get()

                .addOnSuccessListener(
                        queryDocumentSnapshots -> {

                            if (!queryDocumentSnapshots
                                    .isEmpty()) {

                                performLink(
                                        queryDocumentSnapshots
                                                .getDocuments()
                                                .get(0)
                                                .getId()
                                );

                            } else {

                                Toast.makeText(
                                        this,
                                        "Invalid Code!",
                                        Toast.LENGTH_LONG
                                ).show();
                            }
                        });
    }

    private void performLink(
            String childId
    ) {

        db.collection("users")
                .document(userId)

                .update(
                        "childId",
                        childId
                )

                .addOnSuccessListener(aVoid -> {

                    db.collection("users")
                            .document(childId)

                            .update(
                                    "parentId",
                                    userId
                            );

                    linkedChildId =
                            childId;

                    // SAVE LOCALLY
                    getSharedPreferences(
                            "APP_PREF",
                            MODE_PRIVATE
                    )

                            .edit()

                            .putString(
                                    "linked_child_id",
                                    childId
                            )

                            .commit();

                    // FORCE GLOBAL SYNC
                    sendBroadcast(
                            new Intent(
                                    SyncConstants.ACTION_FORCE_SYNC
                            )
                    );

                    Toast.makeText(
                            this,
                            "Link Successful!",
                            Toast.LENGTH_SHORT
                    ).show();

                    showMonitoringUI();

                    syncRemoteControlSwitches();
                });
    }

    private void showMonitoringUI() {

        View card =
                findViewById(
                        R.id.cardLinkChild
                );

        if (card != null) {

            card.setVisibility(
                    View.GONE
            );
        }

        layoutMonitoring.setVisibility(
                View.VISIBLE
        );

        listenToChildUsage();
    }

    private void listenToChildUsage() {

        if (linkedChildId == null) {
            return;
        }

        if (childUsageListener != null) {

            childUsageListener.remove();
        }

        childUsageListener =
                db.collection("users")
                        .document(linkedChildId)

                        .addSnapshotListener(
                                (snapshot, e) -> {

                                    if (snapshot != null
                                            && snapshot.exists()) {

                                        Object usageObj =
                                                snapshot.get(
                                                        "currentUsage"
                                                );

                                        if (usageObj instanceof Map) {

                                            @SuppressWarnings("unchecked")
                                            Map<String, Object> usage =
                                                    (Map<String, Object>)
                                                            usageObj;

                                            updateUI(usage);
                                        }
                                    }
                                });
    }

    private void updateUI(
            Map<String, Object> usage
    ) {

        long distracting =
                getLong(
                        usage,
                        "distractingMillis"
                );

        long productive =
                getLong(
                        usage,
                        "productiveMillis"
                );

        long other =
                getLong(
                        usage,
                        "otherMillis"
                );

        long total =
                distracting
                        + productive
                        + other;

        float pDist =
                total > 0
                        ? (float) distracting / total
                        : 0;

        float pProd =
                total > 0
                        ? (float) productive / total
                        : 0;

        float pOther =
                total > 0
                        ? (float) other / total
                        : 0;

        runOnUiThread(() -> {

            if (donutView != null) {

                donutView.setUsagePercentages(
                        pProd,
                        pDist,
                        pOther
                );
            }

            if (tvTotalUsage != null) {

                tvTotalUsage.setText(
                        formatMillis(total)
                );
            }

            if (tvDistractingTime != null) {

                tvDistractingTime.setText(
                        formatMillis(distracting)
                );
            }

            if (tvProductiveTime != null) {

                tvProductiveTime.setText(
                        formatMillis(productive)
                );
            }

            if (tvOtherTime != null) {

                tvOtherTime.setText(
                        formatMillis(other)
                );
            }
        });
    }

    private long getLong(
            Map<String, Object> map,
            String key
    ) {

        Object val =
                map.get(key);

        if (val instanceof Long) {

            return (Long) val;
        }

        if (val instanceof Integer) {

            return ((Integer) val)
                    .longValue();
        }

        return 0L;
    }

    private String formatMillis(
            long millis
    ) {

        long minutes =
                (millis / 60000) % 60;

        long hours =
                (millis / 3600000);

        return hours
                + "h "
                + minutes
                + "m";
    }

    @Override
    protected void onDestroy() {

        super.onDestroy();

        if (childUsageListener != null) {

            childUsageListener.remove();
        }

        if (remoteSettingsListener != null) {

            remoteSettingsListener.remove();
        }
    }
}