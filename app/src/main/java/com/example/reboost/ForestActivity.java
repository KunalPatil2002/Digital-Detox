package com.example.reboost;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;

import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

public class ForestActivity extends AppCompatActivity {

    private static final String TAG = "ForestActivity";
    private static final String DB_URL = "https://reboot-a4c2e-default-rtdb.firebaseio.com/";
    
    private FocusFieldView forestView;
    private TextView tvTreeCount, tvForestDate;
    private ImageButton btnPrevDay, btnNextDay;
    
    private DatabaseReference mDatabase;
    private String userIdToShow;
    private Calendar selectedDate;
    private SimpleDateFormat displayFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());
    private ValueEventListener forestListener;
    private boolean isLoaded = false;

    // 25 minutes = 1 tree
    private static final float GROWTH_TARGET_MS = 25 * 60 * 1000f;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_forest);

        forestView = findViewById(R.id.forestView);
        tvTreeCount = findViewById(R.id.tvTreeCount);
        tvForestDate = findViewById(R.id.tvForestDate);
        btnPrevDay = findViewById(R.id.btnPrevDay);
        btnNextDay = findViewById(R.id.btnNextDay);

        FirebaseUser currentUser = FirebaseAuth.getInstance().getCurrentUser();
        String targetId = getIntent().getStringExtra("TARGET_USER_ID");

        if (targetId != null) {
            userIdToShow = targetId;
        } else if (currentUser != null) {
            userIdToShow = currentUser.getUid();
        } else {
            Toast.makeText(this, "Please login first", Toast.LENGTH_SHORT).show();
            finish();
            return;
        }

        // 🔥 FIX: Use standardized DB_URL to match FocusActivity
        mDatabase = FirebaseDatabase.getInstance(DB_URL).getReference("users").child(userIdToShow).child("sessions");
        
        selectedDate = Calendar.getInstance();
        updateUIForSelectedDate();

        btnPrevDay.setOnClickListener(v -> {
            selectedDate.add(Calendar.DAY_OF_YEAR, -1);
            updateUIForSelectedDate();
        });

        btnNextDay.setOnClickListener(v -> {
            if (isToday(selectedDate)) return;
            selectedDate.add(Calendar.DAY_OF_YEAR, 1);
            updateUIForSelectedDate();
        });
    }

    private void updateUIForSelectedDate() {
        if (isToday(selectedDate)) {
            tvForestDate.setText("Today");
            btnNextDay.setVisibility(View.INVISIBLE);
        } else {
            tvForestDate.setText(displayFormat.format(selectedDate.getTime()));
            btnNextDay.setVisibility(View.VISIBLE);
        }

        if (forestListener != null) {
            mDatabase.removeEventListener(forestListener);
        }

        // Use same date key as FocusActivity & AnalyticsActivity: YYYY-M-D
        String dateKey = selectedDate.get(Calendar.YEAR) + "-" + 
                        (selectedDate.get(Calendar.MONTH) + 1) + "-" + 
                        selectedDate.get(Calendar.DAY_OF_MONTH);

        Log.d(TAG, "Fetching forest data for key: " + dateKey);

        isLoaded = false;
        tvTreeCount.setText("Loading Forest... 🌲");
        forestView.setGrowthProgress(0f);

        forestListener = new ValueEventListener() {
            @Override
            public void onDataChange(@NonNull DataSnapshot snapshot) {
                long totalMillis = 0;
                if (snapshot.hasChild(dateKey)) {
                    for (DataSnapshot session : snapshot.child(dateKey).getChildren()) {
                        Long duration = session.child("durationMillis").getValue(Long.class);
                        if (duration != null) totalMillis += duration;
                    }
                }
                Log.d(TAG, "Forest data loaded: " + totalMillis + "ms");
                isLoaded = true;
                updateVisuals(totalMillis);
            }

            @Override
            public void onCancelled(@NonNull DatabaseError error) {
                Log.e(TAG, "Database error", error.toException());
                tvTreeCount.setText("Sync Error");
            }
        };

        mDatabase.addValueEventListener(forestListener);
        
        // Safety timeout to prevent infinite "Loading" screen
        new Handler(Looper.getMainLooper()).postDelayed(() -> {
            if (!isLoaded) updateVisuals(0);
        }, 2000);
    }

    private void updateVisuals(long totalMillis) {
        double hours = totalMillis / 3600000.0;
        tvTreeCount.setText(String.format(Locale.getDefault(), "Total Focus: %.2f Hours 🌲", hours));
        
        float progress = (float) totalMillis / GROWTH_TARGET_MS;
        forestView.setGrowthProgress(progress);
    }

    private boolean isToday(Calendar date) {
        Calendar today = Calendar.getInstance();
        return date.get(Calendar.YEAR) == today.get(Calendar.YEAR) &&
               date.get(Calendar.DAY_OF_YEAR) == today.get(Calendar.DAY_OF_YEAR);
    }

    @Override
    protected void onDestroy() {
        super.onDestroy();
        if (forestListener != null) {
            mDatabase.removeEventListener(forestListener);
        }
    }
}
