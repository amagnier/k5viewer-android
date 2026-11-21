package com.f4hwn.k5viewer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Four slotted screw heads, one near each corner of the bounds, like on an instrument panel. */
final class Screws extends Drawable {

    // Slot angles differ per screw: real panels are never screwed in all the same way
    private static final float[] ANGLES = {35, 120, 75, 160};

    private final float offset;
    private final float radius;
    private final Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slot = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** @param offset distance from each edge to a screw center, in px */
    Screws(float offset, float radius) {
        this.offset = offset;
        this.radius = radius;
        slot.setColor(0xFF2A2D30);
        slot.setStrokeWidth(Math.max(1f, radius * 0.32f));
        slot.setStrokeCap(Paint.Cap.ROUND);
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float[][] centers = {
                {b.left + offset, b.top + offset}, {b.right - offset, b.top + offset},
                {b.left + offset, b.bottom - offset}, {b.right - offset, b.bottom - offset},
        };
        for (int i = 0; i < 4; i++) {
            float x = centers[i][0], y = centers[i][1];
            // countersink shadow, then the domed head lit from the top left
            head.setShader(null);
            head.setColor(0x99000000);
            canvas.drawCircle(x, y, radius * 1.25f, head);
            head.setShader(new RadialGradient(x - radius * 0.35f, y - radius * 0.35f, radius * 1.6f,
                    0xFFD4D7DA, 0xFF5C6064, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, radius, head);
            double a = Math.toRadians(ANGLES[i]);
            float dx = (float) Math.cos(a) * radius * 0.72f, dy = (float) Math.sin(a) * radius * 0.72f;
            canvas.drawLine(x - dx, y - dy, x + dx, y + dy, slot);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
