package com.f4hwn.k5viewer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

/** Four screw heads (slotted or hex socket), one near each corner of the bounds, like on an instrument panel. */
final class Screws extends Drawable {

    // Slot angles differ per screw: real panels are never screwed in all the same way
    private static final float[] ANGLES = {35, 120, 75, 160};

    private final float offset;
    private float bottomOffset;
    private float bottomSide;
    private boolean bottomOnly;
    private final float radius;
    private final boolean hex;
    /** One screw in the center of the bounds instead of four in the corners. */
    private boolean single;
    private int firstAngle;
    private final android.graphics.Path path = new android.graphics.Path();
    private final Paint head = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint slot = new Paint(Paint.ANTI_ALIAS_FLAG);

    /** @param offset distance from each edge to a screw center, in px */
    Screws(float offset, float radius) {
        this(offset, radius, false);
    }

    /** @param hex hex socket heads instead of slotted ones */
    Screws(float offset, float radius, boolean hex) {
        this.offset = offset;
        this.radius = radius;
        this.hex = hex;
        this.bottomOffset = offset;
        this.bottomSide = offset;
        slot.setColor(0xFF2A2D30);
        slot.setStrokeWidth(Math.max(1f, radius * 0.32f));
        slot.setStrokeCap(Paint.Cap.ROUND);
    }

    /**
     * Only the two lower screws.
     * @param side distance from the left and right edges
     * @param bottom distance from the bottom edge
     */
    Screws bottomOnly(float side, float bottom) {
        bottomOnly = true;
        bottomSide = side;
        bottomOffset = bottom;
        return this;
    }

    /** A single screw centered in the bounds; {@code variant} picks its socket angle. */
    static Screws single(float radius, boolean hex, int variant) {
        Screws s = new Screws(0, radius, hex);
        s.single = true;
        s.firstAngle = variant % ANGLES.length;
        return s;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float[][] centers = single
                ? new float[][]{{b.exactCenterX(), b.exactCenterY()}}
                : bottomOnly
                ? new float[][]{
                        {b.left + bottomSide, b.bottom - bottomOffset}, {b.right - bottomSide, b.bottom - bottomOffset},
                }
                : new float[][]{
                        {b.left + offset, b.top + offset}, {b.right - offset, b.top + offset},
                        {b.left + offset, b.bottom - offset}, {b.right - offset, b.bottom - offset},
                };
        for (int n = 0; n < centers.length; n++) {
            int i = single ? firstAngle : bottomOnly ? n + 2 : n;
            float x = centers[n][0], y = centers[n][1];
            // countersink shadow, then the domed head lit from the top left
            head.setShader(null);
            head.setColor(hex ? 0xB0000000 : 0x99000000);
            canvas.drawCircle(x, y, radius * (hex ? 1.22f : 1.25f), head);
            head.setShader(new RadialGradient(x - radius * 0.35f, y - radius * 0.35f, radius * (hex ? 1.4f : 1.6f),
                    hex ? 0xFFFFFFFF : 0xFFD4D7DA, hex ? 0xFFDDE0E3 : 0xFF5C6064, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, radius, head);
            if (hex) {
                // thin dark rim so the bright head stands out from the metal around it
                slot.setStyle(Paint.Style.STROKE);
                slot.setColor(0xFF1C1D1F);
                float sw = slot.getStrokeWidth();
                slot.setStrokeWidth(Math.max(1f, radius * 0.12f));
                canvas.drawCircle(x, y, radius, slot);
                slot.setStrokeWidth(sw);
                slot.setColor(0xFF2A2D30);
            }
            if (hex) {
                // hexagonal socket
                path.reset();
                float hr = radius * 0.42f;
                for (int k = 0; k < 6; k++) {
                    double t = Math.toRadians(ANGLES[i] + k * 60);
                    float px = x + (float) Math.cos(t) * hr, py = y + (float) Math.sin(t) * hr;
                    if (k == 0) path.moveTo(px, py);
                    else path.lineTo(px, py);
                }
                path.close();
                head.setShader(null);
                head.setColor(0xFF2A2C2E);
                canvas.drawPath(path, head);
                continue;
            }
            double a = Math.toRadians(ANGLES[i]);
            float dx = (float) Math.cos(a) * radius * 0.72f, dy = (float) Math.sin(a) * radius * 0.72f;
            canvas.drawLine(x - dx, y - dy, x + dx, y + dy, slot);
        }
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
