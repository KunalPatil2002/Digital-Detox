package com.example.reboost;

import android.graphics.Color;
import android.os.Bundle;
import android.util.Log;
import android.view.View;
import android.widget.ImageButton;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

import com.github.mikephil.charting.charts.PieChart;
import com.github.mikephil.charting.components.Legend;
import com.github.mikephil.charting.data.PieData;
import com.github.mikephil.charting.data.PieDataSet;
import com.github.mikephil.charting.data.PieEntry;
import com.github.mikephil.charting.formatter.ValueFormatter;
import com.github.mikephil.charting.utils.ColorTemplate;
import com.google.android.material.tabs.TabLayout;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.database.DataSnapshot;
import com.google.firebase.database.DatabaseError;
import com.google.firebase.database.DatabaseReference;
import com.google.firebase.database.FirebaseDatabase;
import com.google.firebase.database.ValueEventListener;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

public class AnalyticsActivity extends AppCompatActivity {

    private PieChart pieChart;
    private ProgressBar loadingBar;
    private TabLayout tabLayout;
    private TextView tvDateDisplay, tvTotalFocusTime;
    private ImageButton btnPrevious, btnNext;

    private Calendar currentDisplayDate;
    private SimpleDateFormat firebaseDateFormat = new SimpleDateFormat("yyyy-M-d", Locale.getDefault());
    private SimpleDateFormat displayDateFormat = new SimpleDateFormat("EEE, MMM d, yyyy", Locale.getDefault());

