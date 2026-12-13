package com.mapla.signal;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.view.View;

/** Candles with EMA lines, BUY / SELL / target / stop marks and open trade levels. */
final class ChartView extends View {
    private int shown = 80, back = 0;   // candles on screen, candles scrolled into the past
    private final android.view.ScaleGestureDetector zoom;
    private float lastX;
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private Market.Candles c;
    private Engine.Result r;

    ChartView(Context context) {
        super(context);
        zoom = new android.view.ScaleGestureDetector(context, new android.view.ScaleGestureDetector.SimpleOnScaleGestureListener() {
            @Override public boolean onScale(android.view.ScaleGestureDetector d) {
                shown = Math.max(30, Math.min(200, Math.round(shown / d.getScaleFactor())));
                invalidate();
                return true;
            }
        });
    }

    /** Drag to scroll back in time, pinch to zoom. */
    @Override public boolean onTouchEvent(android.view.MotionEvent e) {
        getParent().requestDisallowInterceptTouchEvent(true);
        zoom.onTouchEvent(e);
        if (e.getPointerCount() == 1 && c != null) {
            float w = (getWidth() - 20) / (float) shown;
            if (e.getAction() == android.view.MotionEvent.ACTION_DOWN) lastX = e.getX();
            int moved = (int) ((e.getX() - lastX) / w);
            if (e.getAction() == android.view.MotionEvent.ACTION_MOVE && moved != 0) {
                back = Math.max(0, Math.min(c.close.length - shown, back + moved));
                lastX += moved * w;
                invalidate();
            }
        }
        return true;
    }

    void show(Market.Candles candles, Engine.Result result) {
        if (candles == c && result == r) return;
        c = candles;
        r = result;
        invalidate();
    }

    private float y(double price, double lo, double hi) {
        float h = getHeight() * 0.76f;
        return (float) (h - 40 - (price - lo) / Math.max(hi - lo, 1e-9) * (h - 80));
    }

    @Override protected void onDraw(Canvas canvas) {
        paint.setStyle(Paint.Style.FILL);
        paint.setTextSize(30);
        paint.setFakeBoldText(true);
        if (c == null || r == null || c.close.length != r.marks.length) {
            paint.setColor(Ui.MUTED);
            canvas.drawText("Tap Start to load the chart", 30, getHeight() / 2f, paint);
            return;
        }
        int n = Math.max(1, c.close.length - Math.max(0, Math.min(back, c.close.length - shown)));
        int from = Math.max(0, n - shown);
        double lo = Double.MAX_VALUE, hi = -Double.MAX_VALUE;
        for (int i = from; i < n; i++) {
            lo = Math.min(lo, c.low[i]);
            hi = Math.max(hi, c.high[i]);
        }
        if (r.open != 0 && back == 0) {
            lo = Math.min(lo, Math.min(r.sl, r.tp));
            hi = Math.max(hi, Math.max(r.sl, r.tp));
        }
        float w = (getWidth() - 20) / (float) shown;
        for (int i = from; i < n; i++) {
            float x = 10 + (i - from) * w + w / 2;
            paint.setColor(c.close[i] >= c.open[i] ? Color.rgb(61, 220, 132) : Color.rgb(255, 107, 107));
            paint.setStrokeWidth(2);
            canvas.drawLine(x, y(c.high[i], lo, hi), x, y(c.low[i], lo, hi), paint);
            float a = y(c.open[i], lo, hi), b = y(c.close[i], lo, hi);
            canvas.drawRect(x - w * 0.35f, Math.min(a, b), x + w * 0.35f, Math.max(a, b) + 1, paint);
            if (i > from) {
                paint.setColor(Color.rgb(90, 176, 255));
                canvas.drawLine(x - w, y(r.ema20[i - 1], lo, hi), x, y(r.ema20[i], lo, hi), paint);
                paint.setColor(Color.rgb(245, 197, 66));
                canvas.drawLine(x - w, y(r.ema50[i - 1], lo, hi), x, y(r.ema50[i], lo, hi), paint);
            }
        }
        for (int i = from; i < n; i++) {
            int m = r.marks[i];
            if (m == 0) continue;
            float x = 10 + (i - from) * w + w / 2;
            boolean below = m == 1;
            paint.setColor(m == 1 ? Ui.GREEN : m == -1 ? Ui.RED : m == 2 ? Ui.BLUE : Color.rgb(130, 30, 40));
            String s = m == 1 ? "B" : m == -1 ? "S" : m == 2 ? "✔" : "✖";
            float cy = below ? y(c.low[i], lo, hi) + 32 : y(c.high[i], lo, hi) - 32;
            cy = Math.max(22, Math.min(getHeight() - 22, cy));
            canvas.drawCircle(x, cy, 22, paint);
            paint.setColor(Color.WHITE);
            canvas.drawText(s, x - paint.measureText(s) / 2, cy + 11, paint);
        }
        // RSI panel under the price chart
        float top = getHeight() * 0.78f, height = getHeight() * 0.2f;
        paint.setStrokeWidth(2);
        paint.setColor(Color.rgb(60, 80, 108));
        for (int level : new int[]{30, 70}) {
            float at = top + height * (1 - level / 100f);
            canvas.drawLine(0, at, getWidth(), at, paint);
        }
        paint.setColor(Color.rgb(190, 130, 255));
        for (int i = from + 1; i < n; i++) {
            float x = 10 + (i - from) * w + w / 2;
            canvas.drawLine(x - w, (float) (top + height * (1 - r.rsi[i - 1] / 100)), x,
                    (float) (top + height * (1 - r.rsi[i] / 100)), paint);
        }
        paint.setColor(Ui.MUTED);
        canvas.drawText("RSI " + Math.round(r.rsi[n - 1]), 10, top, paint);
        if (r.open != 0 && back == 0) {
            level(canvas, "ENTRY", r.entry, Color.WHITE, lo, hi);
            level(canvas, "STOP", r.sl, Color.rgb(255, 107, 107), lo, hi);
            level(canvas, "TARGET", r.tp, Color.rgb(61, 220, 132), lo, hi);
        }
    }

    private void level(Canvas canvas, String label, double price, int color, double lo, double hi) {
        float at = y(price, lo, hi);
        paint.setColor(color);
        paint.setStyle(Paint.Style.STROKE);
        paint.setPathEffect(new DashPathEffect(new float[]{12, 10}, 0));
        canvas.drawLine(0, at, getWidth(), at, paint);
        paint.setPathEffect(null);
        paint.setStyle(Paint.Style.FILL);
        canvas.drawText(label + " " + SignalService.num(price), 10, at - 8, paint);
    }
}
