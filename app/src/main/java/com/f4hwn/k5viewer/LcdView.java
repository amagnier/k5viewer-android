package com.f4hwn.k5viewer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.View;

/**
 * Renders the radio's 128x64 frame buffer. Each LCD pixel is drawn as a solid
 * rectangle snapped to device pixels, so the image stays sharp at any scale
 * (a scaled bitmap gets filtered and looks blurry). Tap to change backlight color.
 */
final class LcdView extends View {

    private static final int W = K5ViewerProtocol.WIDTH;
    private static final int H = K5ViewerProtocol.HEIGHT;
    // Blank border, in LCD pixels, between the image and the bezel
    private static final int MARGIN = 1;
    private static final int CELLS_W = W + 2 * MARGIN;
    private static final int CELLS_H = H + 2 * MARGIN;

    // {background, pixel} pairs
    private static final int[][] THEMES = {
            {0xFFE9EEF0, 0xFF1C2126}, // white backlight (like the K1 / K5 V3)
            {0xFFF2B33D, 0xFF2A1E08}, // amber
            {0xFF9FD86B, 0xFF14240A}, // green
            {0xFF101418, 0xFF7FD4FF}, // dark
    };

    private final byte[] frame = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final byte[] snapshot = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final int[] colEdge = new int[W + 1];
    private final int[] rowEdge = new int[H + 1];
    private final Paint pixelPaint = new Paint(); // no anti-aliasing: hard edges
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private int theme;
    private boolean hasFrame;
    private String placeholder = "";

    LcdView(Context context) {
        super(context);
        textPaint.setTextAlign(Paint.Align.CENTER);
        setOnClickListener(v -> {
            theme = (theme + 1) % THEMES.length;
            invalidate();
        });
    }

    /** May be called from any thread. */
    void setFrame(byte[] data) {
        synchronized (frame) {
            System.arraycopy(data, 0, frame, 0, frame.length);
            hasFrame = true;
        }
        postInvalidateOnAnimation();
    }

    void clear(String message) {
        synchronized (frame) {
            hasFrame = false;
        }
        placeholder = message;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        // Keep the 2:1 aspect, fitting inside the height too when it is constrained
        int w = MeasureSpec.getSize(widthSpec);
        int h = w * CELLS_H / CELLS_W;
        int maxH = MeasureSpec.getSize(heightSpec);
        if (MeasureSpec.getMode(heightSpec) != MeasureSpec.UNSPECIFIED && h > maxH) {
            h = maxH;
            w = h * CELLS_W / CELLS_H;
        }
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        // Integer pixel boundaries: every LCD pixel covers whole device pixels
        for (int i = 0; i <= W; i++) colEdge[i] = Math.round((float) (i + MARGIN) * w / CELLS_W);
        for (int i = 0; i <= H; i++) rowEdge[i] = Math.round((float) (i + MARGIN) * h / CELLS_H);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int bg = THEMES[theme][0];
        int fg = THEMES[theme][1];
        canvas.drawColor(bg);

        boolean show;
        synchronized (frame) {
            show = hasFrame;
            if (show) System.arraycopy(frame, 0, snapshot, 0, snapshot.length);
        }

        if (show) {
            pixelPaint.setColor(fg);
            for (int y = 0; y < H; y++) {
                int top = rowEdge[y];
                int bottom = rowEdge[y + 1];
                // Merge horizontal runs of dark pixels into one rectangle
                int x = 0;
                while (x < W) {
                    if (!isOn(y, x)) {
                        x++;
                        continue;
                    }
                    int start = x;
                    while (x < W && isOn(y, x)) x++;
                    canvas.drawRect(colEdge[start], top, colEdge[x], bottom, pixelPaint);
                }
            }
        } else {
            textPaint.setColor(Color.argb(160, Color.red(fg), Color.green(fg), Color.blue(fg)));
            textPaint.setTextSize(getHeight() / 9f);
            float y = getHeight() / 2f - (textPaint.descent() + textPaint.ascent()) / 2;
            canvas.drawText(placeholder, getWidth() / 2f, y, textPaint);
        }
    }

    private boolean isOn(int y, int x) {
        int i = y * W + x;
        return (snapshot[i >> 3] & (1 << (i & 7))) != 0;
    }
}
