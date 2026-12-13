package com.ezapps.dp;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.text.TextPaint;
import android.text.TextUtils;
import android.view.MotionEvent;
import android.view.View;

/** 島（収縮）と展開カードを1つのViewで描画。progress 0..1 でモーフィング。 */
public class IslandView extends View {

    public interface Actions {
        void onTapIsland();
        void onPlayPause();
        void onPrev();
        void onNext();
        void onSeek(float fraction);
        void onVolume(float fraction);
        void onJacketTap();
        void onSpotifyTap();
        void onSwipeUpClose();
        void onTapCardEmpty();
    }

    public Actions actions;
    public Prefs prefs;
    public float progress = 0f;      // 0=収縮 1=展開
    public boolean expanded = false;
    /** ウィンドウ下部に足した透明タッチ判定の高さ(px)。描画はこの分を除いた領域に行う。
     *  島がステータスバー内にあっても、判定だけ下に伸ばしてタップを受けやすくする。 */
    public int touchPadPx = 0;

    // media state (serviceが更新)
    public boolean hasMedia = false;
    public boolean playing = false;
    public String title = "", artist = "";
    public Bitmap art = null;
    public long positionMs = 0, durationMs = 0;
    public float volumeFrac = 0.5f;

    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final TextPaint tp = new TextPaint(Paint.ANTI_ALIAS_FLAG);
    private final RectF r = new RectF();
    private float density;

    // touch
    private float downX, downY;
    private int dragMode = 0; // 0 none 1 seek 2 volume
    private float seekPreview = -1f;

    public IslandView(Context c) {
        super(c);
        density = c.getResources().getDisplayMetrics().density;
        tp.setTypeface(Typeface.create("sans", Typeface.NORMAL));
    }

    private float dp(float v) { return v * density; }

    public int collapsedW() { return Math.round(dp(prefs.islandW())); }
    public int collapsedH() { return Math.round(dp(prefs.islandH())); }
    public int expandedW() {
        int sw = getResources().getDisplayMetrics().widthPixels;
        return Math.min(sw - Math.round(dp(24)), Math.round(dp(360)));
    }
    public int expandedH() { return Math.round(dp(200)); }

    public int currentW() { return Math.round(collapsedW() + (expandedW() - collapsedW()) * progress); }
    public int currentH() { return Math.round(collapsedH() + (expandedH() - collapsedH()) * progress); }

