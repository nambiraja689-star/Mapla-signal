package com.mapla.signal;

import java.util.Locale;

/** Turns a chart symbol such as "BTCUSDT", "GOLD" or "RELIANCE" into a catalog code. */
final class Symbols {
    static String match(CharSequence text) {
        if (text == null || text.length() > 20) return null;
        String s = text.toString().trim().toUpperCase(Locale.US);
        if (s.equals("GOLD") || s.equals("XAUUSD")) return "XAUUSD";
        if (s.equals("SILVER") || s.equals("XAGUSD")) return "SI=F";
        if (s.equals("USOIL")) return "CL=F";
        if (s.equals("NIFTY")) return "^NSEI";
        if (s.equals("BANKNIFTY")) return "^NSEBANK";
        if (s.equals("SENSEX")) return "^BSESN";
        for (String[] group : Catalog.ITEMS) {
            for (String item : group) {
                String code = item.substring(0, item.indexOf('|'));
                String plain = code.replace(".NS", "");
                if (code.endsWith("-USD")) {
                    String coin = code.replace("-USD", "");
                    if (s.equals(coin + "USD") || s.equals(coin + "USDT")) return code;
                } else if (code.endsWith("=X")) {
                    if (s.equals(item.substring(item.indexOf('|') + 1).replace("/", ""))) return code;
                } else if (s.equals(plain)) {
                    return code;
                }
            }
        }
        return null;
    }
}
