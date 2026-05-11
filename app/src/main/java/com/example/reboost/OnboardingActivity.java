package com.example.reboost;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;
import androidx.viewpager2.widget.ViewPager2;

import java.util.ArrayList;
import java.util.List;

public class OnboardingActivity extends AppCompatActivity {

    ViewPager2 viewPager;
    Button btnNext;
    TextView btnSkip;

    List<OnboardingItem> list;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_onboarding);

        viewPager = findViewById(R.id.viewPager);
        btnNext = findViewById(R.id.btnNext);
        btnSkip = findViewById(R.id.btnSkip);

        list = new ArrayList<>();

        list.add(new OnboardingItem(
                R.drawable.onboarding11,
                "Take Back Control",
                "Reduce distractions and build healthy habits"));

        list.add(new OnboardingItem(
                R.drawable.onboarding12,
                "Track Usage",
                "Understand where your time goes"));

        list.add(new OnboardingItem(
                R.drawable.onboarding13,
                "Focus Mode",
                "Block distracting apps instantly"));

        list.add(new OnboardingItem(
                R.drawable.onboarding14,
                "Set App Limits",
                "Control daily usage automatically"));

        viewPager.setAdapter(new OnboardingAdapter(list));

        btnNext.setOnClickListener(v -> {
            if (viewPager.getCurrentItem() < list.size() - 1) {
                viewPager.setCurrentItem(viewPager.getCurrentItem() + 1);
            } else {
                finishOnboarding();
            }
        });

        btnSkip.setOnClickListener(v -> finishOnboarding());
    }

    private void finishOnboarding() {

        getSharedPreferences("APP_PREF", MODE_PRIVATE)
                .edit()
                .putBoolean("onboarding_done", true)
                .apply();

        startActivity(new Intent(this, LoginActivity.class));
        finish();
    }
}