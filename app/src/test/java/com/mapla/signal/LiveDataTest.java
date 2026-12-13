package com.mapla.signal;

import org.junit.Test;
import static org.junit.Assert.assertTrue;

public class LiveDataTest {
    @Test public void everyMarketLoads() {
        String[] codes = {"BTC-USD", "XAUUSD", "GC=F", "EURUSD=X", "^NSEI", "RELIANCE.NS", "AAPL"};
        int failed = 0;
        for (String code : codes) {
            for (int frame : new int[]{2, 5, 6}) {
                try {
                    Market.Candles c = Market.load(code, frame);
                    Engine.Result r = Engine.run(c.high, c.low, c.close, 0.02);
                    System.out.println("LIVE OK " + code + " " + Market.FRAMES[frame] + " candles=" + c.close.length
                            + " last=" + c.close[c.close.length - 1] + " " + r.name());
                } catch (Exception e) {
                    failed++;
                    System.out.println("LIVE FAIL " + code + " " + Market.FRAMES[frame] + " " + e);
                }
            }
        }
        try {
            System.out.println("LIVE SEARCH " + Market.search("tata motors"));
        } catch (Exception e) {
            failed++;
            System.out.println("LIVE FAIL search " + e);
        }
        assertTrue(failed + " downloads failed", failed == 0);
    }
}
