package com.f4hwn.k5viewer;

/**
 * Short start-up animations played on the LCD when the app starts, one per skin,
 * each after the skin's inspiration. Stateless: every frame is drawn from the time
 * since the start, so a dropped frame never puts an animation out of step.
 */
final class BootAnimation {

    static final int NONE = -1;
    /** Handheld radio: a cat leaps over a little handheld, then the brand. */
    static final int CAT = 0;
    /** Base station: a wireframe surface plot of a moving 3D function. */
    static final int SURFACE = 1;
    /** Instrument panel: a radar scope sweeps while the built-in self test runs. */
    static final int RADAR = 2;
    /** Desktop media player: a scrolling title over a dancing spectrum analyzer. */
    static final int SPECTRUM = 3;
    /** Handheld console: the power-on screen, the brand creeping down to the middle. */
    static final int BOOT_SCROLL = 4;
    /** Field computer: the CRT warms up and a noisy scope trace settles as the frequency locks. */
    static final int SIGNAL_LOCK = 5;
    /** High contrast: the model name and a progress bar; no motion beyond the bar, no flashing. */
    static final int PROGRESS = 6;
    /** Lunar lander: a lander game, the craft braking down onto the 5X pad under its HUD. */
    static final int LANDER = 7;

    private BootAnimation() {}

    /** Draws the frame at {@code t} ms; returns false once the animation is over. */
    static boolean render(int style, Raster r, long t, String model) {
        r.clear();
        switch (style) {
            case CAT: return cat(r, t, model);
            case SURFACE: return surfacePlot(r, t);
            case RADAR: return radar(r, t);
            case SPECTRUM: return spectrum(r, t);
            case BOOT_SCROLL: return bootScroll(r, t);
            case SIGNAL_LOCK: return signalLock(r, t);
            case PROGRESS: return progress(r, t, model);
            case LANDER: return lander(r, t);
            default: return false;
        }
    }

    private static float clamp(float x) {
        return x < 0 ? 0 : x > 1 ? 1 : x;
    }

    /** Fast start, slow finish. */
    private static float easeOut(float x) {
        x = 1 - clamp(x);
        return 1 - x * x * x;
    }

    // ---- Handheld radio ----

    // a cat seen from the side, facing right, 16 x 9 ('#' = pixel on)
    private static final String[] CAT_RUN_OPEN = {
            "............#.#.",
            ".#.........#####",
            ".#.........##.##",
            "..#........#####",
            "...############.",
            "...###########..",
            "...##.......##..",
            "..#..........#..",
            ".#............#.",
    };
    private static final String[] CAT_RUN_GATHERED = {
            "............#.#.",
            ".#.........#####",
            ".#.........##.##",
            "..#........#####",
            "...############.",
            "...###########..",
            "....##....##....",
            ".....#....#.....",
            ".....#....#.....",
    };
    private static final String[] CAT_LEAP = {
            "............#.#.",
            "#..........#####",
            ".#.........##.##",
            "..#........#####",
            "...############.",
            "...###########..",
            ".##..........##.",
            "#..............#",
            "................",
    };
    private static final String[] CAT_SIT = {
            "........#.#.....",
            ".......#####....",
            ".......##.##....",
            ".......#####....",
            "........###.....",
            ".......#####....",
            "......######....",
            ".#....######....",
            "..####.#..#.....",
    };
    // the hurdle: a little handheld radio with its antenna
    private static final String[] HANDHELD = {
            "..#.....",
            "########",
            "#......#",
            "#.####.#",
            "#.####.#",
            "#......#",
            "#.#.#..#",
            "#......#",
            "#.#.#..#",
            "########",
    };
    private static final int GROUND = 61;

    /** A cat runs in, leaps over a handheld radio, lands and sits; then the brand shows up. */
    private static boolean cat(Raster r, long t, String model) {
        // everything at twice the sprite size: the cat is 32 x 18 on screen
        r.line(0, GROUND, Raster.W - 1, GROUND);
        r.blit(HANDHELD, 56, GROUND - 2 * HANDHELD.length, 2);
        int top = GROUND - 2 * CAT_SIT.length;
        if (t < 600) {
            // running in, legs alternating
            int x = -32 + (int) (36 * t / 600);
            r.blit((t / 90) % 2 == 0 ? CAT_RUN_OPEN : CAT_RUN_GATHERED, x, top, 2);
        } else if (t < 1400) {
            // the leap: a parabola clearing the radio, landing on the spot where it sits
            float k = (t - 600) / 800f;
            int x = 4 + Math.round(88 * k);
            int lift = Math.round(4 * 32 * k * (1 - k));
            r.blit(CAT_LEAP, x, top - lift, 2);
        } else if (t < 1600) {
            // landed, legs gathered under it
            r.blit(CAT_RUN_GATHERED, 92, top, 2);
        } else {
            r.blit(CAT_SIT, 92, top, 2);
            if (t > 1750) r.textCentered("QUANSHENG", 3, 2);
            if (t > 2050) r.textCentered(model, 21, 1);
        }
        return t < 3200;
    }

