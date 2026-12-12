package com.f4hwn.k5viewer;

import android.content.Context;
import android.graphics.Canvas;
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

    static final int THEME_AMBER = 1;
    static final int THEME_DARK = 3;
    static final int THEME_PLAYER = 5;
    static final int THEME_DMG = 6;
    static final int THEME_HIGH_CONTRAST = 7;
    static final int THEME_TERMINAL = 8;
    static final int THEME_SCOPE = 9;

    // {background, pixel} pairs; a pixel color with alpha lets the backlight show through
    private static final int[][] THEMES = {
            {0xFFE9EEF0, 0xFF1C2126}, // white backlight (like the K1 / K5 V3)
            {0xFFF2B33D, 0xFF2A1E08}, // amber
            {0xFF9FD86B, 0xFF14240A}, // green
            {0xFF101418, 0xFF7FD4FF}, // dark
            {0xFFF08A24, 0xC0301404}, // orange, pixels slightly see-through (75 %)
            {0xFF000000, 0xFF00E81A}, // media player: phosphor green on black
            {0xFFA3AA68, 0xFF2C3320}, // handheld game console: dark olive on grey-green, dot matrix
            {0xFFFFFFFF, 0xFF000000}, // high contrast: pure black on pure white (21:1)
            {0xFF07150A, 0xFF46FF7E}, // field terminal: phosphor green CRT, with scanlines
            {0xFF0E1A12, 0xFFC4F0A4}, // lunar lander: pale green on a scope CRT, with a reticle
    };

    private final byte[] frame = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final byte[] snapshot = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final int[] colEdge = new int[W + 1];
    private final int[] rowEdge = new int[H + 1];
    private final Paint pixelPaint = new Paint(); // no anti-aliasing: hard edges
    private final Raster raster = new Raster(snapshot);
    private int bootStyle = BootAnimation.NONE;
    private long bootStart;
    private String bootModel;

    private int theme;
    private boolean hasFrame;
    private String placeholder = "";
    private boolean usbHint;

    LcdView(Context context) {
        super(context);
        setOnClickListener(v -> {
            theme = (theme + 1) % THEMES.length;
            invalidate();
        });
    }

    /**
     * Plays a start-up animation ({@link BootAnimation}); radio frames arriving meanwhile
     * show once it is over.
     */
    void playBoot(int style, String model) {
        bootStyle = style;
        bootModel = model;
        bootStart = android.os.SystemClock.uptimeMillis();
        invalidate();
    }

    void setTheme(int theme) {
        this.theme = theme;
        invalidate();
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
        clear(message, false);
    }

    /** @param usbHint also show a USB symbol under the message */
    void clear(String message, boolean usbHint) {
        synchronized (frame) {
            hasFrame = false;
        }
        placeholder = message;
        this.usbHint = usbHint;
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
        crtShade = null;
        // Integer pixel boundaries: every LCD pixel covers whole device pixels
        for (int i = 0; i <= W; i++) colEdge[i] = Math.round((float) (i + MARGIN) * w / CELLS_W);
        for (int i = 0; i <= H; i++) rowEdge[i] = Math.round((float) (i + MARGIN) * h / CELLS_H);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        int bg = THEMES[theme][0];
        int fg = THEMES[theme][1];
        canvas.drawColor(bg);
        if (theme == THEME_SCOPE) drawReticle(canvas);

        boolean booting = bootStyle != BootAnimation.NONE
                && BootAnimation.render(bootStyle, raster, android.os.SystemClock.uptimeMillis() - bootStart, bootModel);
        if (booting) {
            postInvalidateOnAnimation();
        } else {
            bootStyle = BootAnimation.NONE;
            boolean show;
            synchronized (frame) {
                show = hasFrame;
                if (show) System.arraycopy(frame, 0, snapshot, 0, snapshot.length);
            }
            // No radio frame: draw the message (and the USB symbol) into the same
            // 128x64 grid, so it looks like the radio's own LCD
            if (!show) renderPlaceholder();
        }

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
        if (theme == THEME_DMG) drawDotGaps(canvas, bg);
        if (theme == THEME_TERMINAL) drawCrt(canvas, 0x1E46FF7E);
        if (theme == THEME_SCOPE) drawCrt(canvas, 0x1A9CF08A);
    }

    private android.graphics.RadialGradient crtShade;
    private int crtGlow;
    private final Paint crtPaint = new Paint();
    private final Paint reticlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    /**
     * A scope reticle etched in the glass, under the picture: rings around the middle, a
     * crosshair with a graduated horizontal axis, and ticks around the outer ring.
     */
    private void drawReticle(Canvas canvas) {
        float w = getWidth(), h = getHeight(), cx = w / 2f, cy = h / 2f;
        float line = Math.max(1f, h / 160f);
        reticlePaint.setStyle(Paint.Style.STROKE);
        reticlePaint.setStrokeWidth(line);
        reticlePaint.setColor(0x4A8FD07A);
        float outer = h * 0.47f;
        canvas.drawCircle(cx, cy, outer, reticlePaint);
        canvas.drawCircle(cx, cy, h * 0.27f, reticlePaint);
        canvas.drawLine(0, cy, w, cy, reticlePaint);
        canvas.drawLine(cx, 0, cx, h, reticlePaint);
        // graduations along the horizontal axis, longer every fifth
        float step = w / 40f;
        for (int i = -20; i <= 20; i++) {
            float x = cx + i * step, tick = h * (i % 5 == 0 ? 0.045f : 0.022f);
            canvas.drawLine(x, cy - tick, x, cy + tick, reticlePaint);
        }
        // ticks just outside the outer ring, every 10 degrees
        for (int a = 0; a < 360; a += 10) {
            double rad = Math.toRadians(a);
            float c = (float) Math.cos(rad), s = (float) Math.sin(rad), len = h * (a % 30 == 0 ? 0.05f : 0.025f);
            canvas.drawLine(cx + c * outer, cy + s * outer, cx + c * (outer + len), cy + s * (outer + len), reticlePaint);
        }
    }

    /** CRT look: a dark scanline under each pixel row, a faint glow in the middle, darker corners. */
    private void drawCrt(Canvas canvas, int glow) {
        float cell = (float) (rowEdge[H] - rowEdge[0]) / H;
        if (cell >= 3) {
            crtPaint.setShader(null);
            crtPaint.setColor(0x55000000);
            float line = Math.max(1, Math.round(cell * 0.28f));
            for (int y = 0; y < H; y++) {
                canvas.drawRect(0, rowEdge[y + 1] - line, getWidth(), rowEdge[y + 1], crtPaint);
            }
        }
        if (crtShade == null || crtGlow != glow) {
            crtGlow = glow;
            crtShade = new android.graphics.RadialGradient(getWidth() / 2f, getHeight() / 2f,
                    Math.max(getWidth(), getHeight()) * 0.62f,
                    new int[]{glow, 0x00000000, 0x99000000}, new float[]{0f, 0.55f, 1f},
                    android.graphics.Shader.TileMode.CLAMP);
        }
        crtPaint.setShader(crtShade);
        canvas.drawRect(0, 0, getWidth(), getHeight(), crtPaint);
    }

    /** Thin backlight-colored lines between the pixels, so they read as separate dots. */
    private void drawDotGaps(Canvas canvas, int bg) {
        float cell = (float) (colEdge[W] - colEdge[0]) / W;
        if (cell < 3) return; // too small to show a gap
        pixelPaint.setColor(bg);
        float g = Math.max(1, Math.round(cell * 0.10f));
        for (int i = 1; i < W; i++) canvas.drawRect(colEdge[i] - g / 2, rowEdge[0], colEdge[i] + g / 2, rowEdge[H], pixelPaint);
        for (int i = 1; i < H; i++) canvas.drawRect(colEdge[0], rowEdge[i] - g / 2, colEdge[W], rowEdge[i] + g / 2, pixelPaint);
    }

    // ---- Placeholder, drawn in LCD pixels ----

    private static final int TEXT_SCALE = 2;
    private static final String USB_PROMPT = "Please connect USB";

    // USB symbol, same convention
    private static final String[] USB = {
            "...............##.......",
            "..............####......",
            "...........#######......",
            "..........#....##.......",
            ".###.....#..........#...",
            "#####...#...........##..",
            "########################",
            "#####......#........##..",
            ".###........#.......#...",
            ".............#..####....",
            "..............######....",
            "................####....",
            "................####....",
    };

    private void renderPlaceholder() {
        raster.clear();
        int textH = 7 * TEXT_SCALE;
        int textY = usbHint ? 13 : (H - textH) / 2;
        raster.textCentered(placeholder, textY, TEXT_SCALE);
        if (usbHint) {
            raster.blit(USB, (W - USB[0].length()) / 2, 33);
            raster.textCentered(USB_PROMPT, 53, 1);
        }
    }

    private boolean isOn(int y, int x) {
        int i = y * W + x;
        return (snapshot[i >> 3] & (1 << (i & 7))) != 0;
    }
}
