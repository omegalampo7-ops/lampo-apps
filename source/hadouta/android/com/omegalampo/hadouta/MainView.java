package com.omegalampo.hadouta;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

public class MainView extends View {
    private final App app;
    private CanvasP painter;
    private float density;

    public MainView(Context ctx, App app) {
        super(ctx);
        this.app = app;
        this.density = getResources().getDisplayMetrics().density;
        setBackgroundColor(0xFF0B0A14);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float w = getWidth() / density, h = getHeight() / density;
        if (painter == null) {
            painter = new CanvasP(canvas, density, w, h, getContext().getAssets());
        } else {
            painter.resize(w, h);
            painter.attach(canvas);
        }
        Draw.render(app, painter);
    }

    /** The banner is added after the first frame and shrinks this view: redraw at the new size
     *  at once, otherwise the canvas keeps drawing the old geometry until the user touches it. */
    @Override
    protected void onSizeChanged(int w, int h, int oldw, int oldh) {
        super.onSizeChanged(w, h, oldw, oldh);
        invalidate();
    }

    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (e.getAction() == MotionEvent.ACTION_DOWN) {
            app.tap(e.getX() / density, e.getY() / density);
            return true;
        }
        return super.onTouchEvent(e);
    }
}
