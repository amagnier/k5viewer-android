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
    };

    private final byte[] frame = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final byte[] snapshot = new byte[K5ViewerProtocol.FRAME_SIZE];
    private final int[] colEdge = new int[W + 1];
    private final int[] rowEdge = new int[H + 1];
    private final Paint pixelPaint = new Paint(); // no anti-aliasing: hard edges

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

        boolean show;
        synchronized (frame) {
            show = hasFrame;
            if (show) System.arraycopy(frame, 0, snapshot, 0, snapshot.length);
        }
        // No radio frame: draw the message (and the USB symbol) into the same
        // 128x64 grid, so it looks like the radio's own LCD
        if (!show) renderPlaceholder();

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
        if (theme == THEME_TERMINAL) drawCrt(canvas);
    }

    private android.graphics.RadialGradient crtShade;
    private final Paint crtPaint = new Paint();

    /** CRT look: a dark scanline under each pixel row, a faint glow in the middle, darker corners. */
    private void drawCrt(Canvas canvas) {
        float cell = (float) (rowEdge[H] - rowEdge[0]) / H;
        if (cell >= 3) {
            crtPaint.setShader(null);
            crtPaint.setColor(0x55000000);
            float line = Math.max(1, Math.round(cell * 0.28f));
            for (int y = 0; y < H; y++) {
                canvas.drawRect(0, rowEdge[y + 1] - line, getWidth(), rowEdge[y + 1], crtPaint);
            }
        }
        if (crtShade == null) {
            crtShade = new android.graphics.RadialGradient(getWidth() / 2f, getHeight() / 2f,
                    Math.max(getWidth(), getHeight()) * 0.62f,
                    new int[]{0x1E46FF7E, 0x00000000, 0x99000000}, new float[]{0f, 0.55f, 1f},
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

    // 5x7 font, one string per row ('#' = pixel on). Lowercase adds an 8th row for
    // descenders. Only the letters the app shows.
    private static final String[][] FONT = {
            {"B", "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."},
            {"P", "####.", "#...#", "#...#", "####.", "#....", "#....", "#...."},
            {"S", ".####", "#....", "#....", ".###.", "....#", "....#", "####."},
            {"U", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            {"A", ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},
            {"D", "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."},
            {"G", ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."},
            {"I", ".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."},
            {"N", "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"},
            {"O", ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            {"R", "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"},
            {"T", "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."},
            {"W", "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."},
            {"\u2026", ".....", ".....", ".....", ".....", ".....", ".....", "#.#.#"},
            {"a", ".....", ".....", ".###.", "....#", ".####", "#...#", ".####", "....."},
            {"c", ".....", ".....", ".###.", "#...#", "#....", "#...#", ".###.", "....."},
            {"e", ".....", ".....", ".###.", "#...#", "#####", "#....", ".###.", "....."},
            {"l", ".##..", "..#..", "..#..", "..#..", "..#..", "..#..", ".###.", "....."},
            {"n", ".....", ".....", "#.##.", "##..#", "#...#", "#...#", "#...#", "....."},
            {"o", ".....", ".....", ".###.", "#...#", "#...#", "#...#", ".###.", "....."},
            {"p", ".....", ".....", "####.", "#...#", "#...#", "####.", "#....", "#...."},
            {"s", ".....", ".....", ".####", "#....", ".###.", "....#", "####.", "....."},
            {"t", "..#..", "..#..", "#####", "..#..", "..#..", "..#..", "...##", "....."},
    };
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
        java.util.Arrays.fill(snapshot, (byte) 0);
        int textH = 7 * TEXT_SCALE;
        int textY = usbHint ? 13 : (H - textH) / 2;
        drawText(placeholder, textY, TEXT_SCALE);
        if (usbHint) {
            blit(USB, (W - USB[0].length()) / 2, 33);
            drawText(USB_PROMPT, 53, 1);
        }
    }

    private void drawText(String text, int top, int scale) {
        int advance = 6 * scale;
        int x = (W - (text.length() * advance - scale)) / 2;
        for (int i = 0; i < text.length(); i++, x += advance) {
            String[] glyph = glyph(text.charAt(i));
            if (glyph == null) continue;
            for (int r = 0; r < glyph.length - 1; r++) {
                for (int c = 0; c < 5; c++) {
                    if (glyph[r + 1].charAt(c) != '#') continue;
                    for (int dy = 0; dy < scale; dy++)
                        for (int dx = 0; dx < scale; dx++)
                            setPx(x + c * scale + dx, top + r * scale + dy, true);
                }
            }
        }
    }

    private static String[] glyph(char ch) {
        for (String[] g : FONT) if (g[0].charAt(0) == ch) return g;
        return null;
    }

    private void blit(String[] sprite, int x0, int y0) {
        for (int r = 0; r < sprite.length; r++) {
            String row = sprite[r];
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') setPx(x0 + c, y0 + r, true);
            }
        }
    }

    private void setPx(int x, int y, boolean on) {
        if (x < 0 || x >= W || y < 0 || y >= H) return;
        int i = y * W + x;
        if (on) snapshot[i >> 3] |= (byte) (1 << (i & 7));
        else snapshot[i >> 3] &= (byte) ~(1 << (i & 7));
    }

    private boolean isOn(int y, int x) {
        int i = y * W + x;
        return (snapshot[i >> 3] & (1 << (i & 7))) != 0;
    }
}
