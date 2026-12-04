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
    /** Field computer: the CRT warms up, the boot log types itself out and the operator waves. */
    static final int TERMINAL = 5;
    /** High contrast: the model name and a progress bar; no motion beyond the bar, no flashing. */
    static final int PROGRESS = 6;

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
            case TERMINAL: return terminal(r, t);
            case PROGRESS: return progress(r, t, model);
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

    // short lines, leaving the right side of the screen to the operator
    private static final String[] LOG = {
            "FIELD TERM K5",
            "MEM..64K   OK",
            "RF MODULE  OK",
            "LCD 128X64 OK",
            "USB...STANDBY",
            "> READY",
    };
    private static final int CHAR_MS = 22, LINE_PAUSE_MS = 110, WARMUP_MS = 500;
    private static final int OPERATOR_X = 81, OPERATOR_Y = 2, OPERATOR_SCAN_MS = 600, WAVE_MS = 220;

    // the field operator: a headset with an antenna and a mic, a jumpsuit with a radio in the
    // chest pocket; arms down, then waving (23 x 30, drawn twice the size)
    private static final String[] OPERATOR_DOWN = {
            "........#..............",
            ".......###.............",
            "........#..............",
            "......########.........",
            ".....#........#........",
            "....#..........#.......",
            "...##..........##......",
            "..###..##..##..###.....",
            "..###..##..##..###.....",
            "..###..........###.....",
            "...###.#....#..##......",
            "....#.#.####...#.......",
            ".....#........#........",
            "......########.........",
            ".........##............",
            ".....##########........",
            "....#....##....##......",
            "...#.#...##....#.#.....",
            "...#.#.........#.#.....",
            "...#.#.####....#.#.....",
            "...#.#.#..#....#.#.....",
            "...#.#.####....#.#.....",
            "...##.#........###.....",
            ".....##########........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            "....##...##...##.......",
            "...###...##...###......",
    };
    private static final String[] OPERATOR_WAVE_A = {
            "........#..............",
            ".......###.............",
            "........#..............",
            "......########.........",
            ".....#........#........",
            "....#..........#.......",
            "...##..........##......",
            "..###..##..##..###.#.#.",
            "..###..##..##..###.###.",
            "..###..........###.###.",
            "...###.#....#..##..###.",
            "....#.#.####...#...#...",
            ".....#........#...#....",
            "......########....#....",
            ".........##......#.....",
            ".....##########..#.....",
            "....#....##....##......",
            "...#.#...##....#.......",
            "...#.#.........#.......",
            "...#.#.####....#.......",
            "...#.#.#..#....#.......",
            "...#.#.####....#.......",
            "...##.#........#.......",
            ".....##########........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            "....##...##...##.......",
            "...###...##...###......",
    };
    private static final String[] OPERATOR_WAVE_B = {
            "........#..............",
            ".......###.............",
            "........#..............",
            "......########.........",
            ".....#........#........",
            "....#..........#.......",
            "...##..........##......",
            "..###..##..##..###..#.#",
            "..###..##..##..###..###",
            "..###..........###..###",
            "...###.#....#..##...###",
            "....#.#.####...#....#..",
            ".....#........#....#...",
            "......########....#....",
            ".........##.......#....",
            ".....##########..#.....",
            "....#....##....##......",
            "...#.#...##....#.......",
            "...#.#.........#.......",
            "...#.#.####....#.......",
            "...#.#.#..#....#.......",
            "...#.#.####....#.......",
            "...##.#........#.......",
            ".....##########........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            ".....#...##...#........",
            "....##...##...##.......",
            "...###...##...###......",
    };

    private static boolean terminal(Raster r, long t) {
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
        long lineStart = 0;
        int y = 2;
        boolean ready = true;
        for (String line : LOG) {
            long typed = (u - lineStart) / CHAR_MS;
            if (typed < 0) { ready = false; break; }
            int n = (int) Math.min(line.length(), typed);
            int end = r.text(line.substring(0, n), 2, y, 1);
            boolean typing = n < line.length();
            boolean lastLine = line == LOG[LOG.length - 1];
            // block cursor after the text being typed, blinking at the prompt
            if (typing || (lastLine && (u / 400) % 2 == 0)) r.fill(end + 1, y, 5, 7);
            if (typing) { ready = false; break; }
            lineStart += line.length() * (long) CHAR_MS + LINE_PAUSE_MS;
            y += 10;
        }
        long readyAt = lineStart;

        // the operator, painted in from the top like the beam, then waving once the log is done
        String[] pose = !ready ? OPERATOR_DOWN : ((u - readyAt) / WAVE_MS) % 2 == 0 ? OPERATOR_WAVE_A : OPERATOR_WAVE_B;
        int rows = Math.min(pose.length, (int) (pose.length * u / OPERATOR_SCAN_MS));
        r.blit(java.util.Arrays.copyOf(pose, rows), OPERATOR_X, OPERATOR_Y, 2);
        return !ready || u < readyAt + 6 * WAVE_MS;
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
}
