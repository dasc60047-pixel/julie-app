package com.shrinu.julie;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityNodeInfo;

public class JulieAccess extends AccessibilityService {
    public static volatile long armedUntil = 0;

    @Override
    public void onAccessibilityEvent(AccessibilityEvent e) {
        if (System.currentTimeMillis() > armedUntil) return;
        AccessibilityNodeInfo root = getRootInActiveWindow();
        if (root == null) return;
        if (tapFirst(root)) armedUntil = 0;
    }

    private boolean tapFirst(AccessibilityNodeInfo n) {
        if (n == null) return false;
        CharSequence d = n.getContentDescription();
        if (d != null && d.toString().toLowerCase().contains("play video")) {
            AccessibilityNodeInfo c = n;
            while (c != null && !c.isClickable()) c = c.getParent();
            if (c != null) return c.performAction(AccessibilityNodeInfo.ACTION_CLICK);
        }
        for (int i = 0; i < n.getChildCount(); i++) {
            if (tapFirst(n.getChild(i))) return true;
        }
        return false;
    }

    @Override
    public void onInterrupt() {}
}
