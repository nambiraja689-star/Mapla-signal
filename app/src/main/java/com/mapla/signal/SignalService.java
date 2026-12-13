package com.mapla.signal;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.os.Handler;
import android.os.IBinder;
import android.os.Looper;
import android.os.PowerManager;
import android.provider.Settings;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.content.Context;
import android.graphics.Typeface;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;

public class SignalService extends Service {
    static volatile boolean running;
    static volatile String status = "Stopped";
    static volatile Market.Candles candles;
    static volatile Engine.Result result;

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ScheduledExecutorService worker;
    private PowerManager.WakeLock wake;
    private TextView bubble;
    private String pair;
    private int frame;
    private View panel;
    private long lastCandle;
    private boolean first = true;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("run", "Running", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("signal", "BUY / SELL signals", NotificationManager.IMPORTANCE_HIGH));
        startForeground(1, note("run", "Mapla Signal running", "Checking prices"));

        SharedPreferences p = getSharedPreferences("s", MODE_PRIVATE);
        pair = p.getString("pair", "BTC-USD");
        frame = p.getInt("frame", 2);
        first = true;
        lastCandle = 0;
        candles = null;
        result = null;
        closePanel();
        running = true;
        status = "Starting " + pair;

        if (wake == null) {
            wake = getSystemService(PowerManager.class).newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "mapla:signal");
            wake.acquire(12 * 60 * 60 * 1000L);
        }
        showBubble();
        if (worker != null) worker.shutdownNow();
        worker = Executors.newSingleThreadScheduledExecutor();
        schedule(worker, 0);
        return START_STICKY;
    }

    private void schedule(ScheduledExecutorService w, long delayMs) {
        w.schedule(() -> {
            long next = check(w);
            if (!w.isShutdown()) schedule(w, next);
        }, delayMs, TimeUnit.MILLISECONDS);
    }

    /** Returns milliseconds until the next check: just after the next candle closes. */
    private long check(ScheduledExecutorService w) {
        String pr = pair;
        int fr = frame;
        long size = Market.FRAME_MS[fr];
        String name = Catalog.name(pr) + " " + Market.FRAMES[fr];
        try {
            Market.Candles c = Market.load(pr, fr);
            Engine.Result r = Engine.run(c.high, c.low, c.close, 0.02);
            if (w.isShutdown()) return size;
            boolean stale = System.currentTimeMillis() - (c.lastOpen + size) > Math.max(3 * size, 20 * 60_000L);
            candles = c;
            result = r;
            int n = c.close.length;
            if (c.lastOpen != lastCandle && !stale) {
                // Alert for marks on candles not seen before; nothing on the first load.
                for (int i = 0; !first && i < n; i++) {
                    int m = r.marks[i];
                    if (m == 0 || c.time[i] <= lastCandle) continue;
                    if (Math.abs(m) == 2) alert(3, (m > 0 ? "TARGET HIT \u2714  " : "STOP LOSS HIT \u2716  ") + name,
                            "Closed at price level on your signal");
                    else alert(2, (m > 0 ? "BUY  " : "SELL  ") + name,
                            "Entry " + num(r.entry) + "  Stop Loss " + num(r.sl) + "  Target " + num(r.tp));
                }
                lastCandle = c.lastOpen;
                first = false;
            }
            int last = r.marks[n - 1];
            status = stale ? "Market closed or old data" : "Updated "
                    + new SimpleDateFormat("h:mm:ss a", Locale.US).format(new Date()) + " \u00b7 " + c.source;
            String text = name + "\n" + (stale ? "OLD DATA"
                    : r.open != 0 ? (r.open > 0 ? "\u25b2 BUY" : "\u25bc SELL") + "\nTP " + num(r.tp) + "\nSL " + num(r.sl)
                    : last == 2 ? "TARGET HIT \u2714" : last == -2 ? "SL HIT \u2716" : "WAIT");
            setBubble(text, stale ? 0 : r.open);
            return stale ? Math.min(size, 900_000L)
                    : Math.max(30_000, Math.min(900_000L, c.lastOpen + 2 * size - System.currentTimeMillis() + 5000));
        } catch (Exception e) {
            if (w.isShutdown()) return size;
            status = "Error: " + e.getMessage();
            setBubble(name + "\nERROR", 0);
            return 60_000;
        }
    }

    private void alert(int id, String title, String text) {
        getSystemService(NotificationManager.class).notify(id, note("signal", title, text));
    }

    static String num(double x) {
        return String.format(Locale.US, x >= 1000 ? "%.2f" : x >= 20 ? "%.3f" : "%.5f", x);
    }

    private Notification note(String channel, String title, String text) {
        PendingIntent open = PendingIntent.getActivity(this, 0, new Intent(this, MainActivity.class),
                PendingIntent.FLAG_IMMUTABLE);
        return new Notification.Builder(this, channel)
                .setSmallIcon(android.R.drawable.stat_notify_more)
                .setContentTitle(title)
                .setContentText(text)
                .setStyle(new Notification.BigTextStyle().bigText(text))
                .setContentIntent(open)
                .build();
    }

    private void showBubble() {
        if (bubble != null || !Settings.canDrawOverlays(this)) return;
        WindowManager wm = getSystemService(WindowManager.class);
        TextView t = new TextView(this);
        t.setText("...");
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(28, 18, 28, 18);
        t.setBackground(Ui.round(Ui.CARD));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        lp.y = 200;
        t.setOnTouchListener(new View.OnTouchListener() {
            float downX, downY;
            int startX, startY;
            boolean moved;
            @Override public boolean onTouch(View v, MotionEvent e) {
                if (e.getAction() == MotionEvent.ACTION_DOWN) {
                    downX = e.getRawX();
                    downY = e.getRawY();
                    startX = lp.x;
                    startY = lp.y;
                    moved = false;
                } else if (e.getAction() == MotionEvent.ACTION_MOVE) {
                    float dx = e.getRawX() - downX, dy = e.getRawY() - downY;
                    moved |= Math.abs(dx) + Math.abs(dy) > 20;
                    lp.x = startX + (int) dx;
                    lp.y = startY + (int) dy;
                    wm.updateViewLayout(v, lp);
                } else if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                    if (panel == null) openPanel(); else closePanel();
                }
                return true;
            }
        });
        wm.addView(t, lp);
        bubble = t;
    }

    private void setBubble(String text, int dir) {
        ui.post(() -> {
            if (bubble == null) return;
            bubble.setText(text);
            bubble.setBackground(Ui.round(dir > 0 ? Ui.GREEN : dir < 0 ? Ui.RED : Ui.CARD));
        });
    }

    /** Quick switch of pair and timeframe without leaving the trading app. */
    private void openPanel() {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(24, 24, 24, 24);
        box.setBackground(Ui.round(Ui.BG));
        String[] recent = recent(this);
        String[] names = new String[recent.length];
        for (int i = 0; i < recent.length; i++) names[i] = Catalog.name(recent[i]);
        grid(box, names, 3, x -> select(this, recent[java.util.Arrays.asList(names).indexOf(x)], -1));
        grid(box, Market.FRAMES, 3, x -> select(this, null, java.util.Arrays.asList(Market.FRAMES).indexOf(x)));
        grid(box, new String[]{"Open app", "Close"}, 2, x -> {
            closePanel();
            if (x.equals("Open app")) startActivity(new Intent(this, MainActivity.class)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        });
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE, PixelFormat.TRANSLUCENT);
        getSystemService(WindowManager.class).addView(box, lp);
        panel = box;
    }

    private void grid(LinearLayout box, String[] items, int columns, java.util.function.Consumer<String> action) {
        LinearLayout row = null;
        for (int i = 0; i < items.length; i++) {
            if (i % columns == 0) {
                row = new LinearLayout(this);
                box.addView(row);
            }
            String item = items[i];
            TextView t = Ui.button(this, item, Ui.CARD);
            t.setOnClickListener(v -> action.accept(item));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(240, -2);
            lp.setMargins(6, 6, 6, 6);
            row.addView(t, lp);
        }
    }

    private void closePanel() {
        if (panel != null) getSystemService(WindowManager.class).removeView(panel);
        panel = null;
    }

    /** The last six instruments chosen, newest first. */
    static String[] recent(Context context) {
        return context.getSharedPreferences("s", MODE_PRIVATE)
                .getString("recent", "XAUUSD,BTC-USD,^NSEI,^NSEBANK,EURUSD=X,RELIANCE.NS").split(",");
    }

    static void remember(Context context, String code) {
        java.util.LinkedHashSet<String> list = new java.util.LinkedHashSet<>();
        list.add(code);
        list.addAll(java.util.Arrays.asList(recent(context)));
        String joined = list.stream().limit(6).collect(java.util.stream.Collectors.joining(","));
        context.getSharedPreferences("s", MODE_PRIVATE).edit().putString("recent", joined).apply();
    }

    /** Saves the choice and reloads the running service. */
    static void select(Context context, String pair, int frame) {
        SharedPreferences p = context.getSharedPreferences("s", MODE_PRIVATE);
        SharedPreferences.Editor e = p.edit();
        if (pair != null) {
            e.putString("pair", pair);
            remember(context, pair);
        }
        if (frame >= 0) e.putInt("frame", frame);
        e.apply();
        context.startForegroundService(new Intent(context, SignalService.class));
    }

    @Override public void onDestroy() {
        running = false;
        status = "Stopped";
        candles = null;
        result = null;
        if (worker != null) worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        closePanel();
        if (bubble != null) getSystemService(WindowManager.class).removeView(bubble);
        bubble = null;
        if (wake != null && wake.isHeld()) wake.release();
    }
}
