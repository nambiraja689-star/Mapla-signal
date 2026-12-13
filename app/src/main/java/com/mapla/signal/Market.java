package com.mapla.signal;

import org.json.JSONArray;
import org.json.JSONObject;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.List;

/**
 * Price download without any API key. Crypto and spot-like gold: Binance public data.
 * Stocks, forex, indices and futures: Yahoo Finance chart data (unofficial, may be delayed).
 */
final class Market {
    static final String[] FRAMES = {"1min", "5min", "15min", "30min", "1h", "4h", "1day"};
    static final long[] FRAME_MS = {60_000L, 300_000L, 900_000L, 1_800_000L, 3_600_000L, 14_400_000L, 86_400_000L};
    private static final String[] BINANCE_FRAMES = {"1m", "5m", "15m", "30m", "1h", "4h", "1d"};
    private static final String[] YAHOO_FRAMES = {"1m", "5m", "15m", "30m", "60m", "60m", "1d"};
    private static final String[] YAHOO_RANGES = {"5d", "1mo", "60d", "60d", "1y", "2y", "5y"};

    static final class Candles {
        double[] time, open, high, low, close;
        String source;
        long lastOpen;
    }

    private static String binanceSymbol(String code) {
        if (code.equals("XAUUSD")) return "PAXGUSDT";   // gold-backed token, close to spot gold
        return code.endsWith("-USD") ? code.replace("-USD", "") + "USDT" : null;
    }

    /** Returns closed candles only, oldest first. */
    static Candles load(String code, int frame) throws Exception {
        List<double[]> rows = new ArrayList<>(); // time, open, high, low, close
        String symbol = binanceSymbol(code);
        String source = code.equals("XAUUSD") ? "PAXG gold token (Binance)" : "Binance";
        if (symbol != null) {
            try {
                JSONArray a = new JSONArray(get("https://data-api.binance.vision/api/v3/klines?symbol="
                        + symbol + "&interval=" + BINANCE_FRAMES[frame] + "&limit=1000"));
                for (int i = 0; i < a.length(); i++) {
                    JSONArray k = a.getJSONArray(i);
                    rows.add(new double[]{k.getLong(0), k.getDouble(1), k.getDouble(2), k.getDouble(3), k.getDouble(4)});
                }
            } catch (Exception e) {
                if (code.equals("XAUUSD")) throw e;
                symbol = null;   // coin not on Binance: try Yahoo
            }
        }
        if (symbol == null) {
            source = "Yahoo Finance";
            yahoo(code, frame, rows);
        }
        long now = System.currentTimeMillis();
        while (!rows.isEmpty() && rows.get(rows.size() - 1)[0] + FRAME_MS[frame] > now) rows.remove(rows.size() - 1);
        if (rows.isEmpty()) throw new Exception("No data for this symbol");
        Candles c = new Candles();
        int n = rows.size();
        c.time = new double[n];
        c.open = new double[n];
        c.high = new double[n];
        c.low = new double[n];
        c.close = new double[n];
        for (int i = 0; i < n; i++) {
            double[] r = rows.get(i);
            c.time[i] = r[0];
            c.open[i] = r[1];
            c.high[i] = r[2];
            c.low[i] = r[3];
            c.close[i] = r[4];
        }
        c.source = source;
        c.lastOpen = (long) rows.get(n - 1)[0];
        return c;
    }

    private static void yahoo(String code, int frame, List<double[]> rows) throws Exception {
        JSONObject result = new JSONObject(get("https://query1.finance.yahoo.com/v8/finance/chart/"
                + URLEncoder.encode(code, "UTF-8") + "?interval=" + YAHOO_FRAMES[frame]
                + "&range=" + YAHOO_RANGES[frame])).getJSONObject("chart").getJSONArray("result").getJSONObject(0);
        JSONArray time = result.getJSONArray("timestamp");
        JSONObject q = result.getJSONObject("indicators").getJSONArray("quote").getJSONObject(0);
        JSONArray o = q.getJSONArray("open"), h = q.getJSONArray("high"), l = q.getJSONArray("low"), c = q.getJSONArray("close");
        for (int i = 0; i < time.length(); i++) {
            if (o.isNull(i) || h.isNull(i) || l.isNull(i) || c.isNull(i)) continue;
            double t = time.getLong(i) * 1000.0;
            if (frame == 5) {   // Yahoo has no 4h candles: join the 1h ones
                t -= t % FRAME_MS[5];
                if (!rows.isEmpty() && rows.get(rows.size() - 1)[0] == t) {
                    double[] last = rows.get(rows.size() - 1);
                    last[2] = Math.max(last[2], h.getDouble(i));
                    last[3] = Math.min(last[3], l.getDouble(i));
                    last[4] = c.getDouble(i);
                    continue;
                }
            }
            rows.add(new double[]{t, o.getDouble(i), h.getDouble(i), l.getDouble(i), c.getDouble(i)});
        }
    }

    /** Finds any stock, ETF, index or coin. Returns "code|name" entries. */
    static List<String> search(String text) throws Exception {
        JSONArray a = new JSONObject(get("https://query2.finance.yahoo.com/v1/finance/search?quotesCount=20&newsCount=0&q="
                + URLEncoder.encode(text, "UTF-8"))).getJSONArray("quotes");
        List<String> found = new ArrayList<>();
        for (int i = 0; i < a.length(); i++) {
            JSONObject q = a.getJSONObject(i);
            String code = q.optString("symbol");
            if (!code.isEmpty()) found.add(code + "|" + q.optString("shortname", code) + " (" + q.optString("exchange") + ")");
        }
        return found;
    }

    private static String get(String url) throws Exception {
        HttpURLConnection con = (HttpURLConnection) new URL(url).openConnection();
        con.setConnectTimeout(15000);
        con.setReadTimeout(15000);
        con.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14)");
        try {
            int code = con.getResponseCode();
            if (code >= 400) throw new Exception("Data server error " + code);
            InputStream in = con.getInputStream();
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            for (int r; (r = in.read(buf)) > 0; ) out.write(buf, 0, r);
            return out.toString("UTF-8");
        } finally {
            con.disconnect();
        }
    }
}
