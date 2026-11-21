package com.f4hwn.k5viewer;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.view.View;

/**
 * Decorative left end of the desk faceplate: a speaker grille of recessed slots,
 * then a round MIC connector and a PHONES jack under their labels.
 */
final class SpeakerGrille extends View {

    private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();

    SpeakerGrille(Context context) {
        super(context);
        line.setStyle(Paint.Style.STROKE);
        text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        text.setTextAlign(Paint.Align.CENTER);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void setPrintColor(int color) {
        text.setColor(color);
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth(), h = getHeight();
        if (w <= 0 || h <= 0) return;
        float dp = getResources().getDisplayMetrics().density;

        // Connectors take the bottom, the grille fills the rest
        float conH = Math.min(h * 0.42f, w * 1.0f);
        float grilleBottom = h - conH;

        // ---- grille: raised rounded rims around dark slots ----
        float pitch = w * 0.16f;
        int count = Math.max(3, Math.min(10, (int) (grilleBottom / pitch)));
        pitch = grilleBottom / count;
        float slotH = Math.min(pitch * 0.62f, w * 0.12f);
        float inset = w * 0.02f;
        for (int i = 0; i < count; i++) {
            float cy = pitch * (i + 0.5f);
            r.set(inset, cy - slotH / 2, w - inset, cy + slotH / 2);
            float rad = slotH / 2;
            // rim: lit along the bottom edge, shaded along the top
            fill.setShader(new LinearGradient(0, r.top, 0, r.bottom,
                    0xFF1E2023, 0xFF3A3D42, Shader.TileMode.CLAMP));
            canvas.drawRoundRect(r, rad, rad, fill);
            fill.setShader(null);
            line.setStrokeWidth(Math.max(1f, dp * 0.8f));
            line.setColor(0xFF4C5056);
            canvas.drawRoundRect(r, rad, rad, line);
            // the opening
            float gap = slotH * 0.26f;
            r.inset(slotH * 0.42f, gap);
            fill.setColor(0xFF040405);
            canvas.drawRoundRect(r, r.height() / 2, r.height() / 2, fill);
        }

        // ---- labels ----
        float labelSize = Math.min(w * 0.12f, 13 * dp);
        text.setTextSize(labelSize);
        float phonesW = text.measureText("PHONES");
        if (phonesW > w * 0.46f) {
            labelSize *= w * 0.46f / phonesW;
            text.setTextSize(labelSize);
        }

        // ---- MIC: metal ring around a black face with pins ----
        float micR = Math.min(w * 0.25f, conH * 0.30f);
        float micX = w * 0.29f, micY = h - micR * 1.35f;
        drawLabel(canvas, "MIC", micX, micY - micR * 1.25f);
        fill.setColor(0xA0000000);
        canvas.drawCircle(micX, micY + dp, micR * 1.12f, fill);
        fill.setShader(new RadialGradient(micX - micR * 0.4f, micY - micR * 0.4f, micR * 1.8f,
                0xFFE6E8EA, 0xFF585C61, Shader.TileMode.CLAMP));
        canvas.drawCircle(micX, micY, micR, fill);
        fill.setShader(null);
        fill.setColor(0xFF111213);
        canvas.drawCircle(micX, micY, micR * 0.70f, fill);
        fill.setColor(0xFF1E2022);
        canvas.drawCircle(micX, micY, micR * 0.58f, fill);
        fill.setColor(0xFFB9BDC1);
        float pinR = micR * 0.07f;
        for (int k = 0; k < 7; k++) {
            double a = Math.toRadians(-90 + k * (360.0 / 7));
            canvas.drawCircle(micX + (float) Math.cos(a) * micR * 0.40f,
                    micY + (float) Math.sin(a) * micR * 0.40f, pinR, fill);
        }
        canvas.drawCircle(micX, micY, pinR, fill);

        // ---- PHONES: small jack, a bit higher ----
        float jackR = micR * 0.55f;
        float jackX = w * 0.77f, jackY = micY - micR * 0.25f;
        drawLabel(canvas, "PHONES", jackX, jackY - jackR * 1.8f);
        fill.setColor(0xA0000000);
        canvas.drawCircle(jackX, jackY + dp * 0.6f, jackR * 1.15f, fill);
        fill.setShader(new RadialGradient(jackX - jackR * 0.4f, jackY - jackR * 0.4f, jackR * 1.8f,
                0xFF5A5E63, 0xFF1A1C1E, Shader.TileMode.CLAMP));
        canvas.drawCircle(jackX, jackY, jackR, fill);
        fill.setShader(null);
        fill.setColor(0xFF020203);
        canvas.drawCircle(jackX, jackY, jackR * 0.52f, fill);
    }

    private void drawLabel(Canvas canvas, String s, float cx, float bottom) {
        canvas.drawText(s, cx, bottom - text.descent(), text);
    }
}
