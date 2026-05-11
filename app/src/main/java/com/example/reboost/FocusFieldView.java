package com.example.reboost;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.util.AttributeSet;
import android.util.Log;
import android.view.View;

import androidx.annotation.Nullable;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

public class FocusFieldView extends View {

    private Paint grassPaint, sidePaint, shadowPaint, trunkPaint, leafPaint, skyObjectPaint, highlightPaint;
    private float growthProgress = 0f; 
    
    private final List<TreePos> island1Positions = new ArrayList<>();
    private final List<TreePos> island2Positions = new ArrayList<>();
    private final List<StarPos> scatteredStars = new ArrayList<>();
    private final Random random = new Random(42);

    private static final int MAX_TREES_PER_ISLAND = 15;

    private static class TreePos {
        float x, y;
        TreePos(float x, float y) { this.x = x; this.y = y; }
    }

    private static class StarPos {
        float x, y, size;
        int alpha;
        StarPos(float x, float y, float size, int alpha) {
            this.x = x; this.y = y; this.size = size; this.alpha = alpha;
        }
    }

    public FocusFieldView(Context context, @Nullable AttributeSet attrs) {
        super(context, attrs);
        init();
    }

    private void init() {
        grassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        sidePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        
        shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadowPaint.setColor(Color.argb(50, 0, 0, 0));
        
        trunkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        trunkPaint.setStyle(Paint.Style.FILL);
        
        leafPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        leafPaint.setStyle(Paint.Style.FILL);
        
        highlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        highlightPaint.setColor(Color.argb(60, 255, 255, 255));
        
        skyObjectPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    }

    public void setGrowthProgress(float progress) {
        if (progress <= 0) {
            island1Positions.clear();
            island2Positions.clear();
        }
        this.growthProgress = progress;
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);

        float w = getWidth();
        float h = getHeight();
        if (w == 0 || h == 0) return;

        drawSkyDecor(canvas, w, h);

        float cx1 = w / 2f;
        float cy1 = h / 2f + 100; 
        float iw1 = w * 0.85f;
        float ih1 = iw1 * 0.45f;

        float cx2 = w * 0.3f;
        float cy2 = h / 2f - 150;
        float iw2 = w * 0.55f;
        float ih2 = iw2 * 0.45f;

        int totalFullTrees = (int) growthProgress;
        float currentTreeProgress = growthProgress - totalFullTrees;

        if (totalFullTrees >= MAX_TREES_PER_ISLAND) {
            drawIsland(canvas, cx2, cy2, iw2, ih2, "#388E3C", "#1B5E20");
            int treesOnIsland2 = totalFullTrees - MAX_TREES_PER_ISLAND;
            drawTreesOnIsland(canvas, island2Positions, cx2, cy2, iw2, ih2, treesOnIsland2, currentTreeProgress, 0.45f);
        }

