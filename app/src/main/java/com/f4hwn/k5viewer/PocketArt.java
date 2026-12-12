package com.f4hwn.k5viewer;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;

/** Faceplate details of the handheld game console skin ({@link Skin#powerStrip}, {@link Skin#pocketBezel}). */
final class PocketArt {

    private PocketArt() {
    }

    /** Height of the power switch strip across the top of the body, in dp. */
    static final float STRIP_DP = 30;

    /** The ridge across the top of the shell, with the power switch slot. */
    static final class PowerStrip extends Drawable {
        private final float dp;
        private final Paint dark = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint light = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        PowerStrip(float dp) {
            this.dp = dp;
            dark.setColor(0x40000000);
            dark.setStrokeWidth(Math.max(1, dp));
            light.setColor(0x80FFFFFF);
            light.setStrokeWidth(Math.max(1, dp));
            text.setColor(0x80000000);
            text.setTextSize(8 * dp);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float y = b.top + STRIP_DP * dp;
            // groove under the strip, from edge to edge
            c.drawLine(b.left + 3 * dp, y, b.right - 3 * dp, y, dark);
            c.drawLine(b.left + 3 * dp, y + dp, b.right - 3 * dp, y + dp, light);
            // and the two short ones closing the raised middle part
            float inset = b.width() * 0.09f;
            for (float x : new float[]{b.left + inset, b.right - inset}) {
                c.drawLine(x, b.top + 3 * dp, x, y, dark);
                c.drawLine(x + dp, b.top + 3 * dp, x + dp, y, light);
            }
            // power switch slot, with its grip ridges
            float sx = b.left + inset + 18 * dp, sy = b.top + STRIP_DP * dp / 2;
            r.set(sx, sy - 7 * dp, sx + 74 * dp, sy + 7 * dp);
            fill.setColor(0x12000000);
            c.drawRoundRect(r, 7 * dp, 7 * dp, fill);
            dark.setStyle(Paint.Style.STROKE);
            c.drawRoundRect(r, 7 * dp, 7 * dp, dark);
            dark.setStyle(Paint.Style.FILL);
            c.drawText("◁ OFF · ON ▷", r.centerX(), sy + 3 * dp, text);
            for (int i = 0; i < 3; i++) {
                float gx = sx + 8 * dp + i * 3 * dp;
                c.drawLine(gx, r.top - 6 * dp, gx, r.top - 1 * dp, dark);
            }
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /**
     * Slate screen surround: rounded, with a large bottom-right corner, the striped
     * "DOT MATRIX WITH STEREO SOUND" title across the top and the battery LED on the left.
     */
    static final class Bezel extends Drawable {
        static final float TOP_DP = 26, SIDE_DP = 34, BOTTOM_DP = 16;

        private final float dp;
        private final int color;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        private final RectF r = new RectF();

        Bezel(float dp, int color) {
            this.dp = dp;
            this.color = color;
            text.setColor(0xFFE2E2EA);
            text.setTextAlign(Paint.Align.CENTER);
            text.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL));
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float s = 12 * dp, big = 36 * dp;
            r.set(b);
            path.reset();
            path.addRoundRect(r, new float[]{s, s, s, s, big, big, s, s}, Path.Direction.CW);
            paint.setShader(null);
            paint.setColor(color);
            c.drawPath(path, paint);

            // title between two pairs of lines (magenta over navy)
            float ty = b.top + TOP_DP * dp / 2;
            text.setTextSize(9.5f * dp);
            String title = "DOT MATRIX WITH STEREO SOUND";
            float tw = text.measureText(title);
            float cx = b.exactCenterX();
            c.drawText(title, cx, ty - (text.descent() + text.ascent()) / 2, text);
            float gap = 8 * dp, edge = 14 * dp, th = 2 * dp;
            for (int side = 0; side < 2; side++) {
                float l = side == 0 ? b.left + edge : cx + tw / 2 + gap;
                float rr = side == 0 ? cx - tw / 2 - gap : b.right - edge;
                if (rr <= l) continue;
                paint.setColor(0xFF9B2252);
                c.drawRect(l, ty - th - dp * 0.5f, rr, ty - dp * 0.5f, paint);
                paint.setColor(0xFF2C3384);
                c.drawRect(l, ty + dp * 0.5f, rr, ty + th + dp * 0.5f, paint);
            }

            // battery LED, lit, with its label under it
            float lx = b.left + SIDE_DP * dp / 2, ly = b.exactCenterY() - 8 * dp, lr = 4 * dp;
            paint.setShader(new RadialGradient(lx, ly, lr * 2.6f, 0x80FF2A2A, 0x00FF2A2A, Shader.TileMode.CLAMP));
            c.drawCircle(lx, ly, lr * 2.6f, paint);
            paint.setShader(new RadialGradient(lx - lr * 0.3f, ly - lr * 0.3f, lr, 0xFFFF8A80, 0xFFD01818, Shader.TileMode.CLAMP));
            c.drawCircle(lx, ly, lr, paint);
            paint.setShader(null);
            text.setTextSize(6.5f * dp);
            c.drawText("BATTERY", lx, ly + lr + 10 * dp, text);
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }

    /** Width of the empty column right of the keypad, and height of the band under it, in dp ({@link Speaker}). */
    static final float SPEAKER_DP = 150, SPEAKER_BAND_DP = 72;

    /**
     * The console's speaker in the bottom-right corner: six slanted slots cut in the shell,
     * a dark recess with a light lower edge.
     */
    static final class Speaker extends Drawable {
        private static final int SLOTS = 6;
        private final float dp;
        private final Paint hole = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lip = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final RectF r = new RectF();

        Speaker(float dp) {
            this.dp = dp;
            hole.setColor(0x55000000);
            lip.setColor(0x99FFFFFF);
        }

        @Override
        public void draw(Canvas c) {
            Rect b = getBounds();
            float w = 6 * dp, len = 44 * dp, gap = 13 * dp;
            // clear of the large rounded corner of the shell
            float right = b.right - 46 * dp, cy = b.top + b.height() * 0.5f;
            for (int i = 0; i < SLOTS; i++) {
                float cx = right - (SLOTS - 1 - i) * gap;
                c.save();
                c.rotate(30, cx, cy); // top leaning right, like the console
                r.set(cx - w / 2, cy - len / 2, cx + w / 2, cy + len / 2);
                r.offset(dp * 0.8f, dp * 0.8f);
                c.drawRoundRect(r, w / 2, w / 2, lip);
                r.offset(-dp * 0.8f, -dp * 0.8f);
                c.drawRoundRect(r, w / 2, w / 2, hole);
                c.restore();
            }
        }

        @Override public void setAlpha(int alpha) { }
        @Override public void setColorFilter(ColorFilter cf) { }
        @Override public int getOpacity() { return PixelFormat.TRANSLUCENT; }
    }
}