    // ---- Base station ----

    private static final int GRID = 11, SAMPLES = 24;

    /** The height of the surface at (x, y) in [-1, 1]: a peak and a trough circling each other over a ripple. */
    private static double surface(double x, double y, double phase, double amp) {
        double ax = 0.45 * Math.cos(phase), ay = 0.45 * Math.sin(phase);
        double peak = Math.exp(-((x - ax) * (x - ax) + (y - ay) * (y - ay)) * 5);
        double trough = Math.exp(-((x + ax) * (x + ax) + (y + ay) * (y + ay)) * 5);
        double ripple = 0.08 * Math.sin(4 * x + 3 * y - phase * 2);
        return amp * (peak - 0.8 * trough + ripple);
    }

    /** A wireframe surface plot: the mesh rises from flat, its bumps orbit, the view turns slowly. */
    private static boolean surfacePlot(Raster r, long t) {
        double amp = easeOut(t / 700f);
        double phase = t / 1000.0 * 1.6;
        double az = -0.95 + t / 1000.0 * 0.2;
        double cosA = Math.cos(az), sinA = Math.sin(az);
        // dotted floor under the mesh, for depth
        int[][] floor = new int[4][];
        double[][] corners = {{-1, -1}, {1, -1}, {1, 1}, {-1, 1}};
        for (int i = 0; i < 4; i++) floor[i] = project(corners[i][0], corners[i][1], -0.9, cosA, sinA);
        for (int i = 0; i < 4; i++) {
            int[] p = floor[i], q = floor[(i + 1) % 4];
            r.line(p[0], p[1], q[0], q[1], true);
        }
        // mesh lines along x, then along y
        for (int dir = 0; dir < 2; dir++) {
            for (int g = 0; g < GRID; g++) {
                double fixed = -1 + 2.0 * g / (GRID - 1);
                int[] prev = null;
                for (int k = 0; k < SAMPLES; k++) {
                    double run = -1 + 2.0 * k / (SAMPLES - 1);
                    double x = dir == 0 ? run : fixed, y = dir == 0 ? fixed : run;
                    int[] p = project(x, y, surface(x, y, phase, amp), cosA, sinA);
                    if (prev != null) r.line(prev[0], prev[1], p[0], p[1]);
                    prev = p;
                }
            }
        }
        return t < 3000;
    }

    /** Turned by the azimuth, seen from a little above. */
    private static int[] project(double x, double y, double z, double cosA, double sinA) {
        double xr = x * cosA - y * sinA, yr = x * sinA + y * cosA;
        return new int[]{(int) Math.round(64 + xr * 42), (int) Math.round(31 + yr * 15 - z * 17)};
    }

    // ---- Instrument panel ----

    private static final float[][] BLIPS = {{0.9f, 17}, {2.3f, 24}, {3.6f, 9}, {4.7f, 21}, {5.6f, 13}};
    private static final String[] TEST = {"SELF TEST", "PWR....OK", "RF.....OK", "LCD....OK", "KEYS...OK"};

    private static boolean radar(Raster r, long t) {
        int cx = 31, cy = 31, rad = 29;
        r.circle(cx, cy, rad, false);
        r.circle(cx, cy, 15, true);
        r.line(cx - rad, cy, cx + rad, cy, true);
        r.line(cx, cy - rad, cx, cy + rad, true);

        // sweep from 12 o'clock, a dotted afterglow trailing it
        double sweep = -Math.PI / 2 + t / 1000.0 * 2 * Math.PI * 0.85;
        for (int k = 4; k >= 0; k--) {
            double a = sweep - k * 0.07;
            r.line(cx, cy, cx + (int) Math.round(Math.cos(a) * rad), cy + (int) Math.round(Math.sin(a) * rad), k > 0);
        }
        // echoes light up as the sweep passes and fade out a little later
        for (float[] b : BLIPS) {
            double behind = sweep - (-Math.PI / 2 + b[0]);
            if (behind < 0) continue;
            behind %= 2 * Math.PI;
            if (behind > 2.2) continue;
            int bx = cx + (int) Math.round(Math.cos(-Math.PI / 2 + b[0]) * b[1]);
            int by = cy + (int) Math.round(Math.sin(-Math.PI / 2 + b[0]) * b[1]);
            if (behind < 1.1) r.fill(bx - 1, by - 1, 3, 3);
            else r.set(bx, by);
        }

        // built-in test results, one line after the other
        int x = 70;
        for (int i = 0; i < TEST.length; i++) {
            if (t > 150 + i * 450L) r.text(TEST[i], x, 2 + i * 10, 1);
        }
        if (t > 2500) {
            // READY, reversed out of a solid box
            r.fill(x - 2, 52, Raster.W - x + 1, 11);
            int tx = x + (Raster.W - x - Raster.textWidth("READY", 1)) / 2;
            textInverse(r, "READY", tx, 54);
        }
        return t < 3300;
    }

