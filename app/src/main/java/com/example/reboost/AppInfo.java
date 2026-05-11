package com.example.reboost;

public class AppInfo {
    private String appName;
    private long usageTime;
    private String packageName;
    private boolean isSelected;

    public AppInfo(String appName, long usageTime, String packageName) {
        this.appName = appName;
        this.usageTime = usageTime;
        this.packageName = packageName;
        this.isSelected = false;
    }

    public String getAppName() {
        return appName;
    }

    public long getUsageTime() {
        return usageTime;
    }

    public String getPackageName() {
        return packageName;
    }

    public boolean isSelected() {
        return isSelected;
    }

    public void setSelected(boolean selected) {
        isSelected = selected;
    }
}
