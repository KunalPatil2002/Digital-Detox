package com.example.reboost;

import android.app.Application;
import androidx.lifecycle.LiveData;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public class AppLimitRepository {
    private AppLimitDao appLimitDao;
    private LiveData<List<AppLimit>> allLimits;
    private final ExecutorService executorService;

    public AppLimitRepository(Application application) {
        AppDatabase db = AppDatabase.getDatabase(application);
        appLimitDao = db.appLimitDao();
        allLimits = appLimitDao.getAllLimits();
        executorService = Executors.newFixedThreadPool(2);
    }

    public LiveData<List<AppLimit>> getAllLimits() {
        return allLimits;
    }

    public void insert(AppLimit appLimit) {
        executorService.execute(() -> appLimitDao.insert(appLimit));
    }

    public void delete(String packageName) {
        executorService.execute(() -> appLimitDao.delete(packageName));
    }
}
