package com.f4hwn.k5viewer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;

import java.util.Random;

/**
 * Wear on a painted metal panel: chipped paint showing the bare metal, rust spots,
 * fine scratches and grime darkening the edges. Always the same pattern for a given
 * size, so the panel doesn't change between redraws.
 */
final class Weathering extends Drawable {

    private final float density;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path path = new Path();

    Weathering(float density) {
        this.density = density;
    }

    @Override
    public void draw(Canvas canvas) {
        Rect b = getBounds();
        float w = b.width(), h = b.height();
        if (w <= 0 || h <= 0) return;
        Random rnd = new Random(0x4B35L);
        canvas.save();
        canvas.translate(b.left, b.top);

        // grime: darker toward the edges, where hands and dirt collect
        paint.setStyle(Paint.Style.FILL);
        float edge = Math.min(w, h) * 0.12f;
        paint.setShader(new LinearGradient(0, 0, edge, 0, 0x40000000, 0, Shader.TileMode.CLAMP));
        canvas.drawRect(0, 0, edge, h, paint);
        paint.setShader(new LinearGradient(w, 0, w - edge, 0, 0x40000000, 0, Shader.TileMode.CLAMP));
        canvas.drawRect(w - edge, 0, w, h, paint);
        paint.setShader(new LinearGradient(0, h, 0, h - edge, 0x38000000, 0, Shader.TileMode.CLAMP));
        canvas.drawRect(0, h - edge, w, h, paint);
        paint.setShader(null);

        // blotches: uneven paint, a little lighter or darker
        for (int i = 0; i < 26; i++) {
            float x = rnd.nextFloat() * w, y = rnd.nextFloat() * h;
            float r = density * (18 + rnd.nextFloat() * 50);
            int c = rnd.nextBoolean() ? 0x14FFFFFF : 0x1C000000;
            paint.setShader(new RadialGradient(x, y, r, c, 0, Shader.TileMode.CLAMP));
            canvas.drawCircle(x, y, r, paint);
        }
        paint.setShader(null);

        // chipped paint, mostly along the edges and the corners
        for (int i = 0; i < 70; i++) {
            float x, y;
            if (rnd.nextFloat() < 0.7f) {
                // near an edge
                float d = rnd.nextFloat() * density * 14;
                switch (rnd.nextInt(4)) {
                    case 0: x = d; y = rnd.nextFloat() * h; break;
                    case 1: x = w - d; y = rnd.nextFloat() * h; break;
                    case 2: x = rnd.nextFloat() * w; y = d; break;
                    default: x = rnd.nextFloat() * w; y = h - d; break;
                }
            } else {
                x = rnd.nextFloat() * w;
                y = rnd.nextFloat() * h;
            }
            float r = density * (0.8f + rnd.nextFloat() * rnd.nextFloat() * 6);
            chip(canvas, rnd, x, y, r, rnd.nextFloat() < 0.25f);
        }

        // fine scratches
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeCap(Paint.Cap.ROUND);
        for (int i = 0; i < 60; i++) {
            float x = rnd.nextFloat() * w, y = rnd.nextFloat() * h;
            double a = rnd.nextDouble() * Math.PI;
            float len = density * (4 + rnd.nextFloat() * 26);
            paint.setStrokeWidth(density * (0.4f + rnd.nextFloat() * 0.6f));
            paint.setColor(rnd.nextFloat() < 0.7f ? 0x30E8F0EC : 0x30000000);
            canvas.drawLine(x, y, x + (float) Math.cos(a) * len, y + (float) Math.sin(a) * len, paint);
        }
        paint.setStyle(Paint.Style.FILL);
        canvas.restore();
    }

    /** An irregular spot of bare grey metal (or rust), with a dark lip where the paint broke. */
    private void chip(Canvas canvas, Random rnd, float x, float y, float r, boolean rust) {
        path.reset();
        int n = 7;
        for (int k = 0; k < n; k++) {
            double t = 2 * Math.PI * k / n;
            float rr = r * (0.55f + rnd.nextFloat() * 0.6f);
            float px = x + (float) Math.cos(t) * rr, py = y + (float) Math.sin(t) * rr * 0.8f;
            if (k == 0) path.moveTo(px, py);
            else path.lineTo(px, py);
        }
        path.close();
        paint.setColor(0x50000000);
        canvas.save();
        canvas.translate(density * 0.6f, density * 0.6f);
        canvas.drawPath(path, paint);
        canvas.restore();
        paint.setColor(rust ? 0xB0704A2E : 0xC08C918E);
        canvas.drawPath(path, paint);
    }

    @Override public void setAlpha(int alpha) {}
    @Override public void setColorFilter(ColorFilter colorFilter) {}
    @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
}
