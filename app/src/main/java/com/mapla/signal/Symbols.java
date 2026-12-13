package com.mapla.signal;

/** Turns a chart symbol such as "BTCUSDT" or "GOLD" into the app's pair name. */
final class Symbols {
    static String match(CharSequence text) {
        if (text == null || text.length() > 20) return null;
        String s = text.toString().trim().toUpperCase(java.util.Locale.US);
        if (s.equals("GOLD") || s.equals("XAUUSD")) return "XAU/USD";
        if (s.equals("SILVER")) return "XAG/USD";
        if (s.equals("BTCUSDT")) return "BTC/USD";
        if (s.equals("ETHUSDT")) return "ETH/USD";
        for (String p : Market.PAIRS) if (s.equals(p.replace("/", ""))) return p;
        return null;
    }
}
