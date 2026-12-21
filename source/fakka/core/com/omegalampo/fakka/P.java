package com.omegalampo.fakka;

/** Platform-independent painter. All UI code draws through this, so the same
 *  layout runs on Android (Canvas) and on the desktop preview (Java2D). */
public interface P {
    float W();          // width in design units (dp)
    float H();

    void save();
    void restore();
    void clip(float l, float t, float r, float b);

    void rect(float l, float t, float r, float b, int color);
    void rrect(float l, float t, float r, float b, float rad, int color);
    void rrectStroke(float l, float t, float r, float b, float rad, float sw, int color);
    void circle(float cx, float cy, float r, int color);
    void ring(float cx, float cy, float r, float sw, int color);
    void line(float x1, float y1, float x2, float y2, float sw, int color);
    void rotate(float deg, float cx, float cy);
    void vgrad(float l, float t, float r, float b, float rad, int top, int bottom);

    /** align: 0 = left, 1 = center, 2 = right. x is the anchor. Returns advance width. */
    float text(String s, float x, float y, float size, int weight, int color, int align);

    float measure(String s, float size, int weight);
    /** Numbers and Latin text: the device font, whose digits have real advances. */
    float textSys(String s, float x, float y, float size, int weight, int color, int align);
    float measureSys(String s, float size, int weight);
    float ascent(float size, int weight);
    float descent(float size, int weight);
}
