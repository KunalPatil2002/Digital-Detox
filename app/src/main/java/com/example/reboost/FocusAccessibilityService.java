package com.example.reboost;

import android.accessibilityservice.AccessibilityService;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.util.Log;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import android.widget.Toast;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.ListenerRegistration;
import com.google.firebase.firestore.MetadataChanges;

import java.util.ArrayList;
import java.util.List;

public class FocusAccessibilityService
        extends AccessibilityService {

    private static final String TAG =
            "FocusAccessibilitySvc";

    private static ArrayList<String> allowedApps =
            new ArrayList<>();

    private static boolean isFocusModeActive =
            false;

    private String launcherPackageName;

    private SharedPreferences blockPrefs;

    private long lastBlockTime = 0;

    private long lastScanTime = 0;

    private static final long SCAN_INTERVAL = 50;

    private FirebaseFirestore firestore;

    private ListenerRegistration remoteSettingsListener;

    private FirebaseAuth.AuthStateListener authStateListener;

    private String currentListenerUid = null;

    // GLOBAL FORCE SYNC RECEIVER
    private final BroadcastReceiver syncReceiver =
            new BroadcastReceiver() {

                @Override
                public void onReceive(
                        Context context,
                        Intent intent
                ) {

                    Log.d(
                            TAG,
                            "FORCE SYNC RECEIVED"
                    );

                    FirebaseUser user =
                            FirebaseAuth.getInstance()
                                    .getCurrentUser();

                    if (user != null) {

                        listenToRemoteSettings(
                                user.getUid()
                        );
                    }
                }
            };

    @Override
    protected void onServiceConnected() {

        super.onServiceConnected();

        Log.d(
                TAG,
                "ACCESSIBILITY CONNECTED"
        );

        blockPrefs =
                getSharedPreferences(
                        "BlockPrefs",
                        Context.MODE_PRIVATE
                );

        firestore =
                FirebaseFirestore.getInstance();

        updateLauncherPackageName();

        // REGISTER FORCE SYNC RECEIVER
        registerReceiver(
                syncReceiver,
                new IntentFilter(
                        SyncConstants.ACTION_FORCE_SYNC
                ),
                Context.RECEIVER_NOT_EXPORTED
        );

        setupAuthListener();
    }

    private void setupAuthListener() {

        if (authStateListener != null) {
            return;
        }

        authStateListener = firebaseAuth -> {

            FirebaseUser user =
                    firebaseAuth.getCurrentUser();

            if (user != null) {

                if (currentListenerUid == null
                        || !currentListenerUid.equals(
                        user.getUid()
                )) {

                    listenToRemoteSettings(
                            user.getUid()
                    );
                }

            } else {

                detachListener();
            }
        };

        FirebaseAuth.getInstance()
                .addAuthStateListener(
                        authStateListener
                );
    }

    private void listenToRemoteSettings(
            String uid
    ) {

        detachListener();

        currentListenerUid = uid;

        Log.d(
                TAG,
                "Attaching instant sync listener for UID: "
                        + uid
        );

        remoteSettingsListener =
                firestore.collection("users")
                        .document(uid)

                        .addSnapshotListener(
                                MetadataChanges.INCLUDE,
                                (snapshot, e) -> {

                                    if (e != null
                                            || snapshot == null
                                            || !snapshot.exists()) {
                                        return;
                                    }

                                    SharedPreferences.Editor editor =
                                            blockPrefs.edit();

                                    // MASTER SHORTS BLOCK
                                    if (snapshot.contains(
                                            "shortsBlocked"
                                    )) {

                                        editor.putBoolean(
                                                "remote_master_shorts",
                                                Boolean.TRUE.equals(
                                                        snapshot.getBoolean(
                                                                "shortsBlocked"
                                                        )
                                                )
                                        );
                                    }

                                    // YOUTUBE SHORTS
                                    if (snapshot.contains(
                                            "shortsBlocked"
                                    )) {

                                        editor.putBoolean(
                                                BlockActivity.KEY_YOUTUBE_BLOCKED,
                                                Boolean.TRUE.equals(
                                                        snapshot.getBoolean(
                                                                "shortsBlocked"
                                                        )
                                                )
                                        );
                                    }

                                    // INSTAGRAM REELS
                                    if (snapshot.contains(
                                            "shortsBlocked"
                                    )) {

                                        editor.putBoolean(
                                                BlockActivity.KEY_INSTAGRAM_BLOCKED,
                                                Boolean.TRUE.equals(
                                                        snapshot.getBoolean(
                                                                "shortsBlocked"
                                                        )
                                                )
                                        );
                                    }

                                    // STRICT MODE
                                    if (snapshot.contains(
                                            "strictMode"
                                    )) {

                                        editor.putBoolean(
                                                "strictMode",
                                                Boolean.TRUE.equals(
                                                        snapshot.getBoolean(
                                                                "strictMode"
                                                        )
                                                )
                                        );
                                    }

                                    // IMPORTANT:
                                    // commit() ensures instant visibility
                                    editor.commit();

                                    Log.d(
                                            TAG,
                                            "Rules refreshed instantly from Parent Dashboard"
                                    );
                                });
    }

    private void detachListener() {

        if (remoteSettingsListener != null) {

            remoteSettingsListener.remove();

            remoteSettingsListener = null;
        }

        currentListenerUid = null;
    }

    @Override
    public void onAccessibilityEvent(
            AccessibilityEvent event
    ) {

        if (event == null) {
            return;
        }

        Log.d(
                TAG,
                "EVENT RECEIVED"
        );

        if (currentListenerUid == null) {
            setupAuthListener();
        }

        CharSequence eventPkg =
                event.getPackageName();

        String eventPkgString =
                eventPkg != null
                        ? eventPkg.toString()
                        : "";

        if (eventPkgString.equals(
                "android"
        ) || eventPkgString.equals(
                "com.android.systemui"
        )) {
            return;
        }

        long currentTime =
                System.currentTimeMillis();

        if (currentTime - lastScanTime
                < SCAN_INTERVAL) {
            return;
        }

        lastScanTime = currentTime;

        AccessibilityNodeInfo rootNode =
                getRootInActiveWindow();

        if (rootNode == null) {
            return;
        }

        try {

            String packageName =
                    rootNode.getPackageName()
                            != null
                            ? rootNode
                            .getPackageName()
                            .toString()
                            : eventPkgString;

            // FOCUS MODE
            if (isFocusModeActive
                    && event.getEventType()
                    == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {

                if (!isAppAllowedDuringFocus(
                        packageName
                ) && !packageName.equals(
                        getPackageName()
                )) {

                    Intent intent =
                            new Intent(
                                    this,
                                    FocusActivity.class
                            );

                    intent.addFlags(
                            Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                                    | Intent.FLAG_ACTIVITY_NEW_TASK
                    );

                    intent.putExtra(
                            "show_warning",
                            true
                    );

                    startActivity(intent);
                }
            }

            // INSTAGRAM
            if (packageName.equals(
                    "com.instagram.android"
            )) {

                handleInstagramSurgicalBlockOptimized(
                        rootNode
                );

            }

            // YOUTUBE
            else if (packageName.equals(
                    "com.google.android.youtube"
            )) {

                handleYouTubeShortsBlocking(
                        rootNode
                );
            }

        } finally {

            rootNode.recycle();
        }
    }

    private boolean isAppAllowedDuringFocus(
            String pkg
    ) {

        if (pkg == null
                || pkg.isEmpty()) {
            return true;
        }

        if (pkg.equals(
                launcherPackageName
        )) {
            return false;
        }

        return allowedApps != null
                && allowedApps.contains(pkg);
    }

    private void handleInstagramSurgicalBlockOptimized(
            AccessibilityNodeInfo rootNode
    ) {

        boolean isBlocked =
                blockPrefs.getBoolean(
                        "remote_master_shorts",
                        false
                )

                        ||

                        blockPrefs.getBoolean(
                                BlockActivity.KEY_INSTAGRAM_BLOCKED,
                                false
                        );

        if (!isBlocked
                || isTemporarilyUnblocked(
                BlockActivity.KEY_INSTAGRAM_UNBLOCKED_UNTIL
        )) {
            return;
        }

        if (isInputFocused(rootNode)) {
            return;
        }

        if (nodeWithDescriptionContains(
                rootNode,
                "Reels"
        ) && nodeWithDescriptionContains(
                rootNode,
                "Audio by"
        )) {

            blockAction(
                    "Instagram Reels Blocked"
            );
        }
    }

    private void handleYouTubeShortsBlocking(
            AccessibilityNodeInfo rootNode
    ) {

        boolean isBlocked =
                blockPrefs.getBoolean(
                        "remote_master_shorts",
                        false
                )

                        ||

                        blockPrefs.getBoolean(
                                BlockActivity.KEY_YOUTUBE_BLOCKED,
                                false
                        );

        if (!isBlocked
                || isTemporarilyUnblocked(
                BlockActivity.KEY_YOUTUBE_UNBLOCKED_UNTIL
        )) {
            return;
        }

        List<AccessibilityNodeInfo> nodes =
                rootNode.findAccessibilityNodeInfosByText(
                        "Shorts"
                );

        if (nodes != null) {

            for (AccessibilityNodeInfo node
                    : nodes) {

                if (node.isSelected()) {

                    blockAction(
                            "Shorts Blocked"
                    );

                    recycle(nodes);

                    return;
                }
            }

            recycle(nodes);
        }

        if (nodeWithDescriptionContains(
                rootNode,
                "Dislike"
        ) && (

                nodeWithDescriptionContains(
                        rootNode,
                        "Comments"
                )

                        ||

                        nodeWithDescriptionContains(
                                rootNode,
                                "Remix"
                        )
        )) {

            blockAction(
                    "Shorts Blocked"
            );
        }
    }

    private void blockAction(
            String msg
    ) {

        if (System.currentTimeMillis()
                - lastBlockTime
                > 1500) {

            lastBlockTime =
                    System.currentTimeMillis();

            performGlobalAction(
                    GLOBAL_ACTION_BACK
            );

            Toast.makeText(
                    this,
                    msg,
                    Toast.LENGTH_SHORT
            ).show();
        }
    }

    private boolean isInputFocused(
            AccessibilityNodeInfo node
    ) {

        if (node == null) {
            return false;
        }

        if (node.isFocused()
                && node.getClassName() != null
                && node.getClassName()
                .toString()
                .contains("EditText")) {

            return true;
        }

        for (int i = 0;
             i < node.getChildCount();
             i++) {

            AccessibilityNodeInfo child =
                    node.getChild(i);

            if (isInputFocused(child)) {

                if (child != null) {
                    child.recycle();
                }

                return true;
            }

            if (child != null) {
                child.recycle();
            }
        }

        return false;
    }

    private boolean nodeWithDescriptionContains(
            AccessibilityNodeInfo node,
            String query
    ) {

        if (node == null) {
            return false;
        }

        CharSequence d =
                node.getContentDescription();

        if (d != null
                && d.toString()
                .toLowerCase()
                .contains(
                        query.toLowerCase()
                )) {

            return true;
        }

        for (int i = 0;
             i < node.getChildCount();
             i++) {

            AccessibilityNodeInfo child =
                    node.getChild(i);

            if (nodeWithDescriptionContains(
                    child,
                    query
            )) {

                if (child != null) {
                    child.recycle();
                }

                return true;
            }

            if (child != null) {
                child.recycle();
            }
        }

        return false;
    }

    private boolean isTemporarilyUnblocked(
            String key
    ) {

        return blockPrefs.getLong(
                key,
                0
        ) > System.currentTimeMillis();
    }

    private void recycle(
            List<AccessibilityNodeInfo> nodes
    ) {

        if (nodes != null) {

            for (AccessibilityNodeInfo n
                    : nodes) {

                if (n != null) {
                    n.recycle();
                }
            }
        }
    }

    @Override
    public void onInterrupt() {
    }

    private void updateLauncherPackageName() {

        Intent intent =
                new Intent(
                        Intent.ACTION_MAIN
                );

        intent.addCategory(
                Intent.CATEGORY_HOME
        );

        ResolveInfo resolveInfo =
                getPackageManager()
                        .resolveActivity(
                                intent,
                                PackageManager.MATCH_DEFAULT_ONLY
                        );

        if (resolveInfo != null) {

            launcherPackageName =
                    resolveInfo.activityInfo.packageName;
        }
    }

    public static void activateFocusMode(
            ArrayList<String> apps,
            FocusActivity.Mode mode
    ) {

        allowedApps = apps;

        isFocusModeActive = true;
    }

    public static void deactivateFocusMode() {

        isFocusModeActive = false;
    }

    @Override
    public void onDestroy() {

        if (authStateListener != null) {

            FirebaseAuth.getInstance()
                    .removeAuthStateListener(
                            authStateListener
                    );
        }

        unregisterReceiver(syncReceiver);

        detachListener();

        super.onDestroy();
    }
}