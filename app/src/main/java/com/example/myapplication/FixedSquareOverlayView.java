package com.example.myapplication;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

/**
 * Draws a fixed-size square crop box (224x224 in view pixels scaled) centered by default.
 * User can drag to move it, but cannot resize it.
 */
public class FixedSquareOverlayView extends View {

    private final Paint shadePaint = new Paint();
    private final Paint framePaint = new Paint();
    private final float cropSizeDp = 224f; // visual size reference; actual bitmap mapping handled in activity
    private final float density;
    private RectF cropRectView = new RectF();
    private float lastX;
    private float lastY;
    private boolean dragging = false;

    public FixedSquareOverlayView(Context context) {
        this(context, null);
    }

    public FixedSquareOverlayView(Context context, AttributeSet attrs) {
        super(context, attrs);
        density = getResources().getDisplayMetrics().density;
        shadePaint.setColor(Color.parseColor("#88000000"));
        framePaint.setColor(Color.WHITE);
        framePaint.setStyle(Paint.Style.STROKE);
        framePaint.setStrokeWidth(3f * density);
        setClickable(true);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        float size = Math.min(w, h);
        float viewCrop = Math.min(size * 0.7f, 224f * density); // fixed visual size but keep within screen
        float left = (w - viewCrop) / 2f;
        float top = (h - viewCrop) / 2f;
        cropRectView.set(left, top, left + viewCrop, top + viewCrop);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        // Shade outside
        canvas.save();
        canvas.drawRect(0, 0, getWidth(), cropRectView.top, shadePaint);
        canvas.drawRect(0, cropRectView.top, cropRectView.left, cropRectView.bottom, shadePaint);
        canvas.drawRect(cropRectView.right, cropRectView.top, getWidth(), cropRectView.bottom, shadePaint);
        canvas.drawRect(0, cropRectView.bottom, getWidth(), getHeight(), shadePaint);
        // Frame
        canvas.drawRect(cropRectView, framePaint);
        canvas.restore();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        switch (event.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                if (cropRectView.contains(event.getX(), event.getY())) {
                    dragging = true;
                    lastX = event.getX();
                    lastY = event.getY();
                    return true;
                }
                return false;
            case MotionEvent.ACTION_MOVE:
                if (dragging) {
                    float dx = event.getX() - lastX;
                    float dy = event.getY() - lastY;
                    moveCrop(dx, dy);
                    lastX = event.getX();
                    lastY = event.getY();
                    invalidate();
                    return true;
                }
                return false;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                dragging = false;
                return true;
        }
        return super.onTouchEvent(event);
    }

    private void moveCrop(float dx, float dy) {
        cropRectView.offset(dx, dy);
        // Clamp within view bounds
        if (cropRectView.left < 0) cropRectView.offset(-cropRectView.left, 0);
        if (cropRectView.top < 0) cropRectView.offset(0, -cropRectView.top);
        if (cropRectView.right > getWidth()) cropRectView.offset(getWidth() - cropRectView.right, 0);
        if (cropRectView.bottom > getHeight()) cropRectView.offset(0, getHeight() - cropRectView.bottom);
    }

    public RectF getCropRectInView() {
        return new RectF(cropRectView);
    }
}


