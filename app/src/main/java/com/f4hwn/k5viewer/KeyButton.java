package com.f4hwn.k5viewer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;

/**
 * A radio key. A tap sends a short press, holding past LONG_PRESS_MS sends a
 * long press. Repeating keys (up/down) instead send short presses while held.
 */
final class KeyButton extends View {

    interface OnKeyListener {
        void onKey(int key, boolean longPress);
    }

    /** Label values drawn as shapes instead of text. */
    static final String GLYPH_UP = "\u25B2";
    static final String GLYPH_DOWN = "\u25BC";
    /** Sub-label drawn as "#" above a padlock, like the F key. */
    static final String SUB_LOCK = "#LOCK";

    private static final long LONG_PRESS_MS = 500;
    private static final long REPEAT_DELAY_MS = 450;
    private static final long REPEAT_INTERVAL_MS = 150;

    // Size of the print relative to the key height; lower = smaller text
    private static final float PRINT_SCALE = 0.62f;

    private final int key;
    private final String label;
    private final String[] subLines;
    private final String badge;
    private final boolean repeat;
    private final OnKeyListener listener;

    private final Paint capPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint mainPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint subPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF rect = new RectF();
    private final RectF tmp = new RectF();
    private final RectF window = new RectF();
    private final Paint lampPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    {
        lampPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
        lampPaint.setLetterSpacing(0.08f);
    }
    private final Path path = new Path();
    /** The metal mount the key is screwed on ({@link Skin#keyMounts}). */
    private final RectF mount = new RectF();
    private Screws mountScrews;

    private Skin skin = Skin.UV_K1;
    private boolean pressed;
    /** Extra scale for this key's main label (e.g. the wide, short side keys). */
    private float labelScale = 1f;
    private boolean longSent;
    /** Wider than tall: thinner side margins so the key fills its cell's width. */
    private boolean wide;
    /** Arrow keys printed left / right (UV-K1) instead of up / down (UV-K5). */
    private boolean horizontal;
    /** Cap colors of this key: the skin's, or its own for a lettered key (see {@link Skin#badgeCaps}). */
    private int cap, capTop, capPressed;
    /** Badge letter as printed by the current skin (null = none). */
    private String badgeText;

    private final Runnable longPress = () -> {
        longSent = true;
        performHapticFeedback(HapticFeedbackConstants.LONG_PRESS);
        send(true);
    };

    private final Runnable repeatPress = new Runnable() {
        @Override
        public void run() {
            longSent = true;
            send(false);
            postDelayed(this, REPEAT_INTERVAL_MS);
        }
    };

