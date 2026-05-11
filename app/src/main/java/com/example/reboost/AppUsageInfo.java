package com.example.reboost;

import android.graphics.drawable.Drawable;

public class AppUsageInfo {
    public static final int TYPE_SUMMARY = 0;
    public static final int TYPE_IGNORED_HEADER = 1;
    public static final int TYPE_APP = 2;
    public static final int TYPE_SECTION_HEADER = 3;

    public int type;
    public Drawable appIcon;
    public String appName;
    public String packageName;
    public long usageTime;
    public String category;
    public String header;
    public long remoteLimitMinutes = 0; // Added for parental control
    
    public long distractingTime, productiveTime, otherTime;
    public float pProd, pDist, pOther;

    public int ignoredCount;
    public boolean isExpanded;

    public AppUsageInfo(Drawable appIcon, String appName, String packageName, long usageTime, String category) {
        this.type = TYPE_APP;
        this.appIcon = appIcon;
        this.appName = appName;
        this.packageName = packageName;
        this.usageTime = usageTime;
        this.category = category;
    }

    public AppUsageInfo(String header, int type) {
        this.type = type;
        this.header = header;
    }

    public AppUsageInfo(long distractingTime, long productiveTime, long otherTime, float pProd, float pDist, float pOther) {
        this.type = TYPE_SUMMARY;
        this.distractingTime = distractingTime;
        this.productiveTime = productiveTime;
        this.otherTime = otherTime;
        this.pProd = pProd;
        this.pDist = pDist;
        this.pOther = pOther;
    }

    public AppUsageInfo(int ignoredCount, boolean isExpanded) {
        this.type = TYPE_IGNORED_HEADER;
        this.ignoredCount = ignoredCount;
        this.isExpanded = isExpanded;
    }

    public String getAppName() { return appName; }
    public String getPackageName() { return packageName; }
    public long getUsageTime() { return usageTime; }
    public String getCategory() { return category; }
}
