package com.example.reboost;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.provider.Settings;
import android.widget.Toast;

public class SleepModeReceiver extends BroadcastReceiver {

    public static final String ACTION_RESCHEDULE = "com.example.reboost.ACTION_RESCHEDULE";

    @Override
    public void onReceive(Context context, Intent intent) {
        boolean grayscaleOn = intent.getBooleanExtra("grayscale_on", false);
        setGrayscale(context, grayscaleOn);

        if (grayscaleOn) {
            Toast.makeText(context, "Sleep Mode is on.", Toast.LENGTH_LONG).show();
        }

        // Broadcast an intent to reschedule the next alarm
        Intent rescheduleIntent = new Intent(ACTION_RESCHEDULE);
        context.sendBroadcast(rescheduleIntent);
    }

    private void setGrayscale(Context context, boolean enabled) {
        try {
            // This is the secure setting that controls grayscale mode.
            Settings.Secure.putInt(context.getContentResolver(), "accessibility_display_daltonizer_enabled", enabled ? 1 : 0);
            if (enabled) {
                // This sets the specific type of color correction to grayscale.
                Settings.Secure.putInt(context.getContentResolver(), "accessibility_display_daltonizer", 0);
            }
        } catch (SecurityException e) {
            // This will happen if the app does not have the WRITE_SECURE_SETTINGS permission.
            Toast.makeText(context, "Permission to change screen color is missing.", Toast.LENGTH_SHORT).show();
        }
    }
}
