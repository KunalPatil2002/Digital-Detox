package com.example.reboost;

import androidx.room.Entity;
import androidx.room.Ignore;
import androidx.room.PrimaryKey;

@Entity(tableName = "focus_sessions")
public class FocusSession {

    @PrimaryKey(autoGenerate = true)
    public int id;

    public long startTimeMillis;
    public long durationMillis;
    public String label;

    // Required empty constructor for Firebase and Room
    public FocusSession() {
    }

    @Ignore
    public FocusSession(long startTimeMillis,
                        long durationMillis,
                        String label) {

        this.startTimeMillis = startTimeMillis;
        this.durationMillis = durationMillis;
        this.label = label;
    }
}