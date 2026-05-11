package com.example.reboost;

import androidx.annotation.NonNull;
import androidx.room.Entity;
import androidx.room.PrimaryKey;

@Entity(tableName = "app_limits")
public class AppLimit {
    @PrimaryKey
    @NonNull
    private String packageName;
    private long dailyLimitMinutes;
    private boolean isEnabled;
    private int currentStreak;
    private String lastStreakUpdateDate; // Format: yyyyMMdd
    private boolean isStreakBroken;

    public AppLimit(@NonNull String packageName, long dailyLimitMinutes, boolean isEnabled) {
        this.packageName = packageName;
        this.dailyLimitMinutes = dailyLimitMinutes;
        this.isEnabled = isEnabled;
        this.currentStreak = 0;
        this.lastStreakUpdateDate = "";
        this.isStreakBroken = false;
    }

    @NonNull
    public String getPackageName() {
        return packageName;
    }

    public long getDailyLimitMinutes() {
        return dailyLimitMinutes;
    }

    public boolean isEnabled() {
        return isEnabled;
    }

    public int getCurrentStreak() {
        return currentStreak;
    }

    public void setCurrentStreak(int currentStreak) {
        this.currentStreak = currentStreak;
    }

    public String getLastStreakUpdateDate() {
        return lastStreakUpdateDate;
    }

    public void setLastStreakUpdateDate(String lastStreakUpdateDate) {
        this.lastStreakUpdateDate = lastStreakUpdateDate;
    }

    public boolean isStreakBroken() {
        return isStreakBroken;
    }

    public void setStreakBroken(boolean streakBroken) {
        isStreakBroken = streakBroken;
    }

    public void setDailyLimitMinutes(long dailyLimitMinutes) {
        this.dailyLimitMinutes = dailyLimitMinutes;
    }

    public void setEnabled(boolean enabled) {
        isEnabled = enabled;
    }

    public void setPackageName(@NonNull String packageName) {
        this.packageName = packageName;
    }
}
