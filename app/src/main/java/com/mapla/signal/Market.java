package com.mapla.signal;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.TimeZone;

/** Price download. BTC/ETH: Binance public data (no key). Others: Twelve Data (free key). */
final class Market {
    static final String[] PAIRS = {"BTC/USD", "ETH/USD", "EUR/USD", "GBP/USD", "USD/JPY", "USD/CHF", "AUD/USD",
            "USD/CAD", "NZD/USD", "EUR/GBP", "EUR/JPY", "GBP/JPY", "USD/INR", "XAU/USD", "XAG/USD"};
    static final String[] FRAMES = {"1min", "5min", "15min", "30min", "1h", "4h"};
    static final long[] FRAME_MS = {60_000L, 300_000L, 900_000L, 1_800_000L, 3_600_000L, 14_400_000L};
    private static final String[] BINANCE_FRAMES = {"1m", "5m", "15m", "30m", "1h", "4h"};

    static final class Candles {
        double[] time, open, high, low, close;
        String source;
        long lastOpen;
    }

    private static String binanceSymbol(String pair) {
        if (pair.startsWith("BTC")) return "BTCUSDT";
        if (pair.startsWith("ETH")) return "ETHUSDT";
        if (pair.equals("XAU/USD")) return "PAXGUSDT";   // gold-backed token, close to spot gold
        return null;
    }

    /** Returns closed candles only, oldest first. */
    static Candles load(String pair, int frame, String key) throws Exception {
        long now = System.currentTimeMillis();
        List<double[]> rows = new ArrayList<>(); // time, high, low, close, open
        String symbol = binanceSymbol(pair);
        boolean binance = symbol != null && !(pair.equals("XAU/USD") && !key.isEmpty());
        if (binance) {
            // USDT markets track the dollar price closely.
            JSONArray a = new JSONArray(get("https://data-api.binance.vision/api/v3/klines?symbol="
                    + symbol + "&interval=" + BINANCE_FRAMES[frame] + "&limit=1000"));
            for (int i = 0; i < a.length(); i++) {
                JSONArray k = a.getJSONArray(i);
                rows.add(new double[]{k.getLong(0), k.getDouble(2), k.getDouble(3), k.getDouble(4), k.getDouble(1)});
            }
        } else {
            if (key.isEmpty()) throw new Exception("This pair needs a Twelve Data API key");
            JSONObject j = new JSONObject(get("https://api.twelvedata.com/time_series?symbol=" + pair
                    + "&interval=" + FRAMES[frame] + "&outputsize=1000&timezone=UTC&apikey="
                    + URLEncoder.encode(key, "UTF-8")));
            if (!j.has("values")) throw new Exception(j.optString("message", "No data for this pair"));
            JSONArray a = j.getJSONArray("values");
            SimpleDateFormat f = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US);
            f.setTimeZone(TimeZone.getTimeZone("UTC"));
            for (int i = a.length() - 1; i >= 0; i--) {
                JSONObject v = a.getJSONObject(i);
                rows.add(new double[]{f.parse(v.getString("datetime")).getTime(),
                        v.getDouble("high"), v.getDouble("low"), v.getDouble("close"), v.getDouble("open")});
            }
        }
        while (!rows.isEmpty() && rows.get(rows.size() - 1)[0] + FRAME_MS[frame] > now) rows.remove(rows.size() - 1);
        if (rows.isEmpty()) throw new Exception("No data");
        Candles c = new Candles();
        int n = rows.size();
        c.time = new double[n];
        c.open = new double[n];
        c.source = !binance ? "Twelve Data" : pair.equals("XAU/USD") ? "PAXG gold token" : "Binance";
        c.high = new double[n];
        c.low = new double[n];
        c.close = new double[n];
        for (int i = 0; i < n; i++) {
            c.time[i] = rows.get(i)[0];
            c.high[i] = rows.get(i)[1];
            c.low[i] = rows.get(i)[2];
            c.close[i] = rows.get(i)[3];
            c.open[i] = rows.get(i)[4];
        }
        c.lastOpen = (long) rows.get(n - 1)[0];
        return c;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(15000);
        try {
            int code = con.getResponseCode();
            InputStream in = code < 400 ? con.getInputStream() : con.getErrorStream();
            if (in == null) throw new Exception("Server error " + code);
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int r; (r = in.read(buf)) > 0; ) out.write(buf, 0, r);
            if (code >= 400) throw new Exception("Server error " + code);
            return out.toString("UTF-8");
        } finally {
            con.disconnect();
        }
    }
}