    /**
     * @param subLabel printed right of the main label; "\n" splits it on two lines
     * @param badge    boxed letter (A-D) printed next to M / up / down / EXIT, or null
     */
    KeyButton(Context context, int key, String label, String subLabel, String badge,
              boolean repeat, OnKeyListener listener) {
        super(context);
        this.key = key;
        this.label = label;
        this.subLines = subLabel == null || subLabel.isEmpty() ? new String[0] : subLabel.split("\n");
        this.badge = badge;
        this.repeat = repeat;
        this.listener = listener;

        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);
        setContentDescription(label + (subLabel == null ? "" : " " + subLabel.replace('\n', ' ')));
        setSkin(Skin.UV_K1);
    }

    void setWide(boolean wide) {
        this.wide = wide;
        invalidate();
    }

    /** UV-K1 print: the up key becomes a left arrow, the down key a right arrow. */
    void setHorizontal(boolean horizontal) {
        if (this.horizontal == horizontal) return;
        this.horizontal = horizontal;
        if (GLYPH_UP.equals(label)) setContentDescription(horizontal ? "Left" : "Up");
        else if (GLYPH_DOWN.equals(label)) setContentDescription(horizontal ? "Right" : "Down");
        invalidate();
    }

    void setLabelScale(float scale) {
        labelScale = scale;
        invalidate();
    }

    void setSkin(Skin skin) {
        this.skin = skin;
        int b = badge != null && badge.length() == 1 ? badge.charAt(0) - 'A' : -1;
        badgeText = badge;
        if (skin.badgeLabels != null) badgeText = b >= 0 && b < skin.badgeLabels.length ? skin.badgeLabels[b] : null;
        if (skin.badgeCaps != null && b >= 0 && 3 * b + 2 < skin.badgeCaps.length) {
            cap = skin.badgeCaps[3 * b];
            capTop = skin.badgeCaps[3 * b + 1];
            capPressed = skin.badgeCaps[3 * b + 2];
        } else {
            cap = skin.keyCap;
            capTop = skin.keyCapTop;
            capPressed = skin.keyCapPressed;
        }
        Typeface bold = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD);
        boolean italic = skin.keyItalic && label.length() > 1;
        mainPaint.setColor(skin.keyPrint);
        mainPaint.setTypeface(italic ? Typeface.create(bold, Typeface.BOLD_ITALIC) : bold);
        subPaint.setColor(skin.keyStacked ? skin.keySubPrint : skin.keyPrint);
        if (skin.keyStacked) {
            // medium-weight print, like silk-screened panel keys
            Typeface medium = Typeface.create("sans-serif-medium", Typeface.NORMAL);
            mainPaint.setTypeface(skin.keyBoldPrint ? bold : medium);
            subPaint.setTypeface(skin.keyBoldPrint ? bold : medium);
        } else {
            subPaint.setTypeface(bold);
        }
        strokePaint.setColor(skin.keyPrint);
        if (skin.keyAnnunciator || skin.keyGlow) {
            // the legend glows (through the smoked glass, or like the screen)
            float glow = getResources().getDisplayMetrics().density * 2.5f;
            int halo = (skin.keyPrint & 0x00FFFFFF) | 0x99000000;
            mainPaint.setShadowLayer(glow, 0, 0, halo);
            subPaint.setShadowLayer(glow, 0, 0, halo);
        } else {
            mainPaint.clearShadowLayer();
            subPaint.clearShadowLayer();
        }
        if (skin.keyAnnunciator && skin.sideGlass != null && isSideKey()) {
            // printed on the colored glass, no glow
            mainPaint.setColor(skin.sideGlass[3]);
            subPaint.setColor(skin.sideGlass[3]);
            strokePaint.setColor(skin.sideGlass[3]);
            mainPaint.clearShadowLayer();
            subPaint.clearShadowLayer();
        }
        invalidate();
    }

    private void send(boolean longPress) {
        listener.onKey(key, longPress);
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                pressed = true;
                longSent = false;
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                if (repeat) postDelayed(repeatPress, REPEAT_DELAY_MS);
                else postDelayed(longPress, LONG_PRESS_MS);
                invalidate();
                return true;
            case MotionEvent.ACTION_UP:
                if (pressed && !longSent) send(false);
                // fall through
            case MotionEvent.ACTION_CANCEL:
                pressed = false;
                removeCallbacks(longPress);
                removeCallbacks(repeatPress);
                invalidate();
                return true;
            default:
                return true;
        }
    }

    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        mountScrews = null; // sized after the mount
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (skin.keyAnnunciator) {
            drawAnnunciator(canvas, w, h);
            return;
        }
        if (skin.sideLamps && isSideKey()) {
            drawSideLamp(canvas, w, h);
            return;
        }
        if (skin.sidePills && isSideKey()) {
            drawSidePill(canvas, w, h);
            return;
        }
        // unit: thickness of the rim, ring and edges; margin: free space around the key
        float unit = Math.min(w, h) * 0.07f;
        float margin = Math.min(w, h) * 0.12f;
        float drop = skin.keyFlat ? 0 : unit * 0.6f;
        float marginX = wide ? Math.min(w, h) * 0.04f : margin;
        if (skin.keyMounts) {
            // the metal mount fills the cell; the cap sits well inside it
            float mm = Math.min(w, h) * 0.05f;
            mount.set(mm, mm, w - mm, h - mm);
            drawMount(canvas, mount);
            float in = Math.min(w, h) * 0.14f;
            rect.set(mount.left + in, mount.top + in * 0.85f, mount.right - in, mount.bottom - in * 1.05f - drop);
        } else {
            rect.set(marginX, margin, w - marginX, h - margin - drop);
        }
        if (skin.keyRound) {
            // a circle centered in the cell, as large as fits
            float d = Math.min(rect.width(), rect.height());
            float cx = rect.centerX(), cy = rect.centerY();
            rect.set(cx - d / 2, cy - d / 2, cx + d / 2, cy + d / 2);
        }
        float r = rect.height() * skin.keyRadius;

        capPaint.setShader(null);
        capPaint.setColor(skin.keyRim);
        if (skin.keyFlat) {
            // dark ring the key sits in; pressed keys shrink into it a little
            float ring = unit * 0.55f;
            canvas.drawRoundRect(rect.left - ring, rect.top - ring, rect.right + ring, rect.bottom + ring,
                    r + ring, r + ring, capPaint);
            if (pressed) rect.inset(ring * 0.35f, ring * 0.35f);
        } else {
            // rim / drop shadow, then the cap; pressed keys sink onto the rim
            canvas.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, r, r, capPaint);
            if (pressed) rect.offset(0, drop);
        }
        if (pressed || capTop == cap) {
            capPaint.setColor(pressed ? capPressed : cap);
        } else {
            // lit from above: lighter at the top edge
            capPaint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                    capTop, cap, Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(rect, r, r, capPaint);
        capPaint.setShader(null);
        if (skin.keyEdge != 0) {
            strokePaint.setColor(skin.keyEdge);
            strokePaint.setStrokeWidth(Math.max(1.5f, unit * 0.22f));
            canvas.drawRoundRect(rect, r, r, strokePaint);
            strokePaint.setColor(skin.keyPrint);
        }
        if (skin.keyHighlight != 0 && !pressed) {
            // reflection along the top edge, fading out toward the middle
            strokePaint.setShader(new LinearGradient(0, rect.top, 0, rect.centerY(),
                    skin.keyHighlight, 0, Shader.TileMode.CLAMP));
            strokePaint.setStrokeWidth(Math.max(1.5f, unit * 0.25f));
            float hi = strokePaint.getStrokeWidth() * 1.2f;
            tmp.set(rect.left + hi, rect.top + hi, rect.right - hi, rect.bottom - hi);
            canvas.drawRoundRect(tmp, r - hi, r - hi, strokePaint);
            strokePaint.setShader(null);
        }
        if (pressed && !skin.keyFlat) {
            strokePaint.setStrokeWidth(Math.max(2f, unit * 0.35f));
            strokePaint.setAlpha(110);
            canvas.drawRoundRect(rect, r, r, strokePaint);
            strokePaint.setAlpha(255);
        }

        drawPrint(canvas, rect);
    }

    /**
     * Cockpit annunciator push-button: a thick black frame with a grey outer edge,
     * a smoked glass window inside, and an amber legend. Pressed, the lamp behind
     * the glass comes on and the legend brightens.
     */
    private void drawAnnunciator(Canvas canvas, float w, float h) {
        float min = Math.min(w, h);
        float margin = min * 0.03f;
        float frame = min * 0.075f;
        rect.set(margin, margin, w - margin, h - margin);
        float r = min * skin.keyRadius;

        // frame: black, a touch lighter at the top, with a thin grey outer edge
        capPaint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                0xFF1C1D1F, skin.keyRim, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, r, r, capPaint);
        capPaint.setShader(null);
        strokePaint.setColor(skin.keyEdge);
        strokePaint.setStrokeWidth(Math.max(1.5f, min * 0.025f));
        canvas.drawRoundRect(rect, r, r, strokePaint);

        // the window; pressed keys sink a little into the frame
        float in = frame + (pressed ? min * 0.012f : 0);
        tmp.set(rect.left + in, rect.top + in, rect.right - in, rect.bottom - in);
        float wr = r * 0.5f;
        int[] glass = isSideKey() ? skin.sideGlass : null;
        if (pressed) {
            capPaint.setShader(new RadialGradient(tmp.centerX(), tmp.centerY(),
                    Math.max(tmp.width(), tmp.height()) * 0.6f,
                    glass != null ? glass[2] : skin.keyLit, glass != null ? glass[1] : skin.keyCapPressed,
                    Shader.TileMode.CLAMP));
        } else {
            capPaint.setShader(new LinearGradient(0, tmp.top, 0, tmp.bottom,
                    glass != null ? glass[0] : skin.keyCapTop, glass != null ? glass[1] : skin.keyCap,
                    Shader.TileMode.CLAMP));
        }
        canvas.drawRoundRect(tmp, wr, wr, capPaint);
        capPaint.setShader(null);

        // recess: dark line where the glass meets the frame
        strokePaint.setColor(0xFF000000);
        strokePaint.setStrokeWidth(Math.max(1.5f, min * 0.03f));
        canvas.drawRoundRect(tmp, wr, wr, strokePaint);

        // glass reflection across the upper half
        if (skin.keyHighlight != 0) {
            capPaint.setShader(new LinearGradient(0, tmp.top, 0, tmp.centerY(),
                    skin.keyHighlight, 0, Shader.TileMode.CLAMP));
            canvas.drawRect(tmp.left + 1, tmp.top + 1, tmp.right - 1, tmp.centerY(), capPaint);
            capPaint.setShader(null);
        }
        strokePaint.setColor(glass != null ? glass[3] : skin.keyPrint);

        window.set(tmp); // drawPrint and drawWear reuse tmp
        if (skin.weathered) drawWear(canvas, rect);
        if (glass != null) {
            // printed on the glass (see setSkin), not lit from behind
            drawPrint(canvas, window);
            return;
        }
        if (pressed) {
            mainPaint.setColor(0xFFFFE6B0);
            subPaint.setColor(0xFFFFD890);
            strokePaint.setColor(0xFFFFE6B0);
        }
        drawPrint(canvas, window);
        if (pressed) {
            mainPaint.setColor(skin.keyPrint);
            subPaint.setColor(skin.keySubPrint);
            strokePaint.setColor(skin.keyPrint);
        }
    }

    /**
     * Worn frame: a few spots where the black paint rubbed off to the metal along the
     * edges, always the same for a given key.
     */
    private void drawWear(Canvas canvas, RectF frame) {
        java.util.Random rnd = new java.util.Random(31L * key + 7);
        float min = Math.min(frame.width(), frame.height());
        capPaint.setShader(null);
        for (int i = 0; i < 6; i++) {
            float x, y;
            float d = rnd.nextFloat() * min * 0.04f;
            switch (rnd.nextInt(4)) {
                case 0: x = frame.left + d; y = frame.top + rnd.nextFloat() * frame.height(); break;
                case 1: x = frame.right - d; y = frame.top + rnd.nextFloat() * frame.height(); break;
                case 2: x = frame.left + rnd.nextFloat() * frame.width(); y = frame.top + d; break;
                default: x = frame.left + rnd.nextFloat() * frame.width(); y = frame.bottom - d; break;
            }
            float rx = min * (0.01f + rnd.nextFloat() * 0.035f), ry = rx * (0.4f + rnd.nextFloat() * 0.5f);
            capPaint.setColor(0x80888C8A);
            tmp.set(x - rx, y - ry, x + rx, y + ry);
            canvas.drawOval(tmp, capPaint);
        }
        // the frame and glass gradients take the paint's alpha
        capPaint.setColor(0xFF000000);
    }

    /**
     * A round orange lamp in a chrome ring, its name printed on the body to the left,
     * like the lit selector buttons of a field computer. Pressed, it flares up.
     */
    private void drawSideLamp(Canvas canvas, float w, float h) {
        float d = h * 0.74f;
        float lr = d / 2;
        lampPaint.setTextSize(h * 0.27f);
        lampPaint.setColor(skin.statusText);
        float tw = lampPaint.measureText(label);
        float gap = h * 0.22f;
        // guard rails beside the lamp: their width and the room they take on each side
        float guardW = skin.lampGuards ? h * 0.13f : 0;
        float guardOut = skin.lampGuards ? lr * 0.22f + guardW : 0;
        float x0 = (w - (tw + gap + d + 2 * guardOut)) / 2;
        float cy = h / 2;
        canvas.drawText(label, x0, cy - (lampPaint.descent() + lampPaint.ascent()) / 2, lampPaint);

        float cx = x0 + tw + gap + guardOut + lr;
        if (skin.lampGuards) {
            for (int s = -1; s <= 1; s += 2) {
                drawGuard(canvas, cx + s * (lr + guardOut - guardW / 2), cy, guardW, h * 0.94f);
            }
        }
        capPaint.setColor(0xFF000000);
        if (pressed) {
            // halo on the body around the flaring lamp
            capPaint.setShader(new RadialGradient(cx, cy, lr * 1.5f,
                    new int[]{0xB0FFA030, 0x00FF8000}, null, Shader.TileMode.CLAMP));
            canvas.drawCircle(cx, cy, lr * 1.5f, capPaint);
        }
        // countersink shadow, chrome ring lit from above, black socket
        capPaint.setShader(null);
        capPaint.setColor(0x80000000);
        canvas.drawCircle(cx, cy + lr * 0.06f, lr * 1.04f, capPaint);
        capPaint.setColor(0xFF000000);
        capPaint.setShader(new LinearGradient(0, cy - lr, 0, cy + lr,
                0xFFE6E8E4, 0xFF5E615A, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, lr, capPaint);
        capPaint.setShader(null);
        canvas.drawCircle(cx, cy, lr * 0.80f, capPaint);
        // the glass dome, lit from inside
        float gr = lr * 0.70f;
        capPaint.setShader(new RadialGradient(cx - gr * 0.15f, cy - gr * 0.2f, gr * 1.15f,
                pressed ? new int[]{0xFFFFF6C8, 0xFFFFC040, 0xFFE86A00}
                        : new int[]{0xFFFFC46A, 0xFFF07A14, 0xFF8A3600},
                new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        canvas.drawCircle(cx, cy, gr, capPaint);
        // specular reflection, top left
        capPaint.setShader(null);
        capPaint.setColor(0x99FFFFFF);
        tmp.set(cx - gr * 0.55f, cy - gr * 0.68f, cx - gr * 0.05f, cy - gr * 0.30f);
        canvas.drawOval(tmp, capPaint);
        capPaint.setColor(0xFF000000);
    }

    /**
     * A square plate of brushed light metal, lit from the top left, with a dark outline and
     * a small slotted screw in each corner.
     */
    private void drawMount(Canvas canvas, RectF m) {
        float min = Math.min(m.width(), m.height());
        float r = min * 0.06f;
        capPaint.setShader(null);
        capPaint.setColor(0x55000000);
        canvas.drawRoundRect(m.left, m.top + min * 0.02f, m.right, m.bottom + min * 0.02f, r, r, capPaint);
        capPaint.setShader(new LinearGradient(m.left, m.top, m.right, m.bottom,
                0xFFB9C1C4, 0xFF7C8589, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(m, r, r, capPaint);
        capPaint.setShader(null);
        strokePaint.setColor(0xFF2B3033);
        strokePaint.setStrokeWidth(Math.max(1f, min * 0.012f));
        canvas.drawRoundRect(m, r, r, strokePaint);
        // dark recess the cap sits in
        float in = min * 0.10f;
        capPaint.setColor(0xFF1E2224);
        tmp.set(m.left + in, m.top + in * 0.9f, m.right - in, m.bottom - in);
        canvas.drawRoundRect(tmp, r * 1.6f, r * 1.6f, capPaint);
        strokePaint.setColor(skin.keyPrint);
        if (mountScrews == null) {
            float d = getResources().getDisplayMetrics().density;
            mountScrews = new Screws(Math.max(d * 4, min * 0.055f), Math.max(d * 1.6f, min * 0.025f));
        }
        mountScrews.setBounds((int) m.left, (int) m.top, (int) m.right, (int) m.bottom);
        mountScrews.draw(canvas);
    }

    /** The badge letter on a small light tab, overlapping the mount's top-right corner and the cap's. */
    private void drawBadgeTab(Canvas canvas, RectF cap) {
        float s = Math.min(mount.width(), mount.height()) * 0.17f;
        float x = cap.right - s * 0.55f, y = cap.top - s * 0.45f;
        tmp.set(x, y, x + s, y + s);
        float r = s * 0.14f;
        capPaint.setShader(null);
        capPaint.setColor(0xFFDCE0DF);
        canvas.drawRoundRect(tmp, r, r, capPaint);
        strokePaint.setColor(0xFF2B3033);
        strokePaint.setStrokeWidth(Math.max(1f, s * 0.07f));
        canvas.drawRoundRect(tmp, r, r, strokePaint);
        strokePaint.setColor(skin.keyPrint);
        int print = subPaint.getColor();
        subPaint.setColor(0xFF22262A);
        subPaint.setTextSize(s * 0.70f);
        subPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(badgeText, tmp.centerX(), tmp.centerY() - (subPaint.descent() + subPaint.ascent()) / 2, subPaint);
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setColor(print);
    }

    /** A vertical chrome rail with rounded ends, guarding a lamp against knocks. */
    private void drawGuard(Canvas canvas, float cx, float cy, float width, float height) {
        tmp.set(cx - width / 2, cy - height / 2, cx + width / 2, cy + height / 2);
        capPaint.setShader(null);
        capPaint.setColor(0x66000000);
        canvas.drawRoundRect(tmp.left + width * 0.25f, tmp.top + width * 0.3f, tmp.right + width * 0.25f,
                tmp.bottom + width * 0.3f, width / 2, width / 2, capPaint);
        capPaint.setShader(new LinearGradient(tmp.left, 0, tmp.right, 0,
                new int[]{0xFF6E7477, 0xFFF2F4F3, 0xFFA5ABAD, 0xFF5A6063}, new float[]{0f, 0.35f, 0.7f, 1f},
                Shader.TileMode.CLAMP));
        canvas.drawRoundRect(tmp, width / 2, width / 2, capPaint);
        capPaint.setShader(null);
        strokePaint.setColor(0xFF2B3033);
        strokePaint.setStrokeWidth(Math.max(1f, width * 0.1f));
        canvas.drawRoundRect(tmp, width / 2, width / 2, strokePaint);
        strokePaint.setColor(skin.keyPrint);
        capPaint.setColor(0xFF000000);
    }

    private boolean isSideKey() {
        return key == K5ViewerProtocol.KEY_SIDE1 || key == K5ViewerProtocol.KEY_SIDE2;
    }

    /**
     * A slim rubber pill tilted up to the right, its name printed on the body under it,
     * like a game console's SELECT / START buttons.
     */
    private void drawSidePill(Canvas canvas, float w, float h) {
        float thick = Math.min(h * 0.30f, w * 0.12f);
        float len = Math.min(thick * 3.6f, w * 0.7f);
        float cx = w / 2, cy = h * 0.34f;
        float drop = thick * 0.14f;
        canvas.save();
        canvas.rotate(-25, cx, cy);
        rect.set(cx - len / 2, cy - thick / 2, cx + len / 2, cy + thick / 2);
        float r = thick / 2;
        capPaint.setShader(null);
        // shadow under the pill, then the pill, sunk into it while pressed
        capPaint.setColor(0x55000000);
        canvas.drawRoundRect(rect.left, rect.top + drop, rect.right, rect.bottom + drop, r, r, capPaint);
        if (pressed) rect.offset(0, drop * 0.7f);
        capPaint.setShader(new LinearGradient(0, rect.top, 0, rect.bottom,
                pressed ? 0xFF77767E : 0xFFA9A8B0, pressed ? 0xFF64636A : 0xFF85848C, Shader.TileMode.CLAMP));
        canvas.drawRoundRect(rect, r, r, capPaint);
        capPaint.setShader(null);
        strokePaint.setColor(0x66000000);
        strokePaint.setStrokeWidth(Math.max(1f, thick * 0.06f));
        canvas.drawRoundRect(rect, r, r, strokePaint);
        canvas.restore();

        int print = subPaint.getColor();
        subPaint.setColor(skin.sidePillPrint);
        subPaint.setTextSize(Math.min(h * 0.20f, thick * 0.75f));
        subPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText(label, cx, h * 0.97f - subPaint.descent(), subPaint);
        subPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setColor(print);
        strokePaint.setColor(skin.keyPrint);
    }

    /** Lays out main label, sub-label and badge as one centered group. */
    private void drawPrint(Canvas canvas, RectF cap) {
        float h = cap.height() * PRINT_SCALE;
        boolean glyph = GLYPH_UP.equals(label) || GLYPH_DOWN.equals(label);
        boolean lock = subLines.length == 1 && SUB_LOCK.equals(subLines[0]);
        boolean digit = label.length() == 1 && !glyph;

        if (skin.keyStacked) {
            drawStacked(canvas, cap, h, glyph, lock);
            return;
        }
        h *= skin.keyPrintScale;

        mainPaint.setTextSize(h * (digit ? 0.66f : 0.46f) * labelScale);
        subPaint.setTextSize(h * (subLines.length > 1 || lock ? 0.27f : 0.32f));

        float mainW = glyph ? h * 0.46f : mainPaint.measureText(label);
        float subW = 0;
        if (lock) {
            subW = h * 0.32f;
        } else {
            for (String line : subLines) subW = Math.max(subW, subPaint.measureText(line));
        }
        float badgeS = badgeText != null ? h * 0.34f : 0;
        float gap = h * 0.07f;
        float total = mainW + (subW > 0 ? gap + subW : 0) + (badgeS > 0 ? gap * 0.6f + badgeS : 0);

        // Shrink the whole group if it would not fit the key
        float scale = Math.min(1f, cap.width() * 0.86f / total);
        canvas.save();
        canvas.scale(scale, scale, cap.centerX(), cap.centerY());

        float x = cap.centerX() - total / 2;
        float cy = cap.centerY();
        float baseline = cy - (mainPaint.descent() + mainPaint.ascent()) / 2;

        if (glyph) {
            drawChevron(canvas, x, cy, mainW, h, GLYPH_UP.equals(label));
        } else {
            mainPaint.setTextAlign(Paint.Align.LEFT);
            canvas.drawText(label, x, baseline, mainPaint);
        }
        x += mainW;

        if (subW > 0) {
            x += gap;
            if (lock) {
                drawHashLock(canvas, x, cy, subW, h);
            } else if (subLines.length == 1) {
                // single line sits on the main label's baseline, like the print
                canvas.drawText(subLines[0], x, baseline, subPaint);
            } else {
                float lineH = subPaint.getTextSize() * 1.0f;
                float firstBase = cy - lineH * (subLines.length - 1) / 2
                        - (subPaint.descent() + subPaint.ascent()) / 2;
                for (int i = 0; i < subLines.length; i++) {
                    String line = subLines[i];
                    float lx = x + (subW - subPaint.measureText(line)) / 2;
                    canvas.drawText(line, lx, firstBase + i * lineH, subPaint);
                }
            }
            x += subW;
        }

        if (badgeS > 0 && badgeText != null) {
            x += gap * 0.6f;
            // M carries its badge raised, the others lowered, as printed on the radio
            float top = key == K5ViewerProtocol.KEY_MENU ? cy - h * 0.36f : cy - h * 0.02f;
            drawBadge(canvas, x, top, badgeS);
        }
        canvas.restore();
    }

    /** Main label above a small sub-label, badge in the top-right corner. */
    private void drawStacked(Canvas canvas, RectF cap, float h, boolean glyph, boolean lock) {
        String sub = lock ? "#" : String.join(subLines.length > 1 && subLines[0].endsWith("/") ? "" : " ", subLines);
        if (skin.keySubCaps) sub = sub.toUpperCase(java.util.Locale.ROOT);
        boolean hasSub = !sub.isEmpty();
        float ps = skin.keyPrintScale;
        mainPaint.setTextSize(h * ps * (label.length() == 1 ? 0.50f : 0.40f) * labelScale);
        subPaint.setTextSize(h * ps * 0.36f);
        mainPaint.setTextAlign(Paint.Align.CENTER);
        subPaint.setTextAlign(Paint.Align.CENTER);

        float cx = cap.centerX();
        // number and label sit close together around the middle, like panel print
        float mainCy = hasSub ? cap.centerY() - h * ps * 0.20f : cap.centerY();
        float glyphH = h * ps * 0.75f;
        float mainW = glyph ? glyphH * 0.46f : mainPaint.measureText(label);
        float scale = Math.min(1f, cap.width() * 0.80f / Math.max(mainW, hasSub ? subPaint.measureText(sub) : 0));
        canvas.save();
        canvas.scale(scale, scale, cx, cap.centerY());
        if (glyph) {
            drawChevron(canvas, cx - mainW / 2, mainCy, mainW, glyphH, GLYPH_UP.equals(label));
        } else {
            canvas.drawText(label, cx, mainCy - (mainPaint.descent() + mainPaint.ascent()) / 2, mainPaint);
        }
        if (hasSub) {
            float subCy = cap.centerY() + h * ps * 0.24f;
            float base = subCy - (subPaint.descent() + subPaint.ascent()) / 2;
            if (lock) {
                // "#" and a small padlock side by side
                float lockW = subPaint.getTextSize() * 0.62f;
                float gap = subPaint.getTextSize() * 0.22f;
                float hashW = subPaint.measureText("#");
                float x = cx - (hashW + gap + lockW) / 2;
                canvas.drawText("#", x + hashW / 2, base, subPaint);
                drawPadlock(canvas, x + hashW + gap, subCy, lockW);
            } else {
                canvas.drawText(sub, cx, base, subPaint);
            }
        }
        canvas.restore();
        mainPaint.setTextAlign(Paint.Align.LEFT);
        subPaint.setTextAlign(Paint.Align.LEFT);

        if (badgeText != null && skin.keyMounts) {
            drawBadgeTab(canvas, cap);
        } else if (badgeText != null && skin.badgeOutside != 0) {
            drawOutsideBadge(canvas, cap);
        } else if (badgeText != null) {
            float s = Math.min(cap.height(), cap.width()) * 0.18f;
            float pad = s * 0.45f;
            drawBadge(canvas, cap.right - pad - s, cap.top + pad, s);
        }
    }

    /** Padlock of the given width, vertically centered on cy. */
    private void drawPadlock(Canvas canvas, float x, float cy, float width) {
        float bh = width * 0.72f;
        float top = cy - bh * 0.15f;
        tmp.set(x, top, x + width, top + bh);
        capPaint.setColor(skin.keyPrint);
        canvas.drawRoundRect(tmp, bh * 0.2f, bh * 0.2f, capPaint);
        strokePaint.setStrokeWidth(width * 0.16f);
        float sw = width * 0.62f;
        float l = x + (width - sw) / 2, r = x + (width + sw) / 2, arcTop = top - sw * 0.85f;
        tmp.set(l, arcTop, r, arcTop + sw);
        canvas.drawArc(tmp, 180, 180, false, strokePaint);
        float legTop = arcTop + sw / 2;
        canvas.drawLine(l, legTop, l, top + 1, strokePaint);
        canvas.drawLine(r, legTop, r, top + 1, strokePaint);
    }

    private void drawChevron(Canvas canvas, float x, float cy, float width, float h, boolean up) {
        float half = h * 0.12f;
        boolean solid = skin.keyAnnunciator;
        // solid triangle, glowing like the legends
        if (solid) half *= 1.5f;
        float cx = x + width / 2;
        path.reset();
        if (horizontal) {
            // same chevron turned a quarter: up -> left, down -> right
            float hw = width / 2;
            float tip = up ? cx - half : cx + half;
            float base = up ? cx + half : cx - half;
            path.moveTo(base, cy - hw);
            path.lineTo(tip, cy);
            path.lineTo(base, cy + hw);
        } else {
            path.moveTo(x, up ? cy + half : cy - half);
            path.lineTo(cx, up ? cy - half : cy + half);
            path.lineTo(x + width, up ? cy + half : cy - half);
        }
        if (solid) {
            path.close();
            canvas.drawPath(path, mainPaint);
            return;
        }
        strokePaint.setStrokeWidth(h * 0.09f);
        canvas.drawPath(path, strokePaint);
    }

    private void drawBadge(Canvas canvas, float x, float top, float size) {
        tmp.set(x, top, x + size, top + size);
        float r = size * 0.18f;
        strokePaint.setStrokeWidth(size * 0.1f);
        canvas.drawRoundRect(tmp, r, r, strokePaint);
        subPaint.setTextSize(size * 0.72f);
        subPaint.setTextAlign(Paint.Align.CENTER);
        float base = tmp.centerY() - (subPaint.descent() + subPaint.ascent()) / 2;
        canvas.drawText(badgeText, tmp.centerX(), base, subPaint);
        subPaint.setTextAlign(Paint.Align.LEFT);
    }

    /** Large letter past the cap's top-right corner, in a notch of the body color cut into the cap. */
    private void drawOutsideBadge(Canvas canvas, RectF cap) {
        float size = Math.min(cap.height(), cap.width()) * 0.30f;
        // on the rounded corner (45 degrees), nudged outward so the notch bites into the cap
        float rr = Math.min(cap.height() * skin.keyRadius, cap.width() / 2);
        float in = rr * 0.29f - size * 0.22f;
        float cx = Math.min(cap.right - in, getWidth() - size * 0.62f);
        float cy = Math.max(cap.top + in, size * 0.62f);
        capPaint.setShader(null);
        capPaint.setColor(skin.bodyGradient[skin.bodyGradient.length / 2]);
        canvas.drawCircle(cx, cy, size * 0.62f, capPaint);
        subPaint.setTextSize(size);
        subPaint.setTextAlign(Paint.Align.CENTER);
        int print = subPaint.getColor();
        subPaint.setColor(skin.badgeOutside);
        canvas.drawText(badgeText, cx, cy - (subPaint.descent() + subPaint.ascent()) / 2, subPaint);
        subPaint.setColor(print);
        subPaint.setTextAlign(Paint.Align.LEFT);
    }

    /** "#" above a small padlock, as printed on the F key. */
    private void drawHashLock(Canvas canvas, float x, float cy, float width, float h) {
        subPaint.setTextAlign(Paint.Align.CENTER);
        canvas.drawText("#", x + width / 2, cy - h * 0.06f, subPaint);
        subPaint.setTextAlign(Paint.Align.LEFT);

        float bw = width * 0.72f;
        float bh = h * 0.17f;
        float left = x + (width - bw) / 2;
        float top = cy + h * 0.07f;
        tmp.set(left, top, left + bw, top + bh);
        capPaint.setColor(skin.keyPrint);
        canvas.drawRoundRect(tmp, bh * 0.2f, bh * 0.2f, capPaint);
        // shackle
        strokePaint.setStrokeWidth(h * 0.045f);
        float sw = bw * 0.62f;
        tmp.set(left + (bw - sw) / 2, top - sw * 0.75f, left + (bw + sw) / 2, top + sw * 0.25f);
        canvas.drawArc(tmp, 180, 180, false, strokePaint);
    }
}
