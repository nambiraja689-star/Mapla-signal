package com.mapla.signal;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;
import java.util.Arrays;
import java.util.Locale;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private SharedPreferences prefs;
    private Spinner pair, frame;
    private TextView signal, levels, past, status;
    private ChartView chart;

    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            render();
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        prefs = getSharedPreferences("s", MODE_PRIVATE);
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(32, 72, 32, 48);

        text(root, "MAPLA SIGNAL", 22, Color.WHITE);
        LinearLayout row = new LinearLayout(this);
        pair = spinner(row, Market.PAIRS);
        frame = spinner(row, Market.FRAMES);
        add(root, row);

        LinearLayout card = card(root);
        signal = text(card, "", 40, Color.WHITE);
        levels = text(card, "", 17, Color.WHITE);
        past = text(card, "", 13, Ui.MUTED);
        status = text(card, "", 13, Ui.MUTED);

        chart = new ChartView(this);
        chart.setBackground(Ui.round(Ui.CARD));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, (int) (320 * getResources().getDisplayMetrics().density));
        lp.setMargins(0, 16, 0, 16);
        root.addView(chart, lp);

        button(root, "START SIGNALS", Ui.BLUE, () -> {
            save();
            startForegroundService(new Intent(this, SignalService.class));
        });
        button(root, "STOP", Ui.CARD, () -> stopService(new Intent(this, SignalService.class)));

        LinearLayout setup = card(root);
        text(setup, "Setup", 18, Color.WHITE);
        button(setup, "1. Allow floating signal", Ui.BG, () -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        button(setup, "2. Auto pair from TradingView (optional)", Ui.BG,
                () -> startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)));
        EditText key = new EditText(this);
        key.setHint("Twelve Data key (forex only)");
        key.setTextColor(Color.WHITE);
        key.setHintTextColor(Ui.MUTED);
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(prefs.getString("key", ""));
        add(setup, key);
        button(setup, "Save key", Ui.BG, () -> prefs.edit().putString("key", key.getText().toString().trim()).apply());
        text(setup, "BTC, ETH and Gold work without a key. Signals are often wrong; practise on a demo account. Not financial advice.", 13, Ui.MUTED);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Ui.BG);
        scroll.addView(root);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    private void save() {
        prefs.edit().putString("pair", (String) pair.getSelectedItem())
                .putInt("frame", frame.getSelectedItemPosition()).apply();
    }

    private void render() {
        Engine.Result r = SignalService.result;
        chart.show(SignalService.candles, r);
        status.setText(SignalService.status);
        if (r == null) {
            signal.setText(SignalService.running ? "Loading..." : "Stopped");
            signal.setTextColor(Color.WHITE);
            levels.setText("");
            past.setText("");
            return;
        }
        signal.setText(r.open > 0 ? "▲ BUY" : r.open < 0 ? "▼ SELL" : "WAIT");
        signal.setTextColor(r.open > 0 ? Color.rgb(61, 220, 132) : r.open < 0 ? Color.rgb(255, 107, 107) : Color.rgb(245, 197, 66));
        levels.setText(r.open == 0 ? "No open trade. Waiting for the next signal." : "Entry      " + SignalService.num(r.entry)
                + "\nTarget    " + SignalService.num(r.tp) + "\nStop        " + SignalService.num(r.sl));
        past.setText(r.trades == 0 ? "Past result: no trades" : String.format(Locale.US,
                "Past result: %d%% wins of %d trades, average %.2fR",
                Math.round(100.0 * r.wins / r.trades), r.trades, r.avgR));
    }

    @Override protected void onResume() {
        super.onResume();
        pair.setSelection(Math.max(0, Arrays.asList(Market.PAIRS).indexOf(prefs.getString("pair", "BTC/USD"))), false);
        frame.setSelection(prefs.getInt("frame", 2), false);
        handler.post(refresh);
    }

    @Override protected void onPause() {
        super.onPause();
        handler.removeCallbacks(refresh);
    }

    private void add(LinearLayout box, View v) {
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(-1, -2);
        lp.setMargins(0, 8, 0, 8);
        box.addView(v, lp);
    }

    private LinearLayout card(LinearLayout parent) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(32, 24, 32, 24);
        box.setBackground(Ui.round(Ui.CARD));
        add(parent, box);
        return box;
    }

    private TextView text(LinearLayout box, String s, int size, int color) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setTextColor(color);
        t.setPadding(0, 6, 0, 6);
        box.addView(t);
        return t;
    }

    private Spinner spinner(LinearLayout row, String[] items) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setBackground(Ui.round(Color.rgb(200, 210, 225)));
        s.setPadding(8, 24, 8, 24);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, -2, 1);
        lp.setMargins(4, 0, 4, 0);
        row.addView(s, lp);
        s.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                String p = (String) pair.getSelectedItem();
                int f = frame == null ? -1 : frame.getSelectedItemPosition();
                if (SignalService.running && f >= 0 && (!p.equals(prefs.getString("pair", "BTC/USD"))
                        || f != prefs.getInt("frame", 2))) SignalService.select(MainActivity.this, p, f);
            }
            @Override public void onNothingSelected(AdapterView<?> parent) { }
        });
        return s;
    }

    private void button(LinearLayout box, String label, int color, Runnable action) {
        TextView t = Ui.button(this, label, color);
        t.setOnClickListener(v -> action.run());
        add(box, t);
    }
}
