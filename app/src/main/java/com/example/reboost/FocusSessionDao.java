package com.example.reboost;

import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.Query;

import java.util.List;

@Dao
public interface FocusSessionDao {

    @Insert
    void insert(FocusSession session);

    @Query("SELECT * FROM focus_sessions WHERE startTimeMillis >= :startTime AND startTimeMillis < :endTime")
    List<FocusSession> getSessionsBetween(long startTime, long endTime);

    @Query("SELECT * FROM focus_sessions WHERE startTimeMillis >= :dayStart AND startTimeMillis < :dayEnd")
    List<FocusSession> getSessionsForDay(long dayStart, long dayEnd);

    @Query("SELECT SUM(durationMillis) FROM focus_sessions WHERE startTimeMillis >= :dayStart AND startTimeMillis < :dayEnd")
    long getTotalFocusTimeForDay(long dayStart, long dayEnd);

    @Query("SELECT * FROM focus_sessions")
    List<FocusSession> getAllSessions();
}