    @Override protected void onDraw(Canvas cv) {
        float w = getWidth(), h = Math.max(1, getHeight() - touchPadPx);
        float corner = dp(prefs.corner()) + (dp(32) - dp(prefs.corner())) * progress;
        r.set(0, 0, w, h);

        boolean glass = progress > 0.02f && prefs.expandedStyle() == 0;
        boolean transparentIsland = progress <= 0.02f && prefs.islandStyle() == 1;

        // 背景
        if (glass) {
            // LiquidGlass風: 半透明グラデーション
            LinearGradient g = new LinearGradient(0, 0, 0, h,
                    new int[]{Color.argb(190, 96, 112, 140), Color.argb(175, 52, 60, 84), Color.argb(185, 30, 34, 52)},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP);
            p.setShader(g); p.setStyle(Paint.Style.FILL);
            cv.drawRoundRect(r, corner, corner, p);
            p.setShader(null);
            // 上部の光沢ハイライト
            cv.save();
            Path clip = new Path(); clip.addRoundRect(r, corner, corner, Path.Direction.CW);
            cv.clipPath(clip);
            LinearGradient hl = new LinearGradient(0, 0, 0, h * 0.55f,
                    Color.argb(90, 255, 255, 255), Color.argb(0, 255, 255, 255), Shader.TileMode.CLAMP);
            p.setShader(hl);
            cv.drawRect(0, 0, w, h * 0.55f, p);
            p.setShader(null);
            cv.restore();
            // 縁の光
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.2f));
            p.setColor(Color.argb(150, 255, 255, 255));
            r.inset(dp(0.7f), dp(0.7f));
            cv.drawRoundRect(r, corner, corner, p);
            r.set(0, 0, w, h);
        } else if (transparentIsland) {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(36, 255, 255, 255));
            cv.drawRoundRect(r, corner, corner, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1f));
            p.setColor(Color.argb(110, 255, 255, 255));
            r.inset(dp(0.6f), dp(0.6f));
            cv.drawRoundRect(r, corner, corner, p);
            r.set(0, 0, w, h);
        } else {
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.rgb(4, 4, 6));
            cv.drawRoundRect(r, corner, corner, p);
            p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1f));
            p.setColor(Color.argb(90, 120, 120, 135));
            r.inset(dp(0.6f), dp(0.6f));
            cv.drawRoundRect(r, corner, corner, p);
            r.set(0, 0, w, h);
        }

        if (progress < 0.5f) {
            drawCollapsed(cv, w, h, 1f - progress * 2f);
        }
        if (progress > 0.35f) {
            float a = Math.min(1f, (progress - 0.35f) / 0.45f);
            cv.save();
            // 展開コンテンツは最終サイズ基準で描き、中心に合わせる
            float ew = expandedW(), eh = expandedH();
            cv.translate((w - ew) / 2f, (h - eh) / 2f);
            drawExpanded(cv, ew, eh, a);
            cv.restore();
        }
    }

    private void drawCollapsed(Canvas cv, float w, float h, float alpha) {
        int a = (int) (255 * alpha);
        float cy = h / 2f;
        if (hasMedia) {
            float s = Math.min(h - dp(10), dp(28));
            float x = dp(7);
            drawArt(cv, x, cy - s / 2, s, s / 2, a);
            // イコライザ（静止）
            float[] hs = playing ? new float[]{7, 13, 9, 15} : new float[]{4, 4, 4, 4};
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(a, 30, 215, 96));
            float ex = w - dp(34);
            for (int i = 0; i < 4; i++) {
                float bh = dp(hs[i]);
                r.set(ex + i * dp(6.5f), cy - bh / 2, ex + i * dp(6.5f) + dp(3.4f), cy + bh / 2);
                cv.drawRoundRect(r, dp(1.7f), dp(1.7f), p);
            }
        } else {
            // 音符ドット
            tp.setTextSize(dp(15));
            tp.setColor(Color.argb(a, 200, 205, 215));
            tp.setTextAlign(Paint.Align.CENTER);
            cv.drawText("♪", w / 2f, cy + dp(5.5f), tp);
        }
    }

    private void drawArt(Canvas cv, float x, float y, float s, float rad, int alpha) {
        r.set(x, y, x + s, y + s);
        if (art != null && !art.isRecycled()) {
            cv.save();
            Path clip = new Path(); clip.addRoundRect(r, rad, rad, Path.Direction.CW);
            cv.clipPath(clip);
            p.setStyle(Paint.Style.FILL); p.setAlpha(alpha);
            cv.drawBitmap(art, null, r, p);
            p.setAlpha(255);
            cv.restore();
        } else {
            LinearGradient g = new LinearGradient(x, y, x + s, y + s,
                    Color.argb(alpha, 30, 160, 120), Color.argb(alpha, 60, 80, 190), Shader.TileMode.CLAMP);
            p.setShader(g); p.setStyle(Paint.Style.FILL);
            cv.drawRoundRect(r, rad, rad, p);
            p.setShader(null);
            tp.setTextSize(s * 0.55f);
            tp.setColor(Color.argb(alpha, 255, 255, 255));
            tp.setTextAlign(Paint.Align.CENTER);
            cv.drawText("♪", x + s / 2, y + s * 0.72f, tp);
        }
    }

    // 展開レイアウト定数（dp, expandedW/H基準）
    private float seekY() { return dp(100); }
    private float controlsY() { return dp(150); }
    private float volumeY() { return dp(184); }

    private void drawExpanded(Canvas cv, float w, float h, float alphaF) {
        int a = (int) (255 * alphaF);
        if (!hasMedia) {
            tp.setTextAlign(Paint.Align.CENTER);
            tp.setTextSize(dp(30));
            tp.setColor(Color.argb(a, 140, 145, 158));
            cv.drawText("♪", w / 2, dp(58), tp);
            tp.setTextSize(dp(16));
            tp.setTypeface(Typeface.create("sans", Typeface.BOLD));
            tp.setColor(Color.argb(a, 255, 255, 255));
            cv.drawText(getContext().getString(R.string.nothing_playing), w / 2, dp(92), tp);
            tp.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            // Spotifyボタン
            float bw = dp(190), bh = dp(46);
            r.set(w / 2 - bw / 2, dp(116), w / 2 + bw / 2, dp(116) + bh);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.argb(a, 30, 215, 96));
            cv.drawRoundRect(r, bh / 2, bh / 2, p);
            tp.setTextSize(dp(16));
            tp.setTypeface(Typeface.create("sans", Typeface.BOLD));
            tp.setColor(Color.argb(a, 0, 0, 0));
            cv.drawText(getContext().getString(R.string.open_spotify), w / 2, dp(116) + bh / 2 + dp(6), tp);
            tp.setTypeface(Typeface.create("sans", Typeface.NORMAL));
            return;
        }

        float pad = dp(18);
        // ジャケット
        float js = dp(58);
        drawArt(cv, pad, dp(16), js, dp(12), a);
        // 曲名/アーティスト
        float tx = pad + js + dp(14);
        float tw = w - tx - pad;
        tp.setTextAlign(Paint.Align.LEFT);
        tp.setTypeface(Typeface.create("sans", Typeface.BOLD));
        tp.setTextSize(dp(17));
        tp.setColor(Color.argb(a, 255, 255, 255));
        String t = TextUtils.ellipsize(title, tp, tw, TextUtils.TruncateAt.END).toString();
        cv.drawText(t, tx, dp(40), tp);
        tp.setTypeface(Typeface.create("sans", Typeface.NORMAL));
        tp.setTextSize(dp(14));
        tp.setColor(Color.argb(a, 185, 190, 202));
        String ar = TextUtils.ellipsize(artist, tp, tw, TextUtils.TruncateAt.END).toString();
        cv.drawText(ar, tx, dp(64), tp);

        // 再生位置バー
        float sx0 = pad, sx1 = w - pad, sy = seekY();
        float frac = seekPreview >= 0 ? seekPreview
                : (durationMs > 0 ? Math.min(1f, (float) positionMs / durationMs) : 0f);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (a * 0.35f), 255, 255, 255));
        r.set(sx0, sy - dp(2.5f), sx1, sy + dp(2.5f));
        cv.drawRoundRect(r, dp(2.5f), dp(2.5f), p);
        p.setColor(Color.argb(a, 255, 255, 255));
        r.set(sx0, sy - dp(2.5f), sx0 + (sx1 - sx0) * frac, sy + dp(2.5f));
        cv.drawRoundRect(r, dp(2.5f), dp(2.5f), p);
        cv.drawCircle(sx0 + (sx1 - sx0) * frac, sy, dp(6), p);
        // 時間 1:21 / 3:00
        long shownPos = seekPreview >= 0 && durationMs > 0 ? (long) (seekPreview * durationMs) : positionMs;
        tp.setTextSize(dp(12.5f));
        tp.setColor(Color.argb(a, 200, 205, 215));
        cv.drawText(fmt(shownPos) + " / " + fmt(durationMs), sx0, sy + dp(20), tp);

        // コントロール
        float cy = controlsY(), cx = w / 2;
        drawPrevNext(cv, cx - dp(78), cy, true, a);
        drawPrevNext(cv, cx + dp(78), cy, false, a);
        // 再生/停止（白丸）
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(a, 255, 255, 255));
        cv.drawCircle(cx, cy, dp(27), p);
        p.setColor(Color.argb(a, 8, 8, 10));
        if (playing) {
            r.set(cx - dp(9), cy - dp(11), cx - dp(2.5f), cy + dp(11));
            cv.drawRoundRect(r, dp(2), dp(2), p);
            r.set(cx + dp(2.5f), cy - dp(11), cx + dp(9), cy + dp(11));
            cv.drawRoundRect(r, dp(2), dp(2), p);
        } else {
            Path tri = new Path();
            tri.moveTo(cx - dp(7), cy - dp(12));
            tri.lineTo(cx - dp(7), cy + dp(12));
            tri.lineTo(cx + dp(13), cy);
            tri.close();
            cv.drawPath(tri, p);
        }

        // 音量バー（小さめ）
        float vx0 = cx - dp(70), vx1 = cx + dp(70), vy = volumeY();
        // スピーカーマーク
        p.setColor(Color.argb(a, 220, 225, 235));
        Path sp = new Path();
        float sx = vx0 - dp(22);
        sp.moveTo(sx, vy - dp(3.5f)); sp.lineTo(sx + dp(5), vy - dp(3.5f));
        sp.lineTo(sx + dp(11), vy - dp(8)); sp.lineTo(sx + dp(11), vy + dp(8));
        sp.lineTo(sx + dp(5), vy + dp(3.5f)); sp.lineTo(sx, vy + dp(3.5f));
        sp.close();
        cv.drawPath(sp, p);
        p.setStyle(Paint.Style.STROKE); p.setStrokeWidth(dp(1.6f));
        r.set(sx + dp(9), vy - dp(6), sx + dp(19), vy + dp(6));
        cv.drawArc(r, -55, 110, false, p);
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb((int) (a * 0.35f), 255, 255, 255));
        r.set(vx0, vy - dp(2), vx1, vy + dp(2));
        cv.drawRoundRect(r, dp(2), dp(2), p);
        p.setColor(Color.argb(a, 255, 255, 255));
        r.set(vx0, vy - dp(2), vx0 + (vx1 - vx0) * volumeFrac, vy + dp(2));
        cv.drawRoundRect(r, dp(2), dp(2), p);
        cv.drawCircle(vx0 + (vx1 - vx0) * volumeFrac, vy, dp(5), p);
    }

    private void drawPrevNext(Canvas cv, float cx, float cy, boolean prev, int a) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(Color.argb(a, 255, 255, 255));
        float dir = prev ? -1 : 1;
        Path tri = new Path();
        tri.moveTo(cx + dir * dp(11), cy);
        tri.lineTo(cx - dir * dp(7), cy - dp(12));
        tri.lineTo(cx - dir * dp(7), cy + dp(12));
        tri.close();
        cv.drawPath(tri, p);
        r.set(cx + dir * dp(13) - dp(2.5f), cy - dp(12), cx + dir * dp(13) + dp(2.5f), cy + dp(12));
        cv.drawRoundRect(r, dp(2), dp(2), p);
    }

    static String fmt(long ms) {
        if (ms < 0) ms = 0;
        long s = ms / 1000;
        return (s / 60) + ":" + String.format("%02d", s % 60);
    }

    // ---- touch ----
    @Override public boolean onTouchEvent(MotionEvent e) {
        float x = e.getX(), y = e.getY();
        // 展開コンテンツ座標系へ変換
        float ex = x - (getWidth() - expandedW()) / 2f;
        float ey = y - (getHeight() - expandedH()) / 2f;
        float w = expandedW();
        switch (e.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = x; downY = y; dragMode = 0;
                if (expanded && hasMedia) {
                    if (Math.abs(ey - seekY()) < dp(22) && ex > dp(8) && ex < w - dp(8)) {
                        dragMode = 1;
                        seekPreview = clamp((ex - dp(18)) / (w - dp(36)));
                        invalidate();
                    } else if (Math.abs(ey - volumeY()) < dp(20) && ex > w / 2 - dp(95) && ex < w / 2 + dp(80)) {
                        dragMode = 2;
                        if (actions != null) actions.onVolume(clamp((ex - (w / 2 - dp(70))) / dp(140)));
                    }
                }
                return true;
            case MotionEvent.ACTION_MOVE:
                if (dragMode == 1) {
                    seekPreview = clamp((ex - dp(18)) / (w - dp(36)));
                    invalidate();
                } else if (dragMode == 2 && actions != null) {
                    actions.onVolume(clamp((ex - (w / 2 - dp(70))) / dp(140)));
                }
                return true;
            case MotionEvent.ACTION_UP:
                float dx = x - downX, dy = y - downY;
                if (dragMode == 1) {
                    if (actions != null && seekPreview >= 0) actions.onSeek(seekPreview);
                    seekPreview = -1; dragMode = 0; invalidate();
                    return true;
                }
                if (dragMode == 2) { dragMode = 0; return true; }
                if (expanded && dy < -dp(36) && Math.abs(dy) > Math.abs(dx)) {
                    if (actions != null) actions.onSwipeUpClose();
                    return true;
                }
                if (Math.abs(dx) > dp(24) || Math.abs(dy) > dp(24)) return true;
                // タップ判定
                if (!expanded) {
                    if (actions != null) actions.onTapIsland();
                } else if (!hasMedia) {
                    float bw = dp(190), bh = dp(46);
                    if (ex > w / 2 - bw / 2 && ex < w / 2 + bw / 2 && ey > dp(116) && ey < dp(116) + bh) {
                        if (actions != null) actions.onSpotifyTap();
                    } else if (actions != null) actions.onTapCardEmpty();
                } else {
                    float cx = w / 2, cy = controlsY();
                    if (dist(ex, ey, cx, cy) < dp(36)) { if (actions != null) actions.onPlayPause(); }
                    else if (dist(ex, ey, cx - dp(78), cy) < dp(34)) { if (actions != null) actions.onPrev(); }
                    else if (dist(ex, ey, cx + dp(78), cy) < dp(34)) { if (actions != null) actions.onNext(); }
                    else if (ex > dp(10) && ex < dp(84) && ey > dp(8) && ey < dp(82)) {
                        if (actions != null) actions.onJacketTap();
                    } else if (actions != null) actions.onTapCardEmpty();
                }
                return true;
            case MotionEvent.ACTION_CANCEL:
                dragMode = 0; seekPreview = -1; invalidate();
                return true;
        }
        return true;
    }

    private float clamp(float v) { return Math.max(0f, Math.min(1f, v)); }
    private float dist(float x1, float y1, float x2, float y2) {
        return (float) Math.hypot(x1 - x2, y1 - y2);
    }
}
