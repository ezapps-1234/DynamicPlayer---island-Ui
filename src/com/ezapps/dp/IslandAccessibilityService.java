package com.ezapps.dp;

import android.accessibilityservice.AccessibilityService;
import android.view.accessibility.AccessibilityEvent;

/**
 * ユーザー補助サービス。目的は1つだけ:
 * TYPE_ACCESSIBILITY_OVERLAY ウィンドウ（ステータスバーより上位レイヤー）を
 * 使えるようにして、島がステータスバーに重なってもタップを受けられるようにする。
 * 画面内容の読み取りはしない（設定XMLでも canRetrieveWindowContent=false）。
 */
public class IslandAccessibilityService extends AccessibilityService {
    public static IslandAccessibilityService instance;

    @Override protected void onServiceConnected() {
        instance = this;
        IslandService s = IslandService.instance;
        if (s != null) s.onAccessibilityChanged();
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) { }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(android.content.Intent intent) {
        clear();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        clear();
        super.onDestroy();
    }

    private void clear() {
        if (instance == this) instance = null;
        IslandService s = IslandService.instance;
        if (s != null) s.onAccessibilityChanged();
    }
}