        drawIsland(canvas, cx1, cy1, iw1, ih1, "#689F38", "#33691E");
        int treesOnIsland1 = Math.min(totalFullTrees, MAX_TREES_PER_ISLAND);
        float progressOnIsland1 = (totalFullTrees < MAX_TREES_PER_ISLAND) ? currentTreeProgress : 0;
        drawTreesOnIsland(canvas, island1Positions, cx1, cy1, iw1, ih1, treesOnIsland1, progressOnIsland1, 0.65f);
    }

    private void drawIsland(Canvas canvas, float cx, float cy, float iw, float ih, String colorTop, String colorBottom) {
        float depth = 80;
        Path side = new Path();
        side.moveTo(cx - iw/2, cy);
        side.lineTo(cx, cy + ih);
        side.lineTo(cx + iw/2, cy);
        side.lineTo(cx + iw/2, cy + depth);
        side.lineTo(cx, cy + ih + depth);
        side.lineTo(cx - iw/2, cy + depth);
        side.close();
        
        sidePaint.setShader(new LinearGradient(cx, cy, cx, cy + ih + depth,
                Color.parseColor("#4E342E"), Color.parseColor("#2D1B18"), Shader.TileMode.CLAMP));
        canvas.drawPath(side, sidePaint);

        Path diamond = new Path();
        diamond.moveTo(cx, cy - ih);
        diamond.lineTo(cx + iw/2, cy);
        diamond.lineTo(cx, cy + ih);
        diamond.lineTo(cx - iw/2, cy);
        diamond.close();
        grassPaint.setShader(new LinearGradient(cx, cy - ih, cx, cy + ih,
                Color.parseColor(colorTop), Color.parseColor(colorBottom), Shader.TileMode.CLAMP));
        canvas.drawPath(diamond, grassPaint);
    }

    private void drawTreesOnIsland(Canvas canvas, List<TreePos> positions, float cx, float cy, float iw, float ih, int fullCount, float partialProgress, float baseScale) {
        int totalToPlant = fullCount + (partialProgress > 0 ? 1 : 0);
        generateTreePositions(positions, cx, cy, iw, ih, totalToPlant);

        for (int i = 0; i < fullCount; i++) {
            TreePos pos = positions.get(i);
            drawGrowingTree(canvas, pos.x, pos.y, 1.0f, baseScale);
        }
        if (partialProgress > 0 && fullCount < positions.size()) {
            TreePos pos = positions.get(fullCount);
            drawGrowingTree(canvas, pos.x, pos.y, partialProgress, baseScale);
        }
    }

    private void generateTreePositions(List<TreePos> positions, float cx, float cy, float iw, float ih, int count) {
        while (positions.size() < count) {
            float rx = (random.nextFloat() * 2 - 1);
            float ry = (random.nextFloat() * 2 - 1);
            if (Math.abs(rx) + Math.abs(ry) <= 0.8f) {
                positions.add(new TreePos(cx + rx * (iw / 2f), cy + ry * (ih / 2f)));
            }
        }
    }

    private void drawSkyDecor(Canvas canvas, float w, float h) {
        skyObjectPaint.setColor(Color.parseColor("#FFF9C4"));
        skyObjectPaint.setAlpha(255);
        canvas.drawCircle(w * 0.85f, h * 0.12f, 50, skyObjectPaint); 

        if (scatteredStars.isEmpty()) {
            for (int i = 0; i < 50; i++) {
                scatteredStars.add(new StarPos(random.nextFloat() * w, random.nextFloat() * (h * 0.5f), 1f + random.nextFloat() * 3f, 100 + random.nextInt(155)));
            }
        }
        skyObjectPaint.setColor(Color.WHITE);
        for (StarPos star : scatteredStars) {
            skyObjectPaint.setAlpha(star.alpha);
            canvas.drawCircle(star.x, star.y, star.size, skyObjectPaint);
        }
    }

    private void drawGrowingTree(Canvas canvas, float x, float y, float progress, float baseScale) {
        float scale = baseScale * (0.5f + (Math.min(progress, 1.0f) * 1.2f)); 
        float trunkW = 14 * scale;
        float trunkH = 50 * scale;
        float canopyR = 35 * scale;

        canvas.drawOval(x - canopyR, y - 5, x + canopyR, y + 5, shadowPaint);

        trunkPaint.setShader(new LinearGradient(x - trunkW/2, y - trunkH, x + trunkW/2, y,
                Color.parseColor("#5D4037"), Color.parseColor("#3E2723"), Shader.TileMode.CLAMP));
        canvas.drawRect(x - trunkW/2, y - trunkH, x + trunkW/2, y, trunkPaint);

        if (progress < 0.1) {
            leafPaint.setColor(Color.parseColor("#AED581"));
            canvas.drawCircle(x, y - trunkH, 10 * scale, leafPaint);
        } else {
            drawCanopyLayer(canvas, x, y - trunkH, canopyR, Color.parseColor("#1B5E20"));
            drawCanopyLayer(canvas, x, y - trunkH - 10*scale, canopyR * 0.8f, Color.parseColor("#388E3C"));
            drawCanopyLayer(canvas, x, y - trunkH - 18*scale, canopyR * 0.6f, Color.parseColor("#81C784"));
            canvas.drawCircle(x - 5*scale, y - trunkH - 20*scale, canopyR * 0.35f, highlightPaint);
        }
        
        if (progress >= 1.0) {
            leafPaint.setColor(Color.parseColor("#D32F2F"));
            canvas.drawCircle(x - 12*scale, y - trunkH - 10*scale, 5*scale, leafPaint);
            canvas.drawCircle(x + 14*scale, y - trunkH - 5*scale, 5*scale, leafPaint);
            canvas.drawCircle(x + 2*scale, y - trunkH - 25*scale, 5*scale, leafPaint);
        }
    }

    private void drawCanopyLayer(Canvas canvas, float x, float y, float radius, int color) {
        leafPaint.setColor(color);
        canvas.drawCircle(x, y, radius, leafPaint);
        canvas.drawOval(x - radius, y - radius/2, x + radius, y + radius/2, leafPaint);
        canvas.drawOval(x - radius/2, y - radius, x + radius/2, y + radius, leafPaint);
    }
}