    /** Text cleared out of an already filled area. */
    private static void textInverse(Raster r, String text, int x, int y) {
        Raster mask = new Raster(new byte[K5ViewerProtocol.FRAME_SIZE]);
        mask.text(text, x, y, 1);
        for (int j = y; j < y + 7; j++) {
            for (int i = x; i < x + Raster.textWidth(text, 1); i++) {
                if (mask.get(i, j)) r.unset(i, j);
            }
        }
    }

    // ---- Desktop media player ----

    private static final String MARQUEE = "*** QUANSHENG-AMP *** 128 KBPS 44 KHZ STEREO ***";

    private static boolean spectrum(Raster r, long t) {
        // title scrolling right to left, the play symbol and the elapsed time
        int mx = Raster.W - (int) (t * 0.07f);
        r.text(MARQUEE, mx, 1, 1);
        for (int i = 0; i < 4; i++) r.line(2 + i, 11 + i, 2 + i, 17 - i);
        r.text(String.format(java.util.Locale.ROOT, "00:%02d", t / 1000), 10, 11, 1);
        r.text("STEREO", Raster.W - Raster.textWidth("STEREO", 1) - 1, 11, 1);
        r.line(0, 20, Raster.W - 1, 20, true);

        // 16 bars, segmented like the classic visualizer, with peaks falling slowly
        float env = clamp(t / 300f) * clamp((3000 - t) / 400f);
        for (int i = 0; i < 16; i++) {
            int h = barHeight(i, t, env);
            int peak = h;
            for (int k = 1; k <= 12; k++) {
                long s = t - k * 50L;
                if (s < 0) break;
                peak = Math.max(peak, barHeight(i, s, env) - (int) (k * 50 * 0.03f));
            }
            int x = i * 8 + 1;
            for (int y = 63; y > 63 - h; y--) {
                if ((y & 1) == 1) r.line(x, y, x + 5, y);
            }
            if (peak > h + 1 && env > 0) r.line(x, 63 - peak, x + 5, 63 - peak);
        }
        return t < 3000;
    }

    private static int barHeight(int i, long t, float env) {
        double v = Math.abs(Math.sin(t * 0.009 * (1 + i * 0.37) + i) * 0.6 + Math.sin(t * 0.017 + i * 2.1) * 0.4);
        // the bass end is busier
        v *= 1 - i / 26.0;
        return (int) Math.round(v * 40 * env);
    }

    // ---- Handheld console ----

    private static final String BRAND = "QUANSHENG";
    private static final String[] REGISTERED = {
            "..###..",
            ".#...#.",
            "#.##..#",
            "#.#.#.#",
            "#.##..#",
            "#.#.#.#",
            ".#...#.",
            "..###..",
    };
    private static final int SCROLL_STEP_MS = 55;

    /**
     * After the handheld console's power-on screen: on a blank screen the brand, in heavy
     * type, creeps down one pixel at a time from above the top edge and stops in the middle;
     * then a small registered mark appears beside it.
     */
    private static boolean bootScroll(Raster r, long t) {
        int w = Raster.textWidth(BRAND, 2) + 1, h = 14;
        int x0 = (Raster.W - w) / 2, end = (Raster.H - h) / 2 - 2;
        int y = Math.min(end, -h + (int) (t / SCROLL_STEP_MS));
        heavyText(r, BRAND, x0, y);
        long stopped = t - (long) (end + h) * SCROLL_STEP_MS;
        if (stopped > 120) r.blit(REGISTERED, x0 + w + 1, end - 2);
        return stopped < 1300;
    }

    /** The 5 x 7 font at twice the size, each stroke one pixel wider: a heavy, blocky wordmark. */
    private static void heavyText(Raster r, String text, int x, int y) {
        Raster thin = new Raster(new byte[K5ViewerProtocol.FRAME_SIZE]);
        // drawn lower down so a wordmark partly above the top edge keeps its hidden rows
        int shift = 20;
        thin.text(text, x, y + shift, 2);
        for (int j = 0; j < Raster.H; j++) {
            for (int i = 0; i < Raster.W; i++) {
                if (thin.get(i, j) || thin.get(i - 1, j)) r.set(i, j - shift);
            }
        }
    }

