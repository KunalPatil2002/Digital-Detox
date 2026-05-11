package com.example.reboost;

public class CategorizedAppUsage {
    long productiveTime;
    long nonProductiveTime;
    long otherTime;

    public CategorizedAppUsage(long productiveTime, long nonProductiveTime, long otherTime) {
        this.productiveTime = productiveTime;
        this.nonProductiveTime = nonProductiveTime;
        this.otherTime = otherTime;
    }
}
