package com.omegalampo.makhrag;

import android.content.Context;
import android.graphics.Canvas;
import android.view.MotionEvent;
import android.view.View;

public class MainView extends View {
    private final App app;
    private CanvasP painter;
    private final float density;

    public MainView(Context ctx, App app) {
        super(ctx);
        this.app = app;
        this.density = getResources().getDisplayMetrics().density;
        setBackgroundColor(0xFF06080F);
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
        app.tick();
        Draw.render(app, painter);
        if (app.needsTicks()) postInvalidateDelayed(400);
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
