package com.mapla.signal;

/** Indicator rules. No Android code here, so it can be tested on any computer. */
public final class Engine {
    public static final class Result {
        public int dir;            // 1 BUY, -1 SELL, 0 WAIT
        public double entry, sl, tp;
        public int trades, wins;
        public double avgR;
        public int open;           // open trade: 1 BUY, -1 SELL, 0 none
        public int[] marks;        // per candle: 1 BUY, -1 SELL, 2 target hit, -2 stop hit
        public double[] ema20, ema50, rsi;
        public String name() { return dir > 0 ? "BUY" : dir < 0 ? "SELL" : "WAIT"; }
    }

    static double[] ema(double[] a, int n) {
        double k = 2.0 / (n + 1);
        double[] o = new double[a.length];
        o[0] = a[0];
        for (int i = 1; i < a.length; i++) o[i] = a[i] * k + o[i - 1] * (1 - k);
        return o;
    }

    static double[] smooth(double[] a, int n) {
        double[] o = new double[a.length];
        o[0] = a[0];
        for (int i = 1; i < a.length; i++) o[i] = (o[i - 1] * (n - 1) + a[i]) / n;
        return o;
    }

    /** Arrays are oldest first and contain closed candles only (at least 300). */
    public static Result run(double[] h, double[] l, double[] c, double costPercent) {
        int n = c.length;
        if (n < 300) throw new IllegalArgumentException("Not enough price history");
        double[] up = new double[n], down = new double[n], tr = new double[n], macd = new double[n];
        tr[0] = h[0] - l[0];
        for (int i = 1; i < n; i++) {
            double d = c[i] - c[i - 1];
            up[i] = Math.max(d, 0);
            down[i] = Math.max(-d, 0);
            tr[i] = Math.max(h[i] - l[i], Math.max(Math.abs(h[i] - c[i - 1]), Math.abs(l[i] - c[i - 1])));
        }
        double[] e9 = ema(c, 9), e20 = ema(c, 20), e50 = ema(c, 50), e200 = ema(c, 200);
        double[] e12 = ema(c, 12), e26 = ema(c, 26), gain = smooth(up, 14), loss = smooth(down, 14), atr = smooth(tr, 14);
        for (int i = 0; i < n; i++) macd[i] = e12[i] - e26[i];
        double[] ms = ema(macd, 9);

        int[] dir = new int[n];
        double[] rsiAll = new double[n];
        for (int i = 0; i < n; i++) {
            double rsi = gain[i] + loss[i] > 0 ? 100 * gain[i] / (gain[i] + loss[i]) : 50;
            rsiAll[i] = rsi;
            int votes = (e9[i] > e20[i] ? 1 : 0) + (e20[i] > e50[i] ? 1 : 0) + (c[i] > e200[i] ? 1 : 0)
                    + (macd[i] > ms[i] ? 1 : 0) + (rsi > 50 ? 1 : 0);
            dir[i] = votes >= 4 ? 1 : votes <= 1 ? -1 : 0;
        }

        Result res = new Result();
        res.marks = new int[n];
        res.ema20 = e20;
        res.ema50 = e50;
        res.rsi = rsiAll;
        double sum = 0, risk = 0;
        // One trade at a time, stop 1.5 ATR, target 3 ATR; stop counts first if one candle touches both.
        for (int i = 201; i < n; i++) {
            if (res.open != 0) {
                boolean lost = res.open > 0 ? l[i] <= res.sl : h[i] >= res.sl;
                boolean won = res.open > 0 ? h[i] >= res.tp : l[i] <= res.tp;
                if (lost || won) {
                    res.trades++;
                    if (!lost) res.wins++;
                    sum += (lost ? -1 : 2) - res.entry * costPercent / 100 / risk;
                    res.marks[i] = lost ? -2 : 2;
                    res.open = 0;
                }
            }
            if (dir[i] != 0 && dir[i] != dir[i - 1] && dir[i] != res.open && atr[i] > 0) {
                if (res.open != 0) {   // opposite signal closes the old trade
                    double r = res.open * (c[i] - res.entry) / risk - res.entry * costPercent / 100 / risk;
                    res.trades++;
                    if (r > 0) res.wins++;
                    sum += r;
                }
                res.open = dir[i];
                res.entry = c[i];
                risk = 1.5 * atr[i];
                res.sl = c[i] - dir[i] * risk;
                res.tp = c[i] + dir[i] * 2 * risk;
                res.marks[i] = dir[i];
            }
        }
        res.avgR = res.trades > 0 ? sum / res.trades : 0;
        res.dir = dir[n - 1];
        return res;
    }
}
