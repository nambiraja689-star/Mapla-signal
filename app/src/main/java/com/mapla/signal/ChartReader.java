package com.mapla.signal;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;
import java.util.HashSet;
import java.util.Set;

/** Optional: finds the pair shown in TradingView and switches to it. Reads nothing else. */
public class ChartReader extends AccessibilityService {
    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!SignalService.running) return;
        Set<String> found = new HashSet<>();
        scan(getRootInActiveWindow(), found, 0);
        // A watchlist shows many pairs; switch only when exactly one is on screen.
        if (found.size() != 1) return;
        String pair = found.iterator().next();
        if (!pair.equals(getSharedPreferences("s", MODE_PRIVATE).getString("pair", "BTC-USD"))) {
            SignalService.select(this, pair, -1);
        }
    }

    private void scan(AccessibilityNodeInfo node, Set<String> found, int depth) {
        if (node == null || depth > 40) return;
        add(node.getText(), found);
        add(node.getContentDescription(), found);
        for (int i = 0; i < node.getChildCount(); i++) scan(node.getChild(i), found, depth + 1);
    }

    private void add(CharSequence text, Set<String> found) {
        String pair = Symbols.match(text);
        if (pair != null) found.add(pair);
    }

    @Override public void onInterrupt() { }
}