    private boolean isWeeklyMode = false;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_analytics);

        pieChart = findViewById(R.id.pieChart);
        loadingBar = findViewById(R.id.loadingBar);
        tabLayout = findViewById(R.id.tabLayout);
        tvDateDisplay = findViewById(R.id.tvDateDisplay);
        tvTotalFocusTime = findViewById(R.id.tvTotalFocusTime);
        btnPrevious = findViewById(R.id.btnPrevious);
        btnNext = findViewById(R.id.btnNext);

        currentDisplayDate = Calendar.getInstance();

        setupPieChart();
        setupTabs();
        setupNavigation();

        loadData();
    }

    private void setupPieChart() {
        pieChart.setUsePercentValues(false);
        pieChart.getDescription().setEnabled(false);
        pieChart.setExtraOffsets(5, 10, 5, 5);
        pieChart.setDragDecelerationFrictionCoef(0.95f);
        pieChart.setDrawHoleEnabled(true);
        pieChart.setHoleColor(Color.TRANSPARENT);
        pieChart.setTransparentCircleRadius(61f);
        pieChart.setEntryLabelColor(Color.WHITE);
        pieChart.setEntryLabelTextSize(12f);

        // Set legend text color to white
        Legend l = pieChart.getLegend();
        l.setTextColor(Color.WHITE);
        l.setVerticalAlignment(Legend.LegendVerticalAlignment.BOTTOM);
        l.setHorizontalAlignment(Legend.LegendHorizontalAlignment.CENTER);
        l.setOrientation(Legend.LegendOrientation.HORIZONTAL);
        l.setDrawInside(false);
        l.setXEntrySpace(7f);
        l.setYEntrySpace(0f);
        l.setYOffset(0f);
    }

    private void setupTabs() {
        tabLayout.addOnTabSelectedListener(new TabLayout.OnTabSelectedListener() {
            @Override
            public void onTabSelected(TabLayout.Tab tab) {
                isWeeklyMode = tab.getPosition() == 1;
                updateDateDisplay();
                loadData();
            }

            @Override
            public void onTabUnselected(TabLayout.Tab tab) {}

            @Override
            public void onTabReselected(TabLayout.Tab tab) {}
        });
    }

    private void setupNavigation() {
        btnPrevious.setOnClickListener(v -> {
            if (isWeeklyMode) {
                currentDisplayDate.add(Calendar.WEEK_OF_YEAR, -1);
            } else {
                currentDisplayDate.add(Calendar.DAY_OF_YEAR, -1);
            }
            updateDateDisplay();
            loadData();
        });

        btnNext.setOnClickListener(v -> {
            if (isWeeklyMode) {
                currentDisplayDate.add(Calendar.WEEK_OF_YEAR, 1);
            } else {
                currentDisplayDate.add(Calendar.DAY_OF_YEAR, 1);
            }
            updateDateDisplay();
            loadData();
        });

        updateDateDisplay();
    }

    private void updateDateDisplay() {
        if (isWeeklyMode) {
            Calendar startOfWeek = (Calendar) currentDisplayDate.clone();
            startOfWeek.set(Calendar.DAY_OF_WEEK, startOfWeek.getFirstDayOfWeek());
            Calendar endOfWeek = (Calendar) startOfWeek.clone();
            endOfWeek.add(Calendar.DAY_OF_WEEK, 6);

            SimpleDateFormat rangeFormat = new SimpleDateFormat("MMM d", Locale.getDefault());
            String range = rangeFormat.format(startOfWeek.getTime()) + " - " + rangeFormat.format(endOfWeek.getTime());
            tvDateDisplay.setText(range);
        } else {
            Calendar today = Calendar.getInstance();
            if (isSameDay(currentDisplayDate, today)) {
                tvDateDisplay.setText("Today");
            } else {
                tvDateDisplay.setText(displayDateFormat.format(currentDisplayDate.getTime()));
            }
        }
    }

    private void loadData() {
        FirebaseUser user = FirebaseAuth.getInstance().getCurrentUser();
        if (user == null) return;

        if (loadingBar != null) loadingBar.setVisibility(View.VISIBLE);

        DatabaseReference ref = FirebaseDatabase.getInstance().getReference("users")
                .child(user.getUid())
                .child("sessions");

        ref.addListenerForSingleValueEvent(new ValueEventListener() {
            @Override
            public void onDataChange(DataSnapshot snapshot) {
                Map<String, Long> labelDurations = new HashMap<>();
                long totalMillis = 0;

                if (isWeeklyMode) {
                    Calendar startOfWeek = (Calendar) currentDisplayDate.clone();
                    startOfWeek.set(Calendar.DAY_OF_WEEK, startOfWeek.getFirstDayOfWeek());

                    for (int i = 0; i < 7; i++) {
                        String dateKey = firebaseDateFormat.format(startOfWeek.getTime());
                        DataSnapshot dateSnapshot = snapshot.child(dateKey);
                        for (DataSnapshot sessionSnapshot : dateSnapshot.getChildren()) {
                            processSession(sessionSnapshot, labelDurations);
                        }
                        startOfWeek.add(Calendar.DAY_OF_WEEK, 1);
                    }
                } else {
                    String dateKey = firebaseDateFormat.format(currentDisplayDate.getTime());
                    DataSnapshot dateSnapshot = snapshot.child(dateKey);
                    for (DataSnapshot sessionSnapshot : dateSnapshot.getChildren()) {
                        processSession(sessionSnapshot, labelDurations);
                    }
                }

                for (Long duration : labelDurations.values()) {
                    totalMillis += duration;
                }

                updateTotalTimeText(totalMillis);
                updateChart(labelDurations);
            }

            @Override
            public void onCancelled(DatabaseError error) {
                if (loadingBar != null) loadingBar.setVisibility(View.GONE);
            }
        });
    }

    private void processSession(DataSnapshot sessionSnapshot, Map<String, Long> labelDurations) {
        String label = sessionSnapshot.child("label").getValue(String.class);
        Long duration = sessionSnapshot.child("durationMillis").getValue(Long.class);
        if (label == null || label.isEmpty()) label = "Unlabeled";
        if (duration != null) {
            labelDurations.put(label, labelDurations.getOrDefault(label, 0L) + duration);
        }
    }

    private void updateTotalTimeText(long totalMillis) {
        long hours = totalMillis / (60 * 60 * 1000);
        long minutes = (totalMillis % (60 * 60 * 1000)) / (60 * 1000);
        tvTotalFocusTime.setText(String.format(Locale.getDefault(), "Total Focus: %dh %dm", hours, minutes));
    }

    private void updateChart(Map<String, Long> data) {
        ArrayList<PieEntry> entries = new ArrayList<>();
        for (Map.Entry<String, Long> entry : data.entrySet()) {
            float totalMinutes = entry.getValue() / (1000f * 60f);
            if (totalMinutes > 0) {
                entries.add(new PieEntry(totalMinutes, entry.getKey()));
            }
        }

        if (loadingBar != null) loadingBar.setVisibility(View.GONE);

        if (entries.isEmpty()) {
            pieChart.clear();
            return;
        }

        PieDataSet dataSet = new PieDataSet(entries, "");
        dataSet.setSliceSpace(3f);
        dataSet.setColors(ColorTemplate.MATERIAL_COLORS);
        dataSet.setValueTextColor(Color.WHITE);
        dataSet.setValueTextSize(14f);

        PieData pieData = new PieData(dataSet);
        pieData.setValueFormatter(new TimeValueFormatter());

        pieChart.setData(pieData);
        pieChart.animateY(1000);
        pieChart.invalidate();
    }

    private boolean isSameDay(Calendar cal1, Calendar cal2) {
        return cal1.get(Calendar.YEAR) == cal2.get(Calendar.YEAR) &&
               cal1.get(Calendar.DAY_OF_YEAR) == cal2.get(Calendar.DAY_OF_YEAR);
    }

    public static class TimeValueFormatter extends ValueFormatter {
        @Override
        public String getPieLabel(float value, PieEntry pieEntry) {
            long totalMinutes = (long) value;
            long hours = totalMinutes / 60;
            long minutes = totalMinutes % 60;
            return hours > 0 ? String.format(Locale.getDefault(), "%dh %dm", hours, minutes) : String.format(Locale.getDefault(), "%dm", minutes);
        }
    }
}
