package com.mapla.signal;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.widget.TextView;

final class Ui {
    static final int BG = Color.rgb(11, 17, 26), CARD = Color.rgb(27, 39, 56), GREEN = Color.rgb(18, 140, 82),
            RED = Color.rgb(196, 52, 62), BLUE = Color.rgb(41, 98, 255), MUTED = Color.rgb(147, 164, 186);

    static GradientDrawable round(int color) {
        GradientDrawable g = new GradientDrawable();
        g.setColor(color);
        g.setCornerRadius(28);
        return g;
    }

    static TextView button(Context c, String label, int color) {
        TextView t = new TextView(c);
        t.setText(label);
        t.setTextColor(Color.WHITE);
        t.setTextSize(14);
        t.setTypeface(Typeface.DEFAULT_BOLD);
        t.setGravity(Gravity.CENTER);
        t.setPadding(20, 30, 20, 30);
        t.setBackground(round(color));
        return t;
    }
}
