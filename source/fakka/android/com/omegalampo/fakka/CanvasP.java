package com.omegalampo.fakka;

import android.content.res.AssetManager;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;

/** Android implementation of the shared painter. */
public class CanvasP implements P {
    private Canvas c;
    private final float d;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint stroke = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Typeface reg, semi, bold;
    private final RectF r = new RectF();
    private float w, h;

    public CanvasP(Canvas canvas, float density, float width, float height, AssetManager assets) {
        this.c = canvas; this.d = density; this.w = width; this.h = height;
        Typeface a = Typeface.createFromAsset(assets, "fonts/NotoSansArabic-Regular.ttf");
        Typeface b = Typeface.createFromAsset(assets, "fonts/NotoSansArabic-SemiBold.ttf");
        Typeface e = Typeface.createFromAsset(assets, "fonts/NotoSansArabic-Bold.ttf");
        reg = a; semi = b; bold = e;
        stroke.setStyle(Paint.Style.STROKE);
        stroke.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Re-bind to the Canvas of the current frame: Android hands onDraw a fresh
     *  Canvas per frame, so a cached reference paints into a dead target. */
    public void attach(Canvas canvas) { this.c = canvas; }
    /** The view shrinks when the banner joins the layout after the first frame,
     *  so the design height has to follow the real view height, not the first one. */
    public void resize(float width, float height) { this.w = width; this.h = height; }

    private Typeface tf(int weight) { return weight == 2 ? bold : (weight == 1 ? semi : reg); }

    public float W() { return w; }
    public float H() { return h; }
    public void save() { c.save(); }
    public void restore() { c.restore(); }
    public void clip(float l, float t, float rr, float b) {
        c.clipRect(l * d, t * d, rr * d, b * d);
    }
    public void rect(float l, float t, float rr, float b, int color) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(color);
        c.drawRect(l * d, t * d, rr * d, b * d, paint);
    }
    public void rrect(float l, float t, float rr, float b, float rad, int color) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(color);
        r.set(l * d, t * d, rr * d, b * d);
        c.drawRoundRect(r, rad * d, rad * d, paint);
    }
    public void rrectStroke(float l, float t, float rr, float b, float rad, float sw, int color) {
        stroke.setShader(null); stroke.setColor(color); stroke.setStrokeWidth(sw * d);
        r.set(l * d, t * d, rr * d, b * d);
        c.drawRoundRect(r, rad * d, rad * d, stroke);
    }
    public void circle(float cx, float cy, float rad, int color) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL); paint.setColor(color);
        c.drawCircle(cx * d, cy * d, rad * d, paint);
    }
    public void ring(float cx, float cy, float rad, float sw, int color) {
        stroke.setShader(null); stroke.setColor(color); stroke.setStrokeWidth(sw * d);
        c.drawCircle(cx * d, cy * d, rad * d, stroke);
    }
    public void line(float x1, float y1, float x2, float y2, float sw, int color) {
        stroke.setShader(null); stroke.setColor(color); stroke.setStrokeWidth(sw * d);
        c.drawLine(x1 * d, y1 * d, x2 * d, y2 * d, stroke);
    }
    public void rotate(float deg, float cx, float cy) {
        c.rotate(deg, cx * d, cy * d);
    }
    public void vgrad(float l, float t, float rr, float b, float rad, int top, int bottom) {
        paint.setStyle(Paint.Style.FILL);
        paint.setShader(new LinearGradient(0, t * d, 0, b * d, top, bottom, Shader.TileMode.CLAMP));
        r.set(l * d, t * d, rr * d, b * d);
        c.drawRoundRect(r, rad * d, rad * d, paint);
        paint.setShader(null);
    }
    // ---- Arabic-Indic digits: lay them out by ink width, not by the font's
    // wide advance, so a number reads as one unit (١٠) instead of "١ ٠".
    private final Rect tb = new Rect();
    private static boolean numChar(char ch) {
        return (ch >= '\u0660' && ch <= '\u0669') || (ch >= '0' && ch <= '9')
                || ch == ':' || ch == ' ' || ch == '.';
    }
    private static boolean numeric(String s) {
        if (s == null || s.length() == 0) return false;
        for (int i = 0; i < s.length(); i++) if (!numChar(s.charAt(i))) return false;
        return true;
    }
    private float advPx(char ch, float sizePx) {
        String c1 = String.valueOf(ch);
        paint.getTextBounds(c1, 0, 1, tb);
        float nat = paint.measureText(c1);
        if (ch >= '\u0660' && ch <= '\u0669') {
            float ink = tb.width();
            return Math.min(nat, Math.max(ink + sizePx * 0.015f, nat * 0.50f));
        }
        return nat;
    }
    public float numText(String s, float x, float y, float size, int weight, int color, int align) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        paint.setColor(color);
        float sizePx = size * d;
        float total = 0;
        for (int i = 0; i < s.length(); i++) total += advPx(s.charAt(i), sizePx);
        float cur = x * d;
        if (align == 1) cur = x * d - total / 2f;
        else if (align == 2) cur = x * d - total;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            String c1 = String.valueOf(ch);
            float adv = advPx(ch, sizePx);
            paint.getTextBounds(c1, 0, 1, tb);
            float gx = cur + adv / 2f - tb.left - tb.width() / 2f;
            c.drawText(c1, gx, y * d, paint);
            cur += adv;
        }
        return total / d;
    }


    // ---- mixed Arabic text + digits: lay out runs right-to-left, and lay each
    // digit run out by ink width so "بعد ١٠ دقايق" reads as one number, not "١ ٠".
    private static boolean hasArabicDigits(String s) {
        if (s == null) return false;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch >= '\u0660' && ch <= '\u0669') return true;
        }
        return false;
    }
    private static boolean numRunChar(char ch) {
        return (ch >= '\u0660' && ch <= '\u0669') || ch == '.' || ch == '\u066b' || ch == ':';
    }
    private float runWidth(String s, float sizePx, boolean num) {
        if (!num) return paint.measureText(s);
        float t = 0;
        for (int i = 0; i < s.length(); i++) t += advPx(s.charAt(i), sizePx);
        return t;
    }
    private void drawNumRun(String s, float leftPx, float yPx, float sizePx) {
        float cur = leftPx;
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            String c1 = String.valueOf(ch);
            float adv = advPx(ch, sizePx);
            paint.getTextBounds(c1, 0, 1, tb);
            float gx = cur + adv / 2f - tb.left - tb.width() / 2f;
            c.drawText(c1, gx, yPx, paint);
            cur += adv;
        }
    }
    public float mixedText(String s, float x, float y, float size, int weight, int color, int align) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        paint.setColor(color);
        float sizePx = size * d;
        java.util.ArrayList<String> runs = new java.util.ArrayList<>();
        java.util.ArrayList<Boolean> isNum = new java.util.ArrayList<>();
        int i = 0;
        while (i < s.length()) {
            boolean num = numRunChar(s.charAt(i));
            int j = i;
            while (j < s.length() && numRunChar(s.charAt(j)) == num) j++;
            runs.add(s.substring(i, j));
            isNum.add(num);
            i = j;
        }
        float total = 0;
        for (int k = 0; k < runs.size(); k++) total += runWidth(runs.get(k), sizePx, isNum.get(k));
        float right = x * d + total;
        if (align == 1) right = x * d + total / 2f;
        else if (align == 2) right = x * d;
        for (int k = 0; k < runs.size(); k++) {
            float wRun = runWidth(runs.get(k), sizePx, isNum.get(k));
            float left = right - wRun;
            if (isNum.get(k)) drawNumRun(runs.get(k), left, y * d, sizePx);
            else c.drawText(runs.get(k), left, y * d, paint);
            right = left;
        }
        return total / d;
    }

    public float text(String s, float x, float y, float size, int weight, int color, int align) {
        if (numeric(s)) {
            // a whole number is drawn in one go: per-glyph ink squeezing could overlap
            // two digits into a blob that reads as if it were rotated
            paint.setShader(null); paint.setStyle(Paint.Style.FILL);
            paint.setTypeface(tf(weight));
            paint.setTextSize(size * d);
            paint.setColor(color);
            float adv = paint.measureText(s) / d;
            float dx = x;
            if (align == 1) dx = x - adv / 2f;
            else if (align == 2) dx = x - adv;
            c.drawText(s, dx * d, y * d, paint);
            return adv;
        }
        if (hasArabicDigits(s)) return mixedText(s, x, y, size, weight, color, align);
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        paint.setColor(color);
        float adv = paint.measureText(s) / d;
        float dx = x;
        if (align == 1) dx = x - adv / 2f;
        else if (align == 2) dx = x - adv;
        c.drawText(s, dx * d, y * d, paint);
        return adv;
    }
    public float textSys(String s, float x, float y, float size, int weight, int color, int align) {
        paint.setShader(null); paint.setStyle(Paint.Style.FILL);
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(size * d);
        paint.setColor(color);
        float adv = paint.measureText(s) / d;
        float dx = x;
        if (align == 1) dx = x - adv / 2f;
        else if (align == 2) dx = x - adv;
        c.drawText(s, dx * d, y * d, paint);
        return adv;
    }
    public float measureSys(String s, float size, int weight) {
        paint.setTypeface(android.graphics.Typeface.DEFAULT);
        paint.setTextSize(size * d);
        return paint.measureText(s) / d;
    }
    public float measure(String s, float size, int weight) {
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        if (hasArabicDigits(s) && !numeric(s)) {
            float sizePx = size * d, t = 0;
            int i = 0;
            while (i < s.length()) {
                boolean num = numRunChar(s.charAt(i));
                int j = i;
                while (j < s.length() && numRunChar(s.charAt(j)) == num) j++;
                t += runWidth(s.substring(i, j), sizePx, num);
                i = j;
            }
            return t / d;
        }
        if (numeric(s)) {            // match what numText actually draws, so labels sit tight
            float sizePx = size * d, total = 0;
            for (int i = 0; i < s.length(); i++) total += advPx(s.charAt(i), sizePx);
            return total / d;
        }
        return paint.measureText(s) / d;
    }
    public float ascent(float size, int weight) {
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        return -paint.ascent() / d;
    }
    public float descent(float size, int weight) {
        paint.setTypeface(tf(weight));
        paint.setTextSize(size * d);
        return paint.descent() / d;
    }
}
