package com.mapla.signal;

import android.Manifest;
import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.text.InputType;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

public class MainActivity extends Activity {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private TextView status;
    private final Runnable refresh = new Runnable() {
        @Override public void run() {
            status.setText(SignalService.status);
            handler.postDelayed(this, 1000);
        }
    };

    @Override protected void onCreate(Bundle b) {
        super.onCreate(b);
        SharedPreferences p = getSharedPreferences("s", MODE_PRIVATE);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(40, 80, 40, 40);

        text(box, "Mapla Signal", 26);
        text(box, "Signals are often wrong. Practise on a demo account first. Not financial advice.", 14);
        Spinner pair = spinner(box, Market.PAIRS);
        pair.setSelection(Math.max(0, java.util.Arrays.asList(Market.PAIRS).indexOf(p.getString("pair", "BTC/USD"))));
        Spinner frame = spinner(box, Market.FRAMES);
        frame.setSelection(p.getInt("frame", 2));
        EditText key = new EditText(this);
        key.setHint("Twelve Data API key (not needed for BTC, ETH)");
        key.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        key.setText(p.getString("key", ""));
        box.addView(key);

        button(box, "Allow floating bubble", () -> startActivity(new Intent(
                Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + getPackageName()))));
        button(box, "Start", () -> {
            p.edit().putString("pair", (String) pair.getSelectedItem())
                    .putInt("frame", frame.getSelectedItemPosition())
                    .putString("key", key.getText().toString().trim()).apply();
            stopService(new Intent(this, SignalService.class));
            startForegroundService(new Intent(this, SignalService.class));
        });
        button(box, "Stop", () -> stopService(new Intent(this, SignalService.class)));
        status = text(box, "", 18);

        ScrollView scroll = new ScrollView(this);
        scroll.addView(box);
        setContentView(scroll);
        if (Build.VERSION.SDK_INT >= 33) requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 1);
    }

    @Override protected void onResume() { super.onResume(); handler.post(refresh); }
    @Override protected void onPause() { super.onPause(); handler.removeCallbacks(refresh); }

    private TextView text(LinearLayout box, String s, int size) {
        TextView t = new TextView(this);
        t.setText(s);
        t.setTextSize(size);
        t.setPadding(0, 12, 0, 12);
        box.addView(t);
        return t;
    }

    private Spinner spinner(LinearLayout box, String[] items) {
        Spinner s = new Spinner(this);
        s.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, items));
        s.setPadding(0, 24, 0, 24);
        box.addView(s);
        return s;
    }

    private void button(LinearLayout box, String label, Runnable action) {
        Button b = new Button(this);
        b.setText(label);
        b.setOnClickListener(v -> action.run());
        box.addView(b);
    }
}
