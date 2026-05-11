package com.example.reboost;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.annotation.Nullable;

public class CustomDonutView extends View {

    private Paint productivePaint, nonProductivePaint, otherPaint, backgroundPaint;
    private RectF rectF;
    private float productivePercentage = 0;
    private float nonProductivePercentage = 0;
    private float otherPercentage = 0;

    public CustomDonutView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        productivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        productivePaint.setColor(Color.GREEN);
        productivePaint.setStyle(Paint.Style.STROKE);
        productivePaint.setStrokeWidth(20);

        nonProductivePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        nonProductivePaint.setColor(Color.parseColor("#FFA500")); // Orange
        nonProductivePaint.setStyle(Paint.Style.STROKE);
        nonProductivePaint.setStrokeWidth(20);

        otherPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        otherPaint.setColor(Color.GRAY);
        otherPaint.setStyle(Paint.Style.STROKE);
        otherPaint.setStrokeWidth(20);

        backgroundPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        backgroundPaint.setColor(Color.parseColor("#333333"));
        backgroundPaint.setStyle(Paint.Style.STROKE);
        backgroundPaint.setStrokeWidth(20);

        rectF = new RectF();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float startAngle = -90;
        float productiveAngle = productivePercentage * 360;
        float nonProductiveAngle = nonProductivePercentage * 360;
        float otherAngle = otherPercentage * 360;

        // Define the bounds of the circle
        rectF.set(20, 20, getWidth() - 20, getHeight() - 20);

        // Draw the background circle
        canvas.drawOval(rectF, backgroundPaint);

        // Draw the segments
        canvas.drawArc(rectF, startAngle, nonProductiveAngle, false, nonProductivePaint);
        startAngle += nonProductiveAngle;
        canvas.drawArc(rectF, startAngle, productiveAngle, false, productivePaint);
        startAngle += productiveAngle;
        canvas.drawArc(rectF, startAngle, otherAngle, false, otherPaint);
    }

    public void setUsagePercentages(float productive, float nonProductive, float other) {
        this.productivePercentage = productive;
        this.nonProductivePercentage = nonProductive;
        this.otherPercentage = other;
        invalidate(); // Redraw the view
    }
}
