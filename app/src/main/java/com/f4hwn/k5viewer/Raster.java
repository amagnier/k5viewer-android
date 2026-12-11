package com.f4hwn.k5viewer;

/** Drawing into a 1-bit LCD frame buffer (one bit per pixel, row-major, LSB first). */
final class Raster {

    static final int W = K5ViewerProtocol.WIDTH;
    static final int H = K5ViewerProtocol.HEIGHT;

    // 5x7 font, one string per row ('#' = pixel on). Lowercase adds an 8th row for descenders.
    private static final String[][] FONT = {
            {"A", ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},
            {"B", "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####."},
            {"C", ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###."},
            {"D", "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####."},
            {"E", "#####", "#....", "#....", "####.", "#....", "#....", "#####"},
            {"F", "#####", "#....", "#....", "####.", "#....", "#....", "#...."},
            {"G", ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###."},
            {"H", "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#"},
            {"I", ".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###."},
            {"J", "..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##.."},
            {"K", "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#"},
            {"L", "#....", "#....", "#....", "#....", "#....", "#....", "#####"},
            {"M", "#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#"},
            {"N", "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#"},
            {"O", ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            {"P", "####.", "#...#", "#...#", "####.", "#....", "#....", "#...."},
            {"Q", ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#"},
            {"R", "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#"},
            {"S", ".####", "#....", "#....", ".###.", "....#", "....#", "####."},
            {"T", "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#.."},
            {"U", "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###."},
            {"V", "#...#", "#...#", "#...#", ".#.#.", ".#.#.", "..#..", "..#.."},
            {"W", "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "#.#.#", ".#.#."},
            {"X", "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#"},
            {"Y", "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#.."},
            {"Z", "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####"},
            {"0", ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###."},
            {"1", "..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###."},
            {"2", ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####"},
            {"3", "#####", "...#.", "..#..", "...#.", "....#", "#...#", ".###."},
            {"4", "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#."},
            {"5", "#####", "#....", "####.", "....#", "....#", "#...#", ".###."},
            {"6", "..##.", ".#...", "#....", "####.", "#...#", "#...#", ".###."},
            {"7", "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#..."},
            {"8", ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###."},
            {"9", ".###.", "#...#", "#...#", ".####", "....#", "...#.", ".##.."},
            {".", ".....", ".....", ".....", ".....", ".....", ".##..", ".##.."},
            {":", ".....", ".##..", ".##..", ".....", ".##..", ".##..", "....."},
            {"-", ".....", ".....", ".....", "#####", ".....", ".....", "....."},
            {"/", ".....", "....#", "...#.", "..#..", ".#...", "#....", "....."},
            {">", ".#...", "..#..", "...#.", "....#", "...#.", "..#..", ".#..."},
            {"*", ".....", "..#..", "#.#.#", ".###.", "#.#.#", "..#..", "....."},
            {"_", ".....", ".....", ".....", ".....", ".....", ".....", "#####"},
            {"!", "..#..", "..#..", "..#..", "..#..", "..#..", ".....", "..#.."},
            {"…", ".....", ".....", ".....", ".....", ".....", ".....", "#.#.#"},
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

    private final byte[] buf;

    Raster(byte[] buf) {
        this.buf = buf;
    }

    void clear() {
        java.util.Arrays.fill(buf, (byte) 0);
    }

    void set(int x, int y) {
        if (x < 0 || x >= W || y < 0 || y >= H) return;
        int i = y * W + x;
        buf[i >> 3] |= (byte) (1 << (i & 7));
    }

    void unset(int x, int y) {
        if (x < 0 || x >= W || y < 0 || y >= H) return;
        int i = y * W + x;
        buf[i >> 3] &= (byte) ~(1 << (i & 7));
    }

    boolean get(int x, int y) {
        if (x < 0 || x >= W || y < 0 || y >= H) return false;
        int i = y * W + x;
        return (buf[i >> 3] & (1 << (i & 7))) != 0;
    }

    /** Bresenham line, both ends included; {@code dotted} draws every other pixel. */
    void line(int x0, int y0, int x1, int y1, boolean dotted) {
        int dx = Math.abs(x1 - x0), dy = -Math.abs(y1 - y0);
        int sx = x0 < x1 ? 1 : -1, sy = y0 < y1 ? 1 : -1;
        int err = dx + dy, n = 0;
        while (true) {
            if (!dotted || (n++ & 1) == 0) set(x0, y0);
            if (x0 == x1 && y0 == y1) return;
            int e2 = 2 * err;
            if (e2 >= dy) { err += dy; x0 += sx; }
            if (e2 <= dx) { err += dx; y0 += sy; }
        }
    }

    void line(int x0, int y0, int x1, int y1) {
        line(x0, y0, x1, y1, false);
    }

    void fill(int x, int y, int w, int h) {
        for (int j = y; j < y + h; j++) for (int i = x; i < x + w; i++) set(i, j);
    }

    void frame(int x, int y, int w, int h) {
        line(x, y, x + w - 1, y);
        line(x, y + h - 1, x + w - 1, y + h - 1);
        line(x, y, x, y + h - 1);
        line(x + w - 1, y, x + w - 1, y + h - 1);
    }

    /** The part of a circle between two angles (radians, 0 = right, clockwise on screen). */
    void arc(float cx, float cy, float r, double from, double to, boolean dotted) {
        int steps = Math.max(8, (int) (Math.abs(to - from) * r * 1.5));
        for (int k = 0; k <= steps; k++) {
            if (dotted && (k & 1) == 1) continue;
            double a = from + (to - from) * k / steps;
            set(Math.round(cx + (float) Math.cos(a) * r), Math.round(cy + (float) Math.sin(a) * r));
        }
    }

    void circle(float cx, float cy, float r, boolean dotted) {
        arc(cx, cy, r, 0, 2 * Math.PI, dotted);
    }

    static int textWidth(String text, int scale) {
        return text.isEmpty() ? 0 : text.length() * 6 * scale - scale;
    }

    /** Text with its top-left corner at (x, y); returns the x after the last character. */
    int text(String text, int x, int y, int scale) {
        int advance = 6 * scale;
        for (int i = 0; i < text.length(); i++, x += advance) {
            String[] glyph = glyph(text.charAt(i));
            if (glyph == null) continue;
            for (int r = 0; r < glyph.length - 1; r++) {
                for (int c = 0; c < 5; c++) {
                    if (glyph[r + 1].charAt(c) == '#') fill(x + c * scale, y + r * scale, scale, scale);
                }
            }
        }
        return x;
    }

    /** Text centered horizontally on the screen. */
    void textCentered(String text, int y, int scale) {
        text(text, (W - textWidth(text, scale)) / 2, y, scale);
    }

    /** A sprite with each of its pixels drawn {@code scale} x {@code scale}. */
    void blit(String[] sprite, int x0, int y0, int scale) {
        for (int r = 0; r < sprite.length; r++) {
            String row = sprite[r];
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') fill(x0 + c * scale, y0 + r * scale, scale, scale);
            }
        }
    }

    void blit(String[] sprite, int x0, int y0) {
        for (int r = 0; r < sprite.length; r++) {
            String row = sprite[r];
            for (int c = 0; c < row.length(); c++) {
                if (row.charAt(c) == '#') set(x0 + c, y0 + r);
            }
        }
    }

    private static String[] glyph(char ch) {
        for (String[] g : FONT) if (g[0].charAt(0) == ch) return g;
        return null;
    }
}