    // ---- Field computer ----

    private static final int WARMUP_MS = 500, LOCK_MS = 2000, READY_HOLD_MS = 1200;
    private static final int SCOPE_TOP = 10, SCOPE_BOTTOM = 52, SCOPE_MID = 31;

    /** A repeatable pseudo-random number in [0, 1), for the trace's noise. */
    private static double hash(double a, double b) {
        double s = Math.sin(a * 12.9898 + b * 78.233) * 43758.5453;
        return s - Math.floor(s);
    }

    private static boolean signalLock(Raster r, long t) {
        if (t < 300) {
            // the beam: a dot opening into a line across the middle
            int half = Math.round(64 * easeOut(t / 300f));
            r.line(64 - half, 32, 63 + half, 32);
            return true;
        }
        if (t < WARMUP_MS) {
            // the line opens into a short-lived band, then the screen settles
            int band = Math.round(8 * (1 - Math.abs((t - 400) / 100f)));
            r.fill(0, 32 - band / 2, Raster.W, Math.max(1, band));
            return true;
        }
        long u = t - WARMUP_MS;
        float lock = clamp((u - 200) / (float) (LOCK_MS - 200));
        float noise = 1 - easeOut(lock);

        // the graticule
        int top = SCOPE_TOP, bottom = SCOPE_BOTTOM, mid = SCOPE_MID;
        r.frame(0, top, Raster.W, bottom - top + 1);
        for (int x = 32; x < Raster.W; x += 32) r.line(x, top + 2, x, bottom - 2, true);
        r.line(2, mid, Raster.W - 3, mid, true);
        for (int x = 4; x < Raster.W; x += 8) { r.set(x, mid - 1); r.set(x, mid + 1); }

        // the trace, drawn by the beam on its first pass, noisy until the signal locks
        double sweep = u < 500 ? 2 + (Raster.W - 4) * u / 500.0 : Raster.W - 2;
        long frameNo = u / 40;
        double amp = 6 + 12 * easeOut(lock);
        double k = 2 * Math.PI * 2.5 / (Raster.W - 2) * (1 + 0.5 * noise * Math.sin(u * 0.004));
        int px = -1, py = 0;
        for (int x = 1; x <= sweep; x++) {
            double y = mid - amp * Math.sin(k * x - u * 0.006) + noise * (hash(x, frameNo) - 0.5) * 22;
            int iy = (int) Math.max(top + 1, Math.min(bottom - 1, Math.round(y)));
            if (px >= 0) r.line(px, py, x, iy); else r.set(x, iy);
            px = x;
            py = iy;
        }

        // the frequency tuning in, and the signal bars
        double f = u >= LOCK_MS ? 145.5 : 145.5 + 24 * noise * Math.sin(u * 0.011);
        r.text("CH1", 1, 1, 1);
        r.text(String.format(java.util.Locale.US, "%07.3f", f), 26, 1, 1);
        r.text("MHZ", 72, 1, 1);
        for (int i = 0; i < 4; i++) {
            int h = 2 + i * 2;
            if (lock > (i + 1) / 4.2f) r.fill(104 + i * 6, 8 - h, 4, h);
            else r.set(105 + i * 6, 7);
        }

        // the status line: scanning, then LOCK and a blinking prompt
        if (u < LOCK_MS) {
            r.text("SCAN...".substring(0, 4 + (int) (u / 200 % 4)), 1, 56, 1);
        } else {
            r.fill(1, 55, Raster.textWidth("LOCK", 1) + 2, 9);
            textInverse(r, "LOCK", 2, 56);
            int end = r.text("> READY", 76, 56, 1);
            if ((u / 400) % 2 == 0) r.fill(end + 1, 56, 5, 7);
        }
        return u < LOCK_MS + READY_HOLD_MS;
    }

    // ---- High contrast ----

    private static boolean progress(Raster r, long t, String model) {
        r.textCentered(model, 10, 3);
        int x = 14, y = 40, w = 100, h = 13;
        r.frame(x, y, w, h);
        r.frame(x + 1, y + 1, w - 2, h - 2);
        int fill = Math.round((w - 8) * easeOut(t / 1400f));
        r.fill(x + 4, y + 4, fill, h - 8);
        return t < 1800;
    }

    // ---- Lunar lander ----

