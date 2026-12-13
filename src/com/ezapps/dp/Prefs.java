package com.ezapps.dp;

import android.content.Context;
import android.content.SharedPreferences;

public class Prefs {
    public static final String ISLAND_STYLE = "island_style";     // 0=黒 1=透明
    public static final String EXPANDED_STYLE = "expanded_style"; // 0=LiquidGlass 1=黒
    public static final String OFFSET_X = "offset_x";             // dp -120..120
    public static final String OFFSET_Y = "offset_y";             // dp -80..120（負でステータスバー内）
    public static final String ISLAND_W = "island_w";             // dp 80..220
    public static final String ISLAND_H = "island_h";             // dp 28..60
    public static final String CORNER = "corner";                 // dp 6..30
    public static final String ANIM = "anim";                     // 0=パッと 1=iPhone風
    public static final String EXPANDED_OFFSET_X = "expanded_offset_x"; // dp -160..160（島位置への加算）
    public static final String EXPANDED_OFFSET_Y = "expanded_offset_y"; // dp -80..200（島位置への加算）

    private final SharedPreferences sp;

    public Prefs(Context c) {
        sp = c.getSharedPreferences("settings", Context.MODE_PRIVATE);
    }

    public int get(String k, int def) { return sp.getInt(k, def); }
    public void put(String k, int v) { sp.edit().putInt(k, v).apply(); }

    public int islandStyle() { return get(ISLAND_STYLE, 0); }
    public int expandedStyle() { return get(EXPANDED_STYLE, 0); }
    public int offsetX() { return get(OFFSET_X, 0); }
    public int offsetY() { return get(OFFSET_Y, 10); }
    public int islandW() { return get(ISLAND_W, 126); }
    public int islandH() { return get(ISLAND_H, 37); }
    public int corner() { return get(CORNER, 19); }
    public int anim() { return get(ANIM, 1); }
    public int expandedOffsetX() { return get(EXPANDED_OFFSET_X, 0); }
    public int expandedOffsetY() { return get(EXPANDED_OFFSET_Y, 0); }
}
