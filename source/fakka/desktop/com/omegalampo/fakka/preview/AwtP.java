package com.omegalampo.fakka.preview;

import com.omegalampo.fakka.P;
import java.awt.*;
import java.awt.geom.*;
import java.awt.image.BufferedImage;
import java.io.File;
import java.util.HashMap;
import java.util.Map;

/** Java2D implementation of the shared painter (desktop preview only). */
public class AwtP implements P {
    private final Graphics2D g;
    private final float scale, w, h;
    private final Map<Integer, Font> fonts = new HashMap<>();
    private final Map<String, Font> base = new HashMap<>();

    public AwtP(Graphics2D g, float scale, float w, float h, String fontDir) {
        this.g = g; this.scale = scale; this.w = w; this.h = h;
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS, RenderingHints.VALUE_FRACTIONALMETRICS_ON);
        g.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        try {
            base.put("r", Font.createFont(Font.TRUETYPE_FONT, new File(fontDir, "NotoSansArabic-Regular.ttf")));
            base.put("s", Font.createFont(Font.TRUETYPE_FONT, new File(fontDir, "NotoSansArabic-SemiBold.ttf")));
            base.put("b", Font.createFont(Font.TRUETYPE_FONT, new File(fontDir, "NotoSansArabic-Bold.ttf")));
        } catch (Exception e) { throw new RuntimeException(e); }
    }

    private static Color c(int argb) { return new Color(argb, true); }

    private Font font(float size, int weight) {
        int key = (int) (size * 10) * 4 + weight;
        Font f = fonts.get(key);
        if (f == null) {
            String k = weight == 2 ? "b" : (weight == 1 ? "s" : "r");
            f = base.get(k).deriveFont(size * scale);
            fonts.put(key, f);
        }
        return f;
    }

    public float W() { return w; }
    public float H() { return h; }
    public void save() { g.setFont(g.getFont()); }
    public void restore() {}
    public void clip(float l, float t, float r, float b) {
        g.clip(new Rectangle2D.Float(l * scale, t * scale, (r - l) * scale, (b - t) * scale));
    }
    public void rect(float l, float t, float r, float b, int color) {
        g.setColor(c(color));
        g.fill(new Rectangle2D.Float(l * scale, t * scale, (r - l) * scale, (b - t) * scale));
    }
    public void rrect(float l, float t, float r, float b, float rad, int color) {
        g.setColor(c(color));
        g.fill(round(l, t, r, b, rad));
    }
    public void rrectStroke(float l, float t, float r, float b, float rad, float sw, int color) {
        g.setColor(c(color));
        g.setStroke(new BasicStroke(sw * scale));
        g.draw(round(l, t, r, b, rad));
    }
    private RoundRectangle2D round(float l, float t, float r, float b, float rad) {
        return new RoundRectangle2D.Float(l * scale, t * scale, (r - l) * scale, (b - t) * scale,
                rad * 2 * scale, rad * 2 * scale);
    }
    public void circle(float cx, float cy, float r, int color) {
        g.setColor(c(color));
        g.fill(new Ellipse2D.Float((cx - r) * scale, (cy - r) * scale, r * 2 * scale, r * 2 * scale));
    }
    public void ring(float cx, float cy, float r, float sw, int color) {
        g.setColor(c(color));
        g.setStroke(new BasicStroke(sw * scale));
        g.draw(new Ellipse2D.Float((cx - r) * scale, (cy - r) * scale, r * 2 * scale, r * 2 * scale));
    }
    public void line(float x1, float y1, float x2, float y2, float sw, int color) {
        g.setColor(c(color));
        g.setStroke(new BasicStroke(sw * scale, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        g.draw(new Line2D.Float(x1 * scale, y1 * scale, x2 * scale, y2 * scale));
    }
    public void rotate(float deg, float cx, float cy) {
        g.rotate(Math.toRadians(deg), cx * scale, cy * scale);
    }
    public void vgrad(float l, float t, float r, float b, float rad, int top, int bottom) {
        g.setPaint(new GradientPaint(0, t * scale, c(top), 0, b * scale, c(bottom)));
        g.fill(round(l, t, r, b, rad));
        g.setPaint(null);
    }
    public float text(String s, float x, float y, float size, int weight, int color, int align) {
        Font f = font(size, weight);
        g.setFont(f);
        FontMetrics fm = g.getFontMetrics(f);
        float adv = fm.stringWidth(s) / scale;
        float dx = x;
        if (align == 1) dx = x - adv / 2f;
        else if (align == 2) dx = x - adv;
        g.setColor(c(color));
        g.drawString(s, dx * scale, y * scale);
        return adv;
    }
    public float textSys(String s, float x, float y, float size, int weight, int color, int align) {
        java.awt.Font f = new java.awt.Font("SansSerif",
                weight >= 2 ? java.awt.Font.BOLD : java.awt.Font.PLAIN, Math.round(size * scale));
        g.setFont(f);
        float adv = g.getFontMetrics(f).stringWidth(s) / scale;
        float dx = x;
        if (align == 1) dx = x - adv / 2f;
        else if (align == 2) dx = x - adv;
        g.setColor(c(color));
        g.drawString(s, dx * scale, y * scale);
        return adv;
    }
    public float measureSys(String s, float size, int weight) {
        java.awt.Font f = new java.awt.Font("SansSerif",
                weight >= 2 ? java.awt.Font.BOLD : java.awt.Font.PLAIN, Math.round(size * scale));
        return g.getFontMetrics(f).stringWidth(s) / scale;
    }
    public float measure(String s, float size, int weight) {
        return g.getFontMetrics(font(size, weight)).stringWidth(s) / scale;
    }
    public float ascent(float size, int weight) {
        return g.getFontMetrics(font(size, weight)).getAscent() / scale;
    }
    public float descent(float size, int weight) {
        return g.getFontMetrics(font(size, weight)).getDescent() / scale;
    }
}
