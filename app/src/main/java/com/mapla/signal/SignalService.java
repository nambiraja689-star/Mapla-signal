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

    private final Handler ui = new Handler(Looper.getMainLooper());
    private ScheduledExecutorService worker;
    private PowerManager.WakeLock wake;
    private TextView bubble;
    private String pair, key;
    private int frame, lastDir;
    private long lastCandle;
    private boolean first = true;

    @Override public IBinder onBind(Intent i) { return null; }

    @Override public int onStartCommand(Intent intent, int flags, int startId) {
        NotificationManager nm = getSystemService(NotificationManager.class);
        nm.createNotificationChannel(new NotificationChannel("run", "Running", NotificationManager.IMPORTANCE_LOW));
        nm.createNotificationChannel(new NotificationChannel("signal", "BUY / SELL signals", NotificationManager.IMPORTANCE_HIGH));
        startForeground(1, note("run", "Mapla Signal running", "Checking prices"));

        SharedPreferences p = getSharedPreferences("s", MODE_PRIVATE);
        pair = p.getString("pair", Market.PAIRS[0]);
        frame = p.getInt("frame", 2);
        key = p.getString("key", "");
        first = true;
        lastDir = 0;
        lastCandle = 0;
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
        long size = Market.FRAME_MS[frame];
        try {
            Market.Candles c = Market.load(pair, frame, key);
            Engine.Result r = Engine.run(c.high, c.low, c.close, 0.02);
            if (w.isShutdown()) return size;
            boolean stale = System.currentTimeMillis() - (c.lastOpen + size) > 3 * size;
            String levels = r.dir == 0 ? "No trade now"
                    : "Entry " + num(r.entry) + "\nStop Loss " + num(r.sl) + "\nTake Profit " + num(r.tp);
            String past = r.trades == 0 ? "Past: no trades"
                    : String.format(Locale.US, "Past: %d%% wins of %d trades, average %.2fR",
                    Math.round(100.0 * r.wins / r.trades), r.trades, r.avgR);
            status = pair + " " + Market.FRAMES[frame] + ": " + (stale ? "MARKET CLOSED / OLD DATA" : r.name())
                    + "\n" + (stale ? "" : levels + "\n") + past + "\nChecked "
                    + new SimpleDateFormat("h:mm:ss a", Locale.US).format(new Date());
            setBubble(stale ? "OLD" : r.name(), stale ? 0 : r.dir);
            // Notify only when the direction changes, never for the first reading or old data.
            if (c.lastOpen != lastCandle && !stale) {
                if (!first && r.dir != 0 && r.dir != lastDir) {
                    getSystemService(NotificationManager.class).notify(2,
                            note("signal", r.name() + "  " + pair + " " + Market.FRAMES[frame],
                                    levels.replace('\n', ' ')));
                }
                lastDir = r.dir;
                lastCandle = c.lastOpen;
                first = false;
            }
            // Wake when the following candle closes; retry in 30 s if the data is late.
            return stale ? size : Math.max(30_000, c.lastOpen + 2 * size - System.currentTimeMillis() + 5000);
        } catch (Exception e) {
            status = "Error: " + e.getMessage();
            setBubble("ERR", 0);
            return 60_000;
        }
    }

    private static String num(double x) {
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
        t.setTextSize(18);
        t.setPadding(32, 20, 32, 20);
        t.setBackgroundColor(Color.DKGRAY);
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
                    startActivity(new Intent(SignalService.this, MainActivity.class)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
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
            bubble.setBackgroundColor(dir > 0 ? Color.rgb(20, 140, 70) : dir < 0 ? Color.rgb(190, 40, 40) : Color.DKGRAY);
        });
    }

    @Override public void onDestroy() {
        running = false;
        status = "Stopped";
        if (worker != null) worker.shutdownNow();
        ui.removeCallbacksAndMessages(null);
        if (bubble != null) getSystemService(WindowManager.class).removeView(bubble);
        bubble = null;
        if (wake != null && wake.isHeld()) wake.release();
    }
}
