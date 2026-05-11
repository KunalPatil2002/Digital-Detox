package com.example.reboost;

import androidx.lifecycle.LiveData;
import androidx.room.Dao;
import androidx.room.Insert;
import androidx.room.OnConflictStrategy;
import androidx.room.Query;
import androidx.room.Update;

import java.util.List;

@Dao
public interface AppLimitDao {
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    void insert(AppLimit appLimit);

    @Update
    void update(AppLimit appLimit);

    @Query("SELECT * FROM app_limits")
    LiveData<List<AppLimit>> getAllLimits();

    @Query("SELECT * FROM app_limits WHERE packageName = :packageName LIMIT 1")
    AppLimit getLimitByPackage(String packageName);

    @Query("SELECT * FROM app_limits WHERE isEnabled = 1")
    List<AppLimit> getActiveLimits();
    
    @Query("DELETE FROM app_limits WHERE packageName = :packageName")
    void delete(String packageName);
}