    /** Jagged moonscape, left to right; the flat stretches are the landing pads. */
    private static final int[][] TERRAIN = {
            {0, 50}, {7, 44}, {13, 52}, {20, 47}, {27, 52}, {37, 52}, {43, 47}, {50, 43}, {56, 48},
            {63, 42}, {70, 49}, {79, 55}, {97, 55}, {103, 45}, {110, 52}, {117, 41}, {127, 47},
    };
    private static final String[] LANDER_SPRITE = {
            "..#####..",
            ".#.....#.",
            ".#.###.#.",
            ".#.....#.",
            "#########",
            ".#.....#.",
            "#.......#",
    };
    private static final int DESCENT_MS = 2600;
    /** Where the lander starts, and where it sets down on the 5X pad (sprite top-left). */
    private static final int LANDER_X0 = 4, LANDER_Y0 = 17, PAD_X = 84, PAD_Y = 55 - 7;

    /** The lander's top-left corner at {@code t} ms: drifting right, braking to a soft touchdown. */
    private static double[] landerAt(long t) {
        float k = clamp(t / (float) DESCENT_MS);
        double x = LANDER_X0 + (PAD_X - LANDER_X0) * easeOut(k * 1.25f);
        // slow to start sinking (clearing the peaks), braked to zero at touchdown
        double y = LANDER_Y0 + (PAD_Y - LANDER_Y0) * (3 * k * k - 2 * k * k * k);
        return new double[]{x, y};
    }

    /**
     * A lander game: vector terrain with 2X and 5X pads, the fuel, altitude and speed readouts,
     * the craft firing its descent engine and braking thruster down onto the 5X pad, a puff of
     * dust, then the landing message and the points.
     */
    private static boolean lander(Raster r, long t) {
        for (int i = 1; i < TERRAIN.length; i++) {
            r.line(TERRAIN[i - 1][0], TERRAIN[i - 1][1], TERRAIN[i][0], TERRAIN[i][1]);
        }
        // the pads' score multipliers, under them
        r.text("2X", 27, 55, 1);
        r.text("5X", 83, 57, 1);
        // a few stars, clear of the messages
        for (int[] s : new int[][]{{40, 17}, {101, 18}, {6, 31}, {122, 34}, {18, 39}, {112, 27}}) r.set(s[0], s[1]);

        long u = Math.min(t, DESCENT_MS);
        double[] p = landerAt(u), q = landerAt(Math.max(0, u - 100));
        int x = (int) Math.round(p[0]), y = (int) Math.round(p[1]);
        boolean flying = t < DESCENT_MS;
        // readouts: speeds from the last 100 ms, scaled up like a game's
        int hs = flying ? (int) Math.round((p[0] - q[0]) * 40) : 0;
        int vs = flying ? (int) Math.round((p[1] - q[1]) * 40) : 0;
        int alt = (int) Math.round((PAD_Y - p[1]) * 25);
        int fuel = 840 - (int) (u * 0.21f);
        r.text(String.format(java.util.Locale.ROOT, "FUEL %04d", fuel), 0, 0, 1);
        r.text(String.format(java.util.Locale.ROOT, "ALT %04d", alt), 81, 0, 1);
        r.text(String.format(java.util.Locale.ROOT, "HS %03d", hs), 0, 8, 1);
        r.text(String.format(java.util.Locale.ROOT, "VS %03d", vs), 93, 8, 1);

        r.blit(LANDER_SPRITE, x, y);
        if (flying) {
            // descent engine: a flickering flame under the craft, shorter as it slows down
            float k = u / (float) DESCENT_MS;
            int len = 2 + Math.round(5 * (1 - k)) + (int) ((t / 70) % 2);
            for (int j = 0; j < len; j++) {
                int half = j < 3 ? 1 : 0;
                r.line(x + 4 - half, y + 7 + j, x + 4 + half, y + 7 + j);
            }
            // braking the drift: puffs from the thruster on the leading side
            if (hs > 6 && (t / 90) % 2 == 0) {
                r.set(x + 10, y + 2);
                r.set(x + 12, y + 1);
                r.set(x + 12, y + 3);
            }
            return true;
        }
        long after = t - DESCENT_MS;
        if (after < 450) {
            // dust thrown out along the pad
            int d = 2 + (int) (after / 45);
            for (int s = -1; s <= 1; s += 2) {
                r.set(x + 4 + s * (5 + d), 53 - (int) (after / 150));
                r.set(x + 4 + s * (3 + d / 2), 54);
            }
        }
        if (after > 300) r.textCentered("GOOD LANDING", 19, 1);
        if (after > 800) r.textCentered("5X  250 POINTS", 28, 1);
        return after < 1900;
    }
}